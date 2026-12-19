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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import com.ethan.orbitlab.data.openrouter.Groq
import com.ethan.orbitlab.data.roleplay.MundoRepository.Epoca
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
                LojasReais.urlBoa(p.optString("link")), LojasReais.urlBoa(p.optString("imagem")),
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

internal fun MundoRepository.pedidoDeLojas(mundoId: String, extra: String, marcasReais: Boolean = false): String = buildString {
    val mundo = _mundos.value.firstOrNull { it.id == mundoId }
    append("Você cria lojas virtuais (apps e sites de compra) que existem no mundo de um roleplay. ")
    append("Tudo coerente com o lugar, a época e a economia do mundo; preços realistas na moeda ").append(moeda(mundoId)).append(". ")
    if (marcasReais) append("O mundo se passa num lugar real de hoje: use marcas e produtos reais, com preços reais de hoje. Produtos concretos e úteis pra história ")
    else append("Misture lojas grandes e pequenas, nomes próprios inventados (nunca marcas reais). Produtos concretos e úteis pra história ")
    append("(roupa, comida, eletrônico, ferramenta, presente, remédio, livro…), com descrição curta e viva. Algumas promoções. ")
    append("entrega_min = minutos até chegar (delivery de comida 30–60; loja comum 120–1440; importado 2–5 dias). ")
    append(extra)
    append("\nDevolva SÓ um JSON: {\"lojas\":[{\"nome\":\"\",\"tipo\":\"\",\"sobre\":\"\",\"emoji\":\"\",\"nota\":4.6,\"entrega_min\":60,\"frete\":\"7,90\",")
    append("\"produtos\":[{\"nome\":\"\",\"descricao\":\"\",\"preco\":\"49,90\",\"desconto\":0,\"estoque\":8,\"emoji\":\"\",\"categoria\":\"\"}]}]}. Português do Brasil.\n\n")
    if (mundo != null) append(contextoDoMural(mundoId).take(3500))
}

/** Abriu o app Lojas: na primeira vez monta as lojas do mundo (reais, se o mundo é numa cidade de verdade). */
fun MundoRepository.abrirLojas(mundoId: String) {
    val d = Lojas.de(mundoId)
    if (d.lojas.isEmpty()) { procurarLojas(mundoId, ""); return }
    // Mundo que já tinha lojas inventadas (de antes das lojas reais): uma vez, vê se é num lugar real e traz as de verdade.
    if (d.lugar == null && d.lojas.none { it.real } && modeloDoMural() != null) {
        scope.launch { if (lugarDoMundo(mundoId).real) procurarLojas(mundoId, "") }
    }
}

/**
 * Novas lojas: vazio = as lojas do mundo; com termo = lojas que vendem aquilo; [mais] = outras além das que já existem.
 * Em cidade real: lojas do mapa (vazio/mais) ou da internet (termo). Se o mapa ou a web falharem, a IA inventa como antes.
 */
fun MundoRepository.procurarLojas(mundoId: String, termo: String, mais: Boolean = false) {
    val k = "$mundoId|lojas"
    if (k in _cidadeAndando.value || modeloDoMural() == null) {
        if (modeloDoMural() == null) _aviso.value = "As lojas precisam da chave do OpenRouter"
        return
    }
    marcarAndando(k, true)
    val ja = Lojas.de(mundoId).lojas.map { it.nome }
    scope.launch {
        try {
            val dia = agoraAbsoluto(mundoId) / 1440
            val lugar = lugarDoMundo(mundoId)
            if (lugar.real) {
                val reais = if (termo.isBlank()) lojasDoMapa(mundoId, lugar, if (mais) 4 else 6, ja, dia)
                else lojasDaWeb(mundoId, lugar, termo, ja, dia)
                if (reais.isNotEmpty()) {
                    reais.forEach { Lojas.guardarLoja(mundoId, it) }
                    return@launch
                }
            }
            val extra = when {
                termo.isBlank() && !mais -> "Crie 5 lojas variadas, cada uma com 6 a 8 produtos."
                termo.isBlank() -> "Crie 3 lojas diferentes das que já existem, cada uma com 6 a 8 produtos. Já existem: ${ja.joinToString(", ")} (não repita)."
                else -> "O usuário procurou «${termo.take(60)}». Crie 2 lojas que vendem isso (6 a 8 produtos cada, a maioria ligada à busca)." +
                    (if (ja.isNotEmpty()) " Já existem: ${ja.joinToString(", ")} (não repita)." else "")
            }
            val r = perguntarAoMural(pedidoDeLojas(mundoId, extra, marcasReais = lugar.real), 3200)
            val novas = r?.optJSONArray("lojas")?.let { arr -> (0 until arr.length()).mapNotNull { lojasDoJson(arr.optJSONObject(it), dia) } }.orEmpty()
                .filter { n -> ja.none { it.equals(n.nome, ignoreCase = true) } }
            novas.forEach { Lojas.guardarLoja(mundoId, it) }
            if (novas.isEmpty()) _aviso.value = "Não deu pra carregar as lojas agora. Tente de novo."
        } finally {
            marcarAndando(k, false)
        }
    }
}

