package com.ethan.orbitlab.data.roleplay

import org.json.JSONObject

/**
 * Lê o JSON que o modelo devolveu mesmo quando vem embrulhado (```json, texto antes) ou cortado
 * no meio porque a resposta bateu no limite de tokens. No corte, volta até o último item completo
 * e fecha aspas, listas e chaves abertas. Devolve null se não tiver nada aproveitável.
 */
internal object JsonTolerante {

    fun objeto(resposta: String): JSONObject? {
        val ini = resposta.indexOf('{')
        if (ini < 0) return null
        val texto = resposta.substring(ini)
        // Inteiro, do jeito que veio.
        val fim = texto.lastIndexOf('}')
        if (fim > 0) runCatching { return JSONObject(texto.substring(0, fim + 1)) }
        // Cortado: tenta fechar a partir de cada vírgula (fora de string), da última pra trás.
        val virgulas = mutableListOf<Int>()
        var emString = false
        var escape = false
        texto.forEachIndexed { i, c ->
            when {
                escape -> escape = false
                c == '\\' && emString -> escape = true
                c == '"' -> emString = !emString
                c == ',' && !emString -> virgulas += i
            }
        }
        // Primeiro: só fechar o que está aberto (o corte pode ter caído no meio de um texto).
        fechar(texto)?.let { return it }
        for (v in virgulas.asReversed().take(40)) {
            fechar(texto.substring(0, v))?.let { return it }
        }
        return null
    }

    private fun fechar(prefixo: String): JSONObject? {
        val pilha = ArrayDeque<Char>()
        var emString = false
        var escape = false
        for (c in prefixo) {
            when {
                escape -> escape = false
                c == '\\' && emString -> escape = true
                c == '"' -> emString = !emString
                emString -> {}
                c == '{' || c == '[' -> pilha.addLast(c)
                c == '}' || c == ']' -> if (pilha.isNotEmpty()) pilha.removeLast()
            }
        }
        val sb = StringBuilder(prefixo.trimEnd())
        if (escape) sb.setLength(sb.length - 1)
        if (emString) sb.append('"')
        while (sb.isNotEmpty() && sb.last() in ",: \n") sb.setLength(sb.length - 1)
        while (pilha.isNotEmpty()) sb.append(if (pilha.removeLast() == '{') '}' else ']')
        return runCatching { JSONObject(sb.toString()) }.getOrNull()
    }
}
