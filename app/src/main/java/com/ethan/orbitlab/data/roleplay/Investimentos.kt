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
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Investimentos calculados pelo app no relógio do jogo: cada ativo tem retorno esperado e risco
 * por ano; o preço anda um passo por dia da história (sorteio estável por mundo e dia). Imóvel e
 * terra pagam aluguel no dia do pagamento. O narrador só fica sabendo do resultado.
 */
object Investimentos {

    data class Ativo(
        val id: String,
        val nome: String,
        val tipo: String,
        /** Retorno esperado ao ano (0.12 = 12%). */
        val retorno: Double,
        /** Volatilidade ao ano (0 = renda fixa). */
        val risco: Double,
        /** Aluguel ao mês sobre o valor (imóvel, terra). */
        val aluguel: Double = 0.0,
        /** Valor mínimo pra aplicar, em centavos. */
        val minimo: Long = 100,
        val descricao: String,
    )

    /** Referências de 2026 (aproximadas); o jogo não é aconselhamento financeiro. */
    val ATUAIS = listOf(
        Ativo("cdb", "CDB 100% do CDI", "Renda fixa", 0.13, 0.0, minimo = 10000, descricao = "Rende todo dia, sem susto. Liquidez diária."),
        Ativo("tesouro", "Tesouro Selic", "Renda fixa", 0.125, 0.004, minimo = 15000, descricao = "Título do governo. Quase não oscila."),
        Ativo("acoes", "Fundo de ações (índice)", "Ações", 0.11, 0.24, minimo = 10000, descricao = "Sobe e cai com a bolsa. No longo prazo tende a render mais."),
        Ativo("tech", "Ações de tecnologia", "Ações", 0.15, 0.45, minimo = 10000, descricao = "Pode dobrar ou cair pela metade num ano."),
        Ativo("btc", "Bitcoin", "Cripto", 0.2, 0.7, minimo = 5000, descricao = "Montanha-russa. Só o que você aceita perder."),
        Ativo("imovel", "Apartamento pequeno", "Imóvel", 0.05, 0.06, aluguel = 0.005, minimo = 25000000, descricao = "Compra inteira. Rende aluguel todo mês e valoriza devagar."),
    )

    val ANTIGOS = listOf(
        Ativo("emprestimo", "Empréstimo a juros", "Crédito", 0.24, 0.05, minimo = 1000, descricao = "Você empresta e cobra juros. Às vezes alguém não paga."),
        Ativo("caravana", "Sociedade numa caravana", "Comércio", 0.25, 0.6, minimo = 5000, descricao = "Lucro grande se a caravana chega. Se for saqueada, perde."),
        Ativo("rebanho", "Rebanho de cabras", "Rebanho", 0.1, 0.2, minimo = 3000, descricao = "Cresce com o tempo, mas doença e seca acontecem."),
        Ativo("terra", "Terra arável", "Terra", 0.03, 0.05, aluguel = 0.01, minimo = 50000, descricao = "Arrende pra quem planta: renda todo mês."),
    )

    fun ativos(atual: Boolean) = if (atual) ATUAIS else ANTIGOS

    data class Posicao(val ativo: String, val cotas: Double, val custo: Long)

