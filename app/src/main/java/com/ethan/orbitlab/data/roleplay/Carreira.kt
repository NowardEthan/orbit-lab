package com.ethan.orbitlab.data.roleplay

import kotlinx.coroutines.flow.update

/**
 * Carreira justa: o app avalia o desempenho todo mês (promoção, aumento, advertência, demissão),
 * conta as horas praticadas por área e oferece vagas com chance visível. O narrador só conta o que
 * o app decidiu.
 */
object Carreira {

    data class Vaga(
        val id: String,
        val cargo: String,
        val empresa: String,
        val centavos: Long,
        val area: String,
        /** Nível mínimo na área (horas / [HORAS_POR_NIVEL]). */
        val requisito: Int,
        val dias: List<Int> = listOf(1, 2, 3, 4, 5),
        val inicio: Int = 9 * 60,
        val fim: Int = 18 * 60,
    )

    const val HORAS_POR_NIVEL = 40.0

    private fun semAcento(x: String) = java.text.Normalizer.normalize(x, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

    private val AREAS = listOf(
        "Programação" to "program|desenvolv|dev|software|ti\\b|sistemas|dados",
        "Atendimento" to "atend|caixa|recep|balcon|garc|barist|telemark",
        "Vendas" to "vend|comercial|corretor|loja",
        "Administração" to "admin|auxiliar|assistente|escritorio|financ|contab|rh\\b|secretar|escriba",
        "Marketing" to "marketing|social media|design|publicid|redator|conteudo",
        "Cozinha" to "cozin|chef|confeit|padeir|estalaj|taverneir",
        "Ensino" to "professor|tutor|monitor|educad|mestre",
        "Saúde" to "enferm|medic|curandeir|farmac|cuidador|fisio",
        "Direção" to "motorist|entreg|condutor|cocheir|motoboy",
        "Ofício" to "ferreir|carpint|pedreir|mecanic|eletric|costur|artesa|soldador",
        "Guarda" to "guarda|soldado|seguranc|vigia|policial",
        "Comércio" to "mercador|comerciante|feirante",
        "Liderança" to "gerente|coorden|supervis|chefe|lider|diretor|capitao",
    )

    fun areaDe(cargo: String): String {
        val t = semAcento(cargo.lowercase())
        return AREAS.firstOrNull { (_, re) -> Regex(re).containsMatchIn(t) }?.first ?: "Trabalho geral"
    }

    fun praticar(h: Map<String, Double>, area: String, horas: Double): Map<String, Double> =
        h + (area to ((h[area] ?: 0.0) + horas).coerceAtMost(HORAS_POR_NIVEL * 10))

    fun nivel(v: Vida.EstadoVida, area: String) = ((v.habilidades[area] ?: 0.0) / HORAS_POR_NIVEL).toInt().coerceAtMost(10)

    // ───────────── Avaliação ─────────────

    private val DEGRAUS = listOf("Júnior" to "Pleno", "Pleno" to "Sênior", "Sênior" to "Líder", "Auxiliar" to "Assistente", "Assistente" to "Analista", "Ajudante" to "Oficial")

    private fun promover(cargo: String): String {
        DEGRAUS.forEach { (de, para) -> if (Regex("(?i)\\b$de\\b").containsMatchIn(cargo)) return cargo.replace(Regex("(?i)\\b$de\\b"), para) }
        return if (cargo.contains("Sênior") || cargo.contains("Líder")) "Coordenador(a) de ${cargo.substringBefore(" ")}" else "$cargo Sênior"
    }

    /** Roda na virada de dia: a cada 30 dias de emprego, uma avaliação. */
    fun avaliar(v: Vida.EstadoVida, avisos: MutableList<String>): Vida.EstadoVida {
        val e = v.emprego ?: return v
        val tempo = v.dia - e.desde
        if (tempo < 30 || v.dia - v.ultimaAvaliacao < 30) return v
        val nivel = nivel(v, areaDe(e.cargo))
        val onde = e.empresa.ifBlank { e.cargo }
        return when {
            e.desempenho < 15 || (e.desempenho < 30 && v.advertencias >= 1) || e.faltasSeguidas >= 5 -> {
                avisos += "Você foi demitido de $onde."
                v.copy(emprego = null, advertencias = 0, ultimaAvaliacao = v.dia, eventos = v.eventos + "Ele foi DEMITIDO de $onde (desempenho ${e.desempenho}/100). Recebe o que é devido; o emprego acabou.")
            }
            e.desempenho < 30 -> {
                avisos += "Advertência no trabalho ($onde)."
                v.copy(advertencias = v.advertencias + 1, ultimaAvaliacao = v.dia, eventos = v.eventos + "Ele recebeu uma ADVERTÊNCIA formal em $onde por desempenho baixo (${e.desempenho}/100). Se não melhorar, é demissão.")
            }
            e.desempenho >= 85 && tempo >= 60 && nivel >= 2 -> {
                val novo = promover(e.cargo)
                val salario = e.centavos * 120 / 100
                avisos += "Promoção! Agora: $novo"
                v.copy(
                    emprego = e.copy(cargo = novo, centavos = salario, desempenho = 65),
                    advertencias = 0, ultimaAvaliacao = v.dia,
                    eventos = v.eventos + "Ele foi PROMOVIDO em $onde: agora é $novo, com 20% a mais de salário.",
                )
            }
            e.desempenho >= 70 -> {
                val salario = e.centavos * 105 / 100
                avisos += "Aumento de 5% em $onde"
                v.copy(emprego = e.copy(centavos = salario), ultimaAvaliacao = v.dia, eventos = v.eventos + "Ele ganhou um AUMENTO de 5% em $onde pelo bom desempenho.")
            }
            else -> v.copy(ultimaAvaliacao = v.dia)
        }
    }

    fun resumo(v: Vida.EstadoVida): String {
        val top = v.habilidades.entries.sortedByDescending { it.value }.take(3).filter { it.value >= HORAS_POR_NIVEL }
        if (top.isEmpty() && v.advertencias == 0) return ""
        return buildString {
            if (top.isNotEmpty()) append("Experiência: ").append(top.joinToString(", ") { "${it.key} nível ${(it.value / HORAS_POR_NIVEL).toInt()}" }).append(".")
            if (v.advertencias > 0) append(" Já levou ${v.advertencias} advertência(s).")
        }
    }

    // ───────────── Vagas ─────────────

    private data class Modelo(val cargo: String, val salario: Long, val area: String, val req: Int, val dias: List<Int> = listOf(1, 2, 3, 4, 5), val ini: Int = 9 * 60, val fim: Int = 18 * 60)

    private val VAGAS_ATUAIS = listOf(
        Modelo("Atendente", 180000, "Atendimento", 0, listOf(1, 2, 3, 4, 5, 6), 8 * 60, 16 * 60),
        Modelo("Vendedor(a)", 220000, "Vendas", 0, listOf(1, 2, 3, 4, 5, 6), 10 * 60, 19 * 60),
        Modelo("Garçom/Garçonete", 190000, "Atendimento", 0, listOf(3, 4, 5, 6, 0), 17 * 60, 23 * 60),
        Modelo("Recepcionista", 200000, "Atendimento", 0),
        Modelo("Auxiliar administrativo", 230000, "Administração", 0),
        Modelo("Entregador(a)", 240000, "Direção", 0, listOf(1, 2, 3, 4, 5, 6), 11 * 60, 20 * 60),
        Modelo("Cozinheiro(a)", 260000, "Cozinha", 1, listOf(2, 3, 4, 5, 6), 10 * 60, 18 * 60),
        Modelo("Assistente de marketing", 320000, "Marketing", 1),
        Modelo("Assistente administrativo", 300000, "Administração", 1),
        Modelo("Professor(a) particular", 380000, "Ensino", 2, listOf(1, 2, 3, 4, 5), 14 * 60, 20 * 60),
        Modelo("Desenvolvedor(a) Júnior", 450000, "Programação", 2),
        Modelo("Técnico(a) de enfermagem", 420000, "Saúde", 2, listOf(1, 3, 5, 6), 7 * 60, 19 * 60),
        Modelo("Analista Pleno", 650000, "Administração", 4),
        Modelo("Desenvolvedor(a) Pleno", 800000, "Programação", 5),
        Modelo("Gerente de loja", 700000, "Vendas", 5),
        Modelo("Coordenador(a)", 1000000, "Liderança", 6),
    )

    private val VAGAS_ANTIGAS = listOf(
        Modelo("Ajudante de ferreiro", 3000, "Ofício", 0, listOf(1, 2, 3, 4, 5, 6), 6 * 60, 17 * 60),
        Modelo("Criado(a) da estalagem", 2500, "Atendimento", 0, (0..6).toList(), 6 * 60, 20 * 60),
        Modelo("Carregador do porto", 3500, "Ofício", 0, listOf(1, 2, 3, 4, 5, 6), 5 * 60, 15 * 60),
        Modelo("Vigia noturno", 4000, "Guarda", 0, (0..6).toList(), 20 * 60, 4 * 60),
        Modelo("Cozinheiro(a) da taverna", 4500, "Cozinha", 1, listOf(2, 3, 4, 5, 6, 0), 10 * 60, 22 * 60),
        Modelo("Escriba", 7000, "Administração", 2),
        Modelo("Guarda da cidade", 6000, "Guarda", 1, (0..6).toList(), 6 * 60, 18 * 60),
        Modelo("Mercador associado", 9000, "Comércio", 3),
        Modelo("Mestre-artesão", 12000, "Ofício", 5),
        Modelo("Capitão da guarda", 15000, "Liderança", 6),
    )

    private val EMPRESAS_ATUAIS = listOf("Café Central", "Loja Aurora", "Grupo Vértice", "Mercado Bom Preço", "Clínica Vida", "Agência Faro", "Tech Ponte", "Restaurante Sabor da Casa", "Colégio Horizonte", "Studio Lume", "Rede Norte", "Escritório Matos & Lima")
    private val EMPRESAS_ANTIGAS = listOf("Forja do Velho Bram", "Estalagem do Javali", "Porto do Sul", "Guilda dos Mercadores", "Casa do Magistrado", "Taverna da Lua", "Guarda da Muralha", "Oficina de Tecelões")

    /** 4 vagas por semana de jogo, sempre as mesmas naquela semana. */
    fun vagas(mundoId: String, v: Vida.EstadoVida, atual: Boolean): List<Vaga> {
        val semana = v.dia / 7
        val r = java.util.Random(mundoId.hashCode() * 31L + semana)
        val modelos = if (atual) VAGAS_ATUAIS else VAGAS_ANTIGAS
        val empresas = if (atual) EMPRESAS_ATUAIS else EMPRESAS_ANTIGAS
        val melhor = v.habilidades.keys.maxOfOrNull { nivel(v, it) } ?: 0
        // Uma vaga acima do nível dele, o resto ao alcance.
        val alcance = modelos.filter { it.req <= melhor + 1 }.shuffled(r).take(3) + modelos.filter { it.req in (melhor + 2)..(melhor + 4) }.shuffled(r).take(1)
        return alcance.distinctBy { it.cargo }.map { m ->
            val empresa = empresas[r.nextInt(empresas.size)]
            Vaga("$semana-${m.cargo}-$empresa", m.cargo, empresa, m.salario, m.area, m.req, m.dias, m.ini, m.fim)
        }
    }

    /** Chance de passar (0-95), pelo nível na área, indicação e se já está empregado bem avaliado. */
    fun chance(v: Vida.EstadoVida, vaga: Vaga, indicacao: Boolean): Int {
        val nivel = nivel(v, vaga.area)
        var c = 40 + 15 * (nivel - vaga.requisito)
        if (indicacao) c += 20
        if ((v.emprego?.desempenho ?: 0) >= 70) c += 5
        return c.coerceIn(5, 95)
    }

    /** Candidata: o app rola. Devolve a frase pro aviso. */
    fun candidatar(mundoId: String, vaga: Vaga, indicacao: String?): String {
        val v = Vida.de(mundoId)
        if (vaga.id in v.candidaturas) return "Você já se candidatou a essa vaga."
        val c = chance(v, vaga, indicacao != null)
        val passou = java.util.Random().nextInt(100) < c
        val novo = if (passou) {
            val antes = v.emprego
            val sai = antes?.let { "Ele pediu demissão de ${it.empresa.ifBlank { it.cargo }} e " }.orEmpty()
            v.copy(
                emprego = Vida.Emprego(vaga.cargo, vaga.empresa, vaga.centavos, "mes", vaga.dias, vaga.inicio, vaga.fim, 60, 0, v.dia + 1),
                candidaturas = v.candidaturas + vaga.id, advertencias = 0, ultimaAvaliacao = v.dia,
                diasTrabalhados = emptyList(), faltasNoPeriodo = 0, horasNoPeriodo = 0.0,
                eventos = v.eventos + (sai.ifBlank { "Ele " } + "foi CONTRATADO como ${vaga.cargo} em ${vaga.empresa}" +
                    (indicacao?.let { " (com indicação de $it)" } ?: "") + ". Começa amanhã."),
            )
        } else {
            v.copy(candidaturas = v.candidaturas + vaga.id, eventos = v.eventos + "Ele foi RECUSADO na vaga de ${vaga.cargo} em ${vaga.empresa}.")
        }
        Vida._vidas.update { it + (mundoId to novo.copy(candidaturas = novo.candidaturas.takeLast(40))) }
        Vida.gravar()
        return if (passou) "Contratado! ${vaga.cargo} em ${vaga.empresa}, começa amanhã." else "Não foi dessa vez: ${vaga.empresa} escolheu outra pessoa ($c% de chance)."
    }
}
