package com.ethan.orbitlab.data.roleplay

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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

/**
 * Lojas virtuais do mundo: a IA cria as lojas e o catálogo, mas preço, estoque, carrinho, pagamento e
 * entrega são do app. O catálogo se renova de tempos em tempos (no relógio do jogo) e o que chega vai
 * pro inventário, com o narrador sabendo que a entrega chegou.
 */
object Lojas {

    data class Produto(
        val id: String,
        val nome: String,
        val descricao: String,
        val centavos: Long,
        /** Preço antes da promoção (0 = sem promoção). */
        val antes: Long = 0,
        val estoque: Int = 10,
        val emoji: String = "",
        val categoria: String = "",
        /** Página do produto numa loja de verdade (vazio = inventado). */
        val link: String = "",
        /** Foto do produto (URL https), quando veio de uma loja de verdade. */
        val imagem: String = "",
    )

    /** Onde o mundo se passa, se for um lugar de verdade (pra montar lojas reais pelo mapa). */
    data class Lugar(
        val real: Boolean,
        val cidade: String = "",
        val bairro: String = "",
        val pais: String = "",
        val lat: Double = 0.0,
        val lon: Double = 0.0,
        /** Nome inventado do lugar na história (ex.: Crestfield), quando a cidade real é só a referência. */
        val ficticia: String = "",
    )

    data class Loja(
        val id: String,
        val nome: String,
        val tipo: String,
        val sobre: String,
        val emoji: String,
        val nota: Double,
        /** Minutos do jogo até chegar. */
        val entrega: Int,
        val frete: Long,
        val produtos: List<Produto>,
        /** Dia do jogo (minuto absoluto / 1440) em que o catálogo foi montado. */
        val dia: Long,
        /** Endereço de verdade (lojas tiradas do mapa). */
        val endereco: String = "",
        /** Loja que existe de verdade no lugar (OpenStreetMap) ou na internet. */
        val real: Boolean = false,
        val site: String = "",
    )

    data class Pedido(
        val id: String,
        val lojaId: String,
        val lojaNome: String,
        val itens: List<String>,
        val centavos: Long,
        val feitoEm: Long,
        val chegaEm: Long,
        val hora: String,
        val entregue: Boolean = false,
        /** Minuto absoluto em que chegou (pro narrador saber que o entregador acabou de passar). */
        val chegouEm: Long = -1,
    )

