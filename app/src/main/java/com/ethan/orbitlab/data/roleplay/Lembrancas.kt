package com.ethan.orbitlab.data.roleplay

import android.util.Base64
import com.ethan.orbitlab.data.PrefsRepository
import com.ethan.orbitlab.data.openrouter.OpenRouterClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.sqrt

/**
 * Memória com busca (RAG) dos mundos: lembranças curtas do que aconteceu, cada uma com quem
 * estava lá/ficou sabendo e um vetor de significado (embedding). A cada turno, busca só as
 * lembranças que têm a ver com o momento, em vez de mandar a história inteira pro modelo.
 *
 * Tudo no aparelho: um arquivo por mundo (`roleplay_lembrancas_<id>.json`).
 */
object Lembrancas {

    /** Multilíngue, barato (~US$ 0,01 por milhão de tokens) e bom em português. */
    const val MODELO_EMBEDDING = "baai/bge-m3"

    data class Lembranca(
        val id: String,
        val texto: String,
        /** Quem estava lá ou ficou sabendo (o usuário sempre sabe). */
        val quem: List<String>,
        val hora: String,
        /** 1 (detalhe) a 5 (marcante). */
        val importancia: Int,
        /** Em que fala da sessão aconteceu (pra não repetir o que já vai no histórico). */
        val ordem: Int,
        /** «cena» ou «celular». */
        val tipo: String,
        val vetor: FloatArray? = null,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Muda a cada gravação (pra tela de memória se atualizar). */
    private val _versao = kotlinx.coroutines.flow.MutableStateFlow(0)
    val versao: kotlinx.coroutines.flow.StateFlow<Int> = _versao
    private var pasta: File? = null
    private val cache = HashMap<String, MutableList<Lembranca>>()

    fun iniciar(dir: File) {
        pasta = dir
    }

    private fun arquivo(mundoId: String) = pasta?.let { File(it, "roleplay_lembrancas_$mundoId.json") }

    @Synchronized
    fun de(mundoId: String): List<Lembranca> = lista(mundoId).toList()

    @Synchronized
    private fun lista(mundoId: String): MutableList<Lembranca> = cache.getOrPut(mundoId) {
        val f = arquivo(mundoId)
        if (f == null || !f.exists()) return@getOrPut mutableListOf()
        runCatching {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Lembranca(
                    o.optString("id"), o.optString("texto"),
                    o.optJSONArray("quem")?.let { q -> (0 until q.length()).map { q.optString(it) } }.orEmpty(),
                    o.optString("hora"), o.optInt("imp", 2), o.optInt("ordem"), o.optString("tipo", "cena"),
                    o.optString("vetor").takeIf { it.isNotBlank() }?.let { decodificar(it) },
                )
            }.toMutableList()
        }.getOrElse { mutableListOf() }
    }

    private fun gravar(mundoId: String) {
        val f = arquivo(mundoId) ?: return
        val copia = synchronized(this) { lista(mundoId).toList() }
        val arr = JSONArray()
        copia.forEach { l ->
            arr.put(
                JSONObject().put("id", l.id).put("texto", l.texto).put("quem", JSONArray(l.quem)).put("hora", l.hora)
                    .put("imp", l.importancia).put("ordem", l.ordem).put("tipo", l.tipo)
                    .apply { l.vetor?.let { put("vetor", codificar(it)) } },
            )
        }
        runCatching { f.writeText(arr.toString()) }
        _versao.value++
    }

    /** Esquece o que veio da história (cenas e capítulos), mantendo as trocas pelo celular. */
    fun limparHistoria(mundoId: String) {
        synchronized(this) { lista(mundoId).removeAll { it.tipo != "celular" } }
        scope.launch { gravar(mundoId) }
    }

    fun apagarMundo(mundoId: String) {
        synchronized(this) { cache.remove(mundoId) }
        arquivo(mundoId)?.delete()
    }

    /** Apaga lembranças a partir de uma fala (quando a fala é apagada ou refeita). */
    fun esquecerDesde(mundoId: String, ordem: Int) {
        val mudou = synchronized(this) { lista(mundoId).removeAll { it.ordem >= ordem && it.tipo == "cena" } }
        if (mudou) scope.launch { gravar(mundoId) }
    }

    /**
     * Tira os capítulos que cobriam falas a partir de [ordem] (um capítulo guarda em [Lembranca.ordem]
     * quantas falas a história tinha quando foi escrito). Devolve os textos tirados.
     */
    fun esquecerCapitulosDepois(mundoId: String, ordem: Int): Set<String> {
        val tirados = synchronized(this) {
            val l = lista(mundoId)
            val fora = l.filter { it.tipo == "capitulo" && it.ordem > ordem }
            l.removeAll(fora.toSet())
            fora.map { it.texto }.toSet()
        }
        if (tirados.isNotEmpty()) scope.launch { gravar(mundoId) }
        return tirados
    }

