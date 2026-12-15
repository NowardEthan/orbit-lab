package com.ethan.orbitlab.data.roleplay

import com.ethan.orbitlab.data.roleplay.RoleplayRepository.Fala
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mensagens do celular na linha do tempo do Mundo e o contexto que a pessoa do celular recebe. */
class LinhaDoTempoCelularTest {

    private fun usuario(t: String) = Fala("u${t.hashCode()}", true, t)
    private fun narra(t: String) = Fala("n${t.hashCode()}", false, t)
    private fun cel(t: String) = Fala("c${t.hashCode()}", false, t, MundoRepository.CELULAR)
    private fun gesto(t: String) = Fala("g${t.hashCode()}", false, t, MundoRepository.GESTO)

    @Test
    fun linhaDoCelularIdaEVolta() {
        val minha = MundoRepository.linhaCelular("Isabella", true, "oi\nsumida", "sábado 09:01")
        assertEquals("📱 [sábado 09:01] Você → Isabella: oi sumida", minha)
        assertEquals(Triple("Isabella", true, "oi sumida"), MundoRepository.lerLinhaCelular(minha))

        val dela = MundoRepository.linhaCelular("Isabella", false, "tô indo: 10 min", "")
        assertEquals(Triple("Isabella", false, "tô indo: 10 min"), MundoRepository.lerLinhaCelular(dela))

        assertNull(MundoRepository.lerLinhaCelular("Ela abre a porta."))
    }

    @Test
    fun soNarracaoDeVerdadeContaComoNarracao() {
        assertTrue(MundoRepository.ehNarracao(narra("A sala está cheia.")))
        assertFalse(MundoRepository.ehNarracao(usuario("Sento do lado dela.")))
        assertFalse(MundoRepository.ehNarracao(cel("📱 Você → Isabella: oi")))
        assertFalse(MundoRepository.ehNarracao(gesto("*Isabella ri baixinho.*")))
    }

    @Test
    fun contatoRecebeACenaComEleEAsFalasDoUsuario() {
        val falas = listOf(
            narra("Começo do semestre."),
            usuario("Pergunto pra Isabella se ela entendeu a integral."),
            narra("Isabella balança a cabeça: \"Nada. O Calloway fala rápido demais.\""),
            usuario("Prometo explicar devagar depois da aula."),
            narra("O professor apaga o quadro."),
            narra("Você sai do prédio."),
            narra("O ônibus atrasa."),
            cel("📱 Você → Isabella: e aí, lembra do que eu falei na sala?"),
        )
        val (texto, inicio) = MundoRepository.trechoParaContato(falas, "Isabella Moreau")
        // A cena com ela e o que o usuário disse antes e depois.
        assertTrue(texto.contains("[O usuário]: Pergunto pra Isabella"))
        assertTrue(texto.contains("O Calloway fala rápido demais"))
        assertTrue(texto.contains("[O usuário]: Prometo explicar devagar"))
        // O agora também entra.
        assertTrue(texto.contains("O ônibus atrasa."))
        // A conversa do celular não vai repetida aqui (ela já é o histórico da conversa).
        assertFalse(texto.contains("📱"))
        assertEquals(1, inicio)
    }

    @Test
    fun semPresencaVaiSoOFimDaHistoria() {
        val falas = listOf(narra("Cena antiga."), usuario("Ando."), narra("Rua vazia."), usuario("Paro."), narra("Chove."))
        val (texto, inicio) = MundoRepository.trechoParaContato(falas, "Derek")
        assertFalse(texto.contains("Cena antiga."))
        assertTrue(texto.contains("Chove."))
        assertEquals(1, inicio)
    }

    @Test
    fun historiaVaziaNaoQuebra() {
        assertEquals("" to 0, MundoRepository.trechoParaContato(emptyList(), "Isabella"))
    }
}
