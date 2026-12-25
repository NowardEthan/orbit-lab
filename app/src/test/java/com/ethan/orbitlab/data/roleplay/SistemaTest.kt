package com.ethan.orbitlab.data.roleplay

import com.ethan.orbitlab.data.roleplay.Sistema.Dados
import com.ethan.orbitlab.data.roleplay.Sistema.Ganho
import com.ethan.orbitlab.data.roleplay.Sistema.Leitura
import com.ethan.orbitlab.data.roleplay.Sistema.Tipo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Avisos do Sistema na cena, pontos, missões e recompensas pagas uma vez só. */
class SistemaTest {

    /** A cena do print do Ethan. */
    private val cena = """
        **Lauren Whitfield:** "Sexta-feira, 17:30 — o prédio deixa de existir."

        a tela azul pisca no canto do seu campo de visão:

        **[MISSÃO CONCLUÍDA: CONHEÇA O CAMPUS]**
        **[RECOMPENSA: CAD${'$'} 250,00 creditados + 1 PONTO DE SORTE]**

        **[NOVO RUMOR]** — A monitora veterana da 210 nunca defende um candidato pro coordenador. Ela defendeu você.

        Lauren desce a escada ao seu lado.
    """.trimIndent()

    @Test
    fun avisosDoPrint() {
        val a = Sistema.avisos(cena)
        assertEquals(listOf(Tipo.MISSAO_FEITA, Tipo.RECOMPENSA, Tipo.RUMOR), a.map { it.tipo })
        assertEquals("NOVO RUMOR", a[2].rotulo)
        assertTrue(a[2].texto.startsWith("A monitora veterana"))
    }

    @Test
    fun recompensaDoPrint() {
        val l = Sistema.lerAvisos(cena)
        assertEquals(listOf(Ganho("Sorte", 1, "Conheça o campus")), l.ganhos)
        assertEquals("CAD\$ 250,00", l.dinheiro.single().valor)
        val r = Sistema.aplicar(Dados(), l, "sexta, 17:34")
        assertEquals(listOf(Ganho("Sorte", 1, "Conheça o campus")), r.atributos)
        assertEquals(Sistema.FEITA, r.dados.missoes.single().situacao)
    }

    @Test
    fun mesmaMissaoNaoPagaDuasVezes() {
        val l = Sistema.lerAvisos(cena)
        val d = Sistema.aplicar(Dados(), l, "").dados
        val r = Sistema.aplicar(d, l, "")
        assertTrue(r.atributos.isEmpty())
        assertTrue(r.dinheiro.isEmpty())
        assertEquals(1, r.repetidas.size)
        assertEquals(d, r.dados)
    }

    @Test
    fun textoComumNaoEAviso() {
        listOf(
            "**Lauren:** \"oi\"", "📱 [Computação 2024/25] **Jin-Su:** alguém tem o slide?", "[foto: o prédio Irving]",
            "Ela aponta a placa [fechada].", "**Moça do caixa:** \"débito?\"", "[TI 2024] Ana: oi gente", "[um link](https://x.y)", "[MISSÃO CONCL",
        ).forEach { assertTrue(it, Sistema.avisosDaLinha(it).isEmpty()) }
    }

    @Test
    fun rotuloNaoEGente() {
        listOf("[NOVO RUMOR]", "Sistema", "Recompensa", "Nova missão", "MISSÃO CONCLUÍDA").forEach { assertTrue(it, Sistema.ehRotulo(it)) }
        listOf("Lauren", "Moça na cena", "Missionária Ana", "Sr. Prêmio").forEach { assertFalse(it, Sistema.ehRotulo(it)) }
        assertEquals("SISTEMA", Sistema.avisosDaLinha("**Sistema:** \"Bem-vindo, usuário.\"").single().rotulo)
    }

