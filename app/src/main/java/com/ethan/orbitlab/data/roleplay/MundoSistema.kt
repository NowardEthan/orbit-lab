package com.ethan.orbitlab.data.roleplay

import com.ethan.orbitlab.data.roleplay.MundoRepository.ATRIBUTOS
import com.ethan.orbitlab.data.roleplay.MundoRepository.Estado
import com.ethan.orbitlab.data.roleplay.MundoRepository.Jogador
import com.ethan.orbitlab.data.roleplay.MundoRepository.Mundo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** O «Sistema» de jogo dentro do mundo: liga os avisos da cena ([Sistema]) aos atributos, ao banco e ao narrador. */

/** Vale o que está no editor; sem escolha, a premissa, o título ou os avisos que já apareceram dizem. */
fun MundoRepository.temSistema(mundo: Mundo): Boolean =
    mundo.jogo && (mundo.sistema ?: (Sistema.noMundo(mundo.titulo, mundo.premissa) || Sistema.tem(mundo.id)))

/** O que o Sistema mudou no dinheiro deste turno, pra o bloco de estado não esquecer nem repetir. */
internal data class AcertoSistema(val entradas: List<Sistema.Dinheiro> = emptyList(), val repetidas: List<String> = emptyList())

private fun lerDoBloco(e: Estado?): Sistema.Leitura = Sistema.Leitura(
    missoes = e?.missoes.orEmpty().mapNotNull { Sistema.lerMissao(it) },
    ganhos = e?.pontos.orEmpty().mapNotNull { Sistema.lerPonto(it) },
)

private fun MundoRepository.lerCena(texto: String, atributos: Collection<String>): Sistema.Leitura =
    Sistema.juntar(lerDoBloco(lerEstado(texto)), Sistema.lerAvisos(semEstado(texto), atributos))

/** Missões, pontos e atributos novos de uma narração que acabou de chegar. */
internal fun MundoRepository.aplicarSistema(mundoId: String, narracao: String, estado: Estado?): AcertoSistema {
    val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return AcertoSistema()
    if (!mundo.jogo) return AcertoSistema()
    criarAtributos(mundoId, estado?.atributos.orEmpty())
    if (mundo.sistema == false) return AcertoSistema()
    val leitura = lerCena(narracao, jogador(mundoId).nomes)
    if (leitura.vazia) return AcertoSistema()
    val antes = Sistema.dados.value[mundoId]
        // Começou agora, sem avisos antigos na história: não tem o que conferir.
        ?: Sistema.Dados(conferido = !temAvisosNaHistoria(mundoId))
    val hora = estado?.hora?.ifBlank { null } ?: _estados.value[mundoId]?.hora.orEmpty()
    val r = Sistema.aplicar(antes, leitura, hora, jogador(mundoId).nomes)
    Sistema.guardar(mundoId, r.dados)
    r.atributos.forEach { somarAtributo(mundoId, it.nome, it.quanto) }
    if (r.atributos.isNotEmpty()) {
        _aviso.value = r.atributos.joinToString(" · ") { g -> g.nome + " " + (if (g.quanto > 0) "+" else "−") + kotlin.math.abs(g.quanto) }
    }
    return AcertoSistema(r.dinheiro, r.repetidas)
}

/** Garante no banco o dinheiro que a cena creditou, e tira recompensa de missão que já tinha sido paga. */
internal fun MundoRepository.comAcerto(e: Estado, a: AcertoSistema): Estado {
    if (a.entradas.isEmpty() && a.repetidas.isEmpty()) return e
    fun entrada(m: String) = !m.trim().startsWith("-") && !m.trim().startsWith("−")
    val movimentos = e.movimentos.filterNot { m ->
        entrada(m) && a.repetidas.any { semAcento(m).contains(semAcento(it), ignoreCase = true) }
    }.toMutableList()
    val jaVieram = movimentos.filter { entrada(it) }.mapNotNull { centavosDe(it) }.toMutableList()
    a.entradas.forEach { d ->
        val v = centavosDe(d.valor)?.takeIf { it > 0 } ?: return@forEach
        if (jaVieram.remove(v)) return@forEach
        movimentos += "+%d,%02d ".format(v / 100, v % 100) + "Recompensa" + (if (d.motivo.isNotBlank()) ": ${d.motivo}" else " do Sistema")
    }
    return e.copy(movimentos = movimentos)
}

// ───────────── Atributos que a história cria ─────────────