/** Abriu uma loja: catálogo vazio (loja do mapa) é montado agora; e a cada 3 dias (no jogo) ele se renova. */
fun MundoRepository.abrirLoja(mundoId: String, lojaId: String) {
    val l = Lojas.loja(mundoId, lojaId) ?: return
    val dia = agoraAbsoluto(mundoId) / 1440
    if (l.produtos.isNotEmpty() && dia - l.dia < 3) return
    val k = "$mundoId|loja|$lojaId"
    if (k in _cidadeAndando.value || modeloDoMural() == null) return
    marcarAndando(k, true)
    scope.launch {
        try {
            val nova = if (l.real) catalogoReal(mundoId, l, dia) else null
            val inventada = nova ?: run {
                val extra = if (l.produtos.isEmpty()) {
                    "Monte o catálogo da loja «${l.nome}» (${l.tipo}" + (if (l.endereco.isNotBlank()) ", ${l.endereco}" else "") +
                        "). 6 a 8 produtos que uma loja assim vende. Devolva uma loja só na lista, com esse nome."
                } else {
                    "Renove o catálogo da loja «${l.nome}» (${l.tipo}; ${l.sobre}). Mantenha nome, tipo, emoji e jeito da loja; " +
                        "fique com uns 3 produtos de antes (preço pode mudar um pouco) e traga 4 novos; promoções novas. Produtos de antes: " +
                        l.produtos.joinToString("; ") { it.nome + " " + emReais(it.centavos, moeda(mundoId)) } + ". Devolva uma loja só na lista."
                }
                val r = perguntarAoMural(pedidoDeLojas(mundoId, extra, marcasReais = l.real), 1800)
                lojasDoJson(r?.optJSONArray("lojas")?.optJSONObject(0), dia, manterId = l.id)
            }
            if (inventada != null) {
                Lojas.guardarLoja(
                    mundoId,
                    inventada.copy(
                        id = l.id, nome = l.nome, emoji = l.emoji.ifBlank { inventada.emoji }, nota = l.nota, entrega = l.entrega, frete = l.frete,
                        tipo = l.tipo.ifBlank { inventada.tipo }, sobre = l.sobre.ifBlank { inventada.sobre },
                        endereco = l.endereco, real = l.real, site = l.site,
                    ),
                )
                if (Lojas.de(mundoId).carrinhoLoja == l.id) Lojas.limparCarrinho(mundoId)
            } else if (l.produtos.isNotEmpty()) {
                Lojas.guardarLoja(mundoId, l.copy(dia = dia))
            } else {
                _aviso.value = "Não deu pra abrir o catálogo agora. Tente de novo."
            }
        } finally {
            marcarAndando(k, false)
        }
    }
}

// ───────────── Lojas de verdade ─────────────

/**
 * Onde o mundo se passa, se for um lugar real de hoje. Pergunta uma vez à IA (pela premissa e pela ficha) e acha a
 * cidade no mapa; fica guardado nas lojas do mundo. Mundo de outra época ou inventado = não real.
 */
