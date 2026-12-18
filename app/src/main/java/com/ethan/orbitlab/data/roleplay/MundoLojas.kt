package com.ethan.orbitlab.data.roleplay

import android.content.Context
import com.ethan.orbitlab.data.PrefsRepository
import com.ethan.orbitlab.data.openrouter.ChatMessage
import com.ethan.orbitlab.data.openrouter.OpenRouterClient
import com.ethan.orbitlab.data.roleplay.RoleplayRepository.Fala
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import com.ethan.orbitlab.data.roleplay.MundoRepository.Movimento


// Lojas virtuais
// Parte do MundoRepository, como extensões: o estado continua no objeto.

internal fun MundoRepository.lojasDoJson(o: JSONObject?, dia: Long, manterId: String? = null): Lojas.Loja? {
    if (o == null) return null
    val nome = o.optString("nome").trim().take(40)
    if (nome.length < 2) return null
    val produtos = o.optJSONArray("produtos")?.let { arr ->
        (0 until arr.length()).mapNotNull { i ->
            val p = arr.optJSONObject(i) ?: return@mapNotNull null
            val n = p.optString("nome").trim().take(60)
            val v = centavosDe(p.optString("preco"))?.takeIf { it > 0 } ?: return@mapNotNull null
            if (n.isBlank()) return@mapNotNull null
            val promo = p.optInt("desconto").coerceIn(0, 70)
            Lojas.Produto(
                Lojas.novaId(), n, p.optString("descricao").trim().take(220),
                if (promo > 0) v * (100 - promo) / 100 else v, if (promo > 0) v else 0,
                p.optInt("estoque", 8).coerceIn(0, 99), p.optString("emoji").trim().take(4), p.optString("categoria").trim().take(24),
            )
        }
    }.orEmpty()
    if (produtos.isEmpty()) return null
    return Lojas.Loja(
        manterId ?: Lojas.novaId(), nome, o.optString("tipo").trim().take(30), o.optString("sobre").trim().take(160),
        o.optString("emoji").trim().take(4), o.optDouble("nota", 4.5).coerceIn(2.5, 5.0),
        o.optInt("entrega_min", 60).coerceIn(15, 60 * 24 * 5), centavosDe(o.optString("frete"))?.coerceAtLeast(0) ?: 0L,
        produtos, dia,
    )
}

internal fun MundoRepository.pedidoDeLojas(mundoId: String, extra: String): String = buildString {
    val mundo = _mundos.value.firstOrNull { it.id == mundoId }
    append("Você cria lojas virtuais (apps e sites de compra) que existem no mundo de um roleplay. ")
    append("Tudo coerente com o lugar, a época e a economia do mundo; preços realistas na moeda ").append(moeda(mundoId)).append(". ")
    append("Misture lojas grandes e pequenas, nomes próprios inventados (nunca marcas reais). Produtos concretos e úteis pra história ")
    append("(roupa, comida, eletrônico, ferramenta, presente, remédio, livro…), com descrição curta e viva. Algumas promoções. ")
    append("entrega_min = minutos até chegar (delivery de comida 30–60; loja comum 120–1440; importado 2–5 dias). ")
    append(extra)
    append("\nDevolva SÓ um JSON: {\"lojas\":[{\"nome\":\"\",\"tipo\":\"\",\"sobre\":\"\",\"emoji\":\"\",\"nota\":4.6,\"entrega_min\":60,\"frete\":\"7,90\",")
    append("\"produtos\":[{\"nome\":\"\",\"descricao\":\"\",\"preco\":\"49,90\",\"desconto\":0,\"estoque\":8,\"emoji\":\"\",\"categoria\":\"\"}]}]}. Português do Brasil.\n\n")
    if (mundo != null) append(contextoDoMural(mundoId).take(3500))
}

/** Abriu o app Lojas: na primeira vez a IA monta as lojas do mundo. */
fun MundoRepository.abrirLojas(mundoId: String) {
    if (Lojas.de(mundoId).lojas.isNotEmpty()) return
    procurarLojas(mundoId, "")
}

/** Novas lojas: vazio = as lojas do mundo; com termo = lojas que vendem aquilo. */
fun MundoRepository.procurarLojas(mundoId: String, termo: String) {
    val k = "$mundoId|lojas"
    if (k in _cidadeAndando.value || modeloDoMural() == null) {
        if (modeloDoMural() == null) _aviso.value = "As lojas precisam da chave do OpenRouter"
        return
    }
    marcarAndando(k, true)
    val ja = Lojas.de(mundoId).lojas.map { it.nome }
    val extra = if (termo.isBlank()) "Crie 5 lojas variadas, cada uma com 6 a 8 produtos."
    else "O usuário procurou «${termo.take(60)}». Crie 2 lojas que vendem isso (6 a 8 produtos cada, a maioria ligada à busca)." +
        (if (ja.isNotEmpty()) " Já existem: ${ja.joinToString(", ")} (não repita)." else "")
    scope.launch {
        try {
            val dia = agoraAbsoluto(mundoId) / 1440
            val r = perguntarAoMural(pedidoDeLojas(mundoId, extra), 3200)
            val novas = r?.optJSONArray("lojas")?.let { arr -> (0 until arr.length()).mapNotNull { lojasDoJson(arr.optJSONObject(it), dia) } }.orEmpty()
                .filter { n -> ja.none { it.equals(n.nome, ignoreCase = true) } }
            novas.forEach { Lojas.guardarLoja(mundoId, it) }
            if (novas.isEmpty()) _aviso.value = "Não deu pra carregar as lojas agora. Tente de novo."
        } finally {
            marcarAndando(k, false)
        }
    }
}

