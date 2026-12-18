package com.ethan.orbitlab.data.roleplay

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Grava um arquivo do roleplay em fila: um pedido de cada vez, juntando os que chegam em [esperaMs].
 * Quem escreve lê o estado na hora de gravar, então a última versão sempre ganha (antes, cada pedido
 * lançava uma gravação com uma foto do estado, e uma foto velha podia terminar depois de uma nova).
 */
internal class GravadorEmFila(
    scope: CoroutineScope,
    private val esperaMs: Long = 300,
    private val escrever: () -> Unit,
) {
    private val pedidos = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            for (p in pedidos) {
                delay(esperaMs)
                // Pedidos que chegaram durante a espera já estão cobertos por esta gravação.
                pedidos.tryReceive()
                runCatching { escrever() }
            }
        }
    }

    fun pedir() {
        pedidos.trySend(Unit)
    }
}
