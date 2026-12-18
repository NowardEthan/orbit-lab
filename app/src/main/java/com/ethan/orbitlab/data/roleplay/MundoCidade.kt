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
import com.ethan.orbitlab.data.roleplay.MundoRepository.ComentarioMural
import com.ethan.orbitlab.data.roleplay.MundoRepository.Estado
import com.ethan.orbitlab.data.roleplay.MundoRepository.Mural
import com.ethan.orbitlab.data.roleplay.MundoRepository.PostMural


// Cidade no celular: Por perto, busca, pistas, grupos
// Parte do MundoRepository, como extensões: o estado continua no objeto.

internal fun MundoRepository.marcarAndando(k: String, sim: Boolean) = _cidadeAndando.update { if (sim) it + k else it - k }

/** Gera os lugares do bairro onde o usuário está (uma vez; depois ficam fixos). */
fun MundoRepository.explorarRegiao(mundoId: String) {
    val e = _estados.value[mundoId] ?: return
    if (e.local.isBlank() || Cidade.bairroDe(mundoId, e.local) != null) return
    val k = "$mundoId|bairro"
    if (k in _cidadeAndando.value || modeloDoMural() == null) return
    marcarAndando(k, true)
    val conhecidos = _progressos.value[mundoId]?.lugares.orEmpty().takeLast(20)
    val pedido = buildString {
        append("Você monta o app «Por perto» do celular num roleplay: os estabelecimentos e lugares em volta de onde o ")
        append("usuário está agora. Devolva SÓ um JSON:\n")
        append("{\"bairro\":\"nome do bairro ou região\",\"lugares\":[{\"nome\":\"\",\"tipo\":\"café, farmácia, bar, loja, praça…\",")
        append("\"descricao\":\"uma frase concreta\",\"endereco\":\"rua e número\",\"abre\":\"07:00\",\"fecha\":\"22:00\",")
        append("\"preco\":2,\"nota\":4.3,\"minutos\":5}]}\n")
        append("Regras: de 8 a 10 lugares variados (comer, comprar, serviços, lazer, um ou dois curiosos). Coerentes com a cidade, ")
        append("a época e o clima da premissa; nomes próprios que soem reais pro lugar. Se a história já citou lugares desta região, ")
        append("inclua com o mesmo nome. preco de 0 (grátis) a 4. abre igual a fecha = 24 horas. minutos = a pé de onde ele está (1 a 20). ")
        append("Nada de mistério forçado; um ou outro lugar pode ter um detalhe que renda história. Português do Brasil.")
        if (conhecidos.isNotEmpty()) append("\n\nLugares que a história já citou: ").append(conhecidos.joinToString("; "))
        append("\n\nO usuário está em: ").append(e.local)
        append("\n\n").append(contextoDoMural(mundoId))
    }
    scope.launch {
        try {
            val raiz = perguntarAoMural(pedido, 1800) ?: return@launch
            val arr = raiz.optJSONArray("lugares") ?: return@launch
            val lugares = (0 until minOf(arr.length(), 12)).mapNotNull { i ->
                val x = arr.optJSONObject(i) ?: return@mapNotNull null
                val nome = x.optString("nome").trim().take(60).ifBlank { return@mapNotNull null }
                Cidade.Lugar(
                    Cidade.novaId(), nome, x.optString("tipo").trim().take(30), x.optString("descricao").trim().take(200),
                    x.optString("endereco").trim().take(80),
                    Cidade.lerHora(x.optString("abre")) ?: 8 * 60, Cidade.lerHora(x.optString("fecha")) ?: 22 * 60,
                    x.optInt("preco", 2).coerceIn(0, 4), x.optDouble("nota", 4.2).coerceIn(1.0, 5.0), x.optInt("minutos", 5).coerceIn(1, 40),
                )
            }
            val bairro = raiz.optString("bairro").trim().take(50).ifBlank { lugarCurto(e.local) }
            Cidade.salvarBairro(mundoId, bairro, e.local, lugares)
        } finally {
            marcarAndando(k, false)
        }
    }
}

/** Nomes que contam como «perto de você» no Mural: o bairro, os lugares dele e onde você está. */
fun MundoRepository.nomesPerto(mundoId: String): List<String> {
    val local = _estados.value[mundoId]?.local.orEmpty()
    val b = Cidade.bairroDe(mundoId, local)
    return (listOfNotNull(lugarCurto(local).takeIf { it.isNotBlank() }, b?.nome) + b?.lugares.orEmpty().map { it.nome }).distinct()
}

