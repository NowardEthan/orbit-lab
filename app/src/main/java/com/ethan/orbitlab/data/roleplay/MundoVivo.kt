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
 * O mundo que se move sozinho: rotina de cada pessoa (onde ela está a cada hora), calendário
 * (data, aniversários, feriados), clima do dia sorteado pelo app, deslocamento com tempo e custo,
 * e cartas que levam dias pra chegar em época sem celular. O narrador recebe o resultado pronto.
 */
object MundoVivo {

    data class Bloco(val dias: List<Int>, val inicio: Int, val fim: Int, val lugar: String)

    data class Carta(val contato: String, val chegaEm: Long)

    /** Resposta de celular que vai demorar: a pessoa está ocupada ou dormindo e só responde em [chegaEm]. */
    data class Resposta(val contato: String, val chegaEm: Long, val motivo: String)

    /** Como a pessoa está agora pro celular: livre, ocupada (até [ate]) ou dormindo (até [ate]). [ate] em minutos do dia. */
    data class Presenca(val tipo: Tipo, val rotulo: String, val ate: Int? = null) {
        enum class Tipo { LIVRE, OCUPADA, DORMINDO }
    }

    data class Dados(
        val rotinas: Map<String, List<Bloco>> = emptyMap(),
        /** Data da história: dia e mês no dia [diaBase] da Vida. null = a história ainda não disse. */
        val dataDia: Int? = null,
        val dataMes: Int? = null,
        val diaBase: Int = 1,
        /** Nome → «dd/mm». */
        val aniversarios: Map<String, String> = emptyMap(),
        val clima: String = "",
        val climaDoDia: Int = 0,
        val cartas: List<Carta> = emptyList(),
        val respostas: List<Resposta> = emptyList(),
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var arquivo: File? = null
    private val _dados = MutableStateFlow<Map<String, Dados>>(emptyMap())
    val dados: StateFlow<Map<String, Dados>> = _dados.asStateFlow()

    fun de(mundoId: String) = _dados.value[mundoId] ?: Dados()

    private fun mexer(mundoId: String, f: (Dados) -> Dados) {
        _dados.update { it + (mundoId to f(it[mundoId] ?: Dados())) }
        gravar()
    }

    fun iniciar(pasta: File) {
        if (arquivo != null) return
        val f = File(pasta, "roleplay_mundo_vivo.json")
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

    private fun primeiro(n: String) = n.trim().substringBefore(' ').lowercase()
    private fun semAcento(x: String) = java.text.Normalizer.normalize(x, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
    private fun hm(m: Int) = "%02d:%02d".format((m / 60) % 24, m % 60)

    // ───────────── Rotinas ─────────────

    private val DIAS_CURTOS = listOf("dom", "seg", "ter", "qua", "qui", "sex", "sab")
    private val HORARIO = Regex("(\\d{1,2})\\s*[:h]\\s*(\\d{2})?\\s*(?:-|–|às|as|a|até)\\s*(\\d{1,2})\\s*[:h]?\\s*(\\d{2})?")

    private fun lerDias(texto: String): List<Int>? {
        val t = semAcento(texto.lowercase())
        if (Regex("todo dia|todos os dias|diari").containsMatchIn(t)) return (0..6).toList()
        if (Regex("fim de semana|fins de semana").containsMatchIn(t)) return listOf(0, 6)
        val faixa = Regex("(dom|seg|ter|qua|qui|sex|sab)\\w*\\s*(?:a|-|–|ate)\\s*(dom|seg|ter|qua|qui|sex|sab)").find(t)
        if (faixa != null) {
            val a = DIAS_CURTOS.indexOf(faixa.groupValues[1])
            val b = DIAS_CURTOS.indexOf(faixa.groupValues[2])
            return if (a <= b) (a..b).toList() else ((a..6) + (0..b)).toList()
        }
        return DIAS_CURTOS.mapIndexedNotNull { i, d -> if (Regex("\\b$d").containsMatchIn(t)) i else null }.ifEmpty { null }
    }

    /** «Ana — seg a sex 08:00-17:00 Faculdade» (uma por item). Repetir o nome soma blocos. */
    fun aoNovasRotinas(mundoId: String, linhas: List<String>) {
        if (linhas.isEmpty()) return
        val novas = mutableMapOf<String, MutableList<Bloco>>()
        linhas.forEach { l ->
            val nome = l.substringBefore(" — ").substringBefore(" - ").trim()
            val resto = l.substringAfter(" — ", l.substringAfter(" - ", ""))
            val h = HORARIO.find(resto) ?: return@forEach
            if (nome.isBlank() || nome.length > 40) return@forEach
            val ini = h.groupValues[1].toInt() * 60 + (h.groupValues[2].toIntOrNull() ?: 0)
            val fim = h.groupValues[3].toInt() * 60 + (h.groupValues[4].toIntOrNull() ?: 0)
            val lugar = resto.substring(h.range.last + 1).trim().trimStart('—', '-', ',', ' ').removePrefix("no ").removePrefix("na ").ifBlank { "fora" }.take(50)
            val dias = lerDias(resto.substring(0, h.range.first)) ?: (0..6).toList()
            novas.getOrPut(nome) { mutableListOf() } += Bloco(dias, ini, fim, lugar)
        }
        if (novas.isEmpty()) return
        mexer(mundoId) { d ->
            val r = d.rotinas.toMutableMap()
            novas.forEach { (nome, blocos) ->
                val chave = r.keys.firstOrNull { primeiro(it) == primeiro(nome) } ?: nome
                r[chave] = blocos.take(6)
            }
            d.copy(rotinas = r)
        }
    }

    /** Onde a pessoa está agora pela rotina (null = não se sabe a rotina dela). */
    fun ondeEsta(mundoId: String, nome: String, diaSemana: Int?, minuto: Int?): String? {
        val blocos = de(mundoId).rotinas.entries.firstOrNull { primeiro(it.key) == primeiro(nome) }?.value ?: return null
        if (minuto == null) return null
        val b = blocos.firstOrNull { b ->
            (diaSemana == null || diaSemana in b.dias) &&
                if (b.fim > b.inicio) minuto in b.inicio until b.fim else minuto >= b.inicio || minuto < b.fim
        }
        return when {
            b != null -> "em ${b.lugar} até ${hm(b.fim)}"
            minuto >= 23 * 60 || minuto < 7 * 60 -> "em casa, provavelmente dormindo"
            else -> "livre (em casa ou por aí)"
        }
    }

    // ───────────── Calendário ─────────────

    private val MESES = listOf("janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro")
    private val DIAS_NO_MES = listOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

    /** «14 de março», «14/03». */
    fun aoNovaData(mundoId: String, texto: String, diaVida: Int) {
        val t = semAcento(texto.lowercase())
        val porExtenso = Regex("(\\d{1,2})\\s*(?:de|º)?\\s*(\\p{L}+)").find(t)?.let { m ->
            val mes = MESES.indexOfFirst { semAcento(it).startsWith(m.groupValues[2].take(3)) }
            if (mes >= 0) m.groupValues[1].toInt() to mes + 1 else null
        }
        val numerica = Regex("(\\d{1,2})/(\\d{1,2})").find(t)?.let { it.groupValues[1].toInt() to it.groupValues[2].toInt() }
        val (d, m) = porExtenso ?: numerica ?: return
        if (m !in 1..12 || d !in 1..DIAS_NO_MES[m - 1] + (if (m == 2) 1 else 0)) return
        mexer(mundoId) { it.copy(dataDia = d, dataMes = m, diaBase = diaVida) }
    }

    /** Data de hoje (dia, mês) pela Vida, ou null. */
    fun hoje(mundoId: String, diaVida: Int): Pair<Int, Int>? {
        val x = de(mundoId)
        var d = x.dataDia ?: return null
        var m = x.dataMes ?: return null
        repeat((diaVida - x.diaBase).coerceIn(0, 3650)) {
            d++
            if (d > DIAS_NO_MES[m - 1]) { d = 1; m = m % 12 + 1 }
        }
        return d to m
    }

    fun dataPorExtenso(dm: Pair<Int, Int>) = "${dm.first} de ${MESES[dm.second - 1]}"

    fun aoAniversarios(mundoId: String, linhas: List<String>) {
        val novos = linhas.mapNotNull { l ->
            val nome = l.substringBefore(" — ").substringBefore(" - ").trim()
            val m = Regex("(\\d{1,2})/(\\d{1,2})").find(l) ?: return@mapNotNull null
            if (nome.isBlank()) null else nome to "%02d/%02d".format(m.groupValues[1].toInt(), m.groupValues[2].toInt())
        }
        if (novos.isNotEmpty()) mexer(mundoId) { it.copy(aniversarios = it.aniversarios + novos) }
    }

    private val FERIADOS = mapOf(
        "01/01" to "Ano-Novo", "21/04" to "Tiradentes", "01/05" to "Dia do Trabalho", "07/09" to "Independência",
        "12/10" to "Nossa Senhora Aparecida", "02/11" to "Finados", "15/11" to "Proclamação da República",
        "20/11" to "Consciência Negra", "24/12" to "véspera de Natal", "25/12" to "Natal", "31/12" to "véspera de Ano-Novo",
    )

    // ───────────── Clima do dia ─────────────

    private val CLIMAS = mapOf(
        "verao" to listOf("sol forte, 32°C", "abafado, pancada de chuva no fim da tarde, 29°C", "chuva forte o dia todo, 24°C", "nublado e quente, 28°C", "céu limpo, 30°C"),
        "outono" to listOf("ensolarado e fresco, 24°C", "nublado, 21°C", "garoa fina, 18°C", "céu limpo, manhã fria, 20°C"),
        "inverno" to listOf("frio e seco, 14°C", "manhã gelada com neblina, 11°C", "céu limpo e frio, 17°C", "chuva fria, 13°C", "vento gelado, 12°C"),
        "primavera" to listOf("sol ameno, 25°C", "pancadas de chuva, 22°C", "céu limpo, 27°C", "nublado e úmido, 23°C"),
    )

    private fun estacao(mes: Int?) = when (mes) {
        12, 1, 2 -> "verao"
        3, 4, 5 -> "outono"
        6, 7, 8 -> "inverno"
        9, 10, 11 -> "primavera"
        else -> listOf("verao", "outono", "inverno", "primavera")[0]
    }

    // ───────────── Virada de dia ─────────────

    /** Chamado quando a Vida vira o dia: sorteia o clima e avisa aniversário/feriado. */
    fun novoDia(mundoId: String, diaVida: Int, atual: Boolean): List<String> {
        val hoje = hoje(mundoId, diaVida)
        val lista = CLIMAS.getValue(estacao(hoje?.second))
        val sorte = java.util.Random((mundoId.hashCode().toLong() shl 16) + diaVida)
        val clima = lista[sorte.nextInt(lista.size)].let { if (atual) it else it.substringBefore(",") }
        mexer(mundoId) { it.copy(clima = clima, climaDoDia = diaVida) }
        val avisos = mutableListOf<String>()
        if (hoje != null) {
            val chave = "%02d/%02d".format(hoje.first, hoje.second)
            de(mundoId).aniversarios.filterValues { it == chave }.keys.forEach { avisos += "Hoje é aniversário de $it" }
            if (atual) FERIADOS[chave]?.let { avisos += "Hoje é $it" }
        }
        return avisos
    }

    // ───────────── Deslocamento ─────────────

    /** «Ônibus — 25 min» → (minutos, custo em centavos, meio). */
    fun lerDeslocamento(texto: String, atual: Boolean): Triple<Int, Long, String>? {
        val t = semAcento(texto.lowercase())
        val horas = Regex("(\\d+(?:[.,]\\d+)?)\\s*h(?!\\w)|(\\d+)\\s*hora").find(t)?.let { m -> (m.groupValues[1].ifBlank { m.groupValues[2] }).replace(',', '.').toDoubleOrNull() }
        val mins = Regex("(\\d+)\\s*min").find(t)?.groupValues?.get(1)?.toIntOrNull()
        val dias = Regex("(\\d+)\\s*dia").find(t)?.groupValues?.get(1)?.toIntOrNull()
        val total = (dias ?: 0) * 1440 + ((horas ?: 0.0) * 60).toInt() + (mins ?: 0)
        if (total <= 0) return null
        val (meio, custo) = when {
            Regex("uber|taxi|99|corrida|app de carro").containsMatchIn(t) && atual -> "Corrida" to 800L + 160L * total.coerceAtMost(120)
            Regex("metro|trem").containsMatchIn(t) && atual -> "Metrô/trem" to 540L
            Regex("onibus|busao|van").containsMatchIn(t) && atual -> "Ônibus" to 500L
            Regex("aviao|voo").containsMatchIn(t) && atual -> "Passagem aérea" to 45000L
            Regex("carroca|charrete|diligencia|carruagem").containsMatchIn(t) && !atual -> "Carroça" to 200L
            Regex("barco|navio|balsa").containsMatchIn(t) && !atual -> "Barco" to 500L
            else -> "" to 0L
        }
        return Triple(total.coerceAtMost(14 * 1440), custo, meio)
    }

    // ───────────── Cartas ─────────────

    /** Carta enviada: a resposta só chega depois de [atrasoMin] minutos de jogo. */
    fun enviarCarta(mundoId: String, contato: String, agoraAbs: Long, atrasoMin: Int) {
        mexer(mundoId) { d -> d.copy(cartas = d.cartas.filterNot { it.contato == contato } + Carta(contato, agoraAbs + atrasoMin)) }
    }

    fun cartasQueChegaram(mundoId: String, agoraAbs: Long): List<String> {
        val d = de(mundoId)
        val chegaram = d.cartas.filter { it.chegaEm <= agoraAbs }
        if (chegaram.isEmpty()) return emptyList()
        mexer(mundoId) { x -> x.copy(cartas = x.cartas - chegaram.toSet()) }
        return chegaram.map { it.contato }
    }

    // ───────────── Presença no celular ─────────────

    private val LUGAR_OCUPADO = Regex(
        "(?i)aula|escola|col[eé]gio|faculdade|universidade|campus|trabalho|escrit[oó]rio|expediente|reuni[aã]o|plant[aã]o|" +
            "turno|hospital|cl[ií]nica|academia|treino|igreja|culto|missa|prova|ensaio|obra|f[aá]brica|loja|consult[oó]rio",
    )

    /**
     * Onde a pessoa está pela rotina diz se ela pega o celular agora. Sem rotina conhecida, só a madrugada conta
     * (de 0h às 6h59 ela está dormindo).
     */
    fun presenca(mundoId: String, nome: String, diaSemana: Int?, minuto: Int?): Presenca {
        if (minuto == null) return Presenca(Presenca.Tipo.LIVRE, "")
        val blocos = de(mundoId).rotinas.entries.firstOrNull { primeiro(it.key) == primeiro(nome) }?.value.orEmpty()
        val b = blocos.firstOrNull { b ->
            (diaSemana == null || diaSemana in b.dias) &&
                if (b.fim > b.inicio) minuto in b.inicio until b.fim else minuto >= b.inicio || minuto < b.fim
        }
        return presencaPelaRotina(b, minuto)
    }

    /** Parte pura de [presenca] (testável). */
    fun presencaPelaRotina(b: Bloco?, minuto: Int): Presenca = when {
        b != null && LUGAR_OCUPADO.containsMatchIn(b.lugar) -> Presenca(Presenca.Tipo.OCUPADA, "${b.lugar} até ${hm(b.fim)}", b.fim)
        b != null -> Presenca(Presenca.Tipo.LIVRE, b.lugar)
        minuto < 7 * 60 -> Presenca(Presenca.Tipo.DORMINDO, "dormindo", 7 * 60)
        else -> Presenca(Presenca.Tipo.LIVRE, "")
    }

    /**
     * Quantos minutos de jogo até a pessoa responder (0 = agora). Ocupada: às vezes responde escondido (1 em 4),
     * senão quando o bloco acaba, mais um pouco. Dormindo: quando acorda, entre 7h e 8h30. [sorte] de 0 a 99.
     */
    fun atrasoDaResposta(p: Presenca, minuto: Int, sorte: Int): Int {
        val ate = p.ate ?: return 0
        return when (p.tipo) {
            Presenca.Tipo.LIVRE -> 0
            Presenca.Tipo.OCUPADA -> if (sorte < 25) 0 else ((ate - minuto + 1440) % 1440) + sorte % 12
            Presenca.Tipo.DORMINDO -> ((ate - minuto + 1440) % 1440) + (sorte * 90 / 100)
        }
    }

    /** Agenda a resposta; se já tem uma a caminho, fica a que chega antes. */
    fun agendarResposta(mundoId: String, contato: String, chegaEm: Long, motivo: String) {
        mexer(mundoId) { d ->
            val ja = d.respostas.firstOrNull { primeiro(it.contato) == primeiro(contato) }
            if (ja != null && ja.chegaEm <= chegaEm) d
            else d.copy(respostas = d.respostas.filterNot { primeiro(it.contato) == primeiro(contato) } + Resposta(contato, chegaEm, motivo))
        }
    }

    fun respostaPendente(mundoId: String, contato: String): Resposta? =
        de(mundoId).respostas.firstOrNull { primeiro(it.contato) == primeiro(contato) }

    fun cancelarResposta(mundoId: String, contato: String) {
        if (respostaPendente(mundoId, contato) == null) return
        mexer(mundoId) { d -> d.copy(respostas = d.respostas.filterNot { primeiro(it.contato) == primeiro(contato) }) }
    }

    fun respostasQueChegaram(mundoId: String, agoraAbs: Long): List<String> {
        val chegaram = de(mundoId).respostas.filter { it.chegaEm <= agoraAbs }
        if (chegaram.isEmpty()) return emptyList()
        mexer(mundoId) { x -> x.copy(respostas = x.respostas - chegaram.toSet()) }
        return chegaram.map { it.contato }
    }

    // ───────────── Pro narrador ─────────────

    fun paraNarrador(mundoId: String, diaVida: Int, diaSemana: Int?, minuto: Int?, presentes: List<String>?, conhecidos: List<String>, atual: Boolean): String {
        val d = de(mundoId)
        val linhas = mutableListOf<String>()
        val hoje = hoje(mundoId, diaVida)
        if (hoje != null) {
            val chave = "%02d/%02d".format(hoje.first, hoje.second)
            var l = "Data de hoje: ${dataPorExtenso(hoje)}"
            if (atual) FERIADOS[chave]?.let { l += " ($it)" }
            linhas += "$l."
            val aniv = d.aniversarios.filterValues { it == chave }.keys
            if (aniv.isNotEmpty()) linhas += "Hoje é aniversário de ${aniv.joinToString(" e ")}: quem é próximo lembra, quem esquece sente."
        } else {
            linhas += "A data da história ainda não foi dita: escreva «data: 14 de março» no estado assim que ela ficar clara."
        }
        if (d.clima.isNotBlank() && d.climaDoDia == diaVida) linhas += "Clima de hoje (o app sorteou; mantenha o dia todo, mudando só com a hora): ${d.clima}."
        val longe = conhecidos.filter { n -> presentes == null || presentes.none { primeiro(it) == primeiro(n) } }
        val onde = longe.mapNotNull { n -> ondeEsta(mundoId, n, diaSemana, minuto)?.let { "$n: $it" } }.take(6)
        if (onde.isNotEmpty()) linhas += "Onde as pessoas estão agora (pela rotina delas; encontro e resposta respeitam isso): ${onde.joinToString("; ")}."
        val semRotina = conhecidos.filter { n -> d.rotinas.keys.none { primeiro(it) == primeiro(n) } }.take(4)
        if (semRotina.isNotEmpty()) {
            linhas += "Rotina ainda desconhecida de: ${semRotina.joinToString(", ")}. Quando ficar clara, escreva em «rotinas» (ex.: Ana — seg a sex 08:00-17:00 Faculdade)."
        }
        if (d.cartas.isNotEmpty()) linhas += "Cartas a caminho (a resposta ainda não chegou; ninguém responde antes): ${d.cartas.joinToString(", ") { it.contato }}."
        return if (linhas.isEmpty()) "" else "\n\nMUNDO HOJE (o app controla):\n" + linhas.joinToString("\n") { "- $it" }
    }

    /** Uma linha pro contato: onde ele está agora. */
    fun paraContato(mundoId: String, nome: String, diaSemana: Int?, minuto: Int?): String =
        ondeEsta(mundoId, nome, diaSemana, minuto)?.let { "\n\nOnde você está agora (sua rotina): $it. Responda de acordo (ocupado, cansado, com tempo…)." }.orEmpty()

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
                        JSONObject()
                            .put("rotinas", JSONObject().apply {
                                d.rotinas.forEach { (n, bs) ->
                                    put(n, JSONArray(bs.map { JSONObject().put("dias", JSONArray(it.dias)).put("inicio", it.inicio).put("fim", it.fim).put("lugar", it.lugar) }))
                                }
                            })
                            .put("dataDia", d.dataDia ?: -1).put("dataMes", d.dataMes ?: -1).put("diaBase", d.diaBase)
                            .put("aniversarios", JSONObject(d.aniversarios as Map<*, *>))
                            .put("clima", d.clima).put("climaDoDia", d.climaDoDia)
                            .put("cartas", JSONArray(d.cartas.map { JSONObject().put("contato", it.contato).put("chegaEm", it.chegaEm) }))
                            .put("respostas", JSONArray(d.respostas.map { JSONObject().put("contato", it.contato).put("chegaEm", it.chegaEm).put("motivo", it.motivo) })),
                    )
                }
                f.writeText(raiz.toString())
            }
        }
    }

    private fun ler(o: JSONObject): Dados {
        val r = o.optJSONObject("rotinas")
        val rotinas = r?.keys()?.asSequence()?.associateWith { n ->
            val a = r.getJSONArray(n)
            (0 until a.length()).map { i ->
                val b = a.getJSONObject(i)
                val ds = b.optJSONArray("dias")
                Bloco(ds?.let { x -> (0 until x.length()).map { x.getInt(it) } }.orEmpty(), b.optInt("inicio"), b.optInt("fim"), b.optString("lugar"))
            }
        }.orEmpty()
        val an = o.optJSONObject("aniversarios")
        val cs = o.optJSONArray("cartas")
        return Dados(
            rotinas = rotinas,
            dataDia = o.optInt("dataDia", -1).takeIf { it > 0 },
            dataMes = o.optInt("dataMes", -1).takeIf { it > 0 },
            diaBase = o.optInt("diaBase", 1),
            aniversarios = an?.keys()?.asSequence()?.associateWith { an.optString(it) }.orEmpty(),
            clima = o.optString("clima"),
            climaDoDia = o.optInt("climaDoDia"),
            cartas = cs?.let { a -> (0 until a.length()).map { a.getJSONObject(it).let { c -> Carta(c.optString("contato"), c.optLong("chegaEm")) } } }.orEmpty(),
            respostas = o.optJSONArray("respostas")?.let { a ->
                (0 until a.length()).map { a.getJSONObject(it).let { c -> Resposta(c.optString("contato"), c.optLong("chegaEm"), c.optString("motivo")) } }
            }.orEmpty(),
        )
    }
}
