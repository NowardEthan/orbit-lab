package com.ethan.orbitlab.data.roleplay

import android.content.Context
import com.ethan.orbitlab.data.PrefsRepository
import com.ethan.orbitlab.data.openrouter.ChatMessage
import com.ethan.orbitlab.data.openrouter.OpenRouterClient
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
 * Memória do roleplay, em duas camadas (tudo local, num JSON em `filesDir`):
 *
 * - **Cena**: resumo da história até aqui + fatos que não podem se perder. Some ao recomeçar.
 * - **Personagem**: o que ele lembra de você, como se sente sobre você e ideias próprias que
 *   quer trazer. Vale em TODAS as cenas dele — é o que faz ele «lembrar de você».
 *
 * De tempos em tempos (a cada [INTERVALO] falas novas) uma chamada barata, fora da conversa,
 * reescreve as duas camadas a partir da memória atual + as falas novas.
 */
object MemoriaRoleplay {

    data class Cena(
        val resumo: String = "",
        val fatos: List<String> = emptyList(),
        /** Quantas falas da cena já entraram na memória. */
        val falasLembradas: Int = 0,
        /** Onde e quando a cena está agora, e quem está presente. */
        val local: String = "",
    )

    data class Personagem(
        val relacao: String = "",
        val sobreVoce: List<String> = emptyList(),
        val ideias: List<String> = emptyList(),
    ) {
        val vazia: Boolean get() = relacao.isBlank() && sobreVoce.isEmpty() && ideias.isEmpty()
    }

    private const val ARQUIVO = "roleplay_memoria.json"
    private const val INTERVALO = 6
    private const val SOBREPOSICAO = 4
    private const val MAX_CARACTERES = 30_000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var arquivo: File? = null

    private val _cenas = MutableStateFlow<Map<String, Cena>>(emptyMap())
    val cenas: StateFlow<Map<String, Cena>> = _cenas.asStateFlow()

    private val _personagens = MutableStateFlow<Map<String, Personagem>>(emptyMap())
    val personagens: StateFlow<Map<String, Personagem>> = _personagens.asStateFlow()

    /** Cenas com memória sendo atualizada agora. */
    private val _atualizando = MutableStateFlow<Set<String>>(emptySet())
    val atualizando: StateFlow<Set<String>> = _atualizando.asStateFlow()

    private val _erro = MutableStateFlow<String?>(null)
    val erro: StateFlow<String?> = _erro.asStateFlow()

    fun carregar(context: Context) {
        if (arquivo != null) return
        val f = File(context.applicationContext.filesDir, ARQUIVO)
        arquivo = f
        if (!f.exists()) return
        runCatching {
            val raiz = JSONObject(f.readText())
            val cs = raiz.optJSONObject("cenas") ?: JSONObject()
            _cenas.value = cs.keys().asSequence().associateWith { id ->
                val o = cs.getJSONObject(id)
                Cena(o.optString("resumo"), lista(o.optJSONArray("fatos")), o.optInt("falasLembradas"), o.optString("local"))
            }
            val ps = raiz.optJSONObject("personagens") ?: JSONObject()
            _personagens.value = ps.keys().asSequence().associateWith { id ->
                val o = ps.getJSONObject(id)
                Personagem(o.optString("relacao"), lista(o.optJSONArray("sobreVoce")), lista(o.optJSONArray("ideias")))
            }
        }
    }

    private fun lista(arr: JSONArray?): List<String> =
        if (arr == null) emptyList() else (0 until arr.length()).map { arr.optString(it).trim() }.filter { it.isNotBlank() }