internal suspend fun MundoRepository.lugarDoMundo(mundoId: String): Lojas.Lugar {
    Lojas.de(mundoId).lugar?.let { return it }
    val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return Lojas.Lugar(false)
    if (mundo.epocaReal != Epoca.ATUAL) return Lojas.Lugar(false).also { g -> Lojas.mexer(mundoId) { it.copy(lugar = g) } }
    val pedido = buildString {
        append("Onde este roleplay se passa, no mapa de verdade? Precisamos de uma cidade REAL de hoje pra buscar lojas reais por perto.\n")
        append("- Cidade real (ex.: Curitiba, Boston): real=true, cidade = ela.\n")
        append("- Cidade, bairro ou faculdade inventados MAS dentro de uma região real (ex.: «Crestfield, Massachusetts, perto de Boston»): ")
        append("real=true, cidade = a cidade real mais próxima ou citada (Boston), ficticia = o nome inventado.\n")
        append("- Mundo todo inventado, sem região real (outro planeta, reino fictício, país que não existe): real=false.\n")
        append("bairro = bairro real onde o usuário mora ou passa mais tempo, só se for real e der pra saber. pais = o país.\n")
        append("Devolva SÓ um JSON: {\"real\":true,\"cidade\":\"\",\"bairro\":\"\",\"pais\":\"\",\"ficticia\":\"\"}\n\n")
        append("Título: ").append(mundo.titulo).append("\n").append(mundo.premissa.take(1500))
        _fichas.value[mundoId]?.texto?.let { append("\n\nFicha do mundo:\n").append(it.take(1500)) }
        if (mundo.voce.isNotBlank()) append("\n\nO usuário: ").append(mundo.voce.take(300))
        _estados.value[mundoId]?.local?.takeIf { it.isNotBlank() }?.let { append("\n\nOnde ele está agora: ").append(it.take(160)) }
    }
    // Falha de rede não fica guardada: tenta de novo na próxima vez.
    val r = perguntarAoMural(pedido, 200) ?: return Lojas.Lugar(false)
    val cidade = r.optString("cidade").trim().take(60)
    val lugar = if (!r.optBoolean("real") || cidade.length < 2) {
        Lojas.Lugar(false)
    } else {
        val bairro = r.optString("bairro").trim().take(60)
        val pais = r.optString("pais").trim().take(40)
        val ponto = (if (bairro.isNotBlank()) LojasReais.coordenadas(listOf(bairro, cidade, pais).filter { it.isNotBlank() }.joinToString(", ")) else null)
            ?: LojasReais.coordenadas(listOf(cidade, pais).filter { it.isNotBlank() }.joinToString(", "))
            ?: return Lojas.Lugar(false) // mapa fora do ar: não guarda, tenta depois
        Lojas.Lugar(true, cidade, bairro, pais, ponto.first, ponto.second, ficticia = r.optString("ficticia").trim().take(60))
    }
    Lojas.mexer(mundoId) { it.copy(lugar = lugar) }
    return lugar
}

/** Lojas de verdade em volta de onde o usuário vive, tiradas do mapa. O catálogo vem quando ele abre cada uma. */
private suspend fun MundoRepository.lojasDoMapa(mundoId: String, lugar: Lojas.Lugar, n: Int, ja: List<String>, dia: Long): List<Lojas.Loja> {
    val achadas = LojasReais.lojasPerto(lugar.lat, lugar.lon, if (lugar.bairro.isNotBlank()) 1500 else 3000)
    val escolhidas = LojasReais.variadas(achadas, n, (mundoId.hashCode() * 31) xor ja.size, ja)
    return escolhidas.map { m ->
        val semente = (mundoId + m.nome).hashCode()
        val rnd = java.util.Random(semente.toLong())
        val comida = LojasReais.ehComida(m.chave)
        Lojas.Loja(
            id = Lojas.novaId(), nome = m.nome, tipo = m.tipo,
            sobre = m.tipo + (if (m.marca.isNotBlank() && !m.nome.contains(m.marca, true)) " · ${m.marca}" else "") + " em ${lugar.bairro.ifBlank { lugar.cidade }}",
            emoji = m.emoji, nota = 4.0 + rnd.nextInt(10) / 10.0,
            entrega = if (comida) 30 + rnd.nextInt(4) * 10 else 90 + rnd.nextInt(6) * 30,
            frete = if (rnd.nextInt(5) == 0) 0 else (490 + rnd.nextInt(9) * 100).toLong(),
            produtos = emptyList(), dia = dia,
            endereco = m.endereco, real = true, site = m.site,
        )
    }
}

/** Pergunta à IA com a busca na web do OpenRouter ligada. Nulo se o modelo é da Groq (sem busca) ou se falhar. */
private suspend fun MundoRepository.perguntarNaWeb(pedido: String, maxTokens: Int): JSONObject? {
    val chave = PrefsRepository.roleplayChaveOpenRouter()
    val modelo = PrefsRepository.roleplayModeloMemoria.value.ifBlank { PrefsRepository.roleplayModelo.value }
    if (chave.isBlank() || modelo.isBlank() || Groq.ehGroq(modelo)) return null
    val r = runCatching {
        kotlinx.coroutines.withTimeoutOrNull(100_000) {
            OpenRouterClient.chatComChave(
                chave, modelo, listOf(ChatMessage("user", pedido)), temperatura = 0.3,
                extras = mapOf(
                    "max_tokens" to maxTokens,
                    "reasoning" to RoleplayRepository.semRaciocinio(),
                    "plugins" to JSONArray().put(JSONObject().put("id", "web").put("max_results", 6)),
                ),
            )
        }
    }.getOrNull().orEmpty()
    return JsonTolerante.objeto(r)
}

