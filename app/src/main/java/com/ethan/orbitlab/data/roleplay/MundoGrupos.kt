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
import com.ethan.orbitlab.data.roleplay.MundoRepository.Celular
import com.ethan.orbitlab.data.roleplay.MundoRepository.Estado


// Mensagens de grupo na narração
// Parte do MundoRepository, como extensões: o estado continua no objeto.

/** Cara de nome de grupo: tem número/barra, emoji ou palavra de grupo («turma», «galera», «família»…). */
internal fun MundoRepository.pareceNomeDeGrupo(n: String): Boolean =
    n.any { it.isDigit() } || '/' in n || n.any { Character.isSurrogate(it) } ||
        Regex("(?i)\\b(grupo|turma|galera|fam[ií]lia|equipe|time|amigos|condom[ií]nio|trabalho|sala|turno|plant[aã]o|rep[uú]blica|class|squad|crew|fofoca|vizinhos|pais|m[aã]es|igreja|clube)\\b").containsMatchIn(n)

/**
 * A linha de mensagem da narração é de grupo? Devolve (grupo, autor, texto). Autor vazio = não deu pra saber quem
 * mandou (a linha é descartada, mas também não vira conversa solta). Entende «[Grupo] Autor», «Grupo — Autor»,
 * o nome de um grupo que já existe e frases como «O celular vibra no grupo: 📱 Grupo — Autor: …».
 */
internal fun MundoRepository.msgDeGrupo(mundoId: String, nome: String, texto: String, fundo: Int = 0): Triple<String, String, String>? {
    val n = nome.trim().trim('*').trim()
    Regex("^\\[([^\\]]{2,50})\\]\\s*(.*)$").find(n)?.let { m ->
        return Triple(m.groupValues[1].trim(), m.groupValues[2].trim().trim('*', ' '), texto)
    }
    Regex("^(.{2,50}?)\\s+(?:—|–|›|»|>|\\||-)\\s+(.{2,40})$").find(n)?.let { m ->
        val g = m.groupValues[1].trim()
        val a = m.groupValues[2].trim().trim('*', ' ')
        if (Cidade.grupoPorNome(mundoId, g) != null || pareceNomeDeGrupo(g)) return Triple(g, a, texto)
    }
    val autorNoTexto = Regex("^\\**([^*:\\n]{2,40}?)\\**\\s*:\\s*\\**\\s*(.+)$").find(texto.trim())
    Cidade.grupoPorNome(mundoId, n)?.let { g ->
        return if (autorNoTexto != null) Triple(g.nome, autorNoTexto.groupValues[1].trim(), autorNoTexto.groupValues[2].trim()) else Triple(g.nome, "", texto)
    }
    val frase = !nomeDeContatoValido(n) || Regex("(?i)\\bgrupo\\b").containsMatchIn(n)
    if (!frase) return null
    // A «mensagem» é outra linha de mensagem dentro de uma frase.
    if (fundo == 0) {
        val dentro = MSG_NA_NARRACAO.matchEntire("📱 " + texto.replace(Regex("^\\s*(?:📱|📲|💬)\\s*"), ""))
        if (dentro != null && texto.contains(':')) {
            msgDeGrupo(mundoId, dentro.groupValues[1], dentro.groupValues[2], 1)?.let { return it }
        }
    }
    if (Regex("(?i)\\bgrupo\\b").containsMatchIn(n)) {
        val ultimo = Cidade.de(mundoId).grupos.maxByOrNull { it.ultimaVez }
        val nomeG = Regex("(?i)grupo\\s+(?:d[aoe]s?\\s+)?[«\"“]?([^«»\"“”]{2,40})[»\"”]?").find(n)?.groupValues?.get(1)?.trim()
            ?.takeIf { it.first().isUpperCase() } ?: ultimo?.nome
        if (nomeG != null && autorNoTexto != null) return Triple(nomeG, autorNoTexto.groupValues[1].trim(), autorNoTexto.groupValues[2].trim())
        return Triple(nomeG ?: n, "", texto)
    }
    return null
}