    private fun gravar() {
        val f = arquivo ?: return
        val cs = _cenas.value
        val ps = _personagens.value
        scope.launch {
            val raiz = JSONObject()
            raiz.put(
                "cenas",
                JSONObject().apply {
                    cs.forEach { (id, c) ->
                        put(
                            id,
                            JSONObject()
                                .put("resumo", c.resumo)
                                .put("fatos", JSONArray(c.fatos))
                                .put("falasLembradas", c.falasLembradas)
                                .put("local", c.local),
                        )
                    }
                },
            )
            raiz.put(
                "personagens",
                JSONObject().apply {
                    ps.forEach { (id, p) ->
                        put(
                            id,
                            JSONObject()
                                .put("relacao", p.relacao)
                                .put("sobreVoce", JSONArray(p.sobreVoce))
                                .put("ideias", JSONArray(p.ideias)),
                        )
                    }
                },
            )
            synchronized(this@MemoriaRoleplay) {
                val tmp = File(f.parentFile, "$ARQUIVO.tmp")
                tmp.writeText(raiz.toString())
                tmp.renameTo(f)
            }
        }
    }

    // ───────────── Edição à mão ─────────────

    fun salvarCena(cenaId: String, resumo: String, fatos: List<String>, local: String) {
        _cenas.update { m ->
            val atual = m[cenaId] ?: Cena()
            m + (
                cenaId to atual.copy(
                    resumo = resumo.trim(),
                    fatos = fatos.map { it.trim() }.filter { it.isNotBlank() },
                    local = local.trim(),
                )
                )
        }
        gravar()
    }

    fun salvarPersonagem(id: String, relacao: String, sobreVoce: List<String>, ideias: List<String>) {
        _personagens.update {
            it + (id to Personagem(
                relacao.trim(),
                sobreVoce.map { s -> s.trim() }.filter { s -> s.isNotBlank() },
                ideias.map { s -> s.trim() }.filter { s -> s.isNotBlank() },
            ))
        }
        gravar()
    }

    /** Recomeçar a cena: esquece a história, mas o personagem continua lembrando de você. */
    fun esquecerCena(cenaId: String) {
        _cenas.update { it - cenaId }
        gravar()
    }

    fun esquecerPersonagem(id: String) {
        _personagens.update { it - id }
        _cenas.update { it - id }
        gravar()
    }

    /** Falas apagadas à mão: não deixa a contagem passar do que existe. */
    fun ajustarContagem(cenaId: String, totalFalas: Int) {
        val c = _cenas.value[cenaId] ?: return
        if (c.falasLembradas > totalFalas) {
            _cenas.update { it + (cenaId to c.copy(falasLembradas = totalFalas)) }
            gravar()
        }
    }

    // ───────────── No prompt ─────────────

    /** O bloco de memória que entra no prompt de quem vai falar. */
    fun blocoPrompt(cenaId: String, falanteId: String, falanteNome: String): String = buildString {
        val c = _cenas.value[cenaId]
        val p = _personagens.value[falanteId]
        if (c != null && c.local.isNotBlank()) {
            append("\n\nOnde e quando a cena está agora (as falas mais recentes valem mais, se mudou depois): ")
            append(c.local)
        }
        if (c != null && (c.resumo.isNotBlank() || c.fatos.isNotEmpty())) {
            append("\n\nMemória da cena (o que já aconteceu, mesmo que não esteja nas falas abaixo):")
            if (c.resumo.isNotBlank()) append("\n").append(c.resumo)
            if (c.fatos.isNotEmpty()) {
                append("\n\nFatos que você não pode esquecer nem contradizer:")
                c.fatos.forEach { append("\n- ").append(it) }
            }
        }
        if (p != null && !p.vazia) {
            val eu = falanteNome.ifBlank { "você" }
            if (p.sobreVoce.isNotEmpty()) {
                append("\n\nO que ").append(eu).append(" lembra do usuário (de todas as conversas):")
                p.sobreVoce.forEach { append("\n- ").append(it) }
            }
            if (p.relacao.isNotBlank()) {
                append("\n\nComo ").append(eu).append(" se sente sobre o usuário agora: ").append(p.relacao)
            }
            if (p.ideias.isNotEmpty()) {
                append("\n\nIdeias e vontades suas para trazer quando fizer sentido (uma de cada vez, ")
                append("sem forçar):")
                p.ideias.forEach { append("\n- ").append(it) }
            }
            append("\n\nUse essas lembranças com naturalidade: cite detalhes do passado quando couber, ")
            append("como alguém que lembra de verdade — sem recitar a lista.")
        }
    }