fun MundoRepository.postPerto(mundoId: String, p: PostMural): Boolean {
    val l = semAcento(p.local.lowercase()).trim()
    if (l.length < 3) return false
    return nomesPerto(mundoId).any { n -> val x = semAcento(n.lowercase()); x.length >= 3 && (l.contains(x) || x.contains(l)) }
}

/** Busca no celular: os resultados são gerados uma vez e ficam (pesquisar de novo dá o mesmo). */
fun MundoRepository.buscar(mundoId: String, termo: String) {
    val t = termo.trim().take(80).ifBlank { return }
    if (Cidade.buscaFeita(mundoId, t) != null) return
    val k = "$mundoId|busca"
    if (k in _cidadeAndando.value || modeloDoMural() == null) return
    marcarAndando(k, true)
    val e = _estados.value[mundoId] ?: Estado()
    val perfis = mural(mundoId).perfis.takeLast(30).joinToString("; ") { "@${it.usuario} (${it.nome})" }
    val lugares = Cidade.de(mundoId).bairros.flatMap { b -> b.lugares.map { "${it.nome} (${b.nome})" } }.take(30)
    val pedido = buildString {
        append("Você é o buscador da internet dentro de um roleplay. O usuário pesquisou: «").append(t).append("». Devolva SÓ um JSON:\n")
        append("{\"resultados\":[{\"titulo\":\"\",\"fonte\":\"site, jornal, perfil ou página\",\"trecho\":\"duas frases do que aparece\",")
        append("\"perfil\":\"handle do Mural sem @ se o resultado for um perfil que já existe, senão vazio\"}]}\n")
        append("Regras: de 3 a 6 resultados, do jeito que a internet mostraria: matérias, avaliações, perfis, páginas de ")
        append("empresa, fóruns. Só informação PÚBLICA: segredo da história não aparece na internet. Tudo coerente com a ficha, ")
        append("as pessoas, os lugares e o Mural (mesmos nomes e @). Se for uma pessoa da história, mostre a pegada pública dela ")
        append("(perfil, matéria, trabalho), sem inventar escândalo. Se não houver nada sobre o termo, poucos resultados genéricos. ")
        append("Um resultado pode trazer um detalhe útil que o usuário pode investigar. Português do Brasil.")
        if (perfis.isNotBlank()) append("\n\nPerfis do Mural: ").append(perfis)
        if (lugares.isNotEmpty()) append("\nLugares conhecidos: ").append(lugares.joinToString("; "))
        if (e.local.isNotBlank()) append("\nO usuário está em: ").append(e.local)
        append("\n\n").append(contextoDoMural(mundoId))
    }
    scope.launch {
        try {
            val raiz = perguntarAoMural(pedido, 1400) ?: return@launch
            val arr = raiz.optJSONArray("resultados") ?: return@launch
            val rs = (0 until minOf(arr.length(), 6)).mapNotNull { i ->
                val x = arr.optJSONObject(i) ?: return@mapNotNull null
                val titulo = x.optString("titulo").trim().take(120).ifBlank { return@mapNotNull null }
                val perfil = x.optString("perfil").removePrefix("@").trim().takeIf { u -> mural(mundoId).perfis.any { it.usuario.equals(u, ignoreCase = true) } }.orEmpty()
                Cidade.Resultado(titulo, x.optString("fonte").trim().take(60), x.optString("trecho").trim().take(300), perfil)
            }
            if (rs.isNotEmpty()) Cidade.guardarBusca(mundoId, Cidade.Busca(t, rs, e.hora))
        } finally {
            marcarAndando(k, false)
        }
    }
}

fun MundoRepository.guardarPista(mundoId: String, texto: String, origem: String) {
    Cidade.guardarPista(mundoId, texto, origem, _estados.value[mundoId]?.hora.orEmpty())
    _aviso.value = "Guardado em Pistas"
}

