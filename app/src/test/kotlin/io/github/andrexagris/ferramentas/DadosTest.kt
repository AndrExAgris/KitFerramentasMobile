package io.github.andrexagris.ferramentas

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.room.Room
import io.github.andrexagris.ferramentas.base.Ponto
import io.github.andrexagris.ferramentas.base.gpx
import io.github.andrexagris.ferramentas.base.idLembrete
import io.github.andrexagris.ferramentas.base.pontosDoGpx
import io.github.andrexagris.ferramentas.dados.Amostra
import io.github.andrexagris.ferramentas.dados.Backup
import io.github.andrexagris.ferramentas.dados.BancoDados
import io.github.andrexagris.ferramentas.dados.ItemSalvo
import io.github.andrexagris.ferramentas.dados.MIGRACAO_1_2
import io.github.andrexagris.ferramentas.dados.MIGRACAO_2_3
import io.github.andrexagris.ferramentas.dados.PreferenciasApp
import io.github.andrexagris.ferramentas.dados.dataStore
import io.github.andrexagris.ferramentas.dados.ordemDosFavoritos
import io.github.andrexagris.ferramentas.servicos.Lembretes
import io.github.andrexagris.ferramentas.servicos.PontoTrajeto
import io.github.andrexagris.ferramentas.ui.telas.encaixarOrdem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class MigracaoTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()

    /** Cria um banco de uma versão antiga pelo esquema que o Room exportou naquela versão, com dados dentro. */
    private fun bancoAntigo(versao: Int, nome: String) {
        val esquema = JSONObject(File("schemas/io.github.andrexagris.ferramentas.dados.BancoDados/$versao.json").readText()).getJSONObject("database")
        val arq = app.getDatabasePath(nome).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(arq, null).use { db ->
            val ents = esquema.getJSONArray("entities")
            for (i in 0 until ents.length()) {
                val e = ents.getJSONObject(i); val t = e.getString("tableName")
                db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", t))
                val ind = e.optJSONArray("indices")
                for (k in 0 until (ind?.length() ?: 0)) db.execSQL(ind!!.getJSONObject(k).getString("createSql").replace("\${TABLE_NAME}", t))
            }
            val s = esquema.getJSONArray("setupQueries"); for (i in 0 until s.length()) db.execSQL(s.getString(i))
            db.execSQL("INSERT INTO amostras (id, serie, tempo, v1, v2, v3, v4, texto) VALUES (7, 'pressao', 1000, 1013.25, 0, 0, 0, 'nota')")
            db.execSQL("INSERT INTO itens (id, tipo, nome, dados, criado) VALUES (3, 'host', 'Roteador', 'ip=192.168.0.1', 55)")
            db.version = versao
        }
    }

    private fun conferir(versao: Int) = runBlocking {
        val nome = "antigo-$versao.db"
        bancoAntigo(versao, nome)
        // O Room confere o esquema inteiro depois das migrações: qualquer diferença para a versão 3 falha aqui.
        val b = Room.databaseBuilder(app, BancoDados::class.java, nome).addMigrations(MIGRACAO_1_2, MIGRACAO_2_3).build()
        try {
            val a = b.amostras().todas().single()
            assertEquals(7L, a.id); assertEquals(1013.25, a.v1!!, 1e-9); assertEquals("nota", a.texto)
            val i = b.itens().todos().single()
            assertEquals("Roteador", i.nome); assertEquals("192.168.0.1", i.campos()["ip"])
            val lista = b.tarefas().criarLista("Compras")
            b.tarefas().adicionar(lista, "Arroz")
            assertEquals("Arroz", b.tarefas().todas().single().texto)
            b.tarefas().apagarLista(lista)
            assertTrue("apagar a lista leva as tarefas", b.tarefas().todas().isEmpty())
        } finally { b.close() }
    }

    @Test fun da1para3() = conferir(1)
    @Test fun da2para3() = conferir(2)
}