/** Põe a mensagem no grupo (cria o grupo se a história ainda não tinha criado). Devolve se entrou. */
internal fun MundoRepository.guardarMsgDeGrupo(mundoId: String, grupo: String, autor: String, texto: String, hora: String, naoLida: Boolean): Boolean {
    val a = autor.trim().trim('*', '"', ' ')
    val t = texto.trim().trim('"', '“', '”', '«', '»').replace("**", "").trim()
    if (a.isBlank() || ehVoce(a) || t.isBlank() || !nomeDeContatoValido(a)) return false
    val nomeG = grupo.trim().trim('"', '«', '»', '[', ']').take(40)
    if (nomeG.length < 2) return false
    val (id, novo) = Cidade.garantirGrupo(mundoId, nomeG, 0, listOf(a), "")
    val g = Cidade.grupo(mundoId, id) ?: return false
    if (repetida(t, g.msgs.map { it.texto })) return false
    Cidade.adicionarMsg(mundoId, id, a, t, hora, naoLida, quando = agoraAbsoluto(mundoId))
    if (novo) _aviso.value = "Você está no grupo $nomeG"
    Cidade.mexerGrupo(mundoId, id) { it.copy(ultimaVez = maxOf(it.ultimaVez, agoraAbsoluto(mundoId))) }
    return true
}

/**
 * Versões antigas guardavam mensagem de grupo como conversa com «Computação 2024/25 — Jin-Su» ou com a frase
 * «O celular vibra no grupo». Aqui essas conversas viram mensagens do grupo certo e somem da lista. Devolve quantas mudou.
 */
internal fun MundoRepository.migrarConversasDeGrupo(mundoId: String): Int {
    val c = celular(mundoId)
    val falsas = c.conversas.keys.filter { k ->
        val r = msgDeGrupo(mundoId, k, "x")
        r != null || !nomeDeContatoValido(k)
    }
    if (falsas.isEmpty() && c.contatos.all { nomeDeContatoValido(it) }) return 0
    falsas.forEach { k ->
        c.conversas[k].orEmpty().filter { !it.deMim }.forEach { m ->
            val r = msgDeGrupo(mundoId, k, m.texto)
            if (r != null) guardarMsgDeGrupo(mundoId, r.first, r.second, r.third, m.hora, naoLida = false)
        }
    }
    val agora = celular(mundoId)
    _celulares.update {
        it + (mundoId to agora.copy(
            conversas = agora.conversas - falsas.toSet(),
            naoLidas = agora.naoLidas - falsas.toSet(),
            contatos = agora.contatos.filter { n -> nomeDeContatoValido(n) && falsas.none { f -> f.equals(n, ignoreCase = true) } },
        ))
    }
    gravar()
    return falsas.size
}

/**
 * «Atualizar pela história»: relê as narrações e a memória e refaz o celular — grupos (nome, quem está, sobre o
 * que é, mensagens que apareceram na história), contatos que o usuário tem de fato, e tira o que não é gente.
 */
