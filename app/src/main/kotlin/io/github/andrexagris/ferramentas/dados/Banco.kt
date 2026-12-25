package io.github.andrexagris.ferramentas.dados

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Uma amostra de uma série temporal (histórico de bateria, pressão, sinal, medições…).
 * serie: nome da série, ex. "bateria". Até quatro valores por amostra; o significado é de cada série; null = sem valor.
 * (Não use Double.NaN: o SQLite grava NaN como NULL, e na versão 1, com colunas NOT NULL, a amostra era recusada.)
 * Tabela genérica de propósito: uma ferramenta nova com histórico não precisa de migração.
 */
@Entity(tableName = "amostras", indices = [Index("serie", "tempo")])
data class Amostra(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val serie: String,
    val tempo: Long,
    val v1: Double? = null,
    val v2: Double? = null,
    val v3: Double? = null,
    val v4: Double? = null,
    val texto: String? = null,
)

/**
 * Algo que a pessoa salvou numa ferramenta: aparelho do Wake-on-LAN, host monitorado, ponto marcado,
 * resultado de teste… tipo separa as listas; dados é texto livre (normalmente "chave=valor" por linha).
 */
@Entity(tableName = "itens", indices = [Index("tipo")])
data class ItemSalvo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tipo: String,
    val nome: String,
    val dados: String,
    val criado: Long = System.currentTimeMillis(),
) {
    fun campos(): Map<String, String> = dados.lines().mapNotNull { l -> l.indexOf('=').takeIf { it > 0 }?.let { l.substring(0, it) to l.substring(it + 1) } }.toMap()

    companion object {
        fun de(tipo: String, nome: String, campos: Map<String, Any?>, id: Long = 0) =
            ItemSalvo(id, tipo, nome, campos.entries.joinToString("\n") { "${it.key}=${it.value ?: ""}" })
    }
}

@Dao
interface AmostrasDao {
    @Insert suspend fun inserir(a: Amostra)

    @Query("SELECT * FROM amostras WHERE serie = :serie AND tempo >= :desde ORDER BY tempo")
    fun observar(serie: String, desde: Long): Flow<List<Amostra>>

    @Query("DELETE FROM amostras WHERE tempo < :antes")
    suspend fun apagarAntigas(antes: Long)

    // Backup
    @Query("SELECT * FROM amostras ORDER BY id") suspend fun todas(): List<Amostra>
    @Query("DELETE FROM amostras") suspend fun apagarTudo()
    @Insert suspend fun inserirTodas(a: List<Amostra>)
}

@Dao
interface ItensDao {
    @Upsert suspend fun salvar(i: ItemSalvo): Long

    @Query("SELECT * FROM itens WHERE tipo = :tipo ORDER BY criado DESC")
    fun observar(tipo: String): Flow<List<ItemSalvo>>

    @Query("SELECT * FROM itens WHERE tipo = :tipo ORDER BY criado DESC")
    suspend fun listar(tipo: String): List<ItemSalvo>

    @Query("DELETE FROM itens WHERE id = :id")
    suspend fun apagar(id: Long)

    // Backup
    @Query("SELECT * FROM itens ORDER BY id") suspend fun todos(): List<ItemSalvo>
    @Query("DELETE FROM itens") suspend fun apagarTudo()
    @Insert suspend fun inserirTodos(i: List<ItemSalvo>)
}

@Database(entities = [Amostra::class, ItemSalvo::class, ListaTarefas::class, Tarefa::class], version = 3, exportSchema = true)
abstract class BancoDados : RoomDatabase() {
    abstract fun amostras(): AmostrasDao
    abstract fun itens(): ItensDao
    abstract fun tarefas(): TarefasDao

    companion object {
        @Volatile private var instancia: BancoDados? = null
        fun de(contexto: Context): BancoDados = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(contexto.applicationContext, BancoDados::class.java, "ferramentas.db").addMigrations(MIGRACAO_1_2, MIGRACAO_2_3).build().also { instancia = it }
        }
    }
}

/** Nomes das séries e tipos usados hoje (para não espalhar textos soltos). */
/** Séries de versões antigas ("bateria", "host") ficam no banco até apagarAntigas levá-las (90 dias). */
object Series {
    const val PRESSAO = "pressao"          // v1 hPa
}

object Tipos {
    const val WOL = "wol"
    const val HOST = "host"
    const val PONTO = "ponto"
    const val CARREGADOR = "carregador"
    const val STANDBY = "standby"
    const val VELOCIDADE = "velocidade"
    const val SAUDE_BATERIA = "saude-bateria"
}

/** Versão 2: v1..v4 aceitam NULL (sem valor). Recria a tabela mantendo as amostras. */
val MIGRACAO_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `amostras_nova` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `serie` TEXT NOT NULL, `tempo` INTEGER NOT NULL, `v1` REAL, `v2` REAL, `v3` REAL, `v4` REAL, `texto` TEXT)")
        db.execSQL("INSERT INTO `amostras_nova` (`id`, `serie`, `tempo`, `v1`, `v2`, `v3`, `v4`, `texto`) SELECT `id`, `serie`, `tempo`, `v1`, `v2`, `v3`, `v4`, `texto` FROM `amostras`")
        db.execSQL("DROP TABLE `amostras`")
        db.execSQL("ALTER TABLE `amostras_nova` RENAME TO `amostras`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_amostras_serie_tempo` ON `amostras` (`serie`, `tempo`)")
    }
}

/** Versão 3 (v0.13.0): só cria as tabelas da Lista de tarefas; nada do que existia muda. */
val MIGRACAO_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `listas_tarefas` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nome` TEXT NOT NULL, `ordem` INTEGER NOT NULL, `criada` INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `tarefas` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `lista` INTEGER NOT NULL, `texto` TEXT NOT NULL, `feita` INTEGER NOT NULL, `ordem` INTEGER NOT NULL, `lembrete` INTEGER, `avisada` INTEGER NOT NULL, `criada` INTEGER NOT NULL, FOREIGN KEY(`lista`) REFERENCES `listas_tarefas`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tarefas_lista` ON `tarefas` (`lista`)")
    }
}