/** «Sorte — acaso a favor dele»: o narrador criou um atributo (ou explicou um que já existe). */
internal fun MundoRepository.criarAtributos(mundoId: String, linhas: List<String>) {
    linhas.forEach { linha ->
        val nome = Sistema.nomeLimpo(linha.substringBefore(" — ").replace(Regex("[+−-]?\\d+"), ""))
        if (nome.length !in 3..20 || !nome.all { it.isLetter() || it == ' ' } || nome == Sistema.LIVRES) return@forEach
        // Contador que o app já soma (XP, pontos) não vira atributo.
        if (nome == "XP" || nome == "Pontos" || Sistema.de(mundoId).pontos.keys.any { Sistema.mesmo(it, nome) }) return@forEach
        val dica = linha.substringAfter(" — ", "").trim().take(90)
        val j = jogador(mundoId)
        val existente = j.nomes.firstOrNull { Sistema.mesmo(it, nome) }
        when {
            existente == null && j.criados.size < MAX_CRIADOS ->
                _jogadores.update { it + (mundoId to j.copy(atributos = j.atributos + (nome to 0), dicas = j.dicas + (nome to dica))) }
            existente != null && existente in j.criados && j.dicas[existente].isNullOrBlank() && dica.isNotBlank() ->
                _jogadores.update { it + (mundoId to j.copy(dicas = j.dicas + (existente to dica))) }
        }
    }
}

private const val MAX_CRIADOS = 8

private fun Jogador.somar(nome: String, quanto: Int): Jogador = when (nome) {
    Sistema.LIVRES -> copy(pontos = (pontos + quanto).coerceAtLeast(0))
    else -> copy(atributos = atributos + (nome to (valor(nome) + quanto).coerceAtLeast(0)))
}

/** Soma (ou gasta) pontos num atributo; se ele não existe, nasce aqui. */
private fun MundoRepository.somarAtributo(mundoId: String, nome: String, quanto: Int) =
    _jogadores.update { it + (mundoId to (it[mundoId] ?: Jogador()).somar(nome, quanto)) }

/** Tira um atributo que a história criou (os quatro de sempre ficam). */
fun MundoRepository.removerAtributo(mundoId: String, nome: String) {
    if (ATRIBUTOS.any { it.first == nome }) return
    _jogadores.update { m ->
        m[mundoId]?.let { j -> m + (mundoId to j.copy(atributos = j.atributos - nome, xp = j.xp - nome, dicas = j.dicas - nome)) } ?: m
    }
    gravar()
}

/** «Carisma +2, Sorte +3 (acaso a favor)»: o bônus que entra no dado, com teto. */
internal fun MundoRepository.atributosParaNarrador(mundoId: String): String {
    val j = jogador(mundoId)
    return j.nomes.joinToString(", ") { n ->
        val total = j.valor(n)
        "$n +${j.bonus(n)}" + (if (total > j.bonus(n)) " (tem $total pontos)" else "") + (j.dicas[n]?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "")
    }
}

// ───────────── Pontos de antes de o app contar ─────────────

private fun MundoRepository.narracoes(mundoId: String) = _sessoes.value[mundoId].orEmpty().filter { ehNarracao(it) }

private fun MundoRepository.temAvisosNaHistoria(mundoId: String): Boolean =
    narracoes(mundoId).any { f -> semEstado(f.texto).let { t -> t.contains('[') && !Sistema.lerAvisos(t).vazia } }

/** A história já dava pontos antes de o app contar, e ninguém conferiu o total. */
fun MundoRepository.sistemaPendente(mundoId: String): Boolean {
    val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return false
    return temSistema(mundo) && !Sistema.de(mundoId).conferido && temAvisosNaHistoria(mundoId)
}

/** Um ponto da releitura: [total] é a conta do app; [pelaLeitura], o que a IA entendeu lendo a história. */
data class ItemSistema(val nome: String, val total: Int, val pelaLeitura: Int?, val atributo: Boolean)

/** O que a releitura achou, esperando o usuário confirmar. [semIA] = só os avisos foram contados. */
data class PropostaSistema(val itens: List<ItemSistema>, val dados: Sistema.Dados, val semIA: Boolean)

private val _propostasSistema = MutableStateFlow<Map<String, PropostaSistema>>(emptyMap())
val MundoRepository.propostasSistema: StateFlow<Map<String, PropostaSistema>> get() = _propostasSistema

private val _relendoSistema = MutableStateFlow<Set<String>>(emptySet())
val MundoRepository.relendoSistema: StateFlow<Set<String>> get() = _relendoSistema