    fun ideiasDe(falanteId: String): List<String> = _personagens.value[falanteId]?.ideias.orEmpty()

    // ───────────── Consolidação ─────────────

    /** Depois de cada resposta: se juntou falas novas o bastante, atualiza a memória em segundo plano. */
    fun talvezAtualizar(
        cenaId: String,
        falas: List<RoleplayRepository.Fala>,
        elenco: List<RoleplayRepository.Personagem>,
    ) {
        val lembradas = _cenas.value[cenaId]?.falasLembradas ?: 0
        if (falas.size - lembradas < INTERVALO) return
        atualizar(cenaId, falas, elenco)
    }

    fun atualizar(
        cenaId: String,
        falas: List<RoleplayRepository.Fala>,
        elenco: List<RoleplayRepository.Personagem>,
    ) {
        if (cenaId in _atualizando.value || falas.isEmpty() || elenco.isEmpty()) return
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModeloMemoria.value.ifBlank { PrefsRepository.roleplayModelo.value }
        if (chave.isBlank() || modelo.isBlank()) return
        _atualizando.update { it + cenaId }
        _erro.value = null
        val cenaAtual = _cenas.value[cenaId] ?: Cena()
        val memPersonagens = elenco.associate { it.id to (_personagens.value[it.id] ?: Personagem()) }
        val nomes = elenco.associate { it.id to it.nome.ifBlank { "Personagem" } }
        val inicio = (cenaAtual.falasLembradas - SOBREPOSICAO).coerceIn(0, falas.size)
        var novas = falas.drop(inicio)
        // Corta do começo se o trecho novo for grande demais.
        while (novas.sumOf { it.texto.length } > MAX_CARACTERES && novas.size > 1) novas = novas.drop(1)
        val total = falas.size

        scope.launch {
            try {
                val resposta = OpenRouterClient.chatComChave(
                    chave,
                    modelo,
                    montarPedido(cenaId, cenaAtual, memPersonagens, nomes, novas),
                    temperatura = 0.3,
                    extras = mapOf("max_tokens" to 1800, "reasoning" to RoleplayRepository.semRaciocinio()),
                )
                aplicar(cenaId, total, resposta, nomes)
            } catch (e: Exception) {
                _erro.value = "Não deu pra atualizar a memória: ${e.message?.take(120)}"
            } finally {
                _atualizando.update { it - cenaId }
            }
        }
    }