/** Quem abre um perfil vê o passado dele: uns posts antigos, coerentes com a ficha (gerados uma vez). */
fun MundoRepository.historicoDoPerfil(mundoId: String, usuario: String) {
    if (usuario == VOCE_MURAL) return
    val m = mural(mundoId)
    val perfil = m.perfis.firstOrNull { it.usuario == usuario } ?: return
    if (perfil.antigos || m.posts.count { it.autor == usuario } >= 6) return
    val k = "$mundoId|perfil|$usuario"
    if (k in _cidadeAndando.value || modeloDoMural() == null) return
    marcarAndando(k, true)
    mexerMural(mundoId) { mm -> mm.copy(perfis = mm.perfis.map { if (it.usuario == usuario) it.copy(antigos = true) else it }) }
    val pedido = buildString {
        append("Você é @").append(perfil.usuario).append(" (").append(perfil.nome).append(") no Mural, a rede social deste mundo.")
        if (perfil.bio.isNotBlank()) append(" Bio: ").append(perfil.bio)
        perfil.pessoa.takeIf { it.isNotBlank() }?.let { p -> pessoa(mundoId, p)?.let { append("\nVocê na história:\n").append(dossie(it, curto = true)) } }
        append("\n\nCrie de 3 a 5 posts ANTIGOS seus (de semanas ou meses atrás, antes da história de agora), coerentes com quem ")
        append("você é: rotina, lugares que frequenta, gente com quem anda, gostos. Só o que você postaria em público. Um deles ")
        append("pode ter um detalhe que alguém atento repararia (um lugar, uma pessoa, uma data), sem segredo escancarado. ")
        append("Nada que contradiga a ficha. Devolva SÓ um JSON:\n")
        append("{\"posts\":[{\"quando\":\"há 3 semanas\",\"legenda\":\"\",\"foto\":\"o que aparece\",\"local\":\"\",\"pessoas\":[],\"curtidas\":0,")
        append("\"comentarios\":[{\"autor\":\"handle\",\"texto\":\"\"}]}]}\nDo mais antigo pro mais recente. Português do Brasil.\n\n")
        append(contextoDoMural(mundoId))
    }
    scope.launch {
        try {
            val raiz = perguntarAoMural(pedido, 1600) ?: return@launch
            val arr = raiz.optJSONArray("posts") ?: return@launch
            val velhos = (0 until minOf(arr.length(), 5)).mapNotNull { i ->
                val x = arr.optJSONObject(i) ?: return@mapNotNull null
                val legenda = x.optString("legenda").trim()
                if (legenda.isBlank() && x.optString("foto").isBlank()) return@mapNotNull null
                val cs = x.optJSONArray("comentarios") ?: JSONArray()
                val quando = x.optString("quando").trim().ifBlank { "há um tempo" }
                PostMural(
                    novaId(), usuario, legenda, x.optString("foto").trim(), x.optString("local").trim(), quando,
                    pessoas = lista(x.optJSONArray("pessoas")).take(5),
                    curtidas = x.optInt("curtidas").coerceIn(0, 2_000_000),
                    comentarios = (0 until minOf(cs.length(), 3)).mapNotNull { j ->
                        val c = cs.optJSONObject(j) ?: return@mapNotNull null
                        val tx = c.optString("texto").trim().ifBlank { return@mapNotNull null }
                        val a = perfilPorAutor(mundoId, c.optString("autor"))?.usuario ?: c.optString("autor").removePrefix("@").trim().ifBlank { return@mapNotNull null }
                        ComentarioMural(novaId(), a, tx, quando)
                    },
                    narracao = narracoesAte(mundoId) - 100,
                    novo = false,
                )
            }
            // Antigos vão pro começo da lista (o feed mostra do mais novo pro mais velho).
            if (velhos.isNotEmpty()) mexerMural(mundoId) { mm -> mm.copy(posts = velhos + mm.posts) }
        } finally {
            marcarAndando(k, false)
        }
    }
}

/** Mostra um post: quem está do lado vê na cena; quem está longe recebe por mensagem. */
fun MundoRepository.mostrarPost(mundoId: String, postId: String, pessoa: String) {
    val p = mural(mundoId).posts.firstOrNull { it.id == postId } ?: return
    val autor = if (p.autor == VOCE_MURAL) "você" else "@" + p.autor
    val resumo = "post de $autor no Mural: «${p.legenda.take(200)}»" + (if (p.foto.isNotBlank()) " [foto: ${p.foto.take(160)}]" else "")
    if (pertoDeVoce(mundoId, pessoa)) {
        enviar(mundoId, "*Mostro no celular pra ${pessoa.substringBefore(' ')} o $resumo*")
    } else {
        conversarPeloCelular(mundoId, pessoa, "↪ Olha esse $resumo")
        _aviso.value = "Post enviado pra ${pessoa.substringBefore(' ')}"
    }
}

// Grupos

fun MundoRepository.criarGrupo(mundoId: String, nome: String, membros: List<String>): String = Cidade.criarGrupo(mundoId, nome, membros)

