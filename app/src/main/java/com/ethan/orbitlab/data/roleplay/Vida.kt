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
 * Vida financeira do jogo (slice of life justo): emprego com salário que o APP paga no dia certo,
 * presença no trabalho, desempenho e custos fixos cobrados pelo relógio da história. O narrador só
 * descreve o emprego e os custos no bloco <estado>; os números e as datas são daqui.
 */
object Vida {

    data class Emprego(
        val cargo: String,
        val empresa: String = "",
        /** Quanto paga, em centavos, por [periodo]. */
        val centavos: Long = 0,
        /** «mes», «semana» ou «hora». */
        val periodo: String = "mes",
        /** Dias de trabalho (0 = domingo … 6 = sábado). */
        val dias: List<Int> = listOf(1, 2, 3, 4, 5),
        /** Início e fim do turno, em minutos desde 00:00 (null = horário livre). */
        val inicio: Int? = null,
        val fim: Int? = null,
        /** 0 a 100: sobe indo trabalhar, cai faltando. */
        val desempenho: Int = 60,
        /** Faltas seguidas (zera quando ele vai). */
        val faltasSeguidas: Int = 0,
        /** Dia do jogo em que começou. */
        val desde: Int = 1,
        /** O texto do narrador de onde veio (pra saber quando mudou). */
        val texto: String = "",
    ) {
        val horasPorTurno: Double get() = if (inicio != null && fim != null) (((fim - inicio + 1440) % 1440) / 60.0).coerceAtLeast(1.0) else 6.0
    }

    data class Custo(val nome: String, val centavos: Long, val periodo: String = "mes")

    data class EstadoVida(
        /** Dia do jogo (1, 2, 3…): conta cada virada de meia-noite. */
        val dia: Int = 1,
        val emprego: Emprego? = null,
        val custos: List<Custo> = emptyList(),
        /** Dias do período atual em que ele trabalhou de verdade (pra pagar e pra presença). */
        val diasTrabalhados: List<Int> = emptyList(),
        /** Faltas desde o último pagamento (descontam no mensal). */
        val faltasNoPeriodo: Int = 0,
        /** Horas trabalhadas desde o último pagamento (pra quem ganha por hora). */
        val horasNoPeriodo: Double = 0.0,
        /** Último aviso pra mostrar (pagamento, falta, conta), consumido pela tela. */
        val historico: List<String> = emptyList(),
        /** Horas praticadas por área de carreira («Atendimento» → 86.0). */
        val habilidades: Map<String, Double> = emptyMap(),
        val advertencias: Int = 0,
        /** Dia da última avaliação de desempenho. */
        val ultimaAvaliacao: Int = 0,
        /** O que o app decidiu e o narrador precisa contar (promoção, demissão, contratação). */
        val eventos: List<String> = emptyList(),
        /** Vagas em que ele já se candidatou (id). */
        val candidaturas: List<String> = emptyList(),
    ) {
        /** Dia do mês (1 a 30) e quantos dias faltam pro pagamento. */
        val diaDoMes: Int get() = (dia - 1) % 30 + 1
        fun diasAtePagamento(): Int? {
            val e = emprego ?: return null
            return if (e.periodo == "mes") ((DIA_PAGAMENTO - diaDoMes + 30) % 30).let { if (it == 0) 30 else it }
            else ((7 - (dia - e.desde) % 7) % 7).let { if (it == 0) 7 else it }
        }
    }

    const val DIA_PAGAMENTO = 5
    const val DIA_CONTAS = 10

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var arquivo: File? = null
    internal val _vidas = MutableStateFlow<Map<String, EstadoVida>>(emptyMap())
    val vidas: StateFlow<Map<String, EstadoVida>> = _vidas.asStateFlow()

    fun de(mundoId: String): EstadoVida = _vidas.value[mundoId] ?: EstadoVida()

