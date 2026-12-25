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
            .let { t -> FALANTE.findAll(t).map { it.groupValues[1].trim() }.filterNot { Sistema.ehRotulo(it) }.toList() }
            .distinctBy { it.lowercase() }

    /** As falas de um personagem na narração (o que está entre aspas depois do nome). */
    private fun falasDe(narracao: String): List<Pair<String, String>> =
        narracao.lines().filterNot { it.trimStart().startsWith("📱") }.mapNotNull { l ->
            val m = FALANTE.find(l)?.takeUnless { Sistema.ehRotulo(it.groupValues[1]) } ?: return@mapNotNull null
            m.groupValues[1].trim() to l.substring(m.range.last + 1).replace(Regex("\\*[^*]*\\*"), "").trim()
        }

    /** Perguntas faladas pelo usuário (fora das ações entre *asteriscos*). */
    fun perguntasDoUsuario(texto: String): List<String> {
        val fala = texto.replace(Regex("\\*[^*]*\\*"), " ").replace(Regex("\\s+"), " ").trim()
        return Regex("[^.!?…]*\\?").findAll(fala).map { it.value.trim().trimStart('"', '«', '—', '-', ' ') }
            .filter { it.length in 4..200 && Regex("\\p{L}").containsMatchIn(it) }.toList().takeLast(3)
    }

    private fun primeiro(nome: String) = nome.trim().substringBefore(' ')

    /** Mesma pessoa, também por título e sobrenome («Professora Lang» = Eleanor Lang). */
    private fun mesmo(a: String, b: String) = Conhecimento.mesma(a, b)

    private fun cita(texto: String, nome: String): Boolean = Conhecimento.cita(texto, nome)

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

    // ───────────── Quem é quem e o que é só pensamento ─────────────

    /** Um laço que o usuário pode usar pra chamar alguém, e o que ele é pra essa pessoa. */
    private data class Termo(val regex: Regex, val nome: String, val usuarioE: String, val naoDevolve: String)

    private fun termo(padrao: String, nome: String, usuarioE: String, naoDevolve: String) =
        Termo(Regex("(?i)(?<![\\p{L}])(?:$padrao)(?![\\p{L}])"), nome, usuarioE, naoDevolve)

    private val TERMOS = listOf(
        termo("sogra|sogrinha|sogrona|sogrita", "sogra", "o genro ou a nora dela (namora o filho ou a filha dela)", "sogra, sogrinha"),
        termo("sogro|sogrinho|sogrão", "sogro", "o genro ou a nora dele (namora o filho ou a filha dele)", "sogro, sogrinho"),
        termo("madrasta", "madrasta", "o enteado ou a enteada dela", "madrasta"),
        termo("padrasto", "padrasto", "o enteado ou a enteada dele", "padrasto"),
        termo("cunhada|cunhadinha", "cunhada", "o cunhado ou a cunhada dela", ""),
        termo("cunhado|cunhadinho", "cunhado", "o cunhado ou a cunhada dele", ""),
        termo("tia|titia", "tia", "o sobrinho ou a sobrinha dela", "tia"),
        termo("tio|titio", "tio", "o sobrinho ou a sobrinha dele", "tio"),
        termo("vó|vovó|avó", "avó", "o neto ou a neta dela", "vó, avó"),
        termo("vô|vovô|avô", "avô", "o neto ou a neta dele", "vô, avô"),
        termo("chefe|patroa|patrão", "chefe", "o funcionário dela ou dele", "chefe"),
        termo("professora|professor|prof", "professor(a)", "o aluno ou a aluna", "professor(a)"),
    )

    private fun semAcoes(texto: String) = texto.replace(Regex("\\*[^*]*\\*"), " ")

    /** Laços que o usuário usou ao falar neste turno («minha sogra», «sogrinha», «tio»). */
    private fun termosDoUsuario(fala: String): List<Pair<Termo, String>> {
        val dita = semAcoes(fala)
        // Só quando ele CHAMA alguém assim («minha sogra», «oi tio», «sogrinha»), não quando fala de alguém.
        val chamando = Regex("(?i)(?:minha|meu|oi|olá|ola|ei|dia|tarde|noite|aí|obrigad[oa]|,|^|\\n)[\\s\"'«—-]*$")
        val carinho = Regex("(?i)(?:inha|inho|ita|ona|titia|titio|vovó|vovô)$")
        return TERMOS.mapNotNull { t ->
            t.regex.findAll(dita).firstOrNull { m ->
                carinho.containsMatchIn(m.value) || chamando.containsMatchIn(dita.substring(maxOf(0, m.range.first - 20), m.range.first))
            }?.let { t to it.value }
        }.take(2)
    }

    private val PENSA = Regex(
        "(?i)^(?:penso|pensei|pensando|fico pensando|acho que|lembro|lembrei|imagino|me pergunto|considero|" +
            "decido não|prefiro não|melhor não (?:falar|contar|dizer)|não (?:falo|conto|digo)|guardo pra mim|em pensamento|na minha cabeça)",
    )

    /** O que o usuário escreveu como pensamento («Ação: penso…», «> …»): ninguém na cena ouve. */
    fun pensamentosDoUsuario(texto: String): List<String> =
        texto.lines().mapNotNull { l ->
            val citacao = l.trimStart().startsWith(">")
            val limpo = l.trim().trimStart('>', '*', '-', '—', ' ').replace(Regex("(?i)^a[çc][ãa]o\\s*:\\s*"), "")
                .trim().trimEnd('*').trim()
            limpo.takeIf { it.length >= 6 && (citacao || PENSA.containsMatchIn(it)) }?.take(220)
        }.take(3)

    /** Laços de família que valem guardar quando o usuário chama alguém assim e a ficha ainda não tem laço. */
    private val LACOS_DE_FAMILIA = setOf("sogra", "sogro", "cunhada", "cunhado", "madrasta", "padrasto")

    /**
     * Laços novos que a fala do usuário deixa claros («Olá minha sogra» pra Helena). Só pra quem ainda não
     * tem laço anotado; «tio» e «chefe» ficam de fora porque também são gíria.
     */
    fun lacosDitos(falaUsuario: String, ultimaNarracao: String, presentes: List<String>?, vinculos: Map<String, String>): List<Pair<String, String>> {
        val alvo = quemFala(falaUsuario, ultimaNarracao, presentes).firstOrNull() ?: return emptyList()
        if (vinculos.any { mesmo(it.key, alvo) }) return emptyList()
        val t = termosDoUsuario(falaUsuario).firstOrNull { it.first.nome in LACOS_DE_FAMILIA }?.first ?: return emptyList()
        return listOf(alvo to "${t.nome} do usuário; ele é ${t.usuarioE}")
    }

    /** Quem é quem pros presentes e pra quem vai falar: o laço fixo, pra ninguém inverter. */
    private fun quemEQuem(nomes: List<String>, vinculos: Map<String, String>): List<String> =
        nomes.mapNotNull { n -> vinculos.entries.firstOrNull { mesmo(it.key, n) }?.let { primeiro(it.key) + ": " + it.value } }
            .distinct().take(6)

    // ───────────── Antes da narração: a ficha ─────────────

    fun ficha(
        mundoId: String,
        falaUsuario: String,
        ultimaNarracao: String,
        presentes: List<String>?,
        narracoesRecentes: List<String>,
        vinculos: Map<String, String> = emptyMap(),
    ): String {
        val d = de(mundoId)
        val linhas = mutableListOf<String>()
        val vaoFalar = if (falaUsuario.isNotBlank()) quemFala(falaUsuario, ultimaNarracao, presentes) else emptyList()
        val lacos = quemEQuem((vaoFalar + presentes.orEmpty() + falantes(ultimaNarracao)).distinctBy { primeiro(it).lowercase() }, vinculos)
        if (lacos.isNotEmpty()) {
            linhas += "QUEM É QUEM com o usuário (fixo; nunca inverta, nem nas falas): " + lacos.joinToString(" | ") + "."
        }
        if (presentes != null) {
            linhas += if (presentes.isEmpty()) "Presentes com você agora: ninguém. Ninguém fala na cena até alguém chegar (e chegar tem que ser narrado)."
            else "Presentes com você agora (lista fechada): ${presentes.joinToString(", ")}. Quem não está nesta lista NÃO fala na cena; " +
                "pode mandar mensagem, ou chegar, se você narrar a chegada."
        }
        if (falaUsuario.isNotBlank()) {
            val quem = vaoFalar
            if (quem.isNotEmpty()) {
                linhas += "Fala agora: ${quem.joinToString(" e ")}" + (if (quem.size == 1) " (no máximo mais uma pessoa, curta)" else "") +
                    ". Os outros presentes reagem com gesto ou ficam quietos."
            }
            termosDoUsuario(falaUsuario).forEach { (t, dito) ->
                val alvo = vaoFalar.firstOrNull() ?: presentes.orEmpty().firstOrNull { p ->
                    vinculos.entries.any { mesmo(it.key, p) && t.regex.containsMatchIn(it.value) }
                }
                val quem = alvo?.let { primeiro(it) } ?: "a pessoa com quem ele fala"
                linhas += "O usuário chamou $quem de «$dito»: é o que $quem é PRA ELE (${t.nome}); ele é ${t.usuarioE}. " +
                    (if (t.naoDevolve.isNotBlank()) "Ninguém chama o usuário de ${t.naoDevolve}. " else "") +
                    "Os outros falam de $quem pelo laço deles (a filha diz «minha mãe», não «tua sogra»)."
            }
            val pensou = pensamentosDoUsuario(falaUsuario)
            if (pensou.isNotEmpty()) {
                linhas += "Só na cabeça do usuário (ninguém ouviu, ninguém sabe, ninguém comenta): " +
                    pensou.joinToString(" | ") { "«$it»" } + ". O que ele disse em voz alta é só o resto."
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
        vinculos: Map<String, String> = emptyMap(),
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
        // Papel invertido: a sogra dizendo que o usuário é que é a sogra.
        val tuE = Regex("(?i)(?<![\\p{L}])(?:tu|você)(?![\\p{L}])[^.!?]{0,25}(?<![\\p{L}])(?:é|és)(?![\\p{L}])|(?<![\\p{L}])(?:é|és)(?![\\p{L}])[^.!?]{0,20}(?<![\\p{L}])(?:tu|você)(?![\\p{L}])")
        falasDe(narracao).forEach { (quem, fala) ->
            val v = vinculos.entries.firstOrNull { mesmo(it.key, quem) }?.value ?: return@forEach
            // Só conta o laço da própria pessoa («sogra do usuário»), não o de alguém citado entre parênteses.
            TERMOS.filter { it.naoDevolve.isNotBlank() && Regex(it.regex.pattern + "\\s+do usuário").containsMatchIn(v.substringBefore('(')) }.forEach { t ->
                val frase = Regex("[^.!?…]*").findAll(fala).map { it.value }.firstOrNull { t.regex.containsMatchIn(it) && tuE.containsMatchIn(it) }
                if (frase != null) registros += Registro(turno, "papel", "${primeiro(quem)} (${t.nome}) inverteu o laço: «${frase.trim().take(90)}»")
            }
        }
        problemasExtras.forEach { (tipo, texto) -> registros += Registro(turno, tipo, texto) }

        _dados.update {
            it + (mundoId to d.copy(turno = turno, perguntas = pendentes, conferencia = (d.conferencia + registros).takeLast(60)))
        }
        gravar()
    }

    /** Anota um registro solto no turno atual (ex.: um vazamento que o app já corrigiu). */
    fun registrar(mundoId: String, tipo: String, texto: String) {
        val d = de(mundoId)
        _dados.update { it + (mundoId to d.copy(conferencia = (d.conferencia + Registro(d.turno, tipo, texto)).takeLast(60))) }
        gravar()
    }

    // ───────────── JSON ─────────────

    private val gravador by lazy { GravadorEmFila(scope) { escreverTudo() } }

    /** Pede pra gravar: a fila junta pedidos seguidos e grava um de cada vez, sempre o estado de agora. */
    private fun gravar() {
        if (arquivo == null) return
        gravador.pedir()
    }

    private fun escreverTudo() {
        val f = arquivo ?: return
        val copia = _dados.value
        run {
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