@RunWith(RobolectricTestRunner::class)
class BackupTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()

    private suspend fun preencher() {
        app.dataStore.edit {
            it[stringSetPreferencesKey("favoritos")] = setOf("bateria.painel", "calc.numero"); it[stringPreferencesKey("favoritos_ordem")] = "calc.numero,bateria.painel"
            it[floatPreferencesKey("medicao.regua.calibracao")] = 1.25f; it[booleanPreferencesKey("coleta.app-aberto")] = true
        }
        app.getSharedPreferences("open-design", Context.MODE_PRIVATE).edit().putString("tema", "claro").commit()
        val b = BancoDados.de(app)
        b.itens().salvar(ItemSalvo.de("host", "Servidor", mapOf("ip" to "10.0.0.2")))
        b.amostras().inserir(Amostra(serie = "pressao", tempo = 5, v1 = 1000.5))
        val l = b.tarefas().criarLista("Compras")
        b.tarefas().adicionar(l, "Café", lembrete = System.currentTimeMillis() + 3_600_000)
        File(app.filesDir, "trajetos").mkdirs(); File(app.filesDir, "trajetos/100-2500-60000.gpx").writeText("<gpx/>")
        File(app.filesDir, "assinaturas").mkdirs(); File(app.filesDir, "assinaturas/1.png").writeBytes(byteArrayOf(1, 2, 3))
    }

    private suspend fun esvaziar() {
        app.dataStore.edit { it.clear() }
        app.getSharedPreferences("open-design", Context.MODE_PRIVATE).edit().clear().commit()
        val b = BancoDados.de(app)
        b.itens().apagarTudo(); b.amostras().apagarTudo(); b.tarefas().apagarTudo()
        File(app.filesDir, "trajetos").deleteRecursively(); File(app.filesDir, "assinaturas").deleteRecursively()
    }

    private suspend fun fazer() = ByteArrayOutputStream().also { Backup.gravar(app, it) }.toByteArray()

    @Test
    fun idaEVolta() = runBlocking {
        esvaziar(); preencher()
        val arq = fazer()
        esvaziar()
        app.dataStore.edit { it[stringPreferencesKey("texto.novo")] = "depois" }
        val lido = Backup.ler(app, ByteArrayInputStream(arq))
        assertEquals(1, lido.resumo.itens); assertEquals(1, lido.resumo.tarefas); assertEquals(1, lido.resumo.trajetos); assertEquals(1, lido.resumo.assinaturas)
        Backup.restaurar(app, lido)
        assertEquals(listOf("calc.numero", "bateria.painel"), PreferenciasApp(app).favoritos.first())
        val p = app.dataStore.data.first()
        assertEquals(1.25f, p[floatPreferencesKey("medicao.regua.calibracao")]); assertEquals(true, p[booleanPreferencesKey("coleta.app-aberto")])
        assertNull("o que não estava no backup sai", p[stringPreferencesKey("texto.novo")])
        assertEquals("claro", app.getSharedPreferences("open-design", Context.MODE_PRIVATE).getString("tema", null))
        val b = BancoDados.de(app)
        assertEquals("10.0.0.2", b.itens().todos().single().campos()["ip"])
        assertEquals(1000.5, b.amostras().todas().single().v1!!, 1e-9); assertNull(b.amostras().todas().single().v2)
        assertEquals("Café", b.tarefas().todas().single().texto)
        assertEquals("<gpx/>", File(app.filesDir, "trajetos/100-2500-60000.gpx").readText())
        assertTrue(File(app.filesDir, "assinaturas/1.png").readBytes().contentEquals(byteArrayOf(1, 2, 3)))
        // Desfazer volta o que havia antes de restaurar.
        assertTrue(Backup.temAnterior(app))
        Backup.desfazer(app)
        assertEquals("depois", app.dataStore.data.first()[stringPreferencesKey("texto.novo")])
        assertTrue(b.tarefas().todas().isEmpty()); assertFalse(Backup.temAnterior(app))
    }

    private fun zip(vararg e: Pair<String, String>) = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { z -> e.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } } }.toByteArray()

    private fun recusa(b: ByteArray) { try { Backup.ler(app, ByteArrayInputStream(b)); fail("devia recusar") } catch (_: Backup.BackupInvalido) {} }

    @Test
    fun arquivoInvalidoNaoEAceito() = runBlocking {
        recusa(ByteArray(0)); recusa("qualquer coisa".toByteArray()); recusa(zip("outro.txt" to "x")); recusa(zip("dados.json" to "{quebrado"))
        recusa(zip("dados.json" to """{"app":"outro","formato":1}""")); recusa(zip("dados.json" to """{"app":"ferramentas","formato":99}"""))
        val bom = fazer(); recusa(bom.copyOf(bom.size / 3))
    }

    @Test
    fun campoErradoNaoApagaNada() = runBlocking {
        esvaziar(); preencher()
        for (j in listOf("""{"app":"ferramentas","formato":1,"itens":[{"tipo":"host"}]}""", """{"app":"ferramentas","formato":1,"ajustes":{"x":{"t":"int","v":"abc"}}}""")) {
            val lido = Backup.ler(app, ByteArrayInputStream(zip("dados.json" to j)))
            assertTrue(runCatching { Backup.restaurar(app, lido) }.isFailure)
            assertEquals(1, BancoDados.de(app).itens().todos().size)
            assertEquals(2, PreferenciasApp(app).favoritos.first().size)
        }
    }

    @Test
    fun nomeDeArquivoMaliciosoFicaDeFora() {
        val lido = Backup.ler(app, ByteArrayInputStream(zip("dados.json" to """{"app":"ferramentas","formato":1}""", "../fora.txt" to "x", "trajetos/../../x.gpx" to "x", "databases/x.db" to "x")))
        assertEquals(0, lido.resumo.trajetos)
        assertFalse(File(app.filesDir.parentFile, "fora.txt").exists())
    }

    @Test
    fun formatoUmMinimoAbre() = runBlocking {
        // Um backup da primeira versão sem alguma parte (feito à mão): o que falta fica vazio, sem erro.
        esvaziar()
        Backup.restaurar(app, Backup.ler(app, ByteArrayInputStream(zip("dados.json" to """{"app":"ferramentas","formato":1,"ajustes":{"recentes":{"t":"texto","v":"calc.juros"}}}"""))))
        assertEquals(listOf("calc.juros"), PreferenciasApp(app).recentes.first())
    }
}