fun MundoRepository.atualizarCelularPelaHistoria(mundoId: String) {
    val k = "$mundoId|atualizar"
    if (k in _cidadeAndando.value) return
    marcarAndando(k, true)
    val mudou = migrarConversasDeGrupo(mundoId)
    // Mensagens de grupo que já estavam na história e não chegaram no celular.
    var doTexto = 0
    _sessoes.value[mundoId].orEmpty().filter { ehNarracao(it) }.forEach { f ->
        val t = semEstado(f.texto)
        GRUPO_NA_NARRACAO.findAll(t).forEach { m ->
            if (guardarMsgDeGrupo(mundoId, m.groupValues[1], m.groupValues[2], m.groupValues[3], "", false)) doTexto++
        }
        MSG_NA_NARRACAO.findAll(t).forEach { m ->
            val r = msgDeGrupo(mundoId, m.groupValues[1], m.groupValues[2]) ?: return@forEach
            if (guardarMsgDeGrupo(mundoId, r.first, r.second, r.third, "", false)) doTexto++
        }
    }
    if (modeloDoMural() == null) {
        marcarAndando(k, false)
        _aviso.value = if (mudou + doTexto > 0) "Celular arrumado: $mudou conversas viraram grupo, $doTexto mensagens recuperadas"
        else "Nada pra arrumar sem a IA (falta a chave do OpenRouter)"
        return
    }
    val cel = celular(mundoId)
    val falas = _sessoes.value[mundoId].orEmpty()
    val chave = Regex("(?i)grupo|📱|n[uú]mero|contato|whats|zap|mensag|adicion|qr|celular|telefone|insta|@")
    val trechos = buildList {
        falas.forEachIndexed { i, f ->
            val t = if (f.doUsuario) "Usuário: " + f.texto else semEstado(f.texto)
            val linhas = t.lines()
            linhas.forEachIndexed { j, l -> if (chave.containsMatchIn(l)) add((if (j > 0) linhas[j - 1] + "\n" else "") + l) }
        }
    }.distinct().joinToString("\n").takeLast(9000)
    val mem = _memorias.value[mundoId]
    val pedido = buildString {
        append("Você arruma o celular do usuário num roleplay, relendo a história. Devolva SÓ um JSON:\n")
        append("{\"grupos\":[{\"nome\":\"\",\"sobre\":\"\",\"total\":0,\"membros\":[\"Nome\"],\"mensagens\":[{\"autor\":\"\",\"texto\":\"\"}]}],")
        append("\"contatos\":[\"Nome\"],\"remover\":[\"nome da lista atual\"],\"renomear\":[{\"de\":\"\",\"para\":\"\"}]}\n")
        append("Regras: grupos = grupos de mensagem em que a história diz que o usuário ENTROU ou foi adicionado (nome exato, ")
        append("quem está nele pelo nome, total de pessoas se a história disser, sobre o que é em poucas palavras, e as mensagens ")
        append("de grupo que apareceram na história, na ordem, com o autor certo; nada inventado). contatos = pessoas cujo número ")
        append("o usuário tem de verdade (trocou número, já mandou ou recebeu mensagem direta). remover = itens da lista atual de ")
        append("conversas/contatos que NÃO são uma pessoa (nome de grupo, pedaço de frase, «O celular vibra…»). renomear = ")
        append("contato com nome cortado ou errado («Jin» → «Jin-Su Park»). Não remova gente de verdade. Português do Brasil.\n\n")
        append("Lista atual de conversas e contatos: ").append((cel.conversas.keys + cel.contatos).distinct().joinToString(" | ")).append("\n")
        val gs = Cidade.de(mundoId).grupos
        if (gs.isNotEmpty()) append("Grupos que o celular já tem: ").append(gs.joinToString(" | ") { it.nome + " (" + it.membros.joinToString(", ") + ")" }).append("\n")
        mem?.personagens.orEmpty().takeIf { it.isNotEmpty() }?.let { append("\nGente da história:\n").append(it.take(25).joinToString("\n").take(2500)).append("\n") }
        mem?.fatos.orEmpty().filter { chave.containsMatchIn(it) }.takeIf { it.isNotEmpty() }?.let { append("\nFatos da memória:\n").append(it.take(20).joinToString("\n")).append("\n") }
        append("\nTrechos da história que falam de celular, grupo e contato:\n").append(trechos)
    }
    scope.launch {
        try {
            val r = perguntarAoMural(pedido, 2200)
            if (r == null) {
                _aviso.value = "Não deu pra reler a história agora. Tente de novo."
                return@launch
            }
            var nGrupos = 0
            var nMsgs = doTexto
            r.optJSONArray("grupos")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val nome = o.optString("nome").trim().take(40)
                    if (nome.length < 2) continue
                    val membros = lista(o.optJSONArray("membros")).filter { nomeDeContatoValido(it) && !ehVoce(it) }
                    val (id, novo) = Cidade.garantirGrupo(mundoId, nome, o.optInt("total"), membros, o.optString("sobre").trim())
                    if (novo) nGrupos++
                    val msgs = o.optJSONArray("mensagens")
                    if (msgs != null) for (j in 0 until msgs.length()) {
                        val mo = msgs.optJSONObject(j) ?: continue
                        if (guardarMsgDeGrupo(mundoId, nome, mo.optString("autor"), mo.optString("texto"), "", false)) nMsgs++
                    }
                    Cidade.mexerGrupo(mundoId, id) { if (it.ultimaVez < 0) it.copy(ultimaVez = agoraAbsoluto(mundoId)) else it }
                }
            }
            val existentes = (celular(mundoId).conversas.keys + celular(mundoId).contatos).toList()
            r.optJSONArray("renomear")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val de = existentes.firstOrNull { it.equals(o.optString("de").trim(), ignoreCase = true) } ?: continue
                    val para = o.optString("para").trim()
                    if (nomeDeContatoValido(para)) renomearContato(mundoId, de, para)
                }
            }
            val remover = lista(r.optJSONArray("remover")).mapNotNull { n -> existentes.firstOrNull { it.equals(n, ignoreCase = true) } }
                .filterNot { n -> _pessoas.value[mundoId].orEmpty().any { p -> p.nome.equals(n, ignoreCase = true) } }
            if (remover.isNotEmpty()) {
                val c = celular(mundoId)
                _celulares.update {
                    it + (mundoId to c.copy(
                        conversas = c.conversas.filterKeys { k2 -> remover.none { n -> n.equals(k2, ignoreCase = true) } },
                        naoLidas = c.naoLidas.filterKeys { k2 -> remover.none { n -> n.equals(k2, ignoreCase = true) } },
                        contatos = c.contatos.filter { k2 -> remover.none { n -> n.equals(k2, ignoreCase = true) } },
                    ))
                }
            }
            var nContatos = 0
            lista(r.optJSONArray("contatos")).filter { nomeDeContatoValido(it) && !ehVoce(it) }.forEach { n ->
                val antes = celular(mundoId).contatos.size
                salvarContato(mundoId, n)
                if (celular(mundoId).contatos.size > antes) nContatos++
            }
            gravar()
            _aviso.value = buildList {
                if (nGrupos > 0) add("$nGrupos grupo(s)")
                if (nMsgs > 0) add("$nMsgs mensagem(ns) de grupo")
                if (nContatos > 0) add("$nContatos contato(s)")
                if (remover.size + mudou > 0) add("${remover.size + mudou} conversa(s) errada(s) arrumada(s)")
            }.let { if (it.isEmpty()) "Seu celular já estava em dia com a história" else "Celular atualizado: " + it.joinToString(", ") }
        } finally {
            marcarAndando(k, false)
        }
    }
}