/** Relê a história: soma os avisos de cada cena e pede pra IA conferir o que ficou dito fora deles. */
fun MundoRepository.relerSistema(mundoId: String) {
    if (mundoId in _relendoSistema.value) return
    _relendoSistema.update { it + mundoId }
    scope.launch {
        try {
            val j = jogador(mundoId)
            val atuais = Sistema.de(mundoId)
            val cenas = narracoes(mundoId)
            val contado = Sistema.contarDoZero(
                cenas.map { f -> lerCena(f.texto, j.nomes) to runCatching { lerEstado(f.texto)?.hora }.getOrNull().orEmpty() }, j.nomes,
            )
            fun contador(nome: String) = j.nomes.none { Sistema.mesmo(it, nome) } && Sistema.ehContador(nome, contado)
            // Já tem um valor hoje (inclusive o que ele distribuiu): só entra o que a história deu e o app não contou.
            fun atual(nome: String) = when {
                nome == Sistema.LIVRES -> j.pontos
                contador(nome) -> atuais.pontos.entries.firstOrNull { Sistema.mesmo(it.key, nome) }?.value ?: 0
                else -> j.nomes.firstOrNull { Sistema.mesmo(it, nome) }?.let { j.valor(it) } ?: 0
            }
            val lida = conferirComIA(cenas.map { semEstado(it.texto) })
            val nomes = (contado.extrato.map { it.nome } + atuais.pontos.keys + lida?.first.orEmpty().keys)
                .distinctBy { semAcento(it.lowercase()) }
            val itens = nomes.map { n ->
                val falta = Sistema.somaDaHistoria(contado, n) - Sistema.somaDaHistoria(atuais, n)
                val ia = lida?.first?.entries?.firstOrNull { Sistema.mesmo(it.key, n) }?.value
                val soIA = contado.extrato.none { Sistema.mesmo(it.nome, n) } && atual(n) == 0
                ItemSistema(
                    j.nomes.firstOrNull { Sistema.mesmo(it, n) } ?: n,
                    if (soIA) ia ?: 0 else (atual(n) + falta).coerceAtLeast(0),
                    ia, atributo = n == Sistema.LIVRES || !contador(n),
                )
            }
            val missoes = contado.missoes + (atuais.missoes + lida?.second.orEmpty()).filter { m -> contado.missoes.none { Sistema.mesmo(it.titulo, m.titulo) } }
                .distinctBy { semAcento(it.titulo.lowercase()) }
            _propostasSistema.update { it + (mundoId to PropostaSistema(itens, contado.copy(missoes = missoes), semIA = lida == null)) }
        } finally {
            _relendoSistema.update { it - mundoId }
        }
    }
}

/** (nome → total, missões) pelo que a IA entendeu; null se não deu pra perguntar. */
private suspend fun MundoRepository.conferirComIA(cenas: List<String>): Pair<Map<String, Int>, List<Sistema.Missao>>? {
    val chave = Regex("(?i)pontos?\\b|miss[ãa]o|miss[õo]es|quest|recompensa|sistema|\\bxp\\b|sorte")
    val trechos = cenas.flatMap { t -> t.lines().filter { chave.containsMatchIn(it) } }.joinToString("\n").takeLast(9000)
    if (trechos.isBlank()) return emptyMap<String, Int>() to emptyList()
    val r = perguntarAoMural(
        buildString {
            append("Num roleplay existe um «Sistema» de jogo que dá missões, pontos e recompensas ao usuário. Leia os trechos (do mais ")
            append("antigo ao mais novo) e diga quanto ele tem HOJE de cada ponto: some o que ganhou e tire o que gastou ou perdeu. ")
            append("Recompensa só prometida não conta. A mesma recompensa repetida conta uma vez. Dinheiro não entra. Não invente.\n")
            append("Devolva SÓ um JSON: {\"pontos\":[{\"nome\":\"Sorte\",\"total\":0}],")
            append("\"missoes\":[{\"titulo\":\"\",\"situacao\":\"ativa|feita|falhou\",\"recompensa\":\"\"}]}. ")
            append("nome sem a palavra «pontos». Português do Brasil.\n\nTrechos:\n").append(trechos)
        },
        900,
    ) ?: return null
    fun itens(k: String) = r.optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty()
    val pontos = itens("pontos").mapNotNull { o ->
        val nome = Sistema.nomeLimpo(o.optString("nome")).takeIf { n -> n.any { it.isLetter() } } ?: return@mapNotNull null
        nome to o.optInt("total").coerceIn(0, 999_999)
    }.take(12).toMap()
    val missoes = itens("missoes").mapNotNull { o ->
        Sistema.lerMissao(o.optString("titulo").replace(" — ", ", ") + " — " + o.optString("situacao") + " — " + o.optString("recompensa"))
    }.take(40)
    return pontos to missoes
}

fun MundoRepository.descartarPropostaSistema(mundoId: String) = _propostasSistema.update { it - mundoId }

/** O usuário conferiu (e talvez corrigiu) os totais: passam a valer. O dinheiro do banco não muda aqui. */
fun MundoRepository.aplicarPropostaSistema(mundoId: String, totais: Map<String, Int>) {
    val p = _propostasSistema.value[mundoId] ?: return
    _propostasSistema.update { it - mundoId }
    val hora = _estados.value[mundoId]?.hora.orEmpty()
    var j = jogador(mundoId)
    val pontos = LinkedHashMap<String, Int>()
    val ajustes = Sistema.de(mundoId).extrato.filter { it.motivo == Sistema.AJUSTE }.toMutableList()
    p.itens.forEach { i ->
        val total = (totais[i.nome] ?: i.total).coerceAtLeast(0)
        if (total != i.total) ajustes += Sistema.Lancamento(i.nome, total - i.total, Sistema.AJUSTE, hora)
        when {
            !i.atributo -> pontos[i.nome] = total
            i.nome == Sistema.LIVRES -> j = j.copy(pontos = total)
            total > 0 || i.nome in j.nomes -> j = j.copy(atributos = j.atributos + (i.nome to total))
        }
    }
    _jogadores.update { it + (mundoId to j) }
    Sistema.guardar(mundoId, p.dados.copy(pontos = pontos, extrato = p.dados.extrato + ajustes, conferido = true))
    gravar()
    _aviso.value = "Pontos conferidos"
}
