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
    data class Linha<T>(val item: T, val naoLidas: Int, val recente: Long, val tamanho: Int)

    /** Não lidas em cima; depois a mais recente (minuto do jogo); conversas antigas sem registro, pelo tamanho. */
    fun <T> ordenar(linhas: List<Linha<T>>): List<T> =
        linhas.sortedWith(
            compareByDescending<Linha<T>> { it.naoLidas > 0 }
                .thenByDescending { it.recente }
                .thenByDescending { it.tamanho },
        ).map { it.item }
}
