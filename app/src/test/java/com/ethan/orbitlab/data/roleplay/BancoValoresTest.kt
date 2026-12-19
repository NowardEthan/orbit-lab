package com.ethan.orbitlab.data.roleplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BancoValoresTest {
    @Test
    fun numeroDoItemNaoGrudaNoValor() {
        assertEquals(1200L, MundoRepository.centavosDe("-12,00 2 expressos duplos (Carteira)"))
        assertEquals(3890L, MundoRepository.centavosDe("-38,90 3 cervejas"))
    }

    @Test
    fun milharComEspacoAindaJunta() {
        assertEquals(123456L, MundoRepository.centavosDe("R$ 1 234,56"))
        assertEquals(1200000L, MundoRepository.centavosDe("12 000"))
    }

    @Test
    fun valoresDeSempre() {
        assertEquals(125000L, MundoRepository.centavosDe("R$ 1.250,00 (Conta principal)"))
        assertEquals(1290L, MundoRepository.centavosDe("12.90"))
        assertEquals(200_000_000_000L, MundoRepository.centavosDe("2 bilhões"))
    }

    @Test
    fun sinalDeMenosNaFrente() {
        assertTrue(MundoRepository.negativoNaFrente("−US$ 11.882,00 (Carteira)"))
        assertTrue(MundoRepository.negativoNaFrente("-R$ 5,00"))
        assertFalse(MundoRepository.negativoNaFrente("Conta-corrente: R$ 5,00"))
        assertEquals(-1188200L, MundoRepository.saldoDe("−US$ 11.882,00 (Carteira)"))
    }

    @Test
    fun descricaoSemConta() {
        assertEquals("2 expressos duplos", MundoRepository.limparDescricao("2 expressos duplos (Carteira)"))
    }
}