    private fun montarPedido(
        cenaId: String,
        cena: Cena,
        mem: Map<String, Personagem>,
        nomes: Map<String, String>,
        novas: List<RoleplayRepository.Fala>,
    ): List<ChatMessage> {
        val sistema = """
            Você mantém a memória de um roleplay de ficção entre o usuário e personagens. Atualize a
            memória juntando a memória atual com as falas novas. Responda SOMENTE com um JSON válido,
            sem texto antes ou depois, neste formato:
            {"local": "...", "resumo": "...", "fatos": ["..."], "personagens": {"Nome do personagem": {"relacao": "...", "sobre_usuario": ["..."], "ideias": ["..."]}}}

            Regras:
            - local: onde a cena está AGORA (lugar exato), quando (hora/dia) e quem está presente, pelo
              estado mais recente das falas. Ex.: "Recepção do prédio de Letras, antes da aula das 10h;
              só os dois, sentados no sofá".
            - resumo: até 12 frases, no passado, com o essencial da história e onde a cena está agora.
            - fatos: até 25 itens curtos e concretos: nomes, relações, promessas, segredos revelados,
              ferimentos, objetos, lugares, combinados, gostos e limites do usuário. Tire o que deixou
              de ser verdade. Não invente.
            - Para CADA personagem listado: relacao = como ele se sente sobre o usuário agora (1 ou 2
              frases, específicas); sobre_usuario = até 12 coisas que ele sabe e lembra do usuário
              (detalhes pessoais, momentos marcantes, piadas internas); ideias = até 5 vontades, planos
              ou ideias próprias e específicas que ele quer trazer para a cena, coerentes com a
              personalidade dele e com a história — coisas que surpreendam, não genéricas, mas
              realistas e do dia a dia (nada de fantasia ou reviravolta mirabolante). Troque as
              ideias que já foram usadas por novas.
            - Mantenha o que continua válido da memória atual. Escreva em português do Brasil.
        """.trimIndent()

        val usuario = buildString {
            append("MEMÓRIA ATUAL DA CENA\n")
            append("Resumo: ").append(cena.resumo.ifBlank { "(vazio)" }).append('\n')
            append("Fatos:\n")
            if (cena.fatos.isEmpty()) append("(nenhum)\n") else cena.fatos.forEach { append("- ").append(it).append('\n') }
            append("\nPERSONAGENS\n")
            nomes.forEach { (id, nome) ->
                val p = mem[id] ?: Personagem()
                append("## ").append(nome).append('\n')
                append("relacao: ").append(p.relacao.ifBlank { "(vazio)" }).append('\n')
                append("sobre_usuario: ").append(p.sobreVoce.joinToString(" | ").ifBlank { "(vazio)" }).append('\n')
                append("ideias: ").append(p.ideias.joinToString(" | ").ifBlank { "(vazio)" }).append('\n')
            }
            append("\nFALAS NOVAS\n")
            novas.forEach { f ->
                val quem = if (f.doUsuario) "Usuário" else nomes[f.falanteId ?: cenaId] ?: "Personagem"
                append("[").append(quem).append("]: ").append(f.texto).append("\n\n")
            }
        }
        return listOf(ChatMessage("system", sistema), ChatMessage("user", usuario))
    }

    private fun aplicar(cenaId: String, total: Int, resposta: String, nomes: Map<String, String>) {
        val json = resposta.substringAfter('{', "").substringBeforeLast('}', "")
        if (json.isBlank()) throw IllegalStateException("o modelo não devolveu a memória no formato certo")
        val o = JSONObject("{$json}")
        val atual = _cenas.value[cenaId] ?: Cena()
        val novaCena = Cena(
            resumo = o.optString("resumo").trim().ifBlank { atual.resumo },
            fatos = lista(o.optJSONArray("fatos")).ifEmpty { atual.fatos }.take(30),
            falasLembradas = total,
            local = o.optString("local").trim().ifBlank { atual.local },
        )
        _cenas.update { it + (cenaId to novaCena) }

        val ps = o.optJSONObject("personagens")
        if (ps != null) {
            val porNome = nomes.entries.associate { (id, nome) -> nome.trim().lowercase() to id }
            ps.keys().forEach { chaveNome ->
                val id = porNome[chaveNome.trim().lowercase()]
                    ?: porNome.entries.firstOrNull { (n, _) ->
                        n.substringBefore(' ') == chaveNome.trim().lowercase().substringBefore(' ')
                    }?.value
                    ?: return@forEach
                val po = ps.optJSONObject(chaveNome) ?: return@forEach
                val antes = _personagens.value[id] ?: Personagem()
                val depois = Personagem(
                    relacao = po.optString("relacao").trim().ifBlank { antes.relacao },
                    sobreVoce = lista(po.optJSONArray("sobre_usuario")).ifEmpty { antes.sobreVoce }.take(15),
                    ideias = lista(po.optJSONArray("ideias")).ifEmpty { antes.ideias }.take(6),
                )
                _personagens.update { it + (id to depois) }
            }
        }
        gravar()
    }
}