/** Abriu o grupo: se faz tempo (no relógio do jogo) que ninguém falava, aparece o que rolou nesse meio-tempo. */
fun MundoRepository.abrirGrupo(mundoId: String, grupoId: String) {
    val g = Cidade.grupo(mundoId, grupoId) ?: return
    val agora = agoraAbsoluto(mundoId)
    val passou = if (g.ultimaVez < 0) Long.MAX_VALUE else agora - g.ultimaVez
    if (passou >= 75 && (g.msgs.isEmpty() || g.msgs.last().autor.isNotBlank() || passou >= 180)) {
        respostasDoGrupo(mundoId, grupoId, iniciativa = true, modo = if (g.msgs.isEmpty()) "chegada" else "andou")
    }
}

/** O que tem dentro de um anexo do grupo (gerado na primeira vez que alguém abre). */
fun MundoRepository.abrirAnexo(mundoId: String, grupoId: String, msgId: String) {
    val g = Cidade.grupo(mundoId, grupoId) ?: return
    val m = g.msgs.firstOrNull { it.id == msgId } ?: return
    if (m.anexoConteudo.isNotBlank() || m.anexoNome.isBlank()) return
    val k = "$mundoId|anexo|$msgId"
    if (k in _cidadeAndando.value || modeloDoMural() == null) return
    marcarAndando(k, true)
    val pedido = buildString {
        append("Num roleplay, ").append(m.autor).append(" mandou no grupo «").append(g.nome).append("» um anexo: ")
        append(m.anexoTipo.ifBlank { "arquivo" }).append(" «").append(m.anexoNome).append("»")
        if (m.texto.isNotBlank()) append(", com a mensagem «").append(m.texto).append("»")
        append(". Escreva o que aparece quando o usuário abre, como o conteúdo real do arquivo ou da página: título, e o texto ")
        append("principal (uma lista tem as questões; um edital tem datas e regras; um slide tem tópicos; um link mostra a página; ")
        append("uma foto/print, o que se vê). Até 180 palavras, concreto, coerente com o mundo e com o que o grupo conversava. ")
        append("Pode ter um detalhe útil (uma data, um nome, um prazo). Sem comentar como IA. Devolva SÓ um JSON: {\"conteudo\":\"\"}. ")
        append("Português do Brasil.\n\nConversa do grupo:\n")
        g.msgs.takeLast(10).forEach { append(it.autor.ifBlank { "Usuário" }).append(": ").append(it.texto).append("\n") }
        append("\n").append(contextoDoMural(mundoId))
    }
    scope.launch {
        try {
            val c = perguntarAoMural(pedido, 700)?.optString("conteudo")?.trim().orEmpty()
            if (c.isNotBlank()) Cidade.mexerGrupo(mundoId, grupoId) { gg -> gg.copy(msgs = gg.msgs.map { if (it.id == msgId) it.copy(anexoConteudo = c) else it }) }
        } finally {
            marcarAndando(k, false)
        }
    }
}

