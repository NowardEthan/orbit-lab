package com.ethan.orbitlab.data.roleplay

import android.content.Context
import com.ethan.orbitlab.data.PrefsRepository
import com.ethan.orbitlab.data.openrouter.ChatMessage
import com.ethan.orbitlab.data.openrouter.OpenRouterClient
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

/**
 * Roleplay privado: personagens e conversas que ficam **só neste aparelho** (um JSON em
 * `filesDir`, fora do Firestore e do luna-core). A resposta vem direto do OpenRouter com a
 * chave que o dono colou nos Ajustes — sem cota do Orbit e sem o prompt da Luna.
 */
object RoleplayRepository {

    data class Personagem(
        val id: String,
        val nome: String,
        val persona: String,
        val saudacao: String,
    )

    data class Fala(
        val id: String,
        val doUsuario: Boolean,
        val texto: String,
    )

    /** Resposta chegando agora (null = parado). */
    data class Gerando(val personagemId: String, val texto: String)

    private const val ARQUIVO = "roleplay.json"

    /** Quanto do histórico vai no prompt (em caracteres, das falas mais novas pra trás). */
    private const val ORCAMENTO_HISTORICO = 24_000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var arquivo: File? = null
    private var job: Job? = null

    private val _personagens = MutableStateFlow<List<Personagem>>(emptyList())
    val personagens: StateFlow<List<Personagem>> = _personagens.asStateFlow()

    private val _conversas = MutableStateFlow<Map<String, List<Fala>>>(emptyMap())
    val conversas: StateFlow<Map<String, List<Fala>>> = _conversas.asStateFlow()

    private val _gerando = MutableStateFlow<Gerando?>(null)
    val gerando: StateFlow<Gerando?> = _gerando.asStateFlow()

    private val _erro = MutableStateFlow<String?>(null)
    val erro: StateFlow<String?> = _erro.asStateFlow()

