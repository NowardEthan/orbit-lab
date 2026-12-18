package com.ethan.orbitlab.data.roleplay

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class PapoRegrasTest {

    private val dia = 1440L

    @Test
    fun rotuloDoDia() {
        val agora = 10 * dia + 600 // dia 10, 10:00; hoje é quarta (3)
        assertNull(PapoRegras.rotuloDoDia(-1, agora, 3))
        assertEquals("Hoje", PapoRegras.rotuloDoDia(10 * dia + 5, agora, 3))
        assertEquals("Ontem", PapoRegras.rotuloDoDia(9 * dia + 1430, agora, 3))
        assertEquals("Domingo", PapoRegras.rotuloDoDia(7 * dia, agora, 3))
        assertEquals("Quinta", PapoRegras.rotuloDoDia(4 * dia, agora, 3))
        assertEquals("Há 3 dias", PapoRegras.rotuloDoDia(7 * dia, agora, null))
        assertEquals("12 de março", PapoRegras.rotuloDoDia(1 * dia, agora, 3) { "12 de março" })
        // Relógio voltou: não inventa «amanhã».
        assertEquals("Hoje", PapoRegras.rotuloDoDia(11 * dia, agora, 3))
    }

    @Test
    fun papoOrdenaPelaMaisRecenteComNaoLidasEmCima() {
        val linhas = listOf(
            PapoRegras.Linha("Ana (muitas, antiga)", 0, 100, 300),
            PapoRegras.Linha("Grupo da turma", 0, 900, 20),
            PapoRegras.Linha("Bia (não lida)", 2, 50, 3),
            PapoRegras.Linha("Caio (sem registro)", 0, -1, 80),
            PapoRegras.Linha("Davi (agora)", 0, 950, 1),
        )
        assertEquals(
            listOf("Bia (não lida)", "Davi (agora)", "Grupo da turma", "Ana (muitas, antiga)", "Caio (sem registro)"),
            PapoRegras.ordenar(linhas),
        )
    }

    @Test
    fun gravadorJuntaPedidosEGravaOEstadoMaisNovo() = runBlocking {
        val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val gravacoes = AtomicInteger(0)
        var estado = 0
        var gravado = -1
        val g = GravadorEmFila(escopo, esperaMs = 100) {
            gravacoes.incrementAndGet()
            gravado = estado
        }
        repeat(20) { estado = it; g.pedir() }
        delay(600)
        assertEquals(19, gravado)
        assertTrue("gravou ${gravacoes.get()} vezes", gravacoes.get() in 1..2)
        escopo.cancel()
    }
}
