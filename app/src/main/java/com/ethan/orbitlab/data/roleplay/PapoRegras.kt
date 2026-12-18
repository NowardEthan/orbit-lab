package com.ethan.orbitlab.data.roleplay

/** Regras puras do Papo (sem estado), separadas pra poder testar. */
object PapoRegras {

    private val DIAS = listOf("Domingo", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado")

    /**
     * Separador de dia: «Hoje», «Ontem», o dia da semana (até 6 dias atrás) ou [dataDoDia] (ex.: «12 de março»).
     * [quando] e [agora] são minutos absolutos do jogo; [semanaHoje] é 0 = domingo … 6 = sábado (null se a
     * história não disse). Mensagem antiga, sem registro ([quando] < 0), não tem separador.
     */
    fun rotuloDoDia(quando: Long, agora: Long, semanaHoje: Int?, dataDoDia: (Int) -> String? = { null }): String? {
        if (quando < 0) return null
        val diaMsg = quando / 1440
        val diff = (agora / 1440 - diaMsg).toInt()
        if (diff <= 0) return "Hoje"
        if (diff == 1) return "Ontem"
        if (diff < 7 && semanaHoje != null) return DIAS[((semanaHoje - diff) % 7 + 7) % 7]
        return dataDoDia(diaMsg.toInt())?.replaceFirstChar { it.uppercase() } ?: "Há $diff dias"
    }

    /** Uma linha da lista do Papo: conversa com uma pessoa ou grupo. */
    data class Linha<T>(val item: T, val naoLidas: Int, val recente: Long, val tamanho: Int, val fixada: Boolean = false)

    /** Fixadas primeiro; depois não lidas; depois a mais recente (minuto do jogo); sem registro, pelo tamanho. */
    fun <T> ordenar(linhas: List<Linha<T>>): List<T> =
        linhas.sortedWith(
            compareByDescending<Linha<T>> { it.fixada }
                .thenByDescending { it.naoLidas > 0 }
                .thenByDescending { it.recente }
                .thenByDescending { it.tamanho },
        ).map { it.item }

    /**
     * Jeito de digitar de cada pessoa, sempre o mesmo pra ela (sorteado pelo nome, sem gravar nada).
     * Vai pro modelo do celular pra cada contato soar diferente: maiúsculas, abreviação, emoji, risada, tamanho.
     */
    fun jeitoDeDigitar(nome: String): String {
        val n = nome.trim().substringBefore(' ').lowercase()
        var h = 17
        n.forEach { h = h * 31 + it.code }
        fun escolha(i: Int, opcoes: Int) = ((h ushr (i * 3)) and 0x7fffffff) % opcoes
        val caixa = listOf(
            "tudo em minúscula, quase sem pontuação",
            "começa com maiúscula e usa ponto final, escrita caprichada",
            "minúscula na maior parte, sem ponto final no fim da frase",
        )[escolha(0, 3)]
        val abrev = listOf(
            "abrevia bastante (vc, tb, pq, msm, td)",
            "abrevia pouco (só vc de vez em quando)",
            "não abrevia",
        )[escolha(1, 3)]
        val emoji = listOf("quase nunca usa emoji", "um emoji de vez em quando", "usa emoji com frequência")[escolha(2, 3)]
        val riso = listOf("ri com kkkk", "ri com hahaha", "ri com rs", "ri com KKKKK quando acha muito engraçado")[escolha(3, 4)]
        val ritmo = listOf(
            "manda várias mensagens curtas seguidas em vez de uma longa",
            "manda uma mensagem só, mais completa",
            "responde curtinho, às vezes uma palavra só",
        )[escolha(4, 3)]
        return "$caixa; $abrev; $emoji; $riso; $ritmo."
    }
}
