package com.ethan.orbitlab.data.roleplay

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Histórias com um «Sistema» de jogo (missões, recompensas, pontos). O narrador escreve os avisos na cena
 * («[MISSÃO CONCLUÍDA: Conheça o campus]»); o app lê, guarda as contas e devolve os totais certos pra ele.
 * Cada missão paga uma vez só. Ponto que é qualidade da pessoa (Sorte, Carisma) vira atributo e soma no dado;
 * o resto (XP, pontos do Sistema) fica aqui como contador.
 *
 * A leitura e as contas são puras, pra dar pra testar.
 */
object Sistema {

    data class Missao(
        val titulo: String,
        /** «ativa», «feita» ou «falhou». */
        val situacao: String = ATIVA,
        val recompensa: String = "",
        val quando: String = "",
    )

    data class Lancamento(val nome: String, val quanto: Int, val motivo: String = "", val quando: String = "")

    data class Dados(
        /** Contadores que não são atributo: «XP» → 40. */
        val pontos: Map<String, Int> = emptyMap(),
        val missoes: List<Missao> = emptyList(),
        val extrato: List<Lancamento> = emptyList(),
        /** false = a história já tinha avisos antes de o app começar a contar, e ninguém conferiu o total. */
        val conferido: Boolean = false,
    ) {
        val ativas: List<Missao> get() = missoes.filter { it.situacao == ATIVA }
        val encerradas: List<Missao> get() = missoes.filter { it.situacao != ATIVA }
    }

    const val ATIVA = "ativa"
    const val FEITA = "feita"
    const val FALHOU = "falhou"

    /** Ajuste manual no extrato: não conta como ponto que veio da história. */
    const val AJUSTE = "Ajuste seu"

    /** Nome reservado pra ponto que o usuário distribui onde quiser. */
    const val LIVRES = "Pontos livres"

    // ───────────── Avisos na cena ─────────────

    enum class Tipo { MISSAO_NOVA, MISSAO_FEITA, MISSAO_FALHOU, RECOMPENSA, PONTOS, RUMOR, OUTRO }

    data class Aviso(val tipo: Tipo, val rotulo: String, val texto: String)

