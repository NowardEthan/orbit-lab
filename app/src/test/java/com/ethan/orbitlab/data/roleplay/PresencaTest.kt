package com.ethan.orbitlab.data.roleplay

import com.ethan.orbitlab.data.roleplay.MundoVivo.Presenca.Tipo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PresencaTest {

    private val aula = MundoVivo.Bloco((0..6).toList(), 8 * 60, 12 * 60, "faculdade")
    private val casa = MundoVivo.Bloco((0..6).toList(), 19 * 60, 23 * 60, "casa da mãe")

    @Test
    fun presencaPelaRotinaEHora() {
        assertEquals(Tipo.OCUPADA, MundoVivo.presencaPelaRotina(aula, 9 * 60).tipo)
        assertEquals(12 * 60, MundoVivo.presencaPelaRotina(aula, 9 * 60).ate)
        assertEquals(Tipo.LIVRE, MundoVivo.presencaPelaRotina(casa, 20 * 60).tipo)
        assertEquals(Tipo.DORMINDO, MundoVivo.presencaPelaRotina(null, 3 * 60).tipo)
        assertEquals(Tipo.LIVRE, MundoVivo.presencaPelaRotina(null, 15 * 60).tipo)
    }

    @Test
    fun atrasoSegueORelogioDoJogo() {
        val ocupada = MundoVivo.presencaPelaRotina(aula, 9 * 60)
        assertEquals(0, MundoVivo.atrasoDaResposta(ocupada, 9 * 60, 10)) // respondeu escondido
        assertEquals(180 + 50 % 12, MundoVivo.atrasoDaResposta(ocupada, 9 * 60, 50)) // depois da aula
        val dormindo = MundoVivo.presencaPelaRotina(null, 3 * 60)
        val a = MundoVivo.atrasoDaResposta(dormindo, 3 * 60, 50)
        assertTrue(a in 240..330)
        assertEquals(0, MundoVivo.atrasoDaResposta(MundoVivo.presencaPelaRotina(null, 15 * 60), 15 * 60, 99))
    }

    @Test
    fun jeitoDeDigitarFixoPorPessoa() {
        assertEquals(PapoRegras.jeitoDeDigitar("Isabella"), PapoRegras.jeitoDeDigitar("isabella Duarte"))
        val todos = listOf("Isabella", "Derek", "Helena", "Lívia", "Marcos", "Jin-Su").map { PapoRegras.jeitoDeDigitar(it) }.toSet()
        assertTrue("todo mundo igual", todos.size > 1)
        assertNotEquals("", PapoRegras.jeitoDeDigitar("Ana"))
    }
}