@RunWith(RobolectricTestRunner::class)
class LembretesTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()

    @Test
    fun agendaAvisaUmaVezECancela() = runBlocking {
        val dao = BancoDados.de(app).tarefas()
        val alarmes = shadowOf(app.getSystemService(AlarmManager::class.java))
        val avisos = shadowOf(app.getSystemService(NotificationManager::class.java))
        alarmes.scheduledAlarms.toList().forEach { it.operation?.let { o -> app.getSystemService(AlarmManager::class.java).cancel(o) } }
        dao.apagarTudo()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val l = dao.criarLista("Casa")
        val futuro = dao.adicionar(l, "Regar", System.currentTimeMillis() + 3_600_000)
        val passado = dao.adicionar(l, "Pagar", System.currentTimeMillis() - 60_000)
        Lembretes.reagendarTodos(app)
        assertEquals("só o futuro vira alarme", 1, alarmes.scheduledAlarms.size)
        assertTrue("o vencido avisa já", avisos.getNotification(idLembrete(passado)) != null)
        assertTrue(dao.uma(passado)!!.avisada)
        // De novo: não repete o aviso.
        app.getSystemService(NotificationManager::class.java).cancelAll()
        Lembretes.reagendarTodos(app)
        assertNull(avisos.getNotification(idLembrete(passado)))
        // Alarme adiantado (a pessoa adiou): não avisa ainda.
        Lembretes.avisar(app, futuro)
        assertFalse(dao.uma(futuro)!!.avisada)
        dao.marcar(futuro, true); Lembretes.agendar(app, dao.uma(futuro)!!)
        assertTrue(alarmes.scheduledAlarms.isEmpty())
    }
}

class OrdemETrajetoTest {
    @Test
    fun ordemDosFavoritosAntigosENovos() {
        // Sem ordem gravada (antes da v0.13.0): a do catálogo.
        assertEquals(listOf("bateria.painel", "calc.juros"), ordemDosFavoritos(setOf("calc.juros", "bateria.painel"), null))
        assertEquals(listOf("calc.juros", "bateria.painel"), ordemDosFavoritos(setOf("calc.juros", "bateria.painel"), "calc.juros,texto.nao-existe"))
    }

    @Test
    fun reordenarNaoMexeNosEscondidos() {
        assertEquals(listOf("c", "x", "a", "y", "b"), encaixarOrdem(listOf("a", "x", "b", "y", "c"), listOf("c", "a", "b")))
    }

    @Test
    fun gpxVaiEVolta() {
        val p = listOf(PontoTrajeto(0, -23.5, -46.6, 700.0, 5f, null), PontoTrajeto(1000, -23.6, -46.7, null, 5f, 1f))
        assertEquals(listOf(Ponto(-23.5, -46.6), Ponto(-23.6, -46.7)), pontosDoGpx(gpx(p)))
        assertEquals(listOf(Ponto(1.0, 2.0)), pontosDoGpx("<trkpt lon='2' lat='1'/><trkpt lat=\"99\" lon=\"0\"/><trkpt lat=\"x\" lon=\"0\"/>"))
        assertTrue(pontosDoGpx("").isEmpty())
    }
}