    @Test
    fun recompensaPrometidaSoContaNoFim() {
        val nova = Sistema.lerAvisos("[NOVA MISSÃO: Ache a chave]\n[RECOMPENSA: 2 PONTOS DE SORTE]")
        assertTrue(nova.ganhos.isEmpty())
        assertEquals("2 PONTOS DE SORTE", nova.missoes.single().recompensa)
        assertTrue(Sistema.lerAvisos("[NOVA MISSÃO: Ache a chave] — No porão. Recompensa: 50 XP").ganhos.isEmpty())
    }

    @Test
    fun jeitosDeDarPonto() {
        fun g(t: String) = Sistema.ganhosDe(t).map { it.nome to it.quanto }
        assertEquals(listOf("Sorte" to 1), g("CAD\$ 250,00 creditados + 1 PONTO DE SORTE"))
        assertEquals(listOf("XP" to 50, "Sorte" to 1), g("+50 XP e +1 Sorte").sortedByDescending { it.second })
        assertEquals(listOf("Carisma" to 2), g("Carisma +2"))
        assertEquals(listOf("Sorte" to -1), g("−1 ponto de sorte"))
        assertEquals(listOf("Sorte" to -1), g("1 ponto de sorte gasto"))
        assertEquals(listOf(Sistema.LIVRES to 3), g("3 pontos de atributo"))
        assertEquals(listOf("Pontos" to 10), g("+10 pontos"))
        assertTrue(g("+250 CAD e +1 poção de cura").isEmpty())
    }

    @Test
    fun blocoECenaNaoContamEmDobro() {
        val bloco = Leitura(listOf(Sistema.lerMissao("Conheça o campus — concluída")!!), listOf(Sistema.lerPonto("+1 Sorte — Conheça o campus")!!))
        val l = Sistema.juntar(bloco, Sistema.lerAvisos(cena))
        assertEquals(1, l.ganhos.sumOf { it.quanto })
        assertEquals(1, l.missoes.size)
    }

    @Test
    fun contadorEAtributo() {
        val r = Sistema.aplicar(Dados(), Leitura(ganhos = listOf(Ganho("XP", 50), Ganho("Sorte", 1), Ganho("Pontos", 5))), "")
        assertEquals(mapOf("XP" to 50, "Pontos" to 5), r.dados.pontos)
        assertEquals(listOf("Sorte"), r.atributos.map { it.nome })
        // Não fica negativo.
        assertEquals(0, Sistema.aplicar(r.dados, Leitura(ganhos = listOf(Ganho("XP", -80))), "").dados.pontos["XP"])
    }

    @Test
    fun contarDoZeroSoma() {
        val outra = Sistema.lerAvisos("[MISSÃO CONCLUÍDA: Primeiro dia]\n[RECOMPENSA: 2 PONTOS DE SORTE]")
        val l = Sistema.lerAvisos(cena)
        val d = Sistema.contarDoZero(listOf(l to "", l to "", outra to ""), listOf("Carisma"))
        assertEquals(3, Sistema.somaDaHistoria(d, "sorte"))
        assertEquals(2, d.missoes.size)
    }

    @Test
    fun outrosNaoVeemATela() {
        val v = Sistema.semAvisos(cena)
        assertFalse(v.contains("RUMOR") || v.contains("SORTE"))
        assertTrue(v.contains("Lauren desce") && v.contains("**Lauren Whitfield:**"))
    }

    @Test
    fun mundoComSistema() {
        assertTrue(Sistema.noMundo("O Sistema", ""))
        assertTrue(Sistema.noMundo("Campus", "Um sistema aparece e dá missões com recompensas."))
        assertFalse(Sistema.noMundo("Campus", "Ele estuda Sistemas de Informação em Toronto."))
    }

    @Test
    fun gravaELe() {
        val d = Sistema.aplicar(Dados(conferido = true), Sistema.lerAvisos(cena), "sexta").dados
        assertEquals(d, Sistema.ler(org.json.JSONObject(Sistema.escrever(d).toString())))
    }
}