/** O usuário escreve no grupo; quem tem a ver responde (de 0 a 3, cada um no seu jeito). */
fun MundoRepository.falarNoGrupo(mundoId: String, grupoId: String, texto: String) {
    val t = texto.trim().ifBlank { return }
    Cidade.adicionarMsg(mundoId, grupoId, "", t, _estados.value[mundoId]?.hora.orEmpty(), naoLida = false, quando = agoraAbsoluto(mundoId))
    respostasDoGrupo(mundoId, grupoId, iniciativa = false)
}

/**
 * O grupo conversa. [modo]: «resposta» (o usuário escreveu), «andou» (o que rolou enquanto ele não olhava,
 * vários assuntos da rotina) ou «chegada» (ele acabou de entrar).
 */
internal fun MundoRepository.respostasDoGrupo(mundoId: String, grupoId: String, iniciativa: Boolean, modo: String = if (iniciativa) "andou" else "resposta") {
    val g = Cidade.grupo(mundoId, grupoId) ?: return
    if (modeloDoMural() == null) return
    val k = "$mundoId|grupo|$grupoId"
    if (k in _cidadeAndando.value) return
    marcarAndando(k, true)
    val hora = _estados.value[mundoId]?.hora.orEmpty()
    val conhecidos = g.membros.mapNotNull { n -> pessoa(mundoId, n) }
    val anteriores = g.msgs.lastOrNull()?.hora.orEmpty()
    val pedido = buildString {
        append("Você simula o grupo de mensagens «").append(g.nome).append("» num roleplay (um app de mensagens como os de hoje).")
        if (g.sobre.isNotBlank()) append(" O grupo é: ").append(g.sobre).append(".")
        append(" Tem ").append(maxOf(g.total, g.membros.size + 1)).append(" participantes.")
        if (conhecidos.isNotEmpty()) {
            append("\nGente da história que está no grupo (cada um escreve do seu jeito):\n")
            conhecidos.forEach { append(dossie(it, curto = true)).append("\n") }
        }
        val outros = g.membros.filter { n -> conhecidos.none { mesmaPessoa(it.nome, n) } }
        if (outros.isNotEmpty()) append("Outros que já apareceram: ").append(outros.joinToString(", ")).append("\n")
        append("\nÚltimas mensagens do grupo:\n")
        if (g.msgs.isEmpty()) append("(nenhuma ainda)\n")
        g.msgs.takeLast(16).forEach { m ->
            append(m.autor.ifBlank { "Usuário" }).append(": ").append(m.texto)
            if (m.anexoNome.isNotBlank()) append(" [").append(m.anexoTipo).append(": ").append(m.anexoNome).append("]")
            append("\n")
        }
        append("\nAgora é ").append(hora).append(".\n")
        when (modo) {
            "chegada" -> append("O usuário acabou de entrar no grupo. Mostre o grupo vivo: de 2 a 4 mensagens (alguém nota que ele entrou ou não, e o assunto do grupo segue).\n")
            "andou" -> append(
                "O usuário não olhou o grupo por um tempo" + (if (anteriores.isNotBlank()) " (a última mensagem foi às $anteriores)" else "") +
                    ". Escreva o que o pessoal mandou nesse intervalo, de 3 a 7 mensagens, com a hora de cada uma (entre a última e agora). " +
                    "Assuntos da rotina do grupo: aula, prova, trabalho, horário, dúvida, meme, combinado, fofoca leve. Se não faz sentido ter conversa agora " +
                    "(madrugada, todo mundo ocupado), poucas ou nenhuma.\n",
            )
            else -> append("Responda à última mensagem do usuário como o grupo responderia: só quem tem a ver (de 0 a 3 pessoas, podem conversar entre si).\n")
        }
        append("Regras: cada um escreve curto, como no celular, no próprio jeito. Às vezes alguém manda um anexo: PDF ou documento ")
        append("(lista de exercícios, slide, edital, planilha), link (site, vídeo, notícia) ou foto/print; aí ponha em \"anexo\" com tipo e ")
        append("nome do arquivo realista (ex.: {\"tipo\":\"pdf\",\"nome\":\"Lista 3 - Estruturas de Dados.pdf\"}). Gente nova do grupo pode aparecer ")
        append("(nome e sobrenome comuns pro lugar). Cada um só sabe o que viveu ou soube; segredo não vai pro grupo. Se marcarem algo com dia e ")
        append("hora que envolva o usuário, ponha em \"combinado\". Devolva SÓ um JSON: ")
        append("{\"mensagens\":[{\"autor\":\"Nome Sobrenome\",\"hora\":\"14:05\",\"texto\":\"\",\"anexo\":{\"tipo\":\"\",\"nome\":\"\"}}],\"combinado\":\"\"}\n")
        append("Português do Brasil.\n\n")
        append(contextoDoMural(mundoId))
    }
    scope.launch {
        try {
            if (modo == "resposta") kotlinx.coroutines.delay(1500L + random.nextInt(2500))
            val raiz = perguntarAoMural(pedido, 1400) ?: return@launch
            val arr = raiz.optJSONArray("mensagens") ?: JSONArray()
            val ditas = mutableListOf<String>()
            val dia = hora.substringBefore(',').takeIf { hora.contains(',') }
            val podeNovos = g.total > g.membros.size + 1
            for (i in 0 until minOf(arr.length(), 8)) {
                val x = arr.optJSONObject(i) ?: continue
                val bruto = x.optString("autor").trim()
                if (bruto.isBlank() || ehVoce(bruto)) continue
                val autor = g.membros.firstOrNull { mesmaPessoa(it, bruto) }
                    ?: if (podeNovos && bruto.length <= 40) bruto else continue
                val tx = RoleplayRepository.semOutrosAlfabetos(x.optString("texto")).trim()
                val an = x.optJSONObject("anexo")
                val anNome = an?.optString("nome")?.trim().orEmpty().take(80)
                val anTipo = an?.optString("tipo")?.trim()?.lowercase().orEmpty().take(10).takeIf { anNome.isNotBlank() }.orEmpty()
                if (tx.isBlank() && anNome.isBlank()) continue
                val h = x.optString("hora").trim().takeIf { modo == "andou" && Regex("^\\d{1,2}:\\d{2}$").matches(it) }
                    ?.let { if (dia != null) "$dia, $it" else it } ?: _estados.value[mundoId]?.hora.orEmpty()
                if (modo == "resposta" && i > 0) kotlinx.coroutines.delay((900L + tx.length * 30L).coerceAtMost(4000))
                Cidade.adicionarMsg(mundoId, grupoId, autor, limparTextoDeMensagem(tx), h, naoLida = true, anexoTipo = anTipo, anexoNome = anNome, quando = agoraAbsoluto(mundoId))
                ditas += "$autor: $tx" + if (anNome.isNotBlank()) " [$anNome]" else ""
            }
            raiz.optString("combinado").trim().takeIf { it.length > 4 }?.let { adicionarCompromisso(mundoId, it) }
            if (ditas.isNotEmpty()) {
                if (modo != "resposta") _aviso.value = "${ditas.size} mensagens novas em ${g.nome}"
                Lembrancas.guardar(
                    mundoId,
                    listOf(Lembrancas.nova("No grupo «${g.nome}»: " + ditas.joinToString(" / ").take(500), g.membros.take(8), hora, 1, _sessoes.value[mundoId].orEmpty().size, tipo = "celular")),
                )
            }
            Cidade.mexerGrupo(mundoId, grupoId) { it.copy(ultimaVez = agoraAbsoluto(mundoId)) }
        } finally {
            marcarAndando(k, false)
        }
    }
}

