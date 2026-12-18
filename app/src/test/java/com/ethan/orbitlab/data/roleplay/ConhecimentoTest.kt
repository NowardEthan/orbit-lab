package com.ethan.orbitlab.data.roleplay

import com.ethan.orbitlab.data.roleplay.Conhecimento.Tipo
import com.ethan.orbitlab.data.roleplay.Conhecimento.Trecho
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Quem sabe o quê: testemunhas, nomes por sobrenome e valores ditos longe de alguém. */
class ConhecimentoTest {

    private fun narra(t: String, presentes: List<String>? = null) = Trecho(Tipo.NARRACAO, t, presentes)
    private fun usuario(t: String) = Trecho(Tipo.USUARIO, t)
    private fun cel(t: String) = Trecho(Tipo.CELULAR, t)

    @Test
    fun nomePorTituloESobrenome() {
        assertTrue(Conhecimento.mesma("Professora Lang", "Eleanor Lang"))
        assertTrue(Conhecimento.mesma("Lang", "Eleanor Lang"))
        assertTrue(Conhecimento.mesma("Eleanor", "Eleanor Lang"))
        assertTrue(Conhecimento.mesma("Prof. Lang", "Eleanor Lang"))
        // Mesmo sobrenome, primeiro nome diferente: outra pessoa (mãe e filha).
        assertFalse(Conhecimento.mesma("Ana Lang", "Eleanor Lang"))
        assertFalse(Conhecimento.mesma("Derek", "Eleanor Lang"))
        assertTrue(Conhecimento.cita("A professora Lang fecha a pasta.", "Eleanor Lang"))
        assertFalse(Conhecimento.cita("Langley é longe.", "Eleanor Lang"))
    }

    @Test
    fun valoresDitos() {
        assertEquals(listOf(2_000_000_00L), Conhecimento.valores("vou doar 2 milhões").map { it.centavos })
        assertEquals(listOf(2_000_000_00L), Conhecimento.valores("US$ 2 milhões pro laboratório").map { it.centavos })
        assertEquals(listOf(500_000_00L), Conhecimento.valores("R$ 500 mil").map { it.centavos })
        assertEquals(listOf(500_000_00L), Conhecimento.valores("quinhentos mil reais").map { it.centavos })
        assertEquals(listOf(1_500_000_00L), Conhecimento.valores("uns 1,5 milhão").map { it.centavos })
        assertEquals(listOf(1_250_50L), Conhecimento.valores("custou R$ 1.250,50").map { it.centavos })
        assertEquals(listOf(10_000_000_000_00L), Conhecimento.valores("tenho 10 bi").map { it.centavos })
        assertEquals(listOf(500_000_00L), Conhecimento.valores("meio milhão").map { it.centavos })
        // Hora, sala e número solto não são valor.
        assertTrue(Conhecimento.valores("às 14:00 na sala 3, umas 20 pessoas").isEmpty())
    }

    @Test
    fun citadaNaoEhTestemunha() {
        val h = listOf(
            narra("Você encontra o Derek no café.\n**Derek:** \"E aí, o que manda?\"", listOf("Derek")),
            usuario("Conto pro Derek que vou doar 2 milhões pro laboratório da professora Lang."),
            narra("**Derek:** \"Dois milhões? A Lang vai surtar.\"", listOf("Derek")),
        )
        val ouv = Conhecimento.ouvintes(h)
        assertTrue(Conhecimento.presenciou(ouv[1], "Derek"))
        assertFalse(Conhecimento.presenciou(ouv[1], "Eleanor Lang"))
        assertFalse(Conhecimento.presenciou(ouv[2], "Eleanor Lang"))
        val naoSabe = Conhecimento.valoresQueNaoSabe(h, ouv, "Eleanor Lang")
        assertEquals(listOf(2_000_000_00L), naoSabe.map { it.valor.centavos })
        assertTrue(Conhecimento.valoresQueNaoSabe(h, ouv, "Derek").isEmpty())
    }

    @Test
    fun langNaoPodeCitarOValor() {
        val h = listOf(
            narra("**Derek:** \"Fala.\"", listOf("Derek")),
            usuario("Falo pro Derek: vou doar US$ 2 milhões pro programa da professora Lang."),
            narra("Você vai até a sala dela.\n**Professora Lang:** \"Entre.\"", listOf("Professora Lang")),
            usuario("Quero fazer uma doação pro programa. Do que vocês precisam?"),
        )
        val nova = "Ela ajeita os óculos.\n**Professora Lang:** \"Com US$ 2 milhões dá pra reformar o laboratório inteiro.\""
        val v = Conhecimento.vazamentos(nova, h)
        assertEquals(1, v.size)
        assertEquals("Professora Lang", v[0].quem)
        assertEquals(2_000_000_00L, v[0].valor.centavos)

        // Se o usuário disse o valor pra ela, não é vazamento.
        val contou = h + usuario("São 2 milhões.")
        assertTrue(Conhecimento.vazamentos(nova, contou.filterIndexed { i, _ -> i != 3 }).isEmpty())
        // Valor inventado agora (nunca dito) também não.
        val outro = "**Professora Lang:** \"Um equipamento novo custa uns 300 mil.\""
        assertTrue(Conhecimento.vazamentos(outro, h).isEmpty())
    }

    @Test
    fun mensagemDeCelularSoOsDoisSabem() {
        val h = listOf(
            narra("**Isabella:** \"Oi.\"", listOf("Isabella")),
            cel("📱 [terça 10:00] Você → Derek: vou doar 2 milhões"),
            narra("**Isabella:** \"Quem era?\"", listOf("Isabella")),
        )
        val ouv = Conhecimento.ouvintes(h)
        assertTrue(Conhecimento.presenciou(ouv[1], "Derek"))
        assertFalse(Conhecimento.presenciou(ouv[1], "Isabella"))
        val nova = "**Isabella:** \"Vai doar 2 milhões, é?\""
        assertEquals(1, Conhecimento.vazamentos(nova, h).size)
        assertTrue(Conhecimento.vazamentos("**Derek:** \"2 milhões, cara!\"", h).isEmpty())
    }

    @Test
    fun pensamentoTiradoEPresentesDoFim() {
        // Quem sai da cena não ouve a fala seguinte do usuário.
        val h = listOf(
            narra("**Ana:** \"Tchau!\" Ela vai embora.", listOf()),
            usuario("Ligo pro banco e confirmo os 3 milhões."),
        )
        val ouv = Conhecimento.ouvintes(h)
        assertTrue(ouv[0].contains("Ana"))
        assertFalse(Conhecimento.presenciou(ouv[1], "Ana"))
    }

    @Test
    fun linhaDeCelularNaNarracaoEhSoDeQuemMandou() {
        val t = narra("Você está com a Ana.\n📱 **Derek:** e os 2 milhões?", listOf("Ana"))
        assertFalse(Conhecimento.vistoPor(t, "Ana").contains("2 milhões"))
        assertTrue(Conhecimento.vistoPor(t, "Derek").contains("2 milhões"))
    }
}
