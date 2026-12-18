package com.ethan.orbitlab.data.openrouter

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Cliente OpenRouter mínimo — chat stream + visão/vídeo multimodal.
 * Harness de **debug** (Fase 5). Produção não embute chave; `isConfigured()` exige DEBUG.
 */
object OpenRouterClient {
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    /**
     * Descarta conexões ociosas do pool. Chamar antes de re-tentar depois de
     * "software caused connection abort": uma conexão keep-alive morta reusada aborta
     * de novo — evictar força uma conexão nova.
     */
    fun evictConnections() {
        runCatching { http.connectionPool.evictAll() }
    }

    sealed class StreamEvent {
        data class Delta(val text: String) : StreamEvent()
        data class Reasoning(val text: String) : StreamEvent()
        data class Done(val fullText: String) : StreamEvent()
        data class Error(val message: String) : StreamEvent()
    }

    fun streamChat(
        messages: List<ChatMessage>,
        model: String = OpenRouterConfig.chatModel,
    ): Flow<StreamEvent> {
        if (!OpenRouterConfig.isConfigured()) {
            return kotlinx.coroutines.flow.flowOf(
                StreamEvent.Error("OPENROUTER_API_KEY ausente. Coloca a chave no luna-core/.env ou local.properties."),
            )
        }
        return streamComChave(OpenRouterConfig.apiKey, model, messages, temperatura = 0.7)
    }

    /**
     * Stream com a chave que o próprio usuário colou no aparelho (roleplay privado).
     * Não passa pelo luna-core: nada de cota nem de prompt da Luna — só o que vier em [messages].
     */
    /** Modelos que recusam «reasoning desligado» (GLM, gpt-oss…): aprendido no primeiro HTTP 400. */
    private val raciocinioObrigatorio: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    private fun ehRaciocinioObrigatorio(code: Int, corpo: String): Boolean {
        val c = corpo.lowercase()
        return code == 400 && c.contains("reasoning") &&
            (c.contains("mandatory") || c.contains("cannot be disabled") || c.contains("required") || c.contains("must be enabled"))
    }

    /**
     * Se o modelo exige raciocínio, troca «reasoning desligado» por raciocínio curto e escondido, e dá
     * mais espaço de tokens (o raciocínio também gasta do max_tokens).
     */
    private fun extrasPara(model: String, extras: Map<String, Any>): Map<String, Any> {
        if (model !in raciocinioObrigatorio || "reasoning" !in extras) return extras
        val m = extras.toMutableMap()
        m["reasoning"] = JSONObject().put("effort", "low").put("exclude", true)
        (m["max_tokens"] as? Int)?.let { m["max_tokens"] = it + 2500 }
        return m
    }