    data class Dados(
        val lojas: List<Loja> = emptyList(),
        val pedidos: List<Pedido> = emptyList(),
        /** produtoId → quantidade. */
        val carrinho: Map<String, Int> = emptyMap(),
        val carrinhoLoja: String = "",
        /** null = ainda não perguntou se o mundo é num lugar real. */
        val lugar: Lugar? = null,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var arquivo: File? = null
    private val _dados = MutableStateFlow<Map<String, Dados>>(emptyMap())
    val dados: StateFlow<Map<String, Dados>> = _dados.asStateFlow()

    fun de(mundoId: String) = _dados.value[mundoId] ?: Dados()
    fun loja(mundoId: String, id: String) = de(mundoId).lojas.firstOrNull { it.id == id }
    fun novaId(): String = UUID.randomUUID().toString()

    fun iniciar(pasta: File) {
        if (arquivo != null) return
        val f = File(pasta, "roleplay_lojas.json")
        arquivo = f
        if (!f.exists()) return
        runCatching {
            val raiz = JSONObject(f.readText())
            _dados.value = raiz.keys().asSequence().associateWith { id -> ler(raiz.getJSONObject(id)) }
        }
    }

    fun apagar(mundoId: String) {
        _dados.update { it - mundoId }
        gravar()
    }

    fun mexer(mundoId: String, f: (Dados) -> Dados) {
        _dados.update { it + (mundoId to f(it[mundoId] ?: Dados())) }
        gravar()
    }

    fun guardarLoja(mundoId: String, l: Loja) = mexer(mundoId) { d ->
        d.copy(lojas = if (d.lojas.any { it.id == l.id }) d.lojas.map { if (it.id == l.id) l else it } else d.lojas + l)
    }

    // ───────────── Carrinho ─────────────

    /** Carrinho é de uma loja só (como nos apps de entrega): produto de outra loja começa um novo. */
    fun porNoCarrinho(mundoId: String, lojaId: String, produtoId: String, delta: Int) = mexer(mundoId) { d ->
        val base = if (d.carrinhoLoja == lojaId) d.carrinho else emptyMap()
        val estoque = d.lojas.firstOrNull { it.id == lojaId }?.produtos?.firstOrNull { it.id == produtoId }?.estoque ?: 0
        val q = ((base[produtoId] ?: 0) + delta).coerceIn(0, estoque.coerceAtLeast(0))
        val novo = if (q == 0) base - produtoId else base + (produtoId to q)
        d.copy(carrinho = novo, carrinhoLoja = if (novo.isEmpty()) "" else lojaId)
    }

    fun limparCarrinho(mundoId: String) = mexer(mundoId) { it.copy(carrinho = emptyMap(), carrinhoLoja = "") }

    /** Itens do carrinho com o produto e a quantidade. */
    fun itensDoCarrinho(mundoId: String): List<Pair<Produto, Int>> {
        val d = de(mundoId)
        val l = d.lojas.firstOrNull { it.id == d.carrinhoLoja } ?: return emptyList()
        return d.carrinho.mapNotNull { (id, q) -> l.produtos.firstOrNull { it.id == id }?.let { it to q } }
    }

    fun subtotal(mundoId: String): Long = itensDoCarrinho(mundoId).sumOf { (p, q) -> p.centavos * q }

    /** Fecha o pedido: tira do estoque, guarda o pedido e esvazia o carrinho. O pagamento é do banco. */
    fun fecharPedido(mundoId: String, agora: Long, hora: String): Pedido? {
        val d = de(mundoId)
        val l = d.lojas.firstOrNull { it.id == d.carrinhoLoja } ?: return null
        val itens = itensDoCarrinho(mundoId).takeIf { it.isNotEmpty() } ?: return null
        val total = itens.sumOf { (p, q) -> p.centavos * q } + l.frete
        val p = Pedido(
            novaId(), l.id, l.nome,
            itens.map { (p, q) -> if (q > 1) "${p.nome} (x$q)" else p.nome },
            total, agora, agora + l.entrega, hora,
        )
        mexer(mundoId) { dd ->
            dd.copy(
                lojas = dd.lojas.map { lj ->
                    if (lj.id != l.id) lj else lj.copy(produtos = lj.produtos.map { pr -> pr.copy(estoque = (pr.estoque - (dd.carrinho[pr.id] ?: 0)).coerceAtLeast(0)) })
                },
                pedidos = (dd.pedidos + p).takeLast(60),
                carrinho = emptyMap(), carrinhoLoja = "",
            )
        }
        return p
    }

    /** Pedidos que chegaram até [agora]. Marca como entregues e devolve. */
    fun chegaram(mundoId: String, agora: Long): List<Pedido> {
        val prontos = de(mundoId).pedidos.filter { !it.entregue && it.chegaEm <= agora }
        if (prontos.isEmpty()) return emptyList()
        val ids = prontos.map { it.id }.toSet()
        mexer(mundoId) { d -> d.copy(pedidos = d.pedidos.map { if (it.id in ids) it.copy(entregue = true, chegouEm = agora) else it }) }
        return prontos
    }

    fun cancelar(mundoId: String, pedidoId: String): Pedido? {
        val p = de(mundoId).pedidos.firstOrNull { it.id == pedidoId && !it.entregue } ?: return null
        mexer(mundoId) { d -> d.copy(pedidos = d.pedidos.filterNot { it.id == pedidoId }) }
        return p
    }

    fun paraNarrador(mundoId: String, agora: Long): String = buildString {
        val d = de(mundoId)
        val caminho = d.pedidos.filter { !it.entregue }
        val chegou = d.pedidos.filter { it.entregue && it.chegouEm >= 0 && agora - it.chegouEm <= 60 }
        if (caminho.isEmpty() && chegou.isEmpty()) return@buildString
        append("\nCOMPRAS PELO CELULAR (o app cobrou; não cobre de novo):")
        caminho.forEach { p ->
            val falta = (p.chegaEm - agora).coerceAtLeast(0)
            append("\n- A caminho, da ").append(p.lojaNome).append(": ").append(p.itens.joinToString(", "))
            append(" (chega em uns ").append(falta).append(" min; ainda NÃO chegou)")
        }
        chegou.forEach { p ->
            append("\n- ACABOU DE CHEGAR da ").append(p.lojaNome).append(": ").append(p.itens.joinToString(", "))
            append(". Entregue onde o usuário mora ou está; os itens já estão no inventário.")
        }
    }

    // ───────────── JSON ─────────────

    private val gravador by lazy { GravadorEmFila(scope) { escreverTudo() } }

    /** Pede pra gravar: a fila junta pedidos seguidos e grava um de cada vez, sempre o estado de agora. */
    private fun gravar() {
        if (arquivo == null) return
        gravador.pedir()
    }

    private fun escreverTudo() {
        val f = arquivo ?: return
        val copia = _dados.value
        run {
            runCatching {
                val raiz = JSONObject()
                copia.forEach { (id, d) -> raiz.put(id, escrever(d)) }
                f.writeText(raiz.toString())
            }
        }
    }

    private fun escrever(d: Dados): JSONObject = JSONObject()
        .put("lojas", JSONArray(d.lojas.map { l ->
            JSONObject().put("id", l.id).put("nome", l.nome).put("tipo", l.tipo).put("sobre", l.sobre).put("emoji", l.emoji)
                .put("nota", l.nota).put("entrega", l.entrega).put("frete", l.frete).put("dia", l.dia)
                .put("endereco", l.endereco).put("real", l.real).put("site", l.site)
                .put("produtos", JSONArray(l.produtos.map { p ->
                    JSONObject().put("id", p.id).put("nome", p.nome).put("descricao", p.descricao).put("centavos", p.centavos)
                        .put("antes", p.antes).put("estoque", p.estoque).put("emoji", p.emoji).put("categoria", p.categoria)
                        .put("link", p.link).put("imagem", p.imagem)
                }))
        }))
        .put("pedidos", JSONArray(d.pedidos.map { p ->
            JSONObject().put("id", p.id).put("lojaId", p.lojaId).put("lojaNome", p.lojaNome).put("itens", JSONArray(p.itens))
                .put("centavos", p.centavos).put("feitoEm", p.feitoEm).put("chegaEm", p.chegaEm).put("hora", p.hora)
                .put("entregue", p.entregue).put("chegouEm", p.chegouEm)
        }))
        .put("carrinho", JSONObject(d.carrinho.mapValues { it.value }))
        .put("carrinhoLoja", d.carrinhoLoja)
        .apply {
            d.lugar?.let { g ->
                put("lugar", JSONObject().put("real", g.real).put("cidade", g.cidade).put("bairro", g.bairro).put("pais", g.pais).put("lat", g.lat).put("lon", g.lon).put("ficticia", g.ficticia))
            }
        }

    private fun objs(a: JSONArray?) = a?.let { arr -> (0 until arr.length()).mapNotNull { arr.optJSONObject(it) } }.orEmpty()
    private fun strs(a: JSONArray?) = a?.let { arr -> (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() } }.orEmpty()

    private fun ler(o: JSONObject): Dados = Dados(
        lojas = objs(o.optJSONArray("lojas")).map { l ->
            Loja(
                l.optString("id"), l.optString("nome"), l.optString("tipo"), l.optString("sobre"), l.optString("emoji"),
                l.optDouble("nota", 4.5), l.optInt("entrega", 60), l.optLong("frete"),
                objs(l.optJSONArray("produtos")).map { p ->
                    Produto(
                        p.optString("id"), p.optString("nome"), p.optString("descricao"), p.optLong("centavos"),
                        p.optLong("antes"), p.optInt("estoque", 10), p.optString("emoji"), p.optString("categoria"),
                        p.optString("link"), p.optString("imagem"),
                    )
                },
                l.optLong("dia"), l.optString("endereco"), l.optBoolean("real"), l.optString("site"),
            )
        },
        pedidos = objs(o.optJSONArray("pedidos")).map { p ->
            Pedido(
                p.optString("id"), p.optString("lojaId"), p.optString("lojaNome"), strs(p.optJSONArray("itens")),
                p.optLong("centavos"), p.optLong("feitoEm"), p.optLong("chegaEm"), p.optString("hora"),
                p.optBoolean("entregue"), p.optLong("chegouEm", -1),
            )
        },
        carrinho = o.optJSONObject("carrinho")?.let { c -> c.keys().asSequence().associateWith { c.optInt(it) }.filterValues { it > 0 } }.orEmpty(),
        carrinhoLoja = o.optString("carrinhoLoja"),
        lugar = o.optJSONObject("lugar")?.let { g ->
            Lugar(g.optBoolean("real"), g.optString("cidade"), g.optString("bairro"), g.optString("pais"), g.optDouble("lat", 0.0), g.optDouble("lon", 0.0), g.optString("ficticia"))
        },
    )
}
