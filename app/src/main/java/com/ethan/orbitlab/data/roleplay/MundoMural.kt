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
import com.ethan.orbitlab.data.roleplay.MundoRepository.Foto
import com.ethan.orbitlab.data.roleplay.MundoRepository.Mural
import com.ethan.orbitlab.data.roleplay.MundoRepository.Perfil
import com.ethan.orbitlab.data.roleplay.MundoRepository.PerfilMural
import com.ethan.orbitlab.data.roleplay.MundoRepository.PostMural

// Mural: a rede social do jogo
// Parte do MundoRepository, como extensões: o estado continua no objeto.

fun MundoRepository.mural(mundoId: String): Mural = _murais.value[mundoId] ?: Mural()

internal fun MundoRepository.mexerMural(mundoId: String, f: (Mural) -> Mural) {
    _murais.update { m -> m + (mundoId to f(m[mundoId] ?: Mural())) }
    gravarMurais()
}

internal fun MundoRepository.arquivoMurais(): File? = arquivo?.parentFile?.let { File(it, "roleplay_mural.json") }

internal fun MundoRepository.carregarMurais() {
    val f = arquivoMurais() ?: return
    if (!f.exists()) return
    runCatching {
        val o = JSONObject(f.readText())
        _murais.value = o.keys().asSequence().associateWith { k ->
            val x = o.getJSONObject(k)
            val ps = x.optJSONArray("perfis") ?: JSONArray()
            val ts = x.optJSONArray("posts") ?: JSONArray()
            Mural(
                perfis = (0 until ps.length()).map { i ->
                    ps.getJSONObject(i).let {
                        PerfilMural(
                            it.optString("usuario"), it.optString("nome"), it.optString("bio"), it.optString("pessoa"),
                            it.optInt("seguidores"), it.optBoolean("voceSegue"), it.optBoolean("antigos"),
                        )
                    }
                },
                posts = (0 until ts.length()).map { i ->
                    ts.getJSONObject(i).let { p ->
                        val cs = p.optJSONArray("comentarios") ?: JSONArray()
                        PostMural(
                            p.optString("id"), p.optString("autor"), p.optString("legenda"), p.optString("foto"),
                            p.optString("local"), p.optString("hora"), p.optString("arquivo"), lista(p.optJSONArray("pessoas")),
                            p.optInt("curtidas"), lista(p.optJSONArray("curtiram")), p.optBoolean("euCurti"),
                            (0 until cs.length()).map { j ->
                                cs.getJSONObject(j).let { c -> ComentarioMural(c.optString("id"), c.optString("autor"), c.optString("texto"), c.optString("hora")) }
                            },
                            p.optInt("narracao"), p.optBoolean("novo"), p.optString("fotoGaleria"),
                        )
                    }
                },
                narracaoGerada = x.optInt("narracaoGerada", -99),
                usado = x.optBoolean("usado"),
            )
        }
    }
}

internal fun MundoRepository.gravarMurais() {
    val f = arquivoMurais() ?: return
    val o = JSONObject()
    _murais.value.forEach { (k, m) ->
        o.put(
            k,
            JSONObject()
                .put("narracaoGerada", m.narracaoGerada).put("usado", m.usado)
                .put(
                    "perfis",
                    JSONArray().apply {
                        m.perfis.takeLast(80).forEach {
                            put(
                                JSONObject().put("usuario", it.usuario).put("nome", it.nome).put("bio", it.bio)
                                    .put("pessoa", it.pessoa).put("seguidores", it.seguidores).put("voceSegue", it.voceSegue)
                                    .put("antigos", it.antigos),
                            )
                        }
                    },
                )
                .put(
                    "posts",
                    JSONArray().apply {
                        m.posts.takeLast(120).forEach { p ->
                            put(
                                JSONObject().put("id", p.id).put("autor", p.autor).put("legenda", p.legenda).put("foto", p.foto)
                                    .put("local", p.local).put("hora", p.hora).put("arquivo", p.arquivo).put("pessoas", JSONArray(p.pessoas))
                                    .put("curtidas", p.curtidas).put("curtiram", JSONArray(p.curtiram)).put("euCurti", p.euCurti)
                                    .put("narracao", p.narracao).put("novo", p.novo).put("fotoGaleria", p.fotoGaleria)
                                    .put(
                                        "comentarios",
                                        JSONArray().apply {
                                            p.comentarios.takeLast(40).forEach { c ->
                                                put(JSONObject().put("id", c.id).put("autor", c.autor).put("texto", c.texto).put("hora", c.hora))
                                            }
                                        },
                                    ),
                            )
                        }
                    },
                ),
        )
    }
    scope.launch { runCatching { synchronized(_murais) { f.writeText(o.toString()) } } }
}

