package com.ethan.orbitlab.data.roleplay

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Narrador assistido: o app decide o que é regra na conversa (quem está na cena, quem fala agora,
 * que pergunta sua ficou sem resposta, o que já foi perguntado) e manda uma ficha curta pro narrador.
 * Depois de cada narração, confere o que veio e registra os deslizes (por enquanto só registra).
 */
object FichaDoTurno {

    data class Pergunta(val texto: String, val para: String, val turno: Int)

    data class Registro(val turno: Int, val tipo: String, val texto: String, val quando: Long = System.currentTimeMillis())

    data class Dados(
        val turno: Int = 0,
        val perguntas: List<Pergunta> = emptyList(),
        val conferencia: List<Registro> = emptyList(),
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var arquivo: File? = null
    private val _dados = MutableStateFlow<Map<String, Dados>>(emptyMap())
    val dados: StateFlow<Map<String, Dados>> = _dados.asStateFlow()

    fun de(mundoId: String) = _dados.value[mundoId] ?: Dados()

    fun iniciar(pasta: File) {
        if (arquivo != null) return
        val f = File(pasta, "roleplay_ficha_turno.json")
        arquivo = f
        if (!f.exists()) return
        runCatching {
            val raiz = JSONObject(f.readText())
            _dados.value = raiz.keys().asSequence().associateWith { id -> ler(raiz.getJSONObject(id)) }
        }
    }

    fun apagar(mundoId: String) {
        _dados.update { it - mundoId }
        gravar()
    }

    fun restaurar(mundoId: String, d: Dados?) {
        _dados.update { if (d != null) it + (mundoId to d) else it - mundoId }
        gravar()
    }

    // ───────────── Ler a cena ─────────────

    private val FALANTE = Regex("(?m)^\\s*\\*\\*([^*:\\n]{2,40}):\\*\\*")

    /** Quem falou na narração (linhas «**Nome:**», sem as mensagens de celular). */
    fun falantes(narracao: String): List<String> =
        narracao.lines().filterNot { it.trimStart().startsWith("📱") }.joinToString("\n")
            .let { t -> FALANTE.findAll(t).map { it.groupValues[1].trim() }.toList() }
            .distinctBy { it.lowercase() }

    /** As falas de um personagem na narração (o que está entre aspas depois do nome). */
    private fun falasDe(narracao: String): List<Pair<String, String>> =
        narracao.lines().filterNot { it.trimStart().startsWith("📱") }.mapNotNull { l ->
            val m = FALANTE.find(l) ?: return@mapNotNull null
            m.groupValues[1].trim() to l.substring(m.range.last + 1).replace(Regex("\\*[^*]*\\*"), "").trim()
        }

    /** Perguntas faladas pelo usuário (fora das ações entre *asteriscos*). */
    fun perguntasDoUsuario(texto: String): List<String> {
        val fala = texto.replace(Regex("\\*[^*]*\\*"), " ").replace(Regex("\\s+"), " ").trim()
        return Regex("[^.!?…]*\\?").findAll(fala).map { it.value.trim().trimStart('"', '«', '—', '-', ' ') }
            .filter { it.length in 4..200 && Regex("\\p{L}").containsMatchIn(it) }.toList().takeLast(3)
    }

    private fun primeiro(nome: String) = nome.trim().substringBefore(' ')

    private fun mesmo(a: String, b: String) = primeiro(a).equals(primeiro(b), ignoreCase = true)

    private fun cita(texto: String, nome: String): Boolean {
        val p = primeiro(nome)
        return p.length >= 2 && Regex("(?i)(?<![\\p{L}])" + Regex.escape(p) + "(?![\\p{L}])").containsMatchIn(texto)
    }

    /**
     * Quem deve falar neste turno: quem o usuário citou; senão quem falou por último com ele.
     * Só gente presente (quando a lista existe).
     */
    fun quemFala(falaUsuario: String, ultimaNarracao: String, presentes: List<String>?): List<String> {
        val ultimos = falantes(ultimaNarracao)
        val candidatos = (presentes.orEmpty() + ultimos).distinctBy { primeiro(it).lowercase() }
        val citados = candidatos.filter { cita(falaUsuario.replace(Regex("\\*[^*]*\\*"), " "), it) || cita(falaUsuario, it) }
        val escolhidos = citados.ifEmpty { ultimos.takeLast(1) }
        return escolhidos.filter { p -> presentes == null || presentes.any { mesmo(it, p) } }.take(2)
    }

    // ───────────── Antes da narração: a ficha ─────────────

    fun ficha(mundoId: String, falaUsuario: String, ultimaNarracao: String, presentes: List<String>?, narracoesRecentes: List<String>): String {
        val d = de(mundoId)
        val linhas = mutableListOf<String>()
        if (presentes != null) {
            linhas += if (presentes.isEmpty()) "Presentes com você agora: ninguém. Ninguém fala na cena até alguém chegar (e chegar tem que ser narrado)."
            else "Presentes com você agora (lista fechada): ${presentes.joinToString(", ")}. Quem não está nesta lista NÃO fala na cena; " +
                "pode mandar mensagem, ou chegar, se você narrar a chegada."
        }
        if (falaUsuario.isNotBlank()) {
            val quem = quemFala(falaUsuario, ultimaNarracao, presentes)
            if (quem.isNotEmpty()) {
                linhas += "Fala agora: ${quem.joinToString(" e ")}" + (if (quem.size == 1) " (no máximo mais uma pessoa, curta)" else "") +
                    ". Os outros presentes reagem com gesto ou ficam quietos."
            }
            val novas = perguntasDoUsuario(falaUsuario)
            if (novas.isNotEmpty()) {
                linhas += "Responda (ou mostre por que a pessoa não responde) o que o usuário perguntou agora: " +
                    novas.joinToString(" | ") { "«$it»" } + "."
            }
        }
        val pendentes = d.perguntas.filter { p -> d.turno - p.turno in 1..4 }
        if (pendentes.isNotEmpty()) {
            linhas += "Perguntas do usuário que ficaram sem resposta nos turnos anteriores (retome se a pessoa ainda estiver aqui): " +
                pendentes.joinToString(" | ") { "«${it.texto}»" + if (it.para.isNotBlank()) " (pra ${it.para})" else "" } + "."
        }
        // O que os personagens já perguntaram: não perguntar de novo.
        val jaPerguntado = narracoesRecentes.takeLast(4).flatMap { falasDe(it) }
            .flatMap { (quem, fala) -> Regex("[^.!?…\"«»]*\\?").findAll(fala).map { primeiro(quem) + ": «" + it.value.trim() + "»" }.toList() }
            .filter { it.length < 180 }.distinct().takeLast(5)
        if (jaPerguntado.isNotEmpty()) {
            linhas += "Já perguntaram ao usuário (NÃO repita a mesma pergunta nem com outras palavras; se ele já respondeu, a conversa segue dali): " +
                jaPerguntado.joinToString(" | ") + "."
        }
        if (linhas.isEmpty()) return ""
        return "FICHA DO TURNO (o app controla; vale mais que o seu palpite):\n" + linhas.joinToString("\n") { "- $it" }
    }

    // ───────────── Depois da narração: registrar e conferir ─────────────

    fun aposNarracao(
        mundoId: String,
        narracao: String,
        falaUsuario: String,
        ultimaNarracaoAntes: String,
        presentesAntes: List<String>?,
        presentesDepois: List<String>?,
        problemasExtras: List<Pair<String, String>> = emptyList(),
    ) {
        val d = de(mundoId)
        val turno = d.turno + 1
        val falaram = falantes(narracao)
        // Perguntas novas do usuário, endereçadas a quem ele citou ou a quem falava com ele.
        val para = quemFala(falaUsuario, ultimaNarracaoAntes, presentesAntes).firstOrNull().orEmpty()
        val novas = perguntasDoUsuario(falaUsuario).map { Pergunta(it, para, turno) }
        // Respondida (pelo jeito): a pessoa a quem foi feita falou nesta narração; sem destinatário, alguém falou.
        fun respondida(p: Pergunta) = if (p.para.isNotBlank()) falaram.any { mesmo(it, p.para) } else falaram.isNotEmpty()
        val pendentes = (d.perguntas + novas).filterNot { respondida(it) }.filter { turno - it.turno <= 4 }.takeLast(6)

        val registros = mutableListOf<Registro>()
        val conhecidosAntes = presentesAntes
        if (conhecidosAntes != null) {
            val depois = presentesDepois ?: conhecidosAntes
            falaram.forEach { f ->
                val estava = conhecidosAntes.any { mesmo(it, f) } || depois.any { mesmo(it, f) }
                // Gente sem nome próprio («Moça do caixa») não conta.
                val nomeProprio = Regex("^\\p{Lu}\\p{L}+$").matches(primeiro(f)) && !f.contains(" d")
                if (!estava && nomeProprio) registros += Registro(turno, "ausente", "$f falou sem estar na cena")
            }
        }
        if (falaram.size > 3) registros += Registro(turno, "muitos", "${falaram.size} pessoas falaram no mesmo turno")
        problemasExtras.forEach { (tipo, texto) -> registros += Registro(turno, tipo, texto) }

        _dados.update {
            it + (mundoId to d.copy(turno = turno, perguntas = pendentes, conferencia = (d.conferencia + registros).takeLast(60)))
        }
        gravar()
    }

    // ───────────── JSON ─────────────

    private fun gravar() {
        val f = arquivo ?: return
        val copia = _dados.value
        scope.launch {
            runCatching {
                val raiz = JSONObject()
                copia.forEach { (id, d) ->
                    raiz.put(
                        id,
                        JSONObject().put("turno", d.turno)
                            .put("perguntas", JSONArray(d.perguntas.map { JSONObject().put("texto", it.texto).put("para", it.para).put("turno", it.turno) }))
                            .put("conferencia", JSONArray(d.conferencia.map { JSONObject().put("turno", it.turno).put("tipo", it.tipo).put("texto", it.texto).put("quando", it.quando) })),
                    )
                }
                f.writeText(raiz.toString())
            }
        }
    }

    private fun ler(o: JSONObject): Dados {
        fun objs(a: JSONArray?) = a?.let { arr -> (0 until arr.length()).mapNotNull { arr.optJSONObject(it) } }.orEmpty()
        return Dados(
            turno = o.optInt("turno"),
            perguntas = objs(o.optJSONArray("perguntas")).map { Pergunta(it.optString("texto"), it.optString("para"), it.optInt("turno")) },
            conferencia = objs(o.optJSONArray("conferencia")).map { Registro(it.optInt("turno"), it.optString("tipo"), it.optString("texto"), it.optLong("quando")) },
        )
    }
}
