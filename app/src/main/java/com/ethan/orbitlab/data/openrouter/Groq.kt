package com.ethan.orbitlab.data.openrouter

import com.ethan.orbitlab.data.PrefsRepository
import org.json.JSONObject

/**
 * Groq como segundo provedor do roleplay privado (chave do próprio dono, colada no aparelho).
 *
 * Um modelo escrito como `groq:<id>` (ex.: `groq:llama-3.3-70b-versatile`) vai pra API da Groq,
 * que é compatível com a da OpenAI; qualquer outro vai pro OpenRouter como sempre. Assim dá pra
 * misturar: narração no OpenRouter e memória na Groq, ou o contrário.
 */
object Groq {
    const val PREFIXO = "groq:"
    const val CHAT_URL = "https://api.groq.com/openai/v1/chat/completions"

    /** Sugestões pra tela de ajustes (catálogo de dez/2026; o plano grátis da Groq cobre todos). */
    val sugestoes: List<Pair<String, String>> = listOf(
        "groq:llama-3.3-70b-versatile" to "Llama 3.3 70B",
        "groq:openai/gpt-oss-120b" to "GPT-OSS 120B",
        "groq:qwen/qwen3.8-27b" to "Qwen 3.8 27B",
        "groq:llama-3.1-8b-instant" to "Llama 3.1 8B (rápido)",
    )

    fun ehGroq(modelo: String): Boolean = modelo.trim().startsWith(PREFIXO, ignoreCase = true)

    /** Pra onde o pedido vai: endereço, chave e o id do modelo como o provedor espera. */
    internal data class Destino(val url: String, val chave: String, val modelo: String, val groq: Boolean)

    /**
     * Resolve o destino de [modelo]. Modelo da Groq usa a chave da Groq salva no aparelho;
     * o resto usa [chave] (a do OpenRouter). Lança [IllegalStateException] com texto pro usuário
     * quando falta a chave certa.
     */
    internal fun destino(chave: String, modelo: String): Destino {
        val m = modelo.trim()
        if (ehGroq(m)) {
            val chaveGroq = PrefsRepository.roleplayChaveGroq()
            check(chaveGroq.isNotBlank()) { "Falta a chave da Groq nos ajustes do roleplay." }
            return Destino(CHAT_URL, chaveGroq, m.substring(PREFIXO.length).trim(), groq = true)
        }
        // Só tem a chave da Groq (roleplayChave cai nela) e o modelo é do OpenRouter.
        check(!chave.startsWith("gsk_")) {
            "Esse modelo é do OpenRouter e não há chave do OpenRouter salva. Use um modelo «groq:…» ou cole a chave."
        }
        return Destino(OpenRouterConfig.CHAT_URL, chave, m, groq = false)
    }

    /**
     * Traduz os extras do OpenRouter pra Groq: tira o que ela recusa com HTTP 400 (reasoning,
     * usage, min_p, repetition_penalty, penalidades) e troca «sem raciocínio» pelo jeito da Groq,
     * conforme a família do modelo.
     */
    internal fun extras(modelo: String, extras: Map<String, Any>): Map<String, Any> {
        val m = extras.filterKeys { it !in RECUSADOS }.toMutableMap()
        val id = modelo.lowercase()
        when {
            "gpt-oss" in id -> {
                // Não dá pra desligar: raciocínio curto e fora da resposta.
                m["reasoning_effort"] = "low"
                m["include_reasoning"] = false
                (m["max_tokens"] as? Int)?.let { m["max_tokens"] = it + 1500 }
            }
            "qwen3" in id -> {
                m["reasoning_effort"] = "none"
            }
            "muse-spark" in id -> {
                m["reasoning_effort"] = "low"
                m["reasoning_format"] = "hidden"
                (m["max_tokens"] as? Int)?.let { m["max_tokens"] = it + 1500 }
            }
        }
        return m
    }

    private val RECUSADOS = setOf(
        "reasoning", "usage", "provider", "transforms", "models", "route",
        "min_p", "top_a", "repetition_penalty", "frequency_penalty", "presence_penalty",
    )

    /** Mensagem de erro mais útil pro limite do plano grátis. */
    internal fun erroAmigavel(code: Int, corpo: String): String? {
        if (code != 429 && code != 413) return null
        val msg = runCatching { JSONObject(corpo).optJSONObject("error")?.optString("message") }.getOrNull().orEmpty()
        return when {
            code == 413 || msg.contains("tokens per minute", true) || msg.contains("TPM") ->
                "A Groq recusou: o pedido passa do limite de tokens por minuto do plano grátis. " +
                    "Espere um minuto ou use um modelo com limite maior."
            msg.contains("per day", true) ->
                "Acabou a cota diária grátis da Groq pra esse modelo. Troque de modelo ou volte amanhã."
            else -> "Limite de uso da Groq atingido. Espere um pouco e toque em Refazer."
        }
    }
}