    data class Dados(
        val posicoes: List<Posicao> = emptyList(),
        /** Preço da cota por ativo (começa em 1,00 = 100 centavos). */
        val precos: Map<String, Double> = emptyMap(),
        /** Preço no começo de cada um dos últimos dias (pro gráfico/variação). */
        val ontem: Map<String, Double> = emptyMap(),
    ) {
        fun preco(id: String) = precos[id] ?: 100.0
        fun valor(p: Posicao) = (p.cotas * preco(p.ativo)).toLong()
        val total: Long get() = posicoes.sumOf { valor(it) }
        val custoTotal: Long get() = posicoes.sumOf { it.custo }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var arquivo: File? = null
    private val _dados = MutableStateFlow<Map<String, Dados>>(emptyMap())
    val dados: StateFlow<Map<String, Dados>> = _dados.asStateFlow()

    fun de(mundoId: String) = _dados.value[mundoId] ?: Dados()

    private fun mexer(mundoId: String, f: (Dados) -> Dados) {
        _dados.update { it + (mundoId to f(it[mundoId] ?: Dados())) }
        gravar()
    }

    fun iniciar(pasta: File) {
        if (arquivo != null) return
        val f = File(pasta, "roleplay_investimentos.json")
        arquivo = f
        if (!f.exists()) return
        runCatching {
            val raiz = JSONObject(f.readText())
            _dados.value = raiz.keys().asSequence().associateWith { id -> ler(raiz.getJSONObject(id)) }
        }
    }

    fun apagar(mundoId: String) { _dados.update { it - mundoId }; gravar() }

    fun restaurar(mundoId: String, d: Dados?) {
        _dados.update { if (d != null) it + (mundoId to d) else it - mundoId }
        gravar()
    }

    // ───────────── Aplicar e resgatar ─────────────

    fun aplicar(mundoId: String, ativo: Ativo, centavos: Long) {
        mexer(mundoId) { d ->
            val cotas = centavos / d.preco(ativo.id)
            val atual = d.posicoes.firstOrNull { it.ativo == ativo.id }
            val nova = if (atual == null) Posicao(ativo.id, cotas, centavos) else atual.copy(cotas = atual.cotas + cotas, custo = atual.custo + centavos)
            d.copy(posicoes = d.posicoes.filterNot { it.ativo == ativo.id } + nova)
        }
    }

    /** Resgata [centavos] (ou tudo, se passar do valor). Devolve quanto saiu de fato. */
    fun resgatar(mundoId: String, ativoId: String, centavos: Long): Long {
        val d = de(mundoId)
        val p = d.posicoes.firstOrNull { it.ativo == ativoId } ?: return 0
        val valor = d.valor(p)
        val sai = centavos.coerceIn(0, valor)
        if (sai <= 0) return 0
        val fracao = sai.toDouble() / valor
        mexer(mundoId) { x ->
            val resto = p.copy(cotas = p.cotas * (1 - fracao), custo = (p.custo * (1 - fracao)).toLong())
            x.copy(posicoes = x.posicoes.filterNot { it.ativo == ativoId } + listOfNotNull(resto.takeIf { it.cotas > 0.0001 && sai < valor }))
        }
        return sai
    }

    // ───────────── O tempo passa ─────────────

    /** Normal padrão estável por mundo, ativo e dia. */
    private fun normal(semente: Long): Double {
        val r = java.util.Random(semente)
        return r.nextGaussian()
    }

    /**
     * Viradas de dia: o preço de cada ativo anda; aluguel cai no dia do pagamento.
     * Devolve lançamentos (centavos, descrição) e avisos.
     */
    fun virarDias(mundoId: String, diaDepois: Int, quantos: Int, atual: Boolean): Pair<List<Pair<Long, String>>, List<String>> {
        val d0 = de(mundoId)
        if (d0.posicoes.isEmpty() && d0.precos.isEmpty()) {
            // Mesmo sem nada aplicado o mercado anda, pra cotação não ficar parada.
        }
        var precos = d0.precos.toMutableMap()
        val lanc = mutableListOf<Pair<Long, String>>()
        val avisos = mutableListOf<String>()
        val antes = d0.total
        val lista = ativos(atual)
        repeat(quantos.coerceIn(0, 400)) { k ->
            val dia = diaDepois - quantos + 1 + k
            lista.forEach { a ->
                val p = precos[a.id] ?: 100.0
                val mu = ln(1 + a.retorno) / 365.0
                val sigma = a.risco / sqrt(365.0)
                val z = if (a.risco > 0) normal(mundoId.hashCode() * 7919L + a.id.hashCode() * 31L + dia) else 0.0
                precos[a.id] = (p * exp(mu - sigma * sigma / 2 + sigma * z)).coerceAtLeast(1.0)
            }
            if ((dia - 1) % 30 + 1 == Vida.DIA_PAGAMENTO) {
                d0.posicoes.forEach { pos ->
                    val a = lista.firstOrNull { it.id == pos.ativo } ?: return@forEach
                    if (a.aluguel > 0) {
                        val v = (pos.cotas * (precos[a.id] ?: 100.0) * a.aluguel).toLong()
                        if (v > 0) lanc += v to (if (atual) "Aluguel · " else "Arrendamento · ") + a.nome
                    }
                }
            }
        }
        val novo = d0.copy(precos = precos, ontem = d0.precos)
        _dados.update { it + (mundoId to novo) }
        gravar()
        if (antes > 0) {
            val var_ = (novo.total - antes).toDouble() / antes
            if (var_ <= -0.1) avisos += "Seus investimentos caíram ${(-var_ * 100).toInt()}%"
            if (var_ >= 0.1) avisos += "Seus investimentos subiram ${(var_ * 100).toInt()}%"
        }
        return lanc to avisos
    }

    fun variacaoDia(d: Dados, id: String): Double? {
        val o = d.ontem[id] ?: return null
        return (d.preco(id) - o) / o
    }

    fun paraNarrador(mundoId: String, atual: Boolean, moeda: String): String {
        val d = de(mundoId)
        if (d.posicoes.isEmpty()) return ""
        val lista = ativos(atual)
        return "\n\nINVESTIMENTOS (o app calcula; não invente ganhos nem perdas): " +
            d.posicoes.joinToString("; ") { p -> (lista.firstOrNull { it.id == p.ativo }?.nome ?: p.ativo) + " " + MundoRepository.emReais(d.valor(p), moeda) } +
            ". Total investido hoje: " + MundoRepository.emReais(d.total, moeda) + "."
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
                copia.forEach { (id, d) ->
                    raiz.put(
                        id,
                        JSONObject()
                            .put("posicoes", JSONArray(d.posicoes.map { JSONObject().put("ativo", it.ativo).put("cotas", it.cotas).put("custo", it.custo) }))
                            .put("precos", JSONObject(d.precos as Map<*, *>))
                            .put("ontem", JSONObject(d.ontem as Map<*, *>)),
                    )
                }
                f.writeText(raiz.toString())
            }
        }
    }

    private fun ler(o: JSONObject): Dados {
        fun mapa(x: JSONObject?) = x?.keys()?.asSequence()?.associateWith { x.optDouble(it, 100.0) }.orEmpty()
        val ps = o.optJSONArray("posicoes")
        return Dados(
            posicoes = ps?.let { a -> (0 until a.length()).map { a.getJSONObject(it).let { p -> Posicao(p.optString("ativo"), p.optDouble("cotas"), p.optLong("custo")) } } }.orEmpty(),
            precos = mapa(o.optJSONObject("precos")),
            ontem = mapa(o.optJSONObject("ontem")),
        )
    }
}