    fun iniciar(pasta: File) {
        if (arquivo != null) return
        val f = File(pasta, "roleplay_vida.json")
        arquivo = f
        if (!f.exists()) return
        runCatching {
            val raiz = JSONObject(f.readText())
            _vidas.value = raiz.keys().asSequence().associateWith { id -> lerVida(raiz.getJSONObject(id)) }
        }
    }

    private fun semAcento(x: String) = java.text.Normalizer.normalize(x, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

    /** Volta a vida de um mundo pra como estava (refazer/apagar a última narração). */
    fun restaurar(mundoId: String, v: EstadoVida?) {
        _vidas.update { if (v != null) it + (mundoId to v) else it - mundoId }
        gravar()
    }

    fun apagar(mundoId: String) {
        _vidas.update { it - mundoId }
        gravar()
    }

    private val gravador by lazy { GravadorEmFila(scope) { escreverTudo() } }

    /** Pede pra gravar: a fila junta pedidos seguidos e grava um de cada vez, sempre o estado de agora. */
    internal fun gravar() {
        if (arquivo == null) return
        gravador.pedir()
    }

    private fun escreverTudo() {
        val f = arquivo ?: return
        val copia = _vidas.value
        run {
            runCatching {
                val raiz = JSONObject()
                copia.forEach { (id, v) -> raiz.put(id, vidaJson(v)) }
                f.writeText(raiz.toString())
            }
        }
    }

    // ───────────── Ler o que o narrador escreveu ─────────────

    private val DIAS_CURTOS = listOf("dom", "seg", "ter", "qua", "qui", "sex", "sab")

    /**
     * «Atendente — Café Central — R$ 1.800/mês — seg a sex 09:00-17:00» → [Emprego].
     * Tolerante: sem valor = 0 (o app avisa), sem dias = seg a sex, sem hora = horário livre.
     */
    fun lerEmprego(texto: String, dia: Int, antes: Emprego?): Emprego? {
        val t = texto.trim()
        if (t.isBlank() || t == "-" || Regex("(?i)^(nenhum|desempregad|sem (trabalho|emprego))").containsMatchIn(t)) return null
        val partes = t.split(" — ", " - ", " | ").map { it.trim() }.filter { it.isNotBlank() }
        val cargo = partes.firstOrNull()?.take(60) ?: return null
        val pedacoValor = partes.firstOrNull { Regex("\\d").containsMatchIn(it) && Regex("(?i)(r\\$|\\$|/|por |hora|m[eê]s|semana|mensal|sal[aá]rio)").containsMatchIn(it) }
        val centavos = pedacoValor?.let { MundoRepository.centavosDe(it) } ?: 0L
        val p = pedacoValor.orEmpty().lowercase()
        val periodo = when {
            Regex("/\\s*h\\b|por hora|/hora|a hora|hora\\b").containsMatchIn(p) -> "hora"
            Regex("semana|semanal").containsMatchIn(p) -> "semana"
            else -> "mes"
        }
        val empresa = partes.drop(1).firstOrNull { it != pedacoValor && !Regex("\\d{1,2}[:h]").containsMatchIn(it) }.orEmpty().take(60)
        val agenda = partes.lastOrNull { Regex("\\d{1,2}[:h]").containsMatchIn(it) || DIAS_CURTOS.any { d -> semAcento(it.lowercase()).contains(d) } }.orEmpty()
        val dias = lerDias(agenda) ?: antes?.dias ?: listOf(1, 2, 3, 4, 5)
        val horas = Regex("(\\d{1,2})\\s*[:h]\\s*(\\d{2})?\\s*(?:-|–|às|as|a|até)\\s*(\\d{1,2})\\s*[:h]?\\s*(\\d{2})?").find(agenda)
        val inicio = horas?.let { it.groupValues[1].toInt() * 60 + (it.groupValues[2].toIntOrNull() ?: 0) }
        val fim = horas?.let { it.groupValues[3].toInt() * 60 + (it.groupValues[4].toIntOrNull() ?: 0) }
        val mesmo = antes != null && antes.cargo.equals(cargo, ignoreCase = true) && antes.empresa.equals(empresa, ignoreCase = true)
        return Emprego(
            cargo = cargo,
            empresa = empresa,
            // Mesmo emprego: o salário é do app (promoção e aumento vêm da avaliação), não do texto do narrador.
            centavos = if (mesmo && antes!!.centavos > 0) antes.centavos else centavos,
            periodo = if (mesmo && antes!!.centavos > 0) antes.periodo else periodo,
            dias = dias,
            inicio = inicio,
            fim = fim,
            desempenho = if (mesmo) antes!!.desempenho else 60,
            faltasSeguidas = if (mesmo) antes!!.faltasSeguidas else 0,
            desde = if (mesmo) antes!!.desde else dia,
            texto = t,
        )
    }

    private fun lerDias(texto: String): List<Int>? {
        val t = semAcento(texto.lowercase())
        if (Regex("todo dia|todos os dias|diari").containsMatchIn(t)) return (0..6).toList()
        val faixa = Regex("(dom|seg|ter|qua|qui|sex|sab)\\w*\\s*(?:a|à|-|–|ate)\\s*(dom|seg|ter|qua|qui|sex|sab)").find(t)
        if (faixa != null) {
            val a = DIAS_CURTOS.indexOf(faixa.groupValues[1])
            val b = DIAS_CURTOS.indexOf(faixa.groupValues[2])
            return if (a <= b) (a..b).toList() else ((a..6) + (0..b)).toList()
        }
        val soltos = DIAS_CURTOS.mapIndexedNotNull { i, d -> if (Regex("\\b$d").containsMatchIn(t)) i else null }
        if (soltos.isNotEmpty()) return soltos
        if (Regex("fim de semana|fins de semana").containsMatchIn(t)) return listOf(0, 6)
        return null
    }

    /** «Aluguel — 1.200/mês; Internet — 99/mês» → custos fixos. */
    fun lerCustos(linhas: List<String>): List<Custo> = linhas.mapNotNull { l ->
        val v = MundoRepository.centavosDe(l) ?: return@mapNotNull null
        if (v <= 0) return@mapNotNull null
        val nome = l.substringBefore(" — ").substringBefore(" - ").substringBefore(":").replace(Regex("[\\d.,]+.*$"), "").trim().ifBlank { "Conta" }
        Custo(nome.take(40), v, if (Regex("(?i)semana").containsMatchIn(l)) "semana" else "mes")
    }.distinctBy { it.nome.lowercase() }.take(10)

    /** Narração entrou: os eventos já foram contados. */
    fun limparEventos(mundoId: String) {
        val v = de(mundoId)
        if (v.eventos.isEmpty()) return
        _vidas.update { it + (mundoId to v.copy(eventos = emptyList())) }
        gravar()
    }

    /** «Cargo — Empresa — R$ 2.400,00/mês — seg a sex 09:00-18:00»: o texto do emprego como o app entende. */
    fun textoDoEmprego(e: Emprego, moeda: String): String {
        val nomes = listOf("dom", "seg", "ter", "qua", "qui", "sex", "sáb")
        val d = e.dias.sorted()
        val dias = when {
            d.size == 7 -> "todo dia"
            d.size > 2 && d.zipWithNext().all { (a, b) -> b == a + 1 } -> nomes[d.first()] + " a " + nomes[d.last()]
            else -> d.joinToString(", ") { nomes[it] }
        }
        fun hm(m: Int) = "%02d:%02d".format(m / 60, m % 60)
        val horas = if (e.inicio != null && e.fim != null) " ${hm(e.inicio)}-${hm(e.fim)}" else ""
        val valor = if (e.centavos > 0) " — " + MundoRepository.emReais(e.centavos, moeda) + "/" + (if (e.periodo == "mes") "mês" else e.periodo) else ""
        return e.cargo + (if (e.empresa.isNotBlank()) " — " + e.empresa else "") + valor + " — " + dias + horas
    }

    /** Depois que o app mudou o emprego: guarda o texto novo e devolve (null = sem emprego). */
    fun sincronizarTexto(mundoId: String, moeda: String): String? {
        val v = de(mundoId)
        val e = v.emprego ?: return null
        val t = textoDoEmprego(e, moeda)
        if (t != e.texto) {
            _vidas.update { it + (mundoId to v.copy(emprego = e.copy(texto = t))) }
            gravar()
        }
        return t
    }

    /** O narrador atualizou trabalho/custos neste turno. */
    fun aoNovoEstado(mundoId: String, trabalho: String?, custos: List<String>?) {
        val v = de(mundoId)
        var nova = v
        if (trabalho != null && trabalho.trim() != v.emprego?.texto) {
            val e = lerEmprego(trabalho, v.dia, v.emprego)
            if (e?.cargo != v.emprego?.cargo || e?.empresa != v.emprego?.empresa) {
                nova = nova.copy(diasTrabalhados = emptyList(), faltasNoPeriodo = 0, horasNoPeriodo = 0.0)
            }
            nova = nova.copy(emprego = e)
        }
        if (custos != null) nova = nova.copy(custos = lerCustos(custos))
        if (nova != v) {
            _vidas.update { it + (mundoId to nova) }
            gravar()
        }
    }

    /** O narrador disse que ele trabalhou (ou ele está no lugar do trabalho no horário). */
    fun marcarTrabalho(mundoId: String, horas: Double?) {
        val v = de(mundoId)
        val e = v.emprego ?: return
        val primeiraVezHoje = v.dia !in v.diasTrabalhados
        val h = horas ?: if (primeiraVezHoje) e.horasPorTurno else return
        _vidas.update {
            it + (
                mundoId to v.copy(
                    diasTrabalhados = (v.diasTrabalhados + v.dia).distinct().takeLast(40),
                    horasNoPeriodo = v.horasNoPeriodo + h.coerceIn(0.0, 16.0),
                    habilidades = Carreira.praticar(v.habilidades, Carreira.areaDe(e.cargo), h.coerceIn(0.0, 16.0)),
                    emprego = if (primeiraVezHoje) e.copy(desempenho = (e.desempenho + 3).coerceAtMost(100), faltasSeguidas = 0) else e,
                )
                )
        }
        gravar()
    }

    /** Ele está no trabalho agora? (mesmo dia de turno, dentro do horário e no lugar da empresa). */
    fun estaNoTrabalho(v: EstadoVida, local: String, diaSemana: Int?, minuto: Int?): Boolean {
        val e = v.emprego ?: return false
        if (e.empresa.isBlank() || diaSemana == null || minuto == null) return false
        if (diaSemana !in e.dias) return false
        val ini = e.inicio ?: return false
        val fim = e.fim ?: return false
        val dentro = if (fim > ini) minuto in ini..fim else minuto >= ini || minuto <= fim
        val nomeEmpresa = e.empresa.substringBefore(" (").lowercase()
        return dentro && nomeEmpresa.length >= 3 && local.lowercase().contains(nomeEmpresa.take(14))
    }

    // ───────────── O tempo passa ─────────────

    /**
     * Viradas de dia: conta faltas, paga salário e cobra contas. Devolve os lançamentos no banco
     * (centavos com sinal, descrição) e os avisos pra mostrar.
     */
    fun virarDias(mundoId: String, quantos: Int, diaSemanaAntes: Int?): Pair<List<Pair<Long, String>>, List<String>> {
        if (quantos <= 0) return emptyList<Pair<Long, String>>() to emptyList()
        var v = de(mundoId)
        val lancamentos = mutableListOf<Pair<Long, String>>()
        val avisos = mutableListOf<String>()
        repeat(quantos.coerceAtMost(60)) { n ->
            // Fecha o dia que acabou: era dia de turno e ele não foi?
            val ontemSemana = diaSemanaAntes?.let { (it + n) % 7 }
            val e = v.emprego
            if (e != null && ontemSemana != null && ontemSemana in e.dias && v.dia !in v.diasTrabalhados && v.dia >= e.desde) {
                val faltas = e.faltasSeguidas + 1
                v = v.copy(
                    faltasNoPeriodo = v.faltasNoPeriodo + 1,
                    emprego = e.copy(desempenho = (e.desempenho - 12).coerceAtLeast(0), faltasSeguidas = faltas),
                )
                avisos += if (faltas >= 3) "Você faltou ${faltas}x seguidas em ${e.empresa.ifBlank { e.cargo }}. Risco de demissão."
                else "Falta no trabalho (${e.cargo}). Desempenho caiu."
            }
            v = v.copy(dia = v.dia + 1)
            val emp = v.emprego
            // Pagamento.
            if (emp != null && emp.centavos > 0) {
                val pagaHoje = when (emp.periodo) {
                    "mes" -> v.diaDoMes == DIA_PAGAMENTO && v.dia - emp.desde >= 7
                    else -> (v.dia - emp.desde) > 0 && (v.dia - emp.desde) % 7 == 0
                }
                if (pagaHoje) {
                    val valor = when (emp.periodo) {
                        "hora" -> (emp.centavos * v.horasNoPeriodo).toLong()
                        "semana" -> {
                            val turnos = emp.dias.size.coerceAtLeast(1)
                            (emp.centavos - emp.centavos * v.faltasNoPeriodo / turnos).coerceAtLeast(0)
                        }
                        else -> (emp.centavos - emp.centavos * v.faltasNoPeriodo / 22).coerceAtLeast(0)
                    }
                    if (valor > 0) {
                        lancamentos += valor to "Salário · ${emp.empresa.ifBlank { emp.cargo }}"
                        avisos += "Caiu o salário: " + MundoRepository.emReais(valor, MundoRepository.moeda(mundoId))
                    }
                    v = v.copy(faltasNoPeriodo = 0, horasNoPeriodo = 0.0, diasTrabalhados = v.diasTrabalhados.filter { it >= v.dia - 1 })
                }
            }
            // Avaliação de desempenho a cada 30 dias de emprego.
            v = Carreira.avaliar(v, avisos)
            // Contas fixas.
            v.custos.forEach { c ->
                val cobra = if (c.periodo == "semana") v.dia % 7 == 1 else v.diaDoMes == DIA_CONTAS
                if (cobra) {
                    lancamentos += -c.centavos to c.nome
                    avisos += "Pagou ${c.nome}: " + MundoRepository.emReais(c.centavos, MundoRepository.moeda(mundoId))
                }
            }
        }
        _vidas.update { it + (mundoId to v) }
        gravar()
        return lancamentos to avisos
    }

    /** O que o narrador precisa saber (vai no prompt). */
    fun paraNarrador(mundoId: String, moeda: String): String {
        val v = de(mundoId)
        return buildString {
            append("\n\nVIDA (o app controla; não invente outros valores): dia ${v.dia} da história (dia ${v.diaDoMes} do mês).")
            val e = v.emprego
            if (e == null) {
                append(" Sem emprego.")
            } else {
                append(" Emprego: ").append(e.cargo)
                if (e.empresa.isNotBlank()) append(" em ").append(e.empresa)
                if (e.centavos > 0) append(", ").append(MundoRepository.emReais(e.centavos, moeda)).append(" por ").append(if (e.periodo == "mes") "mês" else e.periodo)
                append(", desempenho ${e.desempenho}/100")
                if (e.faltasSeguidas > 0) append(", ${e.faltasSeguidas} falta(s) seguida(s)")
                v.diasAtePagamento()?.let { append(", próximo pagamento em $it dia(s)") }
                append(". O SALÁRIO É PAGO PELO APP no dia certo: nunca escreva salário em «movimentos». ")
                append("Se ele faltar muito, o chefe cobra; com desempenho alto, elogios e chance de crescer.")
            }
            if (v.eventos.isNotEmpty()) {
                append(" ACONTECEU AGORA (o app decidiu; narre isso nesta cena, com o chefe/RH/quem fizer sentido): ")
                append(v.eventos.joinToString(" ")).append(" O texto em «trabalho» já foi atualizado pelo app: copie do estado.")
            }
            Carreira.resumo(v).takeIf { it.isNotBlank() }?.let { append(" ").append(it) }
            if (v.custos.isNotEmpty()) {
                append(" Contas fixas (o app cobra todo dia ${DIA_CONTAS}): ")
                append(v.custos.joinToString("; ") { "${it.nome} ${MundoRepository.emReais(it.centavos, moeda)}/${if (it.periodo == "mes") "mês" else "semana"}" })
                append(". Não cobre essas contas em «movimentos».")
            }
        }
    }

    // ───────────── JSON ─────────────

    private fun vidaJson(v: EstadoVida) = JSONObject()
        .put("dia", v.dia)
        .put("faltasNoPeriodo", v.faltasNoPeriodo)
        .put("horasNoPeriodo", v.horasNoPeriodo)
        .put("diasTrabalhados", JSONArray(v.diasTrabalhados))
        .put("habilidades", JSONObject(v.habilidades as Map<*, *>))
        .put("advertencias", v.advertencias)
        .put("ultimaAvaliacao", v.ultimaAvaliacao)
        .put("eventos", JSONArray(v.eventos))
        .put("candidaturas", JSONArray(v.candidaturas))
        .put("custos", JSONArray(v.custos.map { JSONObject().put("nome", it.nome).put("centavos", it.centavos).put("periodo", it.periodo) }))
        .apply {
            v.emprego?.let { e ->
                put(
                    "emprego",
                    JSONObject().put("cargo", e.cargo).put("empresa", e.empresa).put("centavos", e.centavos).put("periodo", e.periodo)
                        .put("dias", JSONArray(e.dias)).put("inicio", e.inicio ?: -1).put("fim", e.fim ?: -1)
                        .put("desempenho", e.desempenho).put("faltasSeguidas", e.faltasSeguidas).put("desde", e.desde).put("texto", e.texto),
                )
            }
        }

    private fun lerVida(o: JSONObject): EstadoVida {
        fun ints(a: JSONArray?) = a?.let { arr -> (0 until arr.length()).map { arr.getInt(it) } }.orEmpty()
        val emp = o.optJSONObject("emprego")?.let { e ->
            Emprego(
                cargo = e.optString("cargo"),
                empresa = e.optString("empresa"),
                centavos = e.optLong("centavos"),
                periodo = e.optString("periodo", "mes"),
                dias = ints(e.optJSONArray("dias")).ifEmpty { listOf(1, 2, 3, 4, 5) },
                inicio = e.optInt("inicio", -1).takeIf { it >= 0 },
                fim = e.optInt("fim", -1).takeIf { it >= 0 },
                desempenho = e.optInt("desempenho", 60),
                faltasSeguidas = e.optInt("faltasSeguidas"),
                desde = e.optInt("desde", 1),
                texto = e.optString("texto"),
            )
        }
        val custos = o.optJSONArray("custos")?.let { arr ->
            (0 until arr.length()).map { i -> arr.getJSONObject(i).let { Custo(it.optString("nome"), it.optLong("centavos"), it.optString("periodo", "mes")) } }
        }.orEmpty()
        return EstadoVida(
            dia = o.optInt("dia", 1),
            emprego = emp,
            custos = custos,
            diasTrabalhados = ints(o.optJSONArray("diasTrabalhados")),
            faltasNoPeriodo = o.optInt("faltasNoPeriodo"),
            horasNoPeriodo = o.optDouble("horasNoPeriodo", 0.0),
            habilidades = o.optJSONObject("habilidades")?.let { h -> h.keys().asSequence().associateWith { h.optDouble(it, 0.0) } }.orEmpty(),
            advertencias = o.optInt("advertencias"),
            ultimaAvaliacao = o.optInt("ultimaAvaliacao"),
            eventos = o.optJSONArray("eventos")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty(),
            candidaturas = o.optJSONArray("candidaturas")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty(),
        )
    }
}
