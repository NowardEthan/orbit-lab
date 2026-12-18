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

/**
 * O corpo e o bolso no dia a dia: fome e sono andam com o relógio, ferimentos têm prazo pra sarar,
 * e compras comuns são cobradas por uma tabela de preços da época. O narrador só diz o que aconteceu
 * («comeu», «dormiu», «compras», «ferimento»); os números são daqui.
 */
object Corpo {

    data class Ferimento(val nome: String, val gravidade: String, val curaEm: Long)

    data class Dados(
        /** 0 = satisfeito, 100 = faminto. */
        val fome: Int = 20,
        /** Minutos acordado desde o último sono. */
        val acordado: Int = 8 * 60,
        val ferimentos: List<Ferimento> = emptyList(),
    ) {
        val horasAcordado: Int get() = acordado / 60
        val rotuloFome: String get() = when {
            fome >= 85 -> "faminto"
            fome >= 60 -> "com fome"
            fome >= 35 -> "dá pra comer"
            else -> "satisfeito"
        }
        val rotuloSono: String get() = when {
            acordado >= 24 * 60 -> "exausto, quase cochilando em pé"
            acordado >= 17 * 60 -> "com muito sono"
            acordado >= 14 * 60 -> "cansado"
            else -> "descansado"
        }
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
        val f = File(pasta, "roleplay_corpo.json")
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

    fun restaurar(mundoId: String, d: Dados?) {
        _dados.update { if (d != null) it + (mundoId to d) else it - mundoId }
        gravar()
    }

    private fun semAcento(x: String) = java.text.Normalizer.normalize(x, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

    // ───────────── O tempo passa ─────────────

    /** [minutos] de jogo se passaram. Devolve um aviso quando o corpo cruza um limite. */
    fun passar(mundoId: String, minutos: Int, agoraAbs: Long): String? {
        if (minutos <= 0) return null
        val antes = de(mundoId)
        val depois = antes.copy(
            fome = (antes.fome + minutos / 12).coerceAtMost(100),
            acordado = (antes.acordado + minutos).coerceAtMost(72 * 60),
            ferimentos = antes.ferimentos.filter { it.curaEm > agoraAbs },
        )
        _dados.update { it + (mundoId to depois) }
        gravar()
        val sarou = antes.ferimentos.filter { it.curaEm <= agoraAbs }
        return when {
            sarou.isNotEmpty() -> "Sarou: " + sarou.joinToString(", ") { it.nome }
            antes.fome < 60 && depois.fome >= 60 -> "Você está com fome"
            antes.fome < 85 && depois.fome >= 85 -> "Você está faminto"
            antes.acordado < 17 * 60 && depois.acordado >= 17 * 60 -> "Você está com muito sono"
            else -> null
        }
    }

    // ───────────── O que o narrador marcou ─────────────

    fun comeu(mundoId: String, texto: String) {
        val t = semAcento(texto.lowercase())
        val quanto = when {
            Regex("banquete|rodizio|churrasco|jantar|almoc|refeic|prato|marmita|feijoada|ceia").containsMatchIn(t) -> 65
            Regex("lanche|sanduiche|pao|salgado|pizza|hamburg|cachorro|fruta|bolo|sopa|ensopado").containsMatchIn(t) -> 40
            Regex("cafe|cha|biscoito|bala|doce|chocolate|bebida").containsMatchIn(t) -> 12
            else -> 35
        }
        mexer(mundoId) { it.copy(fome = (it.fome - quanto).coerceAtLeast(0)) }
    }

    /** «7 horas», «cochilo de 30 min». Sono longo zera o cansaço. */
    fun dormiu(mundoId: String, texto: String) {
        val t = semAcento(texto.lowercase())
        val horas = Regex("(\\d+(?:[.,]\\d+)?)\\s*h").find(t)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
        val mins = Regex("(\\d+)\\s*min").find(t)?.groupValues?.get(1)?.toIntOrNull()
        val total = ((horas ?: 0.0) * 60).toInt() + (mins ?: 0)
        mexer(mundoId) { d ->
            when {
                total >= 5 * 60 || (total == 0 && !Regex("cochil|soneca").containsMatchIn(t)) -> d.copy(acordado = 0, fome = (d.fome + 15).coerceAtMost(100))
                else -> d.copy(acordado = (d.acordado - total * 3).coerceAtLeast(0))
            }
        }
    }

    /** «Corte no braço — leve». Leve sara em 2 dias, moderado em 7, grave em 21. */
    fun ferimentos(mundoId: String, linhas: List<String>, agoraAbs: Long) {
        val novos = linhas.mapNotNull { l ->
            val nome = l.substringBefore(" — ").substringBefore(" - ").trim().take(50)
            if (nome.isBlank()) return@mapNotNull null
            val g = semAcento(l.lowercase())
            val (grav, dias) = when {
                Regex("grave|serio|fratur|quebr|profund").containsMatchIn(g) -> "grave" to 21
                Regex("moderad|medio|torc|luxa").containsMatchIn(g) -> "moderado" to 7
                else -> "leve" to 2
            }
            Ferimento(nome, grav, agoraAbs + dias * 1440L)
        }
        if (novos.isEmpty()) return
        mexer(mundoId) { d -> d.copy(ferimentos = (d.ferimentos.filterNot { f -> novos.any { it.nome.equals(f.nome, true) } } + novos).takeLast(6)) }
    }

    fun curar(mundoId: String, nome: String) = mexer(mundoId) { d -> d.copy(ferimentos = d.ferimentos.filterNot { semAcento(it.nome.lowercase()).contains(semAcento(nome.lowercase().take(12))) }) }

    // ───────────── Preços ─────────────

    /** (palavras, preço em centavos, é comida). Valores de referência no Brasil, 2026. */
    private val PRECOS_ATUAIS = listOf(
        Triple("cafe|cafezinho|expresso", 600L, true),
        Triple("salgado|coxinha|pastel|pao de queijo", 900L, true),
        Triple("lanche|sanduiche|hamburg|cachorro", 3500L, true),
        Triple("pizza", 6500L, true),
        Triple("almoco|prato feito|pf|marmita|refeic", 3200L, true),
        Triple("jantar|restaurante", 8000L, true),
        Triple("acai|sorvete|doce|bolo", 1800L, true),
        Triple("cerveja|chopp", 1200L, false),
        Triple("drink|caipirinha|coquetel", 3200L, false),
        Triple("refrigerante|agua|suco", 700L, false),
        Triple("mercado|supermercado|compras da semana", 25000L, false),
        Triple("farmacia|remedio", 3500L, false),
        Triple("cinema|ingresso", 4000L, false),
        Triple("roupa|camiseta|calca|vestido", 12000L, false),
        Triple("tenis|sapato", 30000L, false),
        Triple("flores|buque", 8000L, false),
        Triple("presente", 10000L, false),
        Triple("corte de cabelo|barbeiro|salao", 6000L, false),
        Triple("gasolina|combustivel|abastec", 25000L, false),
        Triple("livro", 6000L, false),
        Triple("cigarro|maco", 1300L, false),
    )

    /** Em moedas da época (1 = 100 centavos). */
    private val PRECOS_ANTIGOS = listOf(
        Triple("pao|fruta|queijo", 100L, true),
        Triple("refeic|ensopado|sopa|almoco|jantar|prato", 300L, true),
        Triple("banquete|festim", 2000L, true),
        Triple("vinho|cerveja|hidromel|caneca", 200L, false),
        Triple("quarto|estalagem|pousada|hospedagem", 500L, false),
        Triple("banho|termas", 100L, false),
        Triple("roupa|tunica|manto|capa", 1500L, false),
        Triple("botas|sandalias", 800L, false),
        Triple("remedio|unguento|ervas|curandeir", 600L, false),
        Triple("vela|lamparina|oleo", 50L, false),
        Triple("faca|adaga", 1200L, false),
        Triple("espada", 8000L, false),
        Triple("cavalo", 30000L, false),
        Triple("racao|feno", 100L, false),
        Triple("papel|pergaminho|tinta", 150L, false),
    )

    private fun tabela(atual: Boolean) = if (atual) PRECOS_ATUAIS else PRECOS_ANTIGOS

    /** Preço de um item comum (null = não está na tabela: o narrador decide, em «movimentos»). */
    fun preco(item: String, atual: Boolean): Pair<Long, Boolean>? {
        val t = semAcento(item.lowercase())
        val qtd = Regex("^(\\d{1,2})\\s*x?\\s").find(t)?.groupValues?.get(1)?.toIntOrNull() ?: 1
        return tabela(atual).firstOrNull { (pal, _, _) -> Regex("\\b($pal)").containsMatchIn(t) }?.let { (_, v, comida) -> v * qtd.coerceIn(1, 20) to comida }
    }

    fun tabelaParaNarrador(atual: Boolean, moeda: String): String =
        tabela(atual).joinToString("; ") { (pal, v, _) -> pal.substringBefore('|') + " " + MundoRepository.emReais(v, moeda) }

    // ───────────── Pro narrador ─────────────

    fun paraNarrador(mundoId: String, atual: Boolean, moeda: String): String {
        val d = de(mundoId)
        return buildString {
            append("\n\nCORPO (o app controla; mostre na cena, sem citar números): fome ${d.fome}/100 (${d.rotuloFome}); ")
            append("acordado há ${d.horasAcordado}h (${d.rotuloSono}).")
            if (d.ferimentos.isNotEmpty()) {
                append(" Ferimentos: ").append(d.ferimentos.joinToString("; ") { "${it.nome} (${it.gravidade})" })
                append(". Eles limitam o que ele faz (dor, força, correr) até sarar.")
            }
            append(" Quando ele comer, escreva em «comeu»; quando dormir, em «dormiu»; machucou, em «ferimentos».")
            append("\nPREÇOS (o app cobra pelas «compras»; não ponha essas coisas em «movimentos»): ")
            append(tabelaParaNarrador(atual, moeda)).append(".")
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
                copia.forEach { (id, d) ->
                    raiz.put(
                        id,
                        JSONObject().put("fome", d.fome).put("acordado", d.acordado)
                            .put("ferimentos", JSONArray(d.ferimentos.map { JSONObject().put("nome", it.nome).put("gravidade", it.gravidade).put("curaEm", it.curaEm) })),
                    )
                }
                f.writeText(raiz.toString())
            }
        }
    }

    private fun ler(o: JSONObject): Dados {
        val fs = o.optJSONArray("ferimentos")
        return Dados(
            fome = o.optInt("fome", 20),
            acordado = o.optInt("acordado", 8 * 60),
            ferimentos = fs?.let { a -> (0 until a.length()).map { a.getJSONObject(it).let { x -> Ferimento(x.optString("nome"), x.optString("gravidade"), x.optLong("curaEm")) } } }.orEmpty(),
        )
    }
}