private fun MundoRepository.regrasDeProdutoReal(mundoId: String) = buildString {
    append("Use a busca na web. Para cada produto: nome real (com marca e modelo), preço real de hoje na moeda ").append(moeda(mundoId))
    append(", descrição curta e fiel, link = URL da página do produto onde você viu o preço (copie da busca; NUNCA invente URL; ")
    append("sem link, deixe vazio), imagem = URL direta da foto se aparecer (senão vazio). desconto só se a página mostrar promoção. ")
    append("Português do Brasil.\nDevolva SÓ um JSON: {\"lojas\":[{\"nome\":\"\",\"tipo\":\"\",\"sobre\":\"\",\"emoji\":\"\",\"nota\":4.6,\"entrega_min\":120,\"frete\":\"9,90\",")
    append("\"produtos\":[{\"nome\":\"\",\"descricao\":\"\",\"preco\":\"49,90\",\"desconto\":0,\"estoque\":8,\"emoji\":\"\",\"categoria\":\"\",\"link\":\"\",\"imagem\":\"\"}]}]}")
}

/** Catálogo de verdade de uma loja do mapa (ou o mais perto disso), com fotos tiradas das páginas. */
private suspend fun MundoRepository.catalogoReal(mundoId: String, l: Lojas.Loja, dia: Long): Lojas.Loja? {
    val lugar = Lojas.de(mundoId).lugar
    val pedido = buildString {
        append("Loja que existe de verdade: «").append(l.nome).append("» (").append(l.tipo).append(")")
        if (l.endereco.isNotBlank()) append(", ").append(l.endereco)
        if (lugar != null) append(", ").append(listOf(lugar.cidade, lugar.pais).filter { it.isNotBlank() }.joinToString(", "))
        if (l.site.isNotBlank()) append(". Site: ").append(l.site)
        append(".\nAche 6 a 8 produtos que essa loja vende hoje. Se ela não tiver catálogo na internet, traga produtos reais que uma loja ")
        append("desse tipo nessa cidade vende (marcas de verdade), com o preço e o link de onde achou. ")
        if (l.produtos.isNotEmpty()) append("Traga produtos diferentes destes: ").append(l.produtos.joinToString("; ") { it.nome }).append(". ")
        append("Devolva uma loja só na lista, com esse nome; «sobre» = uma frase sobre a loja de verdade.\n")
        append(regrasDeProdutoReal(mundoId))
    }
    val r = perguntarNaWeb(pedido, 2600) ?: return null
    val loja = lojasDoJson(r.optJSONArray("lojas")?.optJSONObject(0), dia, manterId = l.id) ?: return null
    return loja.copy(produtos = comFotos(loja.produtos))
}

/** Busca por termo numa cidade real: lojas de verdade (da cidade ou da internet) com produtos de verdade. */
private suspend fun MundoRepository.lojasDaWeb(mundoId: String, lugar: Lojas.Lugar, termo: String, ja: List<String>, dia: Long): List<Lojas.Loja> {
    val pedido = buildString {
        append("O usuário mora em ").append(listOf(lugar.bairro, lugar.cidade, lugar.pais).filter { it.isNotBlank() }.joinToString(", "))
        append(" e procurou «").append(termo.take(60)).append("» num app de compras. Ache 2 lojas de verdade que vendem isso ")
        append("(da cidade ou lojas online que entregam lá) e 5 a 7 produtos reais de cada, a maioria ligada à busca.")
        if (ja.isNotEmpty()) append(" Já estão no app: ").append(ja.joinToString(", ")).append(" (não repita).")
        append(" entrega_min = minutos até chegar (comida 30–60; loja da cidade 120–1440; online 1–5 dias). «sobre» = uma frase sobre a loja.\n")
        append(regrasDeProdutoReal(mundoId))
    }
    val r = perguntarNaWeb(pedido, 3600) ?: return emptyList()
    val novas = r.optJSONArray("lojas")?.let { arr -> (0 until arr.length()).mapNotNull { lojasDoJson(arr.optJSONObject(it), dia) } }.orEmpty()
        .filter { n -> ja.none { it.equals(n.nome, ignoreCase = true) } }
    return novas.map { it.copy(real = true, produtos = comFotos(it.produtos)) }
}

/** Produtos com link e sem foto ganham a foto que a própria página mostra (og:image), em paralelo. */
private suspend fun comFotos(produtos: List<Lojas.Produto>): List<Lojas.Produto> = coroutineScope {
    produtos.map { p ->
        async {
            if (p.imagem.isNotBlank() || p.link.isBlank()) p
            else p.copy(imagem = LojasReais.fotoDoLink(p.link).orEmpty())
        }
    }.awaitAll()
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