    private fun chave(x: String): String =
        java.text.Normalizer.normalize(x.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    /** O mesmo nome, sem ligar pra maiúscula, acento e pontuação. */
    fun mesmo(a: String, b: String) = chave(a) == chave(b)

    private const val COISA = "(?:missao|missoes|quest|recompensa|rumor|boato|sistema|penalidade|level up)"
    private val ROTULO = Regex("^(?:novo |nova |o |alerta do |aviso do )?$COISA(?: (?:nova|principal|secundaria|diaria|oculta|extra|do sistema|atualizada|aceita|recebida|concluida|completa|completada|cumprida|falhou|fracassada|expirada))*$")
    private val COMECA_ASSIM = Regex("^(?:novo |nova |alerta do |aviso do )?$COISA\\b")
    private val NAO_E_AVISO = Regex("^(?:foto|imagem|selfie|print|mensagem|msg|audio|video|lembrar|combinado|figurinha|sticker|localizacao)\\b")

    /** «[NOVO RUMOR]», «Recompensa», «Sistema»: rótulo de aviso, não nome de gente. */
    fun ehRotulo(nome: String): Boolean = nome.trim().trimStart('*').startsWith("[") || ROTULO.matches(chave(nome))

    private fun gritado(x: String): Boolean {
        val letras = x.filter { it.isLetter() }
        return letras.length >= 3 && letras.all { it.isUpperCase() }
    }

    private fun tipoDe(rotulo: String, texto: String): Tipo {
        val r = chave(rotulo)
        val fim = chave(texto.substringAfterLast(" — ", ""))
        val missao = Regex("\\b(missao|missoes|quest|objetivo)\\b").containsMatchIn(r)
        fun diz(p: String) = Regex("\\b(?:$p)").let { it.containsMatchIn(r) || (missao && it.matchEntire(fim) != null) }
        return when {
            missao && diz("(?:conclu|complet|cumprid|finaliz)\\w*") -> Tipo.MISSAO_FEITA
            missao && diz("(?:falh|fracass|expir|perdid)\\w*") -> Tipo.MISSAO_FALHOU
            missao -> Tipo.MISSAO_NOVA
            Regex("\\b(recompensa|premio|bonus)").containsMatchIn(r) -> Tipo.RECOMPENSA
            Regex("\\b(rumor|boato)").containsMatchIn(r) -> Tipo.RUMOR
            Regex("\\b(pontos?|xp|exp|experiencia|nivel|level|atributo|penalidade)\\b").containsMatchIn(r) -> Tipo.PONTOS
            else -> Tipo.OUTRO
        }
    }

    private val BOLD = Regex("^\\*\\*([^*\\n]{2,60}?)(?::\\*\\*|\\*\\*:?)\\s*(.*)$")

    /**
     * Os avisos de uma linha da narração, ou lista vazia se ela é texto comum. Aceita vários colchetes na mesma
     * linha e texto depois deles («[NOVO RUMOR] — A monitora…»).
     */
    fun avisosDaLinha(linha: String): List<Aviso> {
        val crua = linha.trim().trimStart('>', '-', '•', ' ')
        if (crua.startsWith("📱")) return emptyList()
        BOLD.find(crua)?.let { m ->
            val rotulo = m.groupValues[1].trim()
            if (!rotulo.startsWith("[") && ROTULO.matches(chave(rotulo.substringBefore(':')))) {
                val texto = listOf(rotulo.substringAfter(':', "").trim(), limpar(m.groupValues[2])).filter { it.isNotBlank() }.joinToString(" — ")
                val r = rotulo.substringBefore(':').trim()
                return if (texto.isBlank()) emptyList() else listOf(Aviso(tipoDe(r, texto), r.uppercase(), texto))
            }
        }
        var resto = crua.replace("**", "").replace("__", "").replace("`", "").trim().trim('*', '_').trim()
        if (!resto.startsWith("[")) return emptyList()
        val saida = mutableListOf<Aviso>()
        while (resto.startsWith("[")) {
            val fim = resto.indexOf(']')
            if (fim < 0) return emptyList() // ainda chegando
            val miolo = resto.substring(1, fim).trim()
            resto = resto.substring(fim + 1).trim()
            val rotulo = miolo.substringBefore(':').trim()
            val k = chave(rotulo)
            if (miolo.length !in 2..400 || NAO_E_AVISO.containsMatchIn(k) || resto.startsWith("(")) return emptyList()
            if (!COMECA_ASSIM.containsMatchIn(k) && !gritado(rotulo)) return emptyList()
            // «[TI 2024] Ana: oi» é alguém falando num grupo.
            if (!COMECA_ASSIM.containsMatchIn(k) && Regex("^\\p{Lu}[\\p{L}' -]{1,30}:\\s").containsMatchIn(resto)) return emptyList()
            val texto = miolo.substringAfter(':', "").trim()
            saida += Aviso(tipoDe(rotulo, texto), rotulo.uppercase(), texto)
        }
        val sobra = limpar(resto)
        if (sobra.isNotBlank()) {
            val u = saida.removeAt(saida.size - 1)
            saida += u.copy(texto = listOf(u.texto, sobra).filter { it.isNotBlank() }.joinToString(" — "))
        }
        return saida
    }

    private fun limpar(x: String) = x.replace("*", "").trim().trimStart('—', '–', '-', ':', ' ').trim()

    fun avisos(texto: String): List<Aviso> = texto.lines().flatMap { avisosDaLinha(it) }

    /** A cena como as outras pessoas viram: só o usuário enxerga as telas do Sistema. */
    fun semAvisos(texto: String): String {
        if (!texto.contains('[') && !texto.contains("**")) return texto
        return texto.lines().filter { avisosDaLinha(it).isEmpty() }.joinToString("\n")
    }

    // ───────────── O que os avisos valem ─────────────

    data class Ganho(val nome: String, val quanto: Int, val motivo: String = "")
    data class Dinheiro(val valor: String, val motivo: String = "")

    /** Tudo o que uma narração mudou no Sistema. */
    data class Leitura(
        val missoes: List<Missao> = emptyList(),
        val ganhos: List<Ganho> = emptyList(),
        val dinheiro: List<Dinheiro> = emptyList(),
    ) {
        val vazia: Boolean get() = missoes.isEmpty() && ganhos.isEmpty() && dinheiro.isEmpty()
    }

    private val CONTADORES = setOf(
        "xp", "exp", "experiencia", "ponto", "pontos", "sistema", "missao", "missoes", "quest", "moeda", "moedas", "credito", "creditos",
        "reputacao", "karma", "fama", "honra", "influencia", "loja", "habilidade", "evolucao", "conquista", "gacha", "nivel", "amizade", "afeto",
    )
    private val SOLTOS = setOf("atributo", "atributos", "livre", "livres", "status", "distribuir")

    /** Qualidades comuns em jogo: «+1 SORTE» vale mesmo sem a palavra «ponto». */
    private val QUALIDADES = setOf(
        "sorte", "forca", "agilidade", "inteligencia", "destreza", "constituicao", "vitalidade", "percepcao", "sabedoria", "charme",
        "resistencia", "defesa", "ataque", "intimidacao", "criatividade", "coragem", "disciplina", "carisma", "fisico", "foco", "esperteza",
    )
    private const val NUMERO = "([+−–-]?)\\s*(\\d{1,6})"
    private val COM_PONTO = Regex("(?i)(?<![\\d.,\\p{L}])$NUMERO\\s+pontos?(?:\\s+(?:de|em|do|da|no|na)\\s+([\\p{L}]+)|\\s+(livres?|extras?))?")
    private val SEM_PONTO = Regex("(?i)(?<![\\d.,\\p{L}])$NUMERO\\s+(?:de\\s+|em\\s+)?([\\p{L}]{2,})")
    private val NOME_ANTES = Regex("([\\p{L}]{2,})\\s*:?\\s*([+−])\\s*(\\d{1,4})(?![\\d.,])")
    private val VALOR = Regex("(?i)(?:[A-Z]{0,3}\\$|€|£)\\s*\\d[\\d.,]*(?:\\s*(?:mil|milh\\p{L}+|bilh\\p{L}+)\\b)?|\\d[\\d.,]*\\s*(?:mil |milh\\p{L}+ (?:de )?)?(?:reais|d[oó]lares|euros|libras)\\b")
    private val PERDA = Regex("\\b(penalidade|perd\\w+|gast\\w+|usad\\w+|consumid\\w+|descontad\\w+|debitad\\w+)\\b")

    fun nomeLimpo(bruto: String): String {
        val n = bruto.replace("*", "").trim().replace(Regex("(?i)^pontos?\\s+(?:de|em|do|da)\\s+"), "").trim(' ', '.', ',', ':', '-', '—', '"')
        if (chave(n) in SOLTOS || Regex("^pontos? (livres?|de atributos?|extras?)$").matches(chave(n))) return LIVRES
        if (chave(n) in setOf("xp", "exp", "experiencia")) return "XP"
        if (chave(n) in setOf("ponto", "pontos")) return "Pontos"
        return n.lowercase().replaceFirstChar { it.uppercase() }.take(30)
    }

    /** Pontos citados num aviso («CAD\$ 250,00 + 1 PONTO DE SORTE» → Sorte 1). */
    fun ganhosDe(texto: String, conhecidos: Collection<String> = emptyList(), perda: Boolean = false): List<Ganho> {
        var t = VALOR.replace(texto, " ")
        val saida = mutableListOf<Ganho>()
        fun somar(nome: String, sinal: String, n: String) {
            val v = n.toIntOrNull()?.takeIf { it > 0 } ?: return
            val menos = when (sinal) { "" -> perda || PERDA.containsMatchIn(chave(texto)); "+" -> false; else -> true }
            saida += Ganho(nomeLimpo(nome), if (menos) -v else v)
        }
        fun vale(nome: String) = chave(nome).let { k -> k in QUALIDADES || k in setOf("xp", "exp") || conhecidos.any { chave(it) == k } }
        COM_PONTO.findAll(t).forEach { m ->
            somar(m.groupValues[3].ifBlank { if (m.groupValues[4].isNotBlank()) "livres" else "Pontos" }, m.groupValues[1], m.groupValues[2])
        }
        t = COM_PONTO.replace(t, " ")
        SEM_PONTO.findAll(t).filter { vale(it.groupValues[3]) }.forEach { m -> somar(m.groupValues[3], m.groupValues[1], m.groupValues[2]) }
        t = SEM_PONTO.replace(t) { if (vale(it.groupValues[3])) " " else it.value }
        NOME_ANTES.findAll(t).filter { vale(it.groupValues[1]) }.forEach { m -> somar(m.groupValues[1], m.groupValues[2], m.groupValues[3]) }
        return saida
    }

    private fun tituloDe(texto: String): String =
        texto.substringBefore(" — ").replace(Regex("\\s*\\(?\\d+\\s*/\\s*\\d+\\)?\\s*$"), "").trim(' ', '"', '«', '»', '“', '”', '.').take(90)
            .let { t -> if (gritado(t)) t.lowercase().replaceFirstChar { it.uppercase() } else t }

    /** Lê os avisos da cena. Recompensa que vem junto de missão NOVA é promessa: só vale quando concluir. */
    fun lerAvisos(texto: String, conhecidos: Collection<String> = emptyList()): Leitura {
        val missoes = mutableListOf<Missao>()
        val ganhos = mutableListOf<Ganho>()
        val dinheiro = mutableListOf<Dinheiro>()
        var ultima: Int? = null
        fun receber(t: String, motivo: String, perda: Boolean = false) {
            ganhosDe(t, conhecidos, perda).forEach { ganhos += it.copy(motivo = motivo) }
            if (!perda && !PERDA.containsMatchIn(chave(t))) VALOR.findAll(t).forEach { dinheiro += Dinheiro(it.value.trim(), motivo) }
        }
        avisos(texto).forEach { a ->
            when (a.tipo) {
                Tipo.MISSAO_NOVA, Tipo.MISSAO_FEITA, Tipo.MISSAO_FALHOU -> {
                    val titulo = tituloDe(a.texto).ifBlank { return@forEach }
                    val depois = a.texto.substringAfter(" — ", "")
                    val situacao = when (a.tipo) { Tipo.MISSAO_FEITA -> FEITA; Tipo.MISSAO_FALHOU -> FALHOU; else -> ATIVA }
                    val promessa = if (situacao == ATIVA) Regex("(?i)recompensa\\s*:?\\s*(.+)$").find(depois)?.groupValues?.get(1)?.trim().orEmpty() else ""
                    missoes += Missao(titulo, situacao, promessa.take(120))
                    ultima = missoes.size - 1
                    if (situacao == FEITA && depois.isNotBlank()) receber(depois, titulo)
                }
                Tipo.RECOMPENSA -> {
                    val m = ultima?.let { missoes[it] }
                    val recebida = Regex("credit|recebid|concedid|adicionad").containsMatchIn(chave(a.rotulo + " " + a.texto))
                    if (m != null && m.recompensa.isBlank()) missoes[ultima!!] = m.copy(recompensa = a.texto.take(120))
                    if (m == null || m.situacao == FEITA || (m.situacao == ATIVA && recebida)) receber(a.texto, m?.takeIf { it.situacao == FEITA }?.titulo.orEmpty())
                }
                Tipo.PONTOS -> receber(a.rotulo + " " + a.texto, "", perda = chave(a.rotulo).contains("penalidade"))
                Tipo.OUTRO -> ganhosDe(a.rotulo + " " + a.texto, conhecidos).forEach { ganhos += it }
                Tipo.RUMOR -> Unit
            }
        }
        return Leitura(missoes, ganhos, dinheiro)
    }

    /** «+1 Sorte — Conheça o campus» do bloco de estado. */
    fun lerPonto(linha: String): Ganho? {
        val m = Regex("^([+−–-]?)\\s*(\\d{1,6})\\s+(.+)$").find(linha.trim()) ?: return null
        val nome = nomeLimpo(m.groupValues[3].substringBefore(" — ").substringBefore(" - ")).ifBlank { return null }
        if (!nome.any { it.isLetter() }) return null
        val n = m.groupValues[2].toIntOrNull()?.takeIf { it > 0 } ?: return null
        return Ganho(nome, if (m.groupValues[1].isBlank() || m.groupValues[1] == "+") n else -n, m.groupValues[3].substringAfter(" — ", "").trim().take(90))
    }

    /** «Conheça o campus — concluída» ou «Achar a chave — ativa — 1 ponto de Sorte» do bloco de estado. */
    fun lerMissao(linha: String): Missao? {
        val p = linha.split(" — ").map { it.trim() }
        val titulo = tituloDe(p[0]).ifBlank { return null }
        val s = chave(p.getOrNull(1).orEmpty())
        val situacao = when {
            Regex("^(conclu|complet|cumprid|feit|finaliz)").containsMatchIn(s) -> FEITA
            Regex("^(falh|fracass|expir|perdid|cancel)").containsMatchIn(s) -> FALHOU
            else -> ATIVA
        }
        return Missao(titulo, situacao, p.drop(2).joinToString(" — ").take(120))
    }

    /** Junta o bloco de estado com os avisos da cena, sem contar o mesmo ponto duas vezes. */
    fun juntar(doBloco: Leitura, daCena: Leitura): Leitura {
        val missoes = daCena.missoes.toMutableList()
        doBloco.missoes.forEach { m ->
            val i = missoes.indexOfFirst { mesmo(it.titulo, m.titulo) }
            if (i < 0) missoes += m
            else missoes[i] = missoes[i].let { it.copy(situacao = if (it.situacao == ATIVA) m.situacao else it.situacao, recompensa = it.recompensa.ifBlank { m.recompensa }) }
        }
        // O mesmo ponto nos dois lugares conta uma vez; o que só um dos dois disse também entra.
        val nomesNoBloco = doBloco.ganhos.map { chave(it.nome) }.toSet()
        return Leitura(missoes, doBloco.ganhos + daCena.ganhos.filter { chave(it.nome) !in nomesNoBloco }, daCena.dinheiro)
    }

    // ───────────── Fazer as contas ─────────────

    data class Resultado(
        val dados: Dados,
        /** Pontos que vão pros atributos do jogador (ou [LIVRES]). */
        val atributos: List<Ganho>,
        /** Dinheiro que o app precisa garantir no banco. */
        val dinheiro: List<Dinheiro>,
        /** Missões já pagas antes que o narrador tentou pagar de novo. */
        val repetidas: List<String>,
    )

    fun ehContador(nome: String, dados: Dados): Boolean = chave(nome) in CONTADORES || dados.pontos.keys.any { mesmo(it, nome) }

    fun aplicar(dados: Dados, l: Leitura, hora: String, atributos: Collection<String> = emptyList()): Resultado {
        val jaFeitas = dados.missoes.filter { it.situacao == FEITA }.map { it.titulo }
        val feitasAgora = l.missoes.filter { it.situacao == FEITA }.map { it.titulo }
        val repetidas = feitasAgora.filter { t -> jaFeitas.any { mesmo(it, t) } }
        // Ponto sem motivo, com uma missão só concluída na cena: é dela.
        fun motivo(m: String) = m.ifBlank { feitasAgora.singleOrNull().orEmpty() }
        fun jaPago(m: String) = m.isNotBlank() && jaFeitas.any { mesmo(it, m) }

        var missoes = dados.missoes
        l.missoes.forEach { m ->
            val i = missoes.indexOfFirst { mesmo(it.titulo, m.titulo) }
            missoes = when {
                i < 0 -> missoes + m.copy(quando = hora)
                // Missão encerrada não reabre sozinha.
                missoes[i].situacao != ATIVA -> missoes
                else -> missoes.mapIndexed { k, v ->
                    if (k != i) v else v.copy(situacao = m.situacao, recompensa = v.recompensa.ifBlank { m.recompensa }, quando = if (m.situacao != ATIVA) hora else v.quando)
                }
            }
        }
        var pontos = dados.pontos
        val extrato = dados.extrato.toMutableList()
        val pros = mutableListOf<Ganho>()
        l.ganhos.forEach { g ->
            val porque = motivo(g.motivo)
            if (g.quanto > 0 && jaPago(porque)) return@forEach
            val atributo = atributos.firstOrNull { mesmo(it, g.nome) }
            if (g.nome == LIVRES || atributo != null || !ehContador(g.nome, dados)) {
                val nome = atributo ?: g.nome
                pros += Ganho(nome, g.quanto, porque)
                extrato += Lancamento(nome, g.quanto, porque, hora)
            } else {
                val nome = pontos.keys.firstOrNull { mesmo(it, g.nome) } ?: g.nome
                val antes = pontos[nome] ?: 0
                val depois = (antes + g.quanto).coerceAtLeast(0)
                pontos = pontos + (nome to depois)
                if (depois != antes) extrato += Lancamento(nome, depois - antes, porque, hora)
            }
        }
        return Resultado(
            dados.copy(pontos = pontos, missoes = missoes.takeLast(200), extrato = extrato.takeLast(600)),
            pros,
            l.dinheiro.filterNot { jaPago(motivo(it.motivo)) }.map { it.copy(motivo = motivo(it.motivo)) },
            repetidas,
        )
    }

    /**
     * Conta a história inteira do zero, cena por cena, só pelos avisos e pelo bloco de estado de cada uma.
     * O extrato que sai daqui diz quanto cada ponto rendeu ao todo.
     */
    fun contarDoZero(cenas: List<Pair<Leitura, String>>, atributos: Collection<String>): Dados =
        cenas.fold(Dados(conferido = true)) { d, (l, hora) -> aplicar(d, l, hora, atributos).dados }

    /** Quanto a história já deu de [nome], sem os ajustes feitos à mão. */
    fun somaDaHistoria(d: Dados, nome: String): Int =
        d.extrato.filter { mesmo(it.nome, nome) && it.motivo != AJUSTE }.sumOf { it.quanto }

    // ───────────── O mundo tem um Sistema? ─────────────

    private val PISTAS = Regex(
        "(?i)\\b(litrpg|gamelit|isekai|tela azul|janela do sistema|tela do sistema|sistema (?:de jogo|de missões|de missoes|de recompensas|de pontos|de níveis|que (?:dá|da|recompensa|concede))|" +
            "(?:um|o|do) sistema\\b[^.\\n]{0,80}\\b(?:missão|missões|missoes|recompensa\\w*|pontos)|pontos de (?:sorte|sistema|atributo|experiência)|subir de nível|ganha\\w* xp|quests?)\\b",
    )

    fun noMundo(titulo: String, premissa: String): Boolean =
        chave(titulo).let { it == "o sistema" || it == "sistema" } || PISTAS.containsMatchIn(premissa)

    // ───────────── O que vai pro narrador ─────────────

    /** Os números certos, pro narrador nunca inventar total. [pendente] = a história antiga ainda não foi conferida. */
    fun paraNarrador(d: Dados, pendente: Boolean): String = buildString {
        append("\n\nSISTEMA (contas do app; são a verdade, copie e nunca invente total):")
        if (pendente) append("\nParte dos pontos antigos ainda não foi conferida pelo usuário: se precisar citar um total, siga o que a história já disse.")
        append("\nPontos: ").append(d.pontos.entries.joinToString("; ") { "${it.key} ${it.value}" }.ifBlank { "nenhum contador ainda" })
        append(" (os que são atributo estão em «Atributos do usuário»)")
        append("\nMissões ativas: ").append(
            d.ativas.takeLast(10).joinToString("; ") { it.titulo + (if (it.recompensa.isNotBlank()) " (recompensa: ${it.recompensa})" else "") }.ifBlank { "nenhuma" },
        )
        d.encerradas.takeLast(15).takeIf { it.isNotEmpty() }?.let { l ->
            append("\nMissões encerradas (já pagas; nunca conclua nem recompense de novo): ")
            append(l.joinToString("; ") { it.titulo + (if (it.situacao == FALHOU) " (falhou)" else "") })
        }
    }

    // ───────────── Guardar ─────────────

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var arquivo: File? = null
    private val _dados = MutableStateFlow<Map<String, Dados>>(emptyMap())
    val dados: StateFlow<Map<String, Dados>> = _dados.asStateFlow()

    fun de(mundoId: String) = _dados.value[mundoId] ?: Dados()

    fun tem(mundoId: String) = mundoId in _dados.value

    fun guardar(mundoId: String, d: Dados) {
        _dados.update { it + (mundoId to d) }
        gravador.pedir()
    }

    fun apagar(mundoId: String) {
        _dados.update { it - mundoId }
        gravador.pedir()
    }

    fun restaurar(mundoId: String, d: Dados?) {
        _dados.update { if (d != null) it + (mundoId to d) else it - mundoId }
        gravador.pedir()
    }

    fun iniciar(pasta: File) {
        if (arquivo != null) return
        val f = File(pasta, "roleplay_sistema.json")
        arquivo = f
        if (!f.exists()) return
        runCatching {
            val raiz = JSONObject(f.readText())
            _dados.value = raiz.keys().asSequence().associateWith { ler(raiz.getJSONObject(it)) }
        }
    }

    private val gravador = GravadorEmFila(scope) {
        arquivo?.let { f ->
            val raiz = JSONObject()
            _dados.value.forEach { (id, d) -> raiz.put(id, escrever(d)) }
            f.writeText(raiz.toString())
        }
    }

    internal fun escrever(d: Dados): JSONObject = JSONObject()
        .put("conferido", d.conferido)
        .put("pontos", JSONObject().apply { d.pontos.forEach { (k, v) -> put(k, v) } })
        .put("missoes", JSONArray().apply {
            d.missoes.forEach { put(JSONObject().put("titulo", it.titulo).put("situacao", it.situacao).put("recompensa", it.recompensa).put("quando", it.quando)) }
        })
        .put("extrato", JSONArray().apply {
            d.extrato.forEach { put(JSONObject().put("nome", it.nome).put("quanto", it.quanto).put("motivo", it.motivo).put("quando", it.quando)) }
        })

    internal fun ler(o: JSONObject): Dados {
        fun itens(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty()
        val p = o.optJSONObject("pontos") ?: JSONObject()
        return Dados(
            pontos = p.keys().asSequence().associateWith { p.optInt(it) },
            missoes = itens("missoes").map { Missao(it.optString("titulo"), it.optString("situacao", ATIVA), it.optString("recompensa"), it.optString("quando")) },
            extrato = itens("extrato").map { Lancamento(it.optString("nome"), it.optInt("quanto"), it.optString("motivo"), it.optString("quando")) },
            conferido = o.optBoolean("conferido", false),
        )
    }
}