    fun carregar(context: Context) {
        if (arquivo != null) return
        val f = File(context.applicationContext.filesDir, ARQUIVO)
        arquivo = f
        if (!f.exists()) return
        runCatching {
            val raiz = JSONObject(f.readText())
            val ps = raiz.optJSONArray("personagens") ?: JSONArray()
            _personagens.value = (0 until ps.length()).map { i ->
                val o = ps.getJSONObject(i)
                Personagem(
                    id = o.getString("id"),
                    nome = o.optString("nome"),
                    persona = o.optString("persona"),
                    saudacao = o.optString("saudacao"),
                )
            }
            val cs = raiz.optJSONObject("conversas") ?: JSONObject()
            _conversas.value = cs.keys().asSequence().associateWith { id ->
                val arr = cs.getJSONArray(id)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    Fala(o.getString("id"), o.optBoolean("usuario"), o.optString("texto"))
                }
            }
        }
    }

    private fun gravar() {
        val f = arquivo ?: return
        val ps = _personagens.value
        val cs = _conversas.value
        scope.launch {
            val raiz = JSONObject()
            raiz.put(
                "personagens",
                JSONArray().apply {
                    ps.forEach {
                        put(
                            JSONObject()
                                .put("id", it.id)
                                .put("nome", it.nome)
                                .put("persona", it.persona)
                                .put("saudacao", it.saudacao),
                        )
                    }
                },
            )
            val obj = JSONObject()
            cs.forEach { (id, falas) ->
                obj.put(
                    id,
                    JSONArray().apply {
                        falas.forEach {
                            put(JSONObject().put("id", it.id).put("usuario", it.doUsuario).put("texto", it.texto))
                        }
                    },
                )
            }
            raiz.put("conversas", obj)
            synchronized(this@RoleplayRepository) {
                val tmp = File(f.parentFile, "$ARQUIVO.tmp")
                tmp.writeText(raiz.toString())
                tmp.renameTo(f)
            }
        }
    }

    // ───────────── Personagens ─────────────

    fun salvarPersonagem(id: String?, nome: String, persona: String, saudacao: String): String {
        val novoId = id ?: UUID.randomUUID().toString()
        val p = Personagem(novoId, nome.trim(), persona.trim(), saudacao.trim())
        _personagens.update { lista ->
            if (lista.any { it.id == novoId }) lista.map { if (it.id == novoId) p else it } else lista + p
        }
        // Conversa nova começa com a saudação do personagem, se houver.
        if (id == null && p.saudacao.isNotBlank()) {
            _conversas.update { it + (novoId to listOf(Fala(novaId(), false, p.saudacao))) }
        }
        gravar()
        return novoId
    }

    fun apagarPersonagem(id: String) {
        if (_gerando.value?.personagemId == id) parar()
        _personagens.update { lista -> lista.filterNot { it.id == id } }
        _conversas.update { it - id }
        gravar()
    }

    /** Recomeça do zero (com a saudação, se tiver). */
    fun recomecar(id: String) {
        if (_gerando.value?.personagemId == id) parar()
        val p = _personagens.value.firstOrNull { it.id == id } ?: return
        val inicio = if (p.saudacao.isNotBlank()) listOf(Fala(novaId(), false, p.saudacao)) else emptyList()
        _conversas.update { it + (id to inicio) }
        gravar()
    }

    fun apagarFala(personagemId: String, falaId: String) {
        _conversas.update { mapa ->
            mapa + (personagemId to mapa[personagemId].orEmpty().filterNot { it.id == falaId })
        }
        gravar()
    }

    // ───────────── Conversa ─────────────

    fun enviar(personagemId: String, texto: String) {
        val t = texto.trim()
        if (t.isEmpty() || _gerando.value != null) return
        _conversas.update { mapa ->
            mapa + (personagemId to mapa[personagemId].orEmpty() + Fala(novaId(), true, t))
        }
        gravar()
        responder(personagemId)
    }

    /** Tira a última resposta do personagem e pede outra. */
    fun refazer(personagemId: String) {
        if (_gerando.value != null) return
        val falas = _conversas.value[personagemId].orEmpty()
        val ultima = falas.lastOrNull() ?: return
        if (ultima.doUsuario) {
            responder(personagemId)
            return
        }
        _conversas.update { it + (personagemId to falas.dropLast(1)) }
        responder(personagemId)
    }

    /** O personagem segue falando sem você dizer nada. */
    fun continuar(personagemId: String) {
        if (_gerando.value != null) return
        responder(personagemId, continuar = true)
    }

    fun parar() {
        job?.cancel()
        job = null
        val g = _gerando.value ?: return
        _gerando.value = null
        if (g.texto.isNotBlank()) anexarResposta(g.personagemId, g.texto)
    }

    fun limparErro() {
        _erro.value = null
    }

    private fun responder(personagemId: String, continuar: Boolean = false) {
        val p = _personagens.value.firstOrNull { it.id == personagemId } ?: return
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModelo.value
        if (chave.isBlank() || modelo.isBlank()) {
            _erro.value = "Cola a chave do OpenRouter e o modelo em Configurar."
            return
        }
        _erro.value = null
        val mensagens = montarPrompt(p, _conversas.value[personagemId].orEmpty(), continuar)
        _gerando.value = Gerando(personagemId, "")
        job = scope.launch {
            val texto = StringBuilder()
            OpenRouterClient.streamComChave(chave, modelo, mensagens).collect { ev ->
                when (ev) {
                    is OpenRouterClient.StreamEvent.Delta -> {
                        texto.append(ev.text)
                        _gerando.value = Gerando(personagemId, texto.toString())
                    }
                    is OpenRouterClient.StreamEvent.Done -> {
                        if (_gerando.value != null) {
                            _gerando.value = null
                            anexarResposta(personagemId, ev.fullText.ifBlank { texto.toString() })
                        }
                    }
                    is OpenRouterClient.StreamEvent.Error -> {
                        _gerando.value = null
                        if (texto.isNotBlank()) anexarResposta(personagemId, texto.toString())
                        _erro.value = ev.message
                    }
                    is OpenRouterClient.StreamEvent.Reasoning -> Unit
                }
            }
            // Fechou sem Done nem erro (raro): guarda o que chegou.
            if (_gerando.value?.personagemId == personagemId) {
                _gerando.value = null
                if (texto.isNotBlank()) anexarResposta(personagemId, texto.toString())
            }
        }
    }

    private fun anexarResposta(personagemId: String, texto: String) {
        val t = texto.trim()
        if (t.isEmpty()) return
        _conversas.update { mapa ->
            val falas = mapa[personagemId].orEmpty()
            val ultima = falas.lastOrNull()
            // «Continuar» emenda na última fala do personagem em vez de abrir outra.
            val nova = if (ultima != null && !ultima.doUsuario && emendando) {
                falas.dropLast(1) + ultima.copy(texto = ultima.texto + "\n\n" + t)
            } else {
                falas + Fala(novaId(), false, t)
            }
            mapa + (personagemId to nova)
        }
        emendando = false
        gravar()
    }

    @Volatile private var emendando = false

    private fun montarPrompt(p: Personagem, falas: List<Fala>, continuar: Boolean): List<ChatMessage> {
        emendando = continuar && falas.lastOrNull()?.doUsuario == false
        val sistema = buildString {
            append("Você é ").append(p.nome.ifBlank { "o personagem" })
            append(". Isto é um roleplay de ficção com o usuário. Fique no personagem o tempo todo, ")
            append("falando e agindo como ele. Escreva em português do Brasil, a menos que o personagem ")
            append("ou o usuário peça outra língua. Não fale pelo usuário nem decida o que ele faz.")
            if (p.persona.isNotBlank()) {
                append("\n\nPersonagem:\n").append(p.persona)
            }
        }
        // Do fim pro começo até estourar o orçamento — as falas mais novas sempre entram.
        val historico = ArrayList<Fala>()
        var total = 0
        for (f in falas.asReversed()) {
            total += f.texto.length
            if (total > ORCAMENTO_HISTORICO && historico.isNotEmpty()) break
            historico.add(f)
        }
        historico.reverse()
        return buildList {
            add(ChatMessage("system", sistema))
            historico.forEach { add(ChatMessage(if (it.doUsuario) "user" else "assistant", it.texto)) }
            if (continuar) {
                add(ChatMessage("system", "Continue a cena de onde parou, sem repetir o que já foi dito."))
            }
        }
    }

    // ───────────── Criar personagem conversando ─────────────

    /** Ficha que o modelo devolve ao fim da conversa de criação. */
    data class Rascunho(val nome: String, val persona: String, val saudacao: String)

    private val _criacao = MutableStateFlow<List<Fala>>(emptyList())
    val criacao: StateFlow<List<Fala>> = _criacao.asStateFlow()

    private val _criacaoGerando = MutableStateFlow<String?>(null)
    val criacaoGerando: StateFlow<String?> = _criacaoGerando.asStateFlow()

    private var jobCriacao: Job? = null

    private val SISTEMA_CRIACAO = """
        Você ajuda o usuário a criar um personagem para um roleplay de ficção. Converse em português
        do Brasil, de forma curta e natural. Faça poucas perguntas por vez (no máximo duas) sobre o que
        faltar: quem é o personagem, aparência, personalidade, jeito de falar, história, cenário,
        relação com o usuário e o tom da cena. Sugira ideias quando o usuário não souber.
        Quando tiver o suficiente, ou quando o usuário pedir para finalizar, escreva a ficha completa
        NESTE formato exato, e nada depois dela:
        <personagem>
        {"nome": "...", "persona": "...", "saudacao": "..."}
        </personagem>
        Em "persona", escreva em segunda pessoa e em detalhes ("Você é…"): identidade, aparência,
        personalidade, jeito de falar com exemplos, história, cenário e como trata o usuário.
        Em "saudacao", a primeira fala do personagem abrindo a cena, já no personagem.
        Depois de mostrar a ficha, se o usuário pedir mudanças, mande a ficha inteira de novo.
    """.trimIndent()

    fun conversarCriacao(texto: String) {
        val t = texto.trim()
        if (t.isEmpty() || _criacaoGerando.value != null) return
        _criacao.update { it + Fala(novaId(), true, t) }
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModelo.value
        if (chave.isBlank() || modelo.isBlank()) {
            _erro.value = "Cola a chave do OpenRouter e o modelo em Configurar."
            return
        }
        _erro.value = null
        val mensagens = buildList {
            add(ChatMessage("system", SISTEMA_CRIACAO))
            _criacao.value.forEach { add(ChatMessage(if (it.doUsuario) "user" else "assistant", it.texto)) }
        }
        _criacaoGerando.value = ""
        jobCriacao = scope.launch {
            val buf = StringBuilder()
            OpenRouterClient.streamComChave(chave, modelo, mensagens, temperatura = 0.8).collect { ev ->
                when (ev) {
                    is OpenRouterClient.StreamEvent.Delta -> {
                        buf.append(ev.text)
                        _criacaoGerando.value = buf.toString()
                    }
                    is OpenRouterClient.StreamEvent.Done -> fecharCriacao(ev.fullText.ifBlank { buf.toString() })
                    is OpenRouterClient.StreamEvent.Error -> {
                        fecharCriacao(buf.toString())
                        _erro.value = ev.message
                    }
                    is OpenRouterClient.StreamEvent.Reasoning -> Unit
                }
            }
            fecharCriacao(buf.toString())
        }
    }

    private fun fecharCriacao(texto: String) {
        if (_criacaoGerando.value == null) return
        _criacaoGerando.value = null
        val t = texto.trim()
        if (t.isNotEmpty()) _criacao.update { it + Fala(novaId(), false, t) }
    }

    fun pararCriacao() {
        jobCriacao?.cancel()
        jobCriacao = null
        fecharCriacao(_criacaoGerando.value.orEmpty())
    }

    fun limparCriacao() {
        pararCriacao()
        _criacao.value = emptyList()
        _erro.value = null
    }

    /** A última ficha que o modelo escreveu na conversa de criação, se houver. */
    fun rascunhoDaCriacao(): Rascunho? =
        _criacao.value.asReversed().firstNotNullOfOrNull { f -> if (f.doUsuario) null else extrairRascunho(f.texto) }

    internal fun extrairRascunho(texto: String): Rascunho? {
        val bloco = Regex("<personagem>([\\s\\S]*?)(</personagem>|$)").find(texto)?.groupValues?.get(1)
            ?: return null
        val json = bloco.substringAfter('{', "").substringBeforeLast('}', "")
        if (json.isBlank()) return null
        return runCatching {
            val o = JSONObject("{$json}")
            Rascunho(
                nome = o.optString("nome").trim(),
                persona = o.optString("persona").trim(),
                saudacao = o.optString("saudacao").trim(),
            ).takeIf { it.nome.isNotBlank() || it.persona.isNotBlank() }
        }.getOrNull()
    }

    /** Texto da fala sem o bloco técnico da ficha (pra mostrar na tela). */
    fun semFicha(texto: String): String =
        texto.replace(Regex("<personagem>[\\s\\S]*?(</personagem>|$)"), "").trim()

    private fun novaId(): String = UUID.randomUUID().toString()
}
