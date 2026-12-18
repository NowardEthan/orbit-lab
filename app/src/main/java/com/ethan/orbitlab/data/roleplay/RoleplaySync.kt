package com.ethan.orbitlab.data.roleplay

import com.ethan.orbitlab.data.PrefsRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream

/**
 * Cópia do roleplay na nuvem, pra diagnóstico (o dono pediu: assim dá pra ver a história, a memória,
 * os dossiês e o celular como estão no aparelho e entender um erro de narração sem adivinhar).
 *
 * Depois de cada turno (com uma folga pra juntar gravações), junta todos os `roleplay*.json` da pasta num
 * pacote só e sobe gzipado pro Firebase Storage do próprio usuário:
 * `users/{uid}/roleplay/diagnostico.json.gz`. Fotos não vão. A chave do OpenRouter/Groq nunca está nesses
 * arquivos (fica cifrada nas preferências). O «link de diagnóstico» é a URL de download desse arquivo.
 */
object RoleplaySync {

    private const val CAMINHO = "roleplay/diagnostico.json.gz"
    private const val FOLGA_MS = 15_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pendente: Job? = null

    data class Status(val quando: Long = 0, val bytes: Int = 0, val erro: String? = null, val enviando: Boolean = false)

    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()

    /** Marca que algo mudou: sobe daqui a pouco (várias gravações seguidas viram um envio só). */
    fun agendar(pasta: File?) {
        if (pasta == null || !PrefsRepository.roleplaySync.value) return
        synchronized(this) {
            pendente?.cancel()
            pendente = scope.launch {
                delay(FOLGA_MS)
                enviar(pasta)
            }
        }
    }

    /** O pacote: { versao, quando, arquivos: { nome: conteúdo } }. Arquivo que não é JSON vai como texto. */
    internal fun pacote(pasta: File, agora: Long = System.currentTimeMillis()): String {
        val arquivos = JSONObject()
        pasta.listFiles { f -> f.isFile && f.name.startsWith("roleplay") && f.name.endsWith(".json") }
            ?.sortedBy { it.name }
            ?.forEach { f ->
                val texto = runCatching { f.readText() }.getOrNull() ?: return@forEach
                val valor: Any = runCatching { JSONObject(texto) }.getOrElse { runCatching { org.json.JSONArray(texto) }.getOrDefault(texto) }
                arquivos.put(f.name, valor)
            }
        return JSONObject().put("versao", 1).put("quando", agora).put("arquivos", arquivos).toString()
    }

    private fun gzip(texto: String): ByteArray {
        val saida = ByteArrayOutputStream()
        GZIPOutputStream(saida).use { it.write(texto.toByteArray(Charsets.UTF_8)) }
        return saida.toByteArray()
    }

    private fun referencia() = FirebaseAuth.getInstance().currentUser?.uid?.let { uid ->
        FirebaseStorage.getInstance().reference.child("users/$uid/$CAMINHO")
    }

    /** Sobe agora. Devolve o erro (ou null se deu certo). */
    suspend fun enviar(pasta: File): String? {
        val ref = referencia() ?: return "sem login no app".also { _status.value = _status.value.copy(erro = it) }
        _status.value = _status.value.copy(enviando = true)
        return try {
            val bytes = gzip(pacote(pasta))
            ref.putBytes(bytes, StorageMetadata.Builder().setContentType("application/gzip").build()).await()
            _status.value = Status(System.currentTimeMillis(), bytes.size)
            null
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            val msg = (e.message ?: e.javaClass.simpleName).take(160)
            _status.value = _status.value.copy(erro = msg, enviando = false)
            msg
        }
    }

    /** URL de download do pacote (sobe antes, pra vir atualizado). Null se não deu. */
    suspend fun link(pasta: File?): String? {
        if (pasta != null) enviar(pasta)
        val ref = referencia() ?: return null
        return runCatching { ref.downloadUrl.await().toString() }.getOrNull()
    }
}