/** @ do dono do celular (pelo nome que ele usa). */
fun MundoRepository.usuarioDono(mundoId: String): String =
    handle(celular(mundoId).aparencia.nomeDono.ifBlank { "voce" })

internal fun MundoRepository.handle(nome: String): String {
    val base = java.text.Normalizer.normalize(nome.trim().lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace(Regex("[^a-z0-9._ ]"), "").trim().replace(Regex("\\s+"), ".")
    return base.trim('.').take(24).ifBlank { "perfil" }
}

fun MundoRepository.perfilMural(mundoId: String, usuario: String): PerfilMural? =
    if (usuario == VOCE_MURAL) PerfilMural(VOCE_MURAL, celular(mundoId).aparencia.nomeDono.ifBlank { "Você" })
    else mural(mundoId).perfis.firstOrNull { it.usuario.equals(usuario, ignoreCase = true) }

/** Acha o perfil de alguém pelo @ ou pelo nome (cria se for gente da história). */
internal fun MundoRepository.perfilPorAutor(mundoId: String, autor: String): PerfilMural? {
    val a = autor.trim().removePrefix("@").trim()
    if (a.isBlank()) return null
    if (ehVoce(a) || a.equals(usuarioDono(mundoId), ignoreCase = true)) return PerfilMural(VOCE_MURAL, "Você")
    val ps = mural(mundoId).perfis
    ps.firstOrNull { it.usuario.equals(a, ignoreCase = true) }?.let { return it }
    ps.firstOrNull { it.nome.equals(a, ignoreCase = true) || (it.pessoa.isNotBlank() && mesmaPessoa(it.pessoa, a)) }?.let { return it }
    val p = pessoa(mundoId, a) ?: return null
    val novo = PerfilMural(handle(p.nome), p.nome, pessoa = p.nome, seguidores = 150 + random.nextInt(900))
    mexerMural(mundoId) { it.copy(perfis = it.perfis + novo) }
    return novo
}

fun MundoRepository.abrirMural(mundoId: String) {
    val m = mural(mundoId)
    if (!m.usado) mexerMural(mundoId) { it.copy(usado = true) }
    if (m.posts.none { it.autor != VOCE_MURAL }) atualizarMural(mundoId, forcar = true)
}

fun MundoRepository.marcarMuralVisto(mundoId: String) {
    if (mural(mundoId).posts.none { it.novo }) return
    mexerMural(mundoId) { m -> m.copy(posts = m.posts.map { it.copy(novo = false) }) }
}

internal fun MundoRepository.narracoesAte(mundoId: String) = _sessoes.value[mundoId].orEmpty().count { ehNarracao(it) }

internal fun MundoRepository.modeloDoMural(): Pair<String, String>? {
    val chave = PrefsRepository.roleplayChave()
    val modelo = PrefsRepository.roleplayModeloMemoria.value.ifBlank { PrefsRepository.roleplayModelo.value }
    return if (chave.isBlank() || modelo.isBlank()) null else chave to modelo
}

internal suspend fun MundoRepository.perguntarAoMural(pedido: String, maxTokens: Int): JSONObject? {
    val (chave, modelo) = modeloDoMural() ?: return null
    val r = runCatching {
        kotlinx.coroutines.withTimeoutOrNull(70_000) {
            OpenRouterClient.chatComChave(
                chave, modelo, listOf(ChatMessage("user", pedido)), temperatura = 0.9,
                extras = mapOf("max_tokens" to maxTokens, "reasoning" to RoleplayRepository.semRaciocinio()),
            )
        }
    }.getOrNull().orEmpty()
    return JsonTolerante.objeto(r)
}

/** O mundo, quem é quem e o que acabou de acontecer, pra a IA fazer a rede parecer viva e coerente. */
internal fun MundoRepository.contextoDoMural(mundoId: String): String {
    val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return ""
    val e = _estados.value[mundoId] ?: Estado()
    val m = mural(mundoId)
    val falas = _sessoes.value[mundoId].orEmpty()
    return buildString {
        append("O mundo: ").append(mundo.titulo).append("\n").append(mundo.premissa.take(1000))
        _fichas.value[mundoId]?.texto?.let { append("\n\nFicha fixa do mundo:\n").append(it.take(1500)) }
        if (mundo.voce.isNotBlank()) append("\n\nO dono do celular (o usuário): ").append(mundo.voce.take(300))
        append("\n@ do usuário: ").append(usuarioDono(mundoId))
        val gente = _pessoas.value[mundoId].orEmpty().takeLast(10)
        if (gente.isNotEmpty()) append("\n\nPessoas da história:\n").append(gente.joinToString("\n") { dossie(it, curto = true) })
        if (m.perfis.isNotEmpty()) {
            append("\n\nPerfis que já existem no Mural (reuse o mesmo @):\n")
            append(m.perfis.takeLast(30).joinToString("\n") { "@${it.usuario} — ${it.nome}" + (if (it.bio.isNotBlank()) " — ${it.bio}" else "") })
        }
        val ultimos = m.posts.takeLast(8)
        if (ultimos.isNotEmpty()) {
            append("\n\nPosts recentes (não repita):\n")
            append(ultimos.joinToString("\n") { p -> "@" + (if (p.autor == VOCE_MURAL) usuarioDono(mundoId) else p.autor) + ": " + p.legenda.take(120) })
        }
        if (e.hora.isNotBlank()) append("\n\nAgora na história: ").append(e.hora)
        if (e.local.isNotBlank()) append(" · o usuário está em ").append(lugarCurto(e.local))
        append(oQueCadaUmViu(mundoId, falas))
        append(SIGILO_FORA_DA_CENA)
        if (mundo.adulto) append("\n\nMundo adulto (+18): pode haver posts ousados, sem nudez explícita (é uma rede social).")
    }
}

/** O feed anda: gente da história e gente de fora posta. Sozinho a cada 3 narrações (se o app já foi aberto). */
fun MundoRepository.atualizarMural(mundoId: String, forcar: Boolean = false, perto: Boolean = false) {
    val m = mural(mundoId)
    val n = narracoesAte(mundoId)
    if (!forcar && (!m.usado || n - m.narracaoGerada < 3)) return
    if (mundoId in _muralAndando.value || modeloDoMural() == null) return
    _muralAndando.update { it + mundoId }
    mexerMural(mundoId) { it.copy(narracaoGerada = n) }
    val semCelular = _mundos.value.firstOrNull { it.id == mundoId }?.temCelular == false
    val pedido = buildString {
        if (semCelular) {
            append("ÉPOCA SEM CELULAR: aqui o Mural é o mural da praça e a boca do povo. Cada post é um boato, um recado ")
            append("pregado ou uma notícia de pregoeiro, escrito no jeito da época; «foto» descreve a cena do boato (não existe ")
            append("fotografia); «usuario» é um apelido simples (ex.: ferreiro_tomas); curtidas são quantos comentam o boato.\n\n")
        }
        append("Você simula o Mural, a rede social de fotos deste mundo de roleplay. Crie de 2 a 4 posts NOVOS que fariam ")
        append("sentido agora, neste momento da história. Devolva SÓ um JSON:\n")
        append("{\"posts\":[{\"usuario\":\"handle_sem_arroba\",\"nome\":\"Nome\",\"pessoa\":\"nome da pessoa da história ou vazio\",")
        append("\"bio\":\"só se o perfil for novo\",\"seguidores\":0,\"legenda\":\"\",\"foto\":\"o que aparece na foto, visual e concreto\",")
        append("\"local\":\"\",\"pessoas\":[\"quem aparece na foto\"],\"curtidas\":0,\"curtiram\":[\"handles\"],")
        append("\"comentarios\":[{\"autor\":\"handle\",\"texto\":\"\"}]}]}\n")
        append("Regras:\n")
        append("- Misture gente da história (quando faz sentido ela postar agora: o que está fazendo, sentindo, onde está) e ")
        append("gente de fora: moradores, colegas, lojas, páginas da cidade, conhecidos de conhecidos. Perfis variados.\n")
        append("- Cada perfil tem a sua voz: tamanho, gírias, emojis, humor, indiretas. Loja posta como loja; página posta notícia local.\n")
        append("- Gente da história só posta o que postaria em público e o que ela sabe. Segredo não vai pro feed. Nada que ")
        append("contradiga a história. Pode ter indireta pro usuário se combinar com a relação.\n")
        append("- O usuário NÃO posta aqui (os posts dele ele faz sozinho). Ele pode aparecer numa foto só se estava lá.\n")
        append("- curtidas realistas pro tamanho do perfil. 0 a 3 comentários por post, de outros perfis (podem ser da história).\n")
        append("- Português do Brasil, como as pessoas escrevem na rede. Nomes próprios ficam como são.\n")
        val aqui = nomesPerto(mundoId)
        if (aqui.isNotEmpty()) {
            append("- Perto do usuário agora: ").append(aqui.take(12).joinToString("; ")).append(". ")
            append(if (perto) "TODOS os posts desta vez são de gente e lugares daqui (o «local» tem o nome exato de um deles): " +
                "o que está rolando no bairro, promoções, gente na rua, um aviso, algo curioso que dá pra investigar.\n"
            else "Um ou dois posts devem ser daqui (use o nome exato em «local»).\n")
        }
        append("\n").append(contextoDoMural(mundoId))
    }
    scope.launch {
        try {
            val raiz = perguntarAoMural(pedido, 2200) ?: return@launch
            val arr = raiz.optJSONArray("posts") ?: return@launch
            val hora = _estados.value[mundoId]?.hora.orEmpty()
            val novos = mutableListOf<PostMural>()
            for (i in 0 until minOf(arr.length(), 4)) {
                val x = arr.optJSONObject(i) ?: continue
                val legenda = x.optString("legenda").trim()
                val foto = x.optString("foto").trim()
                if (legenda.isBlank() && foto.isBlank()) continue
                val perfil = garantirPerfil(mundoId, x) ?: continue
                val cs = x.optJSONArray("comentarios") ?: JSONArray()
                novos += PostMural(
                    novaId(), perfil.usuario, legenda, foto, x.optString("local").trim(), hora,
                    pessoas = lista(x.optJSONArray("pessoas")).take(5),
                    curtidas = x.optInt("curtidas").coerceIn(0, 2_000_000),
                    curtiram = lista(x.optJSONArray("curtiram")).map { it.removePrefix("@") }.take(6),
                    comentarios = (0 until minOf(cs.length(), 4)).mapNotNull { j ->
                        val c = cs.optJSONObject(j) ?: return@mapNotNull null
                        val t = c.optString("texto").trim().ifBlank { return@mapNotNull null }
                        val a = perfilPorAutor(mundoId, c.optString("autor"))?.usuario ?: c.optString("autor").removePrefix("@").trim().ifBlank { return@mapNotNull null }
                        ComentarioMural(novaId(), a, t, hora)
                    },
                    narracao = narracoesAte(mundoId),
                )
            }
            if (novos.isNotEmpty()) mexerMural(mundoId) { it.copy(posts = it.posts + novos) }
        } finally {
            _muralAndando.update { it - mundoId }
        }
    }
}

/** Perfil do autor de um post gerado: reusa o que existe, senão cria. */
internal fun MundoRepository.garantirPerfil(mundoId: String, x: JSONObject): PerfilMural? {
    val nome = x.optString("nome").trim()
    val daHistoria = x.optString("pessoa").trim().takeIf { it.isNotBlank() && pessoa(mundoId, it) != null }
        ?: nome.takeIf { it.isNotBlank() && pessoa(mundoId, it) != null }.orEmpty()
    val usuario = handle(x.optString("usuario").removePrefix("@").ifBlank { nome })
    if (usuario == usuarioDono(mundoId)) return null
    val ps = mural(mundoId).perfis
    ps.firstOrNull { it.usuario.equals(usuario, ignoreCase = true) }?.let { return it }
    if (daHistoria.isNotBlank()) ps.firstOrNull { it.pessoa.isNotBlank() && mesmaPessoa(it.pessoa, daHistoria) }?.let { return it }
    val novo = PerfilMural(
        usuario, nome.ifBlank { usuario }, x.optString("bio").trim().take(150), daHistoria,
        x.optInt("seguidores").takeIf { it > 0 } ?: (80 + random.nextInt(2000)),
    )
    mexerMural(mundoId) { it.copy(perfis = it.perfis + novo) }
    return novo
}

fun MundoRepository.seguirNoMural(mundoId: String, usuario: String) {
    mexerMural(mundoId) { m -> m.copy(perfis = m.perfis.map { if (it.usuario == usuario) it.copy(voceSegue = !it.voceSegue) else it }) }
}

fun MundoRepository.curtirPost(mundoId: String, postId: String) {
    mexerMural(mundoId) { m ->
        m.copy(posts = m.posts.map { if (it.id == postId) it.copy(euCurti = !it.euCurti, curtidas = (it.curtidas + if (it.euCurti) -1 else 1).coerceAtLeast(0)) else it })
    }
}

/** O usuário posta uma foto da galeria (ou só texto). Quem conhece ele reage aos poucos. */
fun MundoRepository.postarNoMural(mundoId: String, fotoId: String?, legenda: String, marcados: List<String>) {
    val e = _estados.value[mundoId] ?: Estado()
    val foto = fotoId?.let { id -> celular(mundoId).fotos.firstOrNull { it.id == id } }
    val post = PostMural(
        novaId(), VOCE_MURAL, legenda.trim(), foto?.descricao.orEmpty(), foto?.local?.ifBlank { null } ?: lugarCurto(e.local), e.hora,
        arquivo = foto?.arquivo.orEmpty(), pessoas = (foto?.pessoas.orEmpty() + marcados).distinct().take(6),
        narracao = narracoesAte(mundoId), novo = false, fotoGaleria = foto?.id.orEmpty(),
    )
    mexerMural(mundoId) { it.copy(posts = it.posts + post, usado = true) }
    reacoesAoPost(mundoId, post)
}

internal fun MundoRepository.reacoesAoPost(mundoId: String, post: PostMural) {
    if (modeloDoMural() == null) return
    val pedido = buildString {
        append("O usuário (@").append(usuarioDono(mundoId)).append(") acabou de postar no Mural, a rede social deste mundo.\n")
        append("Post: «").append(post.legenda).append("»")
        if (post.foto.isNotBlank()) append(" · foto: ").append(post.foto)
        if (post.pessoas.isNotEmpty()) append(" · marcou: ").append(post.pessoas.joinToString(", "))
        append("\nDecida quem reage, de acordo com a relação de cada um com ele e com o que está acontecendo na história. ")
        append("Quem gosta dele curte e comenta; quem está brigado pode ignorar ou mandar indireta; gente de fora também curte. ")
        append("Devolva SÓ um JSON: {\"curtidas\":0,\"curtiram\":[\"handle ou Nome\"],\"comentarios\":[{\"autor\":\"handle ou Nome da história\",\"texto\":\"\"}]}\n")
        append("curtidas: total realista (um perfil comum). comentarios: de 0 a 4, cada um na voz de quem escreve. ")
        append("Português do Brasil.\n\n")
        append(contextoDoMural(mundoId))
    }
    scope.launch {
        val raiz = perguntarAoMural(pedido, 900) ?: return@launch
        val total = raiz.optInt("curtidas").coerceIn(0, 100_000)
        val quem = lista(raiz.optJSONArray("curtiram")).take(8).mapNotNull { perfilPorAutor(mundoId, it)?.usuario ?: it.removePrefix("@") }
        val cs = raiz.optJSONArray("comentarios") ?: JSONArray()
        val comentarios = (0 until minOf(cs.length(), 4)).mapNotNull { j ->
            val c = cs.optJSONObject(j) ?: return@mapNotNull null
            val t = c.optString("texto").trim().ifBlank { return@mapNotNull null }
            val a = perfilPorAutor(mundoId, c.optString("autor"))?.usuario ?: return@mapNotNull null
            a to t
        }
        // Chega aos poucos, como numa rede de verdade.
        val passos = 4
        for (i in 1..passos) {
            kotlinx.coroutines.delay(6_000L + random.nextInt(14_000))
            val hora = _estados.value[mundoId]?.hora.orEmpty()
            mexerMural(mundoId) { m ->
                m.copy(
                    posts = m.posts.map { p ->
                        if (p.id != post.id) return@map p
                        val novos = comentarios.filterIndexed { k, _ -> k % passos == i - 1 }.map { (a, t) -> ComentarioMural(novaId(), a, t, hora) }
                        p.copy(
                            curtidas = total * i / passos + (if (p.euCurti) 1 else 0),
                            curtiram = quem.take(quem.size * i / passos),
                            comentarios = p.comentarios + novos,
                        )
                    },
                )
            }
        }
    }
}

/** O usuário comenta. Às vezes o dono do post (ou quem foi citado) responde. */
fun MundoRepository.comentarNoMural(mundoId: String, postId: String, texto: String) {
    val t = texto.trim().ifBlank { return }
    val hora = _estados.value[mundoId]?.hora.orEmpty()
    mexerMural(mundoId) { m ->
        m.copy(posts = m.posts.map { if (it.id == postId) it.copy(comentarios = it.comentarios + ComentarioMural(novaId(), VOCE_MURAL, t, hora)) else it })
    }
    val post = mural(mundoId).posts.firstOrNull { it.id == postId } ?: return
    val responde = if (post.autor != VOCE_MURAL) post.autor
    else post.comentarios.lastOrNull { it.autor != VOCE_MURAL }?.autor ?: return
    if (random.nextInt(100) >= 75) return
    val perfil = perfilMural(mundoId, responde) ?: return
    val pedido = buildString {
        append("Você é @").append(perfil.usuario).append(" (").append(perfil.nome).append(") no Mural, a rede social deste mundo.")
        if (perfil.bio.isNotBlank()) append(" Bio: ").append(perfil.bio)
        perfil.pessoa.takeIf { it.isNotBlank() }?.let { p -> pessoa(mundoId, p)?.let { append("\nVocê na história:\n").append(dossie(it, curto = true)) } }
        append("\n\nPost de @").append(if (post.autor == VOCE_MURAL) usuarioDono(mundoId) else post.autor).append(": «").append(post.legenda).append("»")
        append("\nComentários:\n")
        (post.comentarios.takeLast(6)).forEach { c -> append("@").append(if (c.autor == VOCE_MURAL) usuarioDono(mundoId) else c.autor).append(": ").append(c.texto).append("\n") }
        append("\nResponda ao último comentário do usuário (@").append(usuarioDono(mundoId)).append(") como você responderia num ")
        append("comentário: curto, no seu jeito, coerente com a relação de vocês. Devolva SÓ um JSON: {\"texto\":\"\"} ")
        append("(texto vazio = você só curtiu e não respondeu). Português do Brasil.\n\n")
        append(contextoDoMural(mundoId))
    }
    scope.launch {
        kotlinx.coroutines.delay(5_000L + random.nextInt(15_000))
        val r = perguntarAoMural(pedido, 300)?.optString("texto")?.trim().orEmpty()
        if (r.isBlank()) return@launch
        val h = _estados.value[mundoId]?.hora.orEmpty()
        mexerMural(mundoId) { m ->
            m.copy(posts = m.posts.map { if (it.id == postId) it.copy(comentarios = it.comentarios + ComentarioMural(novaId(), perfil.usuario, r, h)) else it })
        }
    }
}

/** A imagem de um post só é gerada quando o usuário toca nela. */
fun MundoRepository.gerarFotoDoPost(mundoId: String, postId: String) {
    if (!podeGerarImagem()) return
    val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return
    val post = mural(mundoId).posts.firstOrNull { it.id == postId } ?: return
    if (post.arquivo.isNotBlank() && File(post.arquivo).exists()) return
    val k = "mural|$postId"
    if (k in _gerandoFotos.value) return
    val autor = perfilMural(mundoId, post.autor)
    val refs = mutableListOf<String>()
    val prompt = buildString {
        append("Foto realista postada numa rede social, tirada com celular: enquadramento de post, luz natural, ")
        append("sem texto, legenda, interface ou marca d'água. ")
        append("O que aparece: ").append(post.foto.ifBlank { post.legenda }).append(". ")
        if (post.local.isNotBlank()) append("Lugar: ").append(post.local).append(". ")
        if (post.hora.isNotBlank()) append("Momento: ").append(post.hora).append(". ")
        if (autor != null && autor.pessoa.isBlank() && autor.usuario != VOCE_MURAL && autor.bio.isNotBlank()) {
            append("Quem postou: ").append(autor.nome).append(" (").append(autor.bio).append("). ")
        }
        val quem = post.pessoas.ifEmpty { listOfNotNull(autor?.pessoa?.takeIf { it.isNotBlank() }) }
        if (quem.isNotEmpty()) {
            append("\nQuem aparece na foto:")
            quem.take(4).forEach { n ->
                val voce = ehVoce(n) || n == VOCE_NA_FOTO
                val nome = if (voce) celular(mundoId).aparencia.nomeDono.ifBlank { "o dono do celular" } else n
                append("\n- ").append(nome).append(": ")
                val estranho = if (voce) null else naoHumano(mundo, n)
                if (estranho != null) { append(estranho); return@forEach }
                val ap = if (voce) aparenciaDoUsuario(mundo) else aparenciaDe(mundo, n)
                if (ap.isNotBlank()) append(ap.take(300)).append(" ")
                val ref = retratoDe(mundoId, if (voce) celular(mundoId).aparencia.nomeDono.ifBlank { n } else n)
                    ?.takeIf { refs.size < 4 }?.let { dataUrl(it) }
                if (ref != null) {
                    refs += ref
                    append("O rosto é o da imagem de referência ${refs.size}: mantenha o mesmo rosto, cabelo e tom de pele.")
                }
            }
        }
    }
    _gerandoFotos.update { it + k }
    scope.launch {
        val caminho = gerarESalvar(prompt, "4:5", refs, "mural_$postId")
        _gerandoFotos.update { it - k }
        if (caminho != null) mexerMural(mundoId) { m -> m.copy(posts = m.posts.map { if (it.id == postId) it.copy(arquivo = caminho) else it }) }
    }
}

/** O que rolou no Mural e o narrador/a pessoa deve saber (pode comentar na cena). [quem] = só o que envolve essa pessoa. */
internal fun MundoRepository.muralParaContexto(mundoId: String, quem: String? = null): List<String> {
    val m = mural(mundoId)
    if (m.posts.isEmpty()) return emptyList()
    val n = narracoesAte(mundoId)
    val dono = usuarioDono(mundoId)
    fun nomeDe(u: String) = if (u == VOCE_MURAL) "o usuário (@$dono)" else perfilMural(mundoId, u)?.let { p -> p.pessoa.ifBlank { "@" + p.usuario } } ?: "@$u"
    fun envolve(p: PostMural): Boolean {
        if (quem == null) return true
        val perfil = m.perfis.firstOrNull { it.pessoa.isNotBlank() && mesmaPessoa(it.pessoa, quem) }?.usuario
        return p.autor == VOCE_MURAL || (perfil != null && (p.autor == perfil || p.comentarios.any { it.autor == perfil }))
    }
    return m.posts.filter { n - it.narracao <= 6 && envolve(it) }.filter { p ->
        p.autor == VOCE_MURAL || p.comentarios.any { it.autor == VOCE_MURAL } || p.euCurti ||
            m.perfis.firstOrNull { it.usuario == p.autor }?.pessoa?.isNotBlank() == true
    }.takeLast(5).map { p ->
        buildString {
            append(nomeDe(p.autor)).append(" postou")
            if (p.hora.isNotBlank()) append(" (").append(p.hora).append(")")
            append(": «").append(p.legenda.take(160)).append("»")
            if (p.foto.isNotBlank()) append(" [foto: ").append(p.foto.take(120)).append("]")
            if (p.euCurti && p.autor != VOCE_MURAL) append("; o usuário curtiu")
            val cs = p.comentarios.takeLast(4)
            if (cs.isNotEmpty()) append("; comentários: ").append(cs.joinToString(" / ") { nomeDe(it.autor) + ": «" + it.texto.take(100) + "»" })
        }
    }
}


/**
 * Rede social, grupos, buscas e lojas não recebem a cena inteira: só o que cada pessoa viu de verdade (estava lá),
 * o que já se espalhou e pra quem, e onde o usuário está (isso qualquer um na rua vê).
 */
internal fun MundoRepository.oQueCadaUmViu(mundoId: String, falas: List<Fala>): String = runCatching {
    val e = _estados.value[mundoId] ?: Estado()
    val (_, ouv) = testemunhas(mundoId, falas)
    val gente = _pessoas.value[mundoId].orEmpty().takeLast(8)
    buildString {
        e.presentes?.takeIf { it.isNotEmpty() }?.let { append("\nCom ele agora (quem passar vê): ").append(it.joinToString(", ")) }
        val vistas = gente.mapNotNull { p ->
            val i = falas.indices.lastOrNull { k -> ehNarracao(falas[k]) && Conhecimento.presenciou(ouv.getOrNull(k).orEmpty(), p.nome) }
                ?: return@mapNotNull null
            if (falas.size - i > 12) return@mapNotNull null
            val t = Conhecimento.vistoPor(Conhecimento.Trecho(Conhecimento.Tipo.NARRACAO, Sistema.semAvisos(semEstado(falas[i].texto))), p.nome)
            p.nome to t.takeLast(600)
        }
        if (vistas.isNotEmpty()) {
            append("\n\nO que cada pessoa da história VIU com os próprios olhos, por último (cada um só sabe o seu trecho):")
            vistas.forEach { (n, t) -> append("\n[").append(n).append(" viu]: ").append(t.replace("\n", " ")) }
        }
        val boatos = noticias.value[mundoId].orEmpty().takeLast(6).filter { it.sabem.isNotEmpty() }
        if (boatos.isNotEmpty()) {
            append("\n\nO que já se espalhou (só quem está listado sabe):")
            boatos.forEach { b -> append("\n- ").append(b.fato.take(200)).append(" — sabem: ").append(b.sabem.keys.joinToString(", ")) }
        }
    }
}.getOrDefault("")

private const val SIGILO_FORA_DA_CENA = "\n\nSIGILO: ninguém aqui tem acesso à história inteira. Gente de fora (perfis, lojas, páginas, colegas que " +
    "não estavam junto) só sabe o que é público: o que alguém postou, o que se vê na rua. Uma pessoa da história só fala " +
    "do usuário o que ELA viu no trecho dela acima ou o que está em «já se espalhou» com o nome dela. Planos, valores, " +
    "conversas a dois, apresentações e segredos do usuário NÃO aparecem em post, comentário, grupo nem busca. Na dúvida, não sabe."