/** Encontro combinado por mensagem vai pra agenda (sem repetir). */
fun MundoRepository.adicionarCompromisso(mundoId: String, texto: String) {
    val t = texto.trim().trim('.', ' ').take(120).ifBlank { return }
    val e = _estados.value[mundoId] ?: return
    if (repetida(t, e.compromissos)) return
    _estados.update { it + (mundoId to e.copy(agenda = e.compromissos + t)) }
    _aviso.value = "Na agenda: $t"
    gravar()
}

/** Mensagens no ritmo da rotina: quem acabou de sair de um compromisso às vezes escreve. */
internal fun MundoRepository.iniciativaDaRotina(mundoId: String, e: Estado) {
    if (!PrefsRepository.roleplayIniciativa.value) return
    val cel = celular(mundoId)
    val d = dia(e.hora)
    val m = minutos(e.hora) ?: return
    for (c in cel.contatos) {
        val k = "$mundoId|$c"
        val agora = MundoVivo.ondeEsta(mundoId, c, d, m)
        val antes = ondeEstava[k]
        ondeEstava[k] = agora
        if (antes == null || agora == antes || !antes.startsWith("em ")) continue
        if (k in _digitando.value || pertoDeVoce(mundoId, c) || cel.conversas[c].orEmpty().isEmpty()) continue
        if (random.nextInt(100) >= 35) continue
        val lugar = antes.removePrefix("em ").substringBefore(" até ")
        responderPeloCelular(mundoId, c, iniciativa = true, momento = "você acabou de sair de $lugar")
        return
    }
    // Grupo parado há um tempo: às vezes alguém puxa assunto.
    // Grupo parado há um tempo (no relógio do jogo): às vezes o pessoal conversa sozinho.
    val agoraAbs = agoraAbsoluto(mundoId)
    val grupos = Cidade.de(mundoId).grupos.filter { it.ultimaVez >= 0 && agoraAbs - it.ultimaVez >= 120 }
    if (grupos.isNotEmpty() && m in 7 * 60..23 * 60 && random.nextInt(100) < 6) {
        respostasDoGrupo(mundoId, grupos[random.nextInt(grupos.size)].id, iniciativa = true)
    }
}
