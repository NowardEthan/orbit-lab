package com.ethan.orbitlab.data.roleplay

import org.junit.Assert.assertEquals
import org.junit.Test

class EmailNoEstadoTest {
    private val linha = "Margaret Ashford — Re: Orientação — \"Podemos conversar na office hours — quinta ou sexta?\"; " +
        "Meridian Realty — Re: Interesse — Cobertura duplex, 7 Crestview Court — \"Bom dia! Sim, temos horário.\""

    @Test fun separaDoisEmailsNaMesmaLinha() {
        val partes = MundoRepository.separarLinhasDeEmail(linha)
        assertEquals(2, partes.size)
        val (de, assunto, corpo) = MundoRepository.lerLinhaEmail(partes[1])!!
        assertEquals("Meridian Realty", de)
        assertEquals("Re: Interesse — Cobertura duplex, 7 Crestview Court", assunto)
        assertEquals("Bom dia! Sim, temos horário.", corpo)
    }

    @Test fun travessaoDentroDoTextoNaoSepara() {
        val (_, assunto, corpo) = MundoRepository.lerLinhaEmail(MundoRepository.separarLinhasDeEmail(linha)[0])!!
        assertEquals("Re: Orientação", assunto)
        assertEquals("Podemos conversar na office hours — quinta ou sexta?", corpo)
    }
}