    private fun codificar(v: FloatArray): String {
        val b = ByteBuffer.allocate(v.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        v.forEach { b.putFloat(it) }
        return Base64.encodeToString(b.array(), Base64.NO_WRAP)
    }

    private fun decodificar(s: String): FloatArray? = runCatching {
        val b = ByteBuffer.wrap(Base64.decode(s, Base64.NO_WRAP)).order(ByteOrder.LITTLE_ENDIAN)
        FloatArray(b.remaining() / 4) { b.getFloat() }
    }.getOrNull()

    private fun normalizar(v: FloatArray): FloatArray {
        var n = 0.0
        v.forEach { n += it * it }
        val r = sqrt(n).toFloat().takeIf { it > 0f } ?: return v
        return FloatArray(v.size) { v[it] / r }
    }

    private fun cosseno(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size) return 0f
        var s = 0f
        for (i in a.indices) s += a[i] * b[i]
        return s
    }

    private suspend fun vetores(textos: List<String>): List<FloatArray?> {
        val chave = PrefsRepository.roleplayChave()
        if (chave.isBlank() || textos.isEmpty()) return textos.map { null }
        val r = runCatching {
            withTimeoutOrNull(20_000) { OpenRouterClient.embeddings(chave, MODELO_EMBEDDING, textos) }
        }.getOrNull()
        return if (r == null || r.size != textos.size) textos.map { null } else r.map { normalizar(it) }
    }

    /** Guarda lembranças novas (gera os vetores numa chamada só). */
    fun guardar(mundoId: String, novas: List<Lembranca>) {
        val limpas = novas.filter { it.texto.isNotBlank() }
        if (limpas.isEmpty()) return
        scope.launch {
            val vs = vetores(limpas.map { it.texto })
            val prontas = limpas.mapIndexed { i, l -> l.copy(vetor = vs[i]) }
            synchronized(this@Lembrancas) {
                val l = lista(mundoId)
                prontas.forEach { p -> if (l.none { it.texto.equals(p.texto, ignoreCase = true) }) l += p }
            }
            // Quem ficou sem vetor (rede caiu) tenta de novo agora.
            completarVetores(mundoId)
            gravar(mundoId)
        }
    }

    private suspend fun completarVetores(mundoId: String) {
        val sem = synchronized(this) { lista(mundoId).filter { it.vetor == null }.take(64) }
        if (sem.isEmpty()) return
        val vs = vetores(sem.map { it.texto })
        if (vs.all { it == null }) return
        synchronized(this) {
            val l = lista(mundoId)
            sem.forEachIndexed { i, s ->
                val idx = l.indexOfFirst { it.id == s.id }
                if (idx >= 0 && vs[i] != null) l[idx] = l[idx].copy(vetor = vs[i])
            }
        }
    }

    fun nova(texto: String, quem: List<String>, hora: String, importancia: Int, ordem: Int, tipo: String = "cena") =
        Lembranca(UUID.randomUUID().toString(), texto.trim().take(if (tipo == "capitulo") 2500 else 400), quem.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            hora, importancia.coerceIn(1, 5), ordem, tipo)

    private fun sabe(l: Lembranca, pessoa: String): Boolean {
        val p = pessoa.substringBefore(' ')
        return l.quem.any { it.substringBefore(' ').equals(p, ignoreCase = true) }
    }

    /**
     * As lembranças que mais têm a ver com [consulta].
     * @param antesDe só lembranças anteriores a essa fala (o resto já vai inteiro no histórico).
     * @param emCena nomes de quem está na cena (ganham peso).
     * @param soDe só o que essa pessoa viveu ou soube (pro celular).
     */
    suspend fun buscar(
        mundoId: String,
        consulta: String,
        quantas: Int = 8,
        antesDe: Int = Int.MAX_VALUE,
        emCena: List<String> = emptyList(),
        soDe: String? = null,
        tipos: Set<String> = setOf("cena", "celular"),
        fora: Set<String> = emptySet(),
    ): List<Lembranca> {
        val todas = de(mundoId).filter {
            it.tipo in tipos && it.texto !in fora && (it.ordem < antesDe || it.tipo == "celular") && (soDe == null || sabe(it, soDe))
        }
        if (todas.isEmpty() || consulta.isBlank()) return emptyList()
        val q = vetores(listOf(consulta.takeLast(1500))).firstOrNull()
        val maxOrdem = todas.maxOf { it.ordem }.coerceAtLeast(1)
        val palavras = Regex("[\\p{L}][\\p{L}\\p{N}]{3,}").findAll(consulta.lowercase()).map { it.value }.toSet()
        return todas.map { l ->
            val sim = if (q != null && l.vetor != null) {
                cosseno(q, l.vetor)
            } else {
                // Sem vetor: palavras em comum (melhor que nada).
                val ps = Regex("[\\p{L}][\\p{L}\\p{N}]{3,}").findAll(l.texto.lowercase()).map { it.value }.toSet()
                if (ps.isEmpty()) 0f else (ps intersect palavras).size.toFloat() / ps.size
            }
            val bonusCena = if (emCena.any { sabe(l, it) }) 0.06f else 0f
            val nota = sim + 0.02f * l.importancia + bonusCena + 0.04f * (l.ordem.toFloat() / maxOrdem)
            l to nota
        }.sortedByDescending { it.second }.take(quantas).map { it.first }.sortedBy { it.ordem }
    }

    fun texto(ls: List<Lembranca>): String = ls.joinToString("\n") { l ->
        "- " + (if (l.hora.isNotBlank()) "[${l.hora}] " else "") + l.texto +
            (if (l.quem.isNotEmpty()) " (sabem: ${l.quem.joinToString(", ")})" else "")
    }
}