    fun streamComChave(
        apiKey: String,
        model: String,
        messages: List<ChatMessage>,
        temperatura: Double = 0.9,
        /** Parâmetros extras de amostragem (repetition_penalty, max_tokens…). */
        extras: Map<String, Any> = emptyMap(),
        /** Custo em dólares (créditos do OpenRouter) e tokens, quando o provedor manda o uso no fim. */
        onUso: ((custo: Double, tokens: Int) -> Unit)? = null,
    ): Flow<StreamEvent> = callbackFlow {
        if (apiKey.isBlank() || model.isBlank()) {
            trySend(StreamEvent.Error("Falta a chave ou o modelo."))
            close()
            return@callbackFlow
        }

        val destino = runCatching { Groq.destino(apiKey, model) }.getOrElse { e ->
            trySend(StreamEvent.Error(e.message ?: "Falta a chave."))
            close()
            return@callbackFlow
        }

        fun pedido(): Request = montarPedido(destino, model, messages, temperatura, extras, stream = true)

        val full = StringBuilder()
        val factory = EventSources.createFactory(http)
        var tentouDeNovo = false
        var source: EventSource? = null
        val ouvinte = object : EventSourceListener() {
            override fun onEvent(
                eventSource: EventSource,
                id: String?,
                type: String?,
                data: String,
            ) {
                if (data == "[DONE]") {
                    trySend(StreamEvent.Done(full.toString()))
                    close()
                    return
                }
                runCatching {
                    val root = JSONObject(data)
                    root.optJSONObject("usage")?.let { u ->
                        val custo = u.optDouble("cost", Double.NaN)
                        if (!custo.isNaN()) onUso?.invoke(custo, u.optInt("total_tokens"))
                    }
                    val delta = root.optJSONArray("choices")
                        ?.optJSONObject(0)
                        ?.optJSONObject("delta")
                        ?: return@runCatching
                    val content = delta.optString("content", "")
                    if (content.isNotEmpty()) {
                        full.append(content)
                        trySend(StreamEvent.Delta(content))
                    }
                    val reasoning = delta.optString("reasoning", "")
                        .ifBlank { delta.optString("reasoning_content", "") }
                    if (reasoning.isNotEmpty()) {
                        trySend(StreamEvent.Reasoning(reasoning))
                    }
                }
            }

            override fun onFailure(
                eventSource: EventSource,
                t: Throwable?,
                response: okhttp3.Response?,
            ) {
                val corpo = response?.let { r -> runCatching { r.body?.string() }.getOrNull().orEmpty() }.orEmpty()
                // Modelo que não deixa desligar o raciocínio: tenta de novo, uma vez, com raciocínio curto.
                if (response != null && !destino.groq && !tentouDeNovo && full.isEmpty() && ehRaciocinioObrigatorio(response.code, corpo)) {
                    tentouDeNovo = true
                    raciocinioObrigatorio += model
                    source = factory.newEventSource(pedido(), this)
                    return
                }
                val detalhe = response?.let { r -> if (destino.groq) Groq.erroAmigavel(r.code, corpo) else null }
                    ?: response?.let { r ->
                    val erro = runCatching {
                        JSONObject(corpo).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    "HTTP ${r.code}" + (erro?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: "")
                }
                val msg = detalhe ?: t?.message ?: (if (destino.groq) "Falha no stream da Groq." else "Falha no stream OpenRouter.")
                trySend(StreamEvent.Error(msg))
                close()
            }

            override fun onClosed(eventSource: EventSource) {
                if (full.isNotEmpty()) {
                    trySend(StreamEvent.Done(full.toString()))
                }
                close()
            }
        }
        source = factory.newEventSource(pedido(), ouvinte)

        awaitClose { source?.cancel() }
    }

    /** Corpo + cabeçalhos do pedido, pro OpenRouter ou pra Groq (modelo «groq:…»). */
    private fun montarPedido(
        destino: Groq.Destino,
        model: String,
        messages: List<ChatMessage>,
        temperatura: Double,
        extras: Map<String, Any>,
        stream: Boolean,
    ): Request {
        val extrasFinais = if (destino.groq) Groq.extras(destino.modelo, extras) else extrasPara(model, extras)
        val body = JSONObject().apply {
            put("model", destino.modelo)
            put("stream", stream)
            put("temperature", temperatura)
            extrasFinais.forEach { (k, v) -> put(k, v) }
            put("messages", messagesToJson(messages))
        }
        val b = Request.Builder()
            .url(destino.url)
            .header("Authorization", "Bearer ${destino.chave}")
            .header("Content-Type", "application/json")
        if (!destino.groq) {
            b.header("HTTP-Referer", "https://orbitlab.local").header("X-Title", "OrbitLab")
        }
        return b.post(body.toString().toRequestBody("application/json".toMediaType())).build()
    }

    /** Chamada única (sem stream) com a chave do próprio usuário — usada pra memória do roleplay. */
    suspend fun chatComChave(
        apiKey: String,
        model: String,
        messages: List<ChatMessage>,
        temperatura: Double = 0.3,
        extras: Map<String, Any> = emptyMap(),
    ): String = withContext(Dispatchers.IO) {
        val destino = runCatching { Groq.destino(apiKey, model) }.getOrElse { e -> throw IOException(e.message, e) }
        val request = montarPedido(destino, model, messages, temperatura, extras, stream = false)
        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (!destino.groq && model !in raciocinioObrigatorio && ehRaciocinioObrigatorio(response.code, raw)) {
                    raciocinioObrigatorio += model
                    return@withContext chatComChave(apiKey, model, messages, temperatura, extras)
                }
                if (destino.groq) {
                    throw IOException(Groq.erroAmigavel(response.code, raw) ?: "Groq HTTP ${response.code}: ${raw.take(200)}")
                }
                throw IOException("OpenRouter HTTP ${response.code}: ${raw.take(200)}")
            }
            // «content» pode vir null (o modelo só «pensou», ou foi barrado): aí é resposta vazia, não o texto "null".
            val msg = JSONObject(raw).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
            if (msg == null || msg.isNull("content")) "" else msg.optString("content").trim().takeUnless { it == "null" }.orEmpty()
        }
    }

    /**
     * Gera uma imagem pelo Image API do OpenRouter (chave do dono, colada no aparelho).
     * [referencias] = data URLs ou https de imagens de referência (rosto, por exemplo).
     * Devolve os bytes da imagem, ou lança erro.
     */
    suspend fun gerarImagem(
        apiKey: String,
        model: String,
        prompt: String,
        proporcao: String = "3:4",
        referencias: List<String> = emptyList(),
    ): ByteArray = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("model", model)
            put("prompt", prompt)
            put("aspect_ratio", proporcao)
            put("n", 1)
            put("response_format", "b64_json")
            if (referencias.isNotEmpty()) {
                put(
                    "input_references",
                    JSONArray().apply {
                        referencias.take(4).forEach { put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", it))) }
                    },
                )
            }
        }
        val request = Request.Builder()
            .url("${OpenRouterConfig.BASE_URL}/images")
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .header("HTTP-Referer", "https://orbitlab.local")
            .header("X-Title", "OrbitLab")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("OpenRouter HTTP ${response.code}: ${raw.take(200)}")
            val item = JSONObject(raw).optJSONArray("data")?.optJSONObject(0) ?: throw IOException("Sem imagem na resposta")
            val b64 = item.optString("b64_json")
            if (b64.isNotBlank()) return@use Base64.decode(b64.substringAfter("base64,"), Base64.DEFAULT)
            val url = item.optString("url").ifBlank { throw IOException("Sem imagem na resposta") }
            http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (!r.isSuccessful) throw IOException("Download HTTP ${r.code}")
                r.body?.bytes() ?: throw IOException("Imagem vazia")
            }
        }
    }

    /** Embeddings (vetores de significado) de vários textos de uma vez, na mesma ordem. */
    suspend fun embeddings(apiKey: String, model: String, textos: List<String>): List<FloatArray> = withContext(Dispatchers.IO) {
        if (textos.isEmpty()) return@withContext emptyList()
        val body = JSONObject().apply {
            put("model", model)
            put("input", JSONArray().apply { textos.forEach { put(it.take(2000)) } })
        }
        val request = Request.Builder()
            .url("${OpenRouterConfig.BASE_URL}/embeddings")
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .header("HTTP-Referer", "https://orbitlab.local")
            .header("X-Title", "OrbitLab")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("OpenRouter HTTP ${response.code}: ${raw.take(200)}")
            val data = JSONObject(raw).optJSONArray("data") ?: throw IOException("Sem embeddings na resposta")
            val porIndice = (0 until data.length()).map { data.getJSONObject(it) }
                .sortedBy { it.optInt("index") }
            porIndice.map { o ->
                val v = o.getJSONArray("embedding")
                FloatArray(v.length()) { i -> v.getDouble(i).toFloat() }
            }
        }
    }

    /**
     * Chat completo (sem SSE) — uma resposta JSON.
     */
    suspend fun chat(
        messages: List<ChatMessage>,
        model: String = OpenRouterConfig.chatModel,
    ): String = withContext(Dispatchers.IO) {
        if (!OpenRouterConfig.isConfigured()) {
            error("OPENROUTER_API_KEY ausente. Coloca a chave no luna-core/.env ou local.properties.")
        }

        val body = JSONObject().apply {
            put("model", model)
            put("stream", false)
            put("temperature", 0.7)
            put("messages", messagesToJson(messages))
        }

        val request = Request.Builder()
            .url(OpenRouterConfig.CHAT_URL)
            .header("Authorization", "Bearer ${OpenRouterConfig.apiKey}")
            .header("Content-Type", "application/json")
            .header("HTTP-Referer", "https://orbitlab.local")
            .header("X-Title", "OrbitLab")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("OpenRouter HTTP ${response.code}: ${raw.take(200)}")
            }
            val message = JSONObject(raw)
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
            val content = if (message == null || message.isNull("content")) "" else message.optString("content").trim()
            content.ifBlank { "…" }
        }
    }

    /**
     * Uma chamada (não-stream) multimodal — imagem ou vídeo via URL HTTPS ou data URI.
     */
    suspend fun analisarMidia(
        midiaUrl: String,
        mime: String,
        pergunta: String?,
        ehVideo: Boolean,
    ): String = withContext(Dispatchers.IO) {
        if (!OpenRouterConfig.isConfigured()) {
            error("OPENROUTER_API_KEY ausente.")
        }
        val model = if (ehVideo) OpenRouterConfig.videoModel else OpenRouterConfig.visionModel
        val instrucao = buildString {
            append(
                if (ehVideo) {
                    "Você é os olhos de quem não pode ver este vídeo. Descreva o que acontece, " +
                        "em português do Brasil, factual. Transcreva texto legível. Não invente."
                } else {
                    "Você é os olhos de quem não pode ver esta imagem. Descreva o que está nela, " +
                        "em português do Brasil, factual. Transcreva texto legível (OCR). Não invente."
                },
            )
            if (!pergunta.isNullOrBlank()) {
                append("\n\nPergunta específica: ").append(pergunta.trim())
            }
        }
        val midiaPart = if (ehVideo) {
            JSONObject().put("type", "video_url")
                .put("video_url", JSONObject().put("url", midiaUrl))
        } else {
            JSONObject().put("type", "image_url")
                .put("image_url", JSONObject().put("url", midiaUrl))
        }
        val userContent = JSONArray()
            .put(JSONObject().put("type", "text").put("text", instrucao))
            .put(midiaPart)

        val body = JSONObject().apply {
            put("model", model)
            put("temperature", 0.2)
            put(
                "messages",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", userContent),
                ),
            )
        }

        val request = Request.Builder()
            .url(OpenRouterConfig.CHAT_URL)
            .header("Authorization", "Bearer ${OpenRouterConfig.apiKey}")
            .header("Content-Type", "application/json")
            .header("HTTP-Referer", "https://orbitlab.local")
            .header("X-Title", "OrbitLab")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Visão OpenRouter HTTP ${response.code}: ${raw.take(200)}")
            }
            val content = JSONObject(raw)
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.let { if (it.isNull("content")) "" else it.optString("content") }
                .orEmpty()
            content.trim().ifBlank { "Não consegui analisar a mídia." }
        }
    }

    /** Lê URI local (content:// / file://) → data URI base64 (imagens pequenas). */
    suspend fun uriToDataUri(context: Context, uri: Uri, mime: String): String =
        withContext(Dispatchers.IO) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Não deu pra ler o arquivo.")
            if (bytes.size > 12 * 1024 * 1024) {
                error("Arquivo grande demais pra mandar em base64 (>12 MB). Usa URL do Storage.")
            }
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:${mime.ifBlank { "image/jpeg" }};base64,$b64"
        }

    private fun messagesToJson(messages: List<ChatMessage>): JSONArray {
        val arr = JSONArray()
        messages.forEach { msg ->
            arr.put(
                JSONObject()
                    .put("role", msg.role)
                    .put("content", msg.content),
            )
        }
        return arr
    }
}

data class ChatMessage(
    val role: String, // system | user | assistant
    val content: String,
)
