package io.github.andrexagris.ferramentas.dados

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Uma lista de tarefas ou de compras. ordem: posição na tela, a menor primeiro. */
@Entity(tableName = "listas_tarefas")
data class ListaTarefas(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nome: String,
    val ordem: Int = 0,
    val criada: Long = System.currentTimeMillis(),
)

/** Uma tarefa. lembrete: hora do aviso (relógio de parede, em ms); fica gravado depois de avisar, para a tela mostrar que passou. */
@Entity(
    tableName = "tarefas",
    foreignKeys = [ForeignKey(entity = ListaTarefas::class, parentColumns = ["id"], childColumns = ["lista"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("lista")],
)
data class Tarefa(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lista: Long,
    val texto: String,
    val feita: Boolean = false,
    val ordem: Int = 0,
    val lembrete: Long? = null,
    /** O aviso deste lembrete já saiu: não sai de novo ao reiniciar o aparelho. */
    val avisada: Boolean = false,
    val criada: Long = System.currentTimeMillis(),
)

data class ResumoLista(val id: Long, val nome: String, val ordem: Int, val total: Int, val feitas: Int)

@Dao
interface TarefasDao {
    @Query("SELECT l.id, l.nome, l.ordem, COUNT(t.id) AS total, COALESCE(SUM(t.feita), 0) AS feitas FROM listas_tarefas l LEFT JOIN tarefas t ON t.lista = l.id GROUP BY l.id ORDER BY l.ordem, l.id")
    fun observarListas(): Flow<List<ResumoLista>>

    @Query("SELECT * FROM tarefas WHERE lista = :lista ORDER BY ordem, id")
    fun observar(lista: Long): Flow<List<Tarefa>>

    @Query("SELECT * FROM listas_tarefas ORDER BY ordem, id") suspend fun listas(): List<ListaTarefas>
    @Query("SELECT * FROM tarefas ORDER BY lista, ordem, id") suspend fun todas(): List<Tarefa>
    @Query("SELECT * FROM tarefas WHERE id = :id") suspend fun uma(id: Long): Tarefa?
    @Query("SELECT nome FROM listas_tarefas WHERE id = :id") suspend fun nomeDaLista(id: Long): String?
    @Query("SELECT * FROM tarefas WHERE lembrete IS NOT NULL AND feita = 0 AND avisada = 0") suspend fun comLembrete(): List<Tarefa>
    @Query("SELECT * FROM tarefas WHERE lista = :lista AND lembrete IS NOT NULL") suspend fun comLembreteDaLista(lista: Long): List<Tarefa>
    @Query("SELECT * FROM tarefas WHERE lista = :lista AND feita = 1") suspend fun feitasDaLista(lista: Long): List<Tarefa>

    @Insert suspend fun inserirLista(l: ListaTarefas): Long
    @Insert suspend fun inserir(t: Tarefa): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun inserirTodas(t: List<Tarefa>)
    @Insert suspend fun inserirListas(l: List<ListaTarefas>)
    @Update suspend fun atualizar(t: Tarefa)

    @Query("UPDATE listas_tarefas SET nome = :nome WHERE id = :id") suspend fun renomearLista(id: Long, nome: String)
    @Query("UPDATE listas_tarefas SET ordem = :ordem WHERE id = :id") suspend fun ordemDaLista(id: Long, ordem: Int)
    @Query("UPDATE tarefas SET ordem = :ordem WHERE id = :id") suspend fun ordemDaTarefa(id: Long, ordem: Int)
    @Query("UPDATE tarefas SET feita = :feita WHERE id = :id") suspend fun marcar(id: Long, feita: Boolean)
    @Query("UPDATE tarefas SET avisada = 1 WHERE id = :id") suspend fun marcarAvisada(id: Long)
    @Query("UPDATE tarefas SET feita = 0 WHERE lista = :lista") suspend fun desmarcarTodas(lista: Long)

    @Query("DELETE FROM listas_tarefas WHERE id = :id") suspend fun apagarLista(id: Long)
    @Query("DELETE FROM listas_tarefas") suspend fun apagarTudo()
    @Query("DELETE FROM tarefas WHERE id = :id") suspend fun apagar(id: Long)
    @Query("DELETE FROM tarefas WHERE lista = :lista AND feita = 1") suspend fun apagarFeitas(lista: Long)

    @Query("SELECT COALESCE(MAX(ordem), -1) + 1 FROM listas_tarefas") suspend fun proximaOrdemLista(): Int
    @Query("SELECT COALESCE(MAX(ordem), -1) + 1 FROM tarefas WHERE lista = :lista") suspend fun proximaOrdem(lista: Long): Int

    @Transaction suspend fun ordenarListas(ids: List<Long>) = ids.forEachIndexed { i, id -> ordemDaLista(id, i) }
    @Transaction suspend fun ordenarTarefas(ids: List<Long>) = ids.forEachIndexed { i, id -> ordemDaTarefa(id, i) }
    @Transaction suspend fun criarLista(nome: String): Long = inserirLista(ListaTarefas(nome = nome, ordem = proximaOrdemLista()))
    @Transaction suspend fun adicionar(lista: Long, texto: String, lembrete: Long? = null): Long =
        inserir(Tarefa(lista = lista, texto = texto, ordem = proximaOrdem(lista), lembrete = lembrete))
}