/** A história pôs o usuário num grupo («grupos» no bloco de estado): o grupo aparece no celular, já com conversa. */
internal fun MundoRepository.entrarEmGrupo(mundoId: String, linha: String) {
    val partes = linha.split(" — ", " - ").map { it.trim() }.filter { it.isNotBlank() }
    val nome = partes.firstOrNull()?.trim('"', '«', '»')?.take(40) ?: return
    if (nome.length < 2) return
    val total = Regex("(\\d{1,4})\\s*(pessoas|participantes|membros)", RegexOption.IGNORE_CASE).find(linha)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val membros = partes.drop(1).filterNot { Regex("\\d+\\s*(pessoas|participantes|membros)", RegexOption.IGNORE_CASE).containsMatchIn(it) }
        .flatMap { it.split(',', ';') }.map { it.trim() }.filter { it.isNotBlank() && it.length <= 40 && !ehVoce(it) && it.first().isUpperCase() }
    val sobre = partes.drop(1).firstOrNull { it.lowercase().startsWith("sobre") }?.substringAfter(' ').orEmpty()
    val (id, novo) = Cidade.garantirGrupo(mundoId, nome, total, membros, sobre)
    if (novo) {
        _aviso.value = "Você entrou no grupo $nome"
        respostasDoGrupo(mundoId, id, iniciativa = true, modo = "chegada")
    }
}