/** Abriu uma loja: se faz 3 dias (no jogo) que o catálogo não muda, ele se renova (produtos novos, promoções, estoque). */
fun MundoRepository.abrirLoja(mundoId: String, lojaId: String) {
    val l = Lojas.loja(mundoId, lojaId) ?: return
    val dia = agoraAbsoluto(mundoId) / 1440
    if (dia - l.dia < 3) return
    val k = "$mundoId|loja|$lojaId"
    if (k in _cidadeAndando.value || modeloDoMural() == null) return
    marcarAndando(k, true)
    val extra = "Renove o catálogo da loja «${l.nome}» (${l.tipo}; ${l.sobre}). Mantenha nome, tipo, emoji e jeito da loja; " +
        "fique com uns 3 produtos de antes (preço pode mudar um pouco) e traga 4 novos; promoções novas. Produtos de antes: " +
        l.produtos.joinToString("; ") { it.nome + " " + emReais(it.centavos, moeda(mundoId)) } + ". Devolva uma loja só na lista."
    scope.launch {
        try {
            val r = perguntarAoMural(pedidoDeLojas(mundoId, extra), 1800)
            val nova = lojasDoJson(r?.optJSONArray("lojas")?.optJSONObject(0), dia, manterId = l.id)
            if (nova != null) {
                Lojas.guardarLoja(mundoId, nova.copy(nome = l.nome, emoji = l.emoji.ifBlank { nova.emoji }, nota = l.nota, entrega = l.entrega, frete = l.frete))
                if (Lojas.de(mundoId).carrinhoLoja == l.id) Lojas.limparCarrinho(mundoId)
            } else {
                Lojas.guardarLoja(mundoId, l.copy(dia = dia))
            }
        } finally {
            marcarAndando(k, false)
        }
    }
}

/** Paga o carrinho pelo banco e faz o pedido. Devolve o erro, se tiver. */
fun MundoRepository.pagarCarrinho(mundoId: String): String? {
    val d = Lojas.de(mundoId)
    val l = Lojas.loja(mundoId, d.carrinhoLoja) ?: return "Carrinho vazio."
    val total = Lojas.subtotal(mundoId) + l.frete
    if (total <= 0) return "Carrinho vazio."
    val c = celular(mundoId)
    val conta = contaPrincipal(c) ?: return "Você ainda não tem conta. Defina o saldo no Banco, em «Ajustar»."
    if (conta.centavos < total) return "Saldo insuficiente em ${conta.nome} (${emReais(conta.centavos, moeda(mundoId))})."
    val hora = _estados.value[mundoId]?.hora.orEmpty()
    val p = Lojas.fecharPedido(mundoId, agoraAbsoluto(mundoId), hora) ?: return "Carrinho vazio."
    aplicarBanco(
        mundoId,
        c.contas.map { if (it.nome == conta.nome) it.copy(centavos = it.centavos - total) else it },
        c.extrato + Movimento(novaId(), conta.nome, -total, "Compra · ${l.nome}", hora),
    )
    val chega = somarMinutos(hora, l.entrega)
    _aviso.value = "Pedido feito na ${l.nome}" + (chega?.let { " · chega por volta de ${it.takeLast(5)}" } ?: "")
    Lembrancas.guardar(
        mundoId,
        listOf(Lembrancas.nova("Comprou pelo celular na ${l.nome}: ${p.itens.joinToString(", ")} (${emReais(total, moeda(mundoId))})", emptyList(), hora, 1, _sessoes.value[mundoId].orEmpty().size, tipo = "celular")),
    )
    gravar()
    return null
}

/** Cancelar antes de chegar: o dinheiro volta. */
fun MundoRepository.cancelarPedido(mundoId: String, pedidoId: String) {
    val p = Lojas.cancelar(mundoId, pedidoId) ?: return
    val c = celular(mundoId)
    val conta = contaPrincipal(c) ?: return
    val hora = _estados.value[mundoId]?.hora.orEmpty()
    aplicarBanco(
        mundoId,
        c.contas.map { if (it.nome == conta.nome) it.copy(centavos = it.centavos + p.centavos) else it },
        c.extrato + Movimento(novaId(), conta.nome, p.centavos, "Estorno · ${p.lojaNome}", hora),
    )
    _aviso.value = "Pedido cancelado · ${emReais(p.centavos, moeda(mundoId))} de volta"
    gravar()
}

/** No relógio: o que chegou vai pro inventário e aparece o aviso. */
internal fun MundoRepository.entregarPedidos(mundoId: String) {
    val chegaram = Lojas.chegaram(mundoId, agoraAbsoluto(mundoId))
    if (chegaram.isEmpty()) return
    val e = _estados.value[mundoId] ?: return
    val novos = chegaram.flatMap { it.itens }
    _estados.update { it + (mundoId to e.copy(inventario = (e.inventario + novos).distinct())) }
    _aviso.value = "Chegou sua entrega: " + chegaram.joinToString(" · ") { it.lojaNome }
    gravar()
}
