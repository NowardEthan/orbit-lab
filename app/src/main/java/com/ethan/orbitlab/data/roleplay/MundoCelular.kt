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
import com.ethan.orbitlab.data.roleplay.MundoRepository.Aparencia
import com.ethan.orbitlab.data.roleplay.MundoRepository.Celular
import com.ethan.orbitlab.data.roleplay.MundoRepository.Email
import com.ethan.orbitlab.data.roleplay.MundoRepository.Estado
import com.ethan.orbitlab.data.roleplay.MundoRepository.Foto
import com.ethan.orbitlab.data.roleplay.MundoRepository.MsgCel
import com.ethan.orbitlab.data.roleplay.MundoRepository.Mundo
import com.ethan.orbitlab.data.roleplay.MundoRepository.Mural
import com.ethan.orbitlab.data.roleplay.MundoRepository.Perfil


// Celular do jogo: fotos com IA, perfil, e-mail e as respostas de cada contato
// Parte do MundoRepository, como extensões: o estado continua no objeto.

internal fun MundoRepository.pastaFotos(): File? = arquivo?.parentFile?.let { File(it, "roleplay_fotos").apply { mkdirs() } }

internal fun MundoRepository.podeGerarImagem(): Boolean =
    PrefsRepository.roleplayModeloImagem.value.isNotBlank() && PrefsRepository.roleplayChaveOpenRouter().isNotBlank() &&
        PrefsRepository.roleplayImagensRestantes() > 0

internal fun MundoRepository.aparenciaDe(mundo: Mundo, nome: String): String {
    val primeiro = nome.substringBefore(' ')
    val p = RoleplayRepository.personagens.value.firstOrNull {
        it.id in mundo.elenco && it.nome.substringBefore(' ').equals(primeiro, ignoreCase = true)
    }
    val mem = _memorias.value[mundo.id]?.personagens.orEmpty().firstOrNull {
        primeiro.length >= 2 && Regex("(?i)(?<![\\p{L}])" + Regex.escape(primeiro) + "(?![\\p{L}])").containsMatchIn(it.substringBefore(" — "))
    }
    return listOfNotNull(p?.persona?.take(500), mem).joinToString(" ")
}

/** Aparência do usuário (pelo «quem é você» do mundo). */
internal fun MundoRepository.aparenciaDoUsuario(mundo: Mundo): String = mundo.voce.take(500)

/**
 * Se alguém não é gente (uma IA, um robô…), diz como aparece no mundo. Só conta quando o termo
 * está colado no nome («Luna, a IA do campus», «a IA Luna»), pra não confundir quem estuda IA.
 * Null = é uma pessoa.
 */
internal fun MundoRepository.naoHumano(mundo: Mundo, nome: String): String? {
    val primeiro = Regex.escape(nome.substringBefore(' '))
    val texto = listOf(aparenciaDe(mundo, nome), mundo.premissa, _fichas.value[mundo.id]?.texto.orEmpty()).joinToString("\n")
    val depois = Regex("(?i:\\b$primeiro\\b)[\\s,(:—–-]*(?i:que\\s+)?(?i:é|era|sendo|como)?\\s*(?i:uma|a|um|o)?\\s*$TERMO_NAO_HUMANO")
    val antes = Regex("$TERMO_NAO_HUMANO\\s*(?i:chamad[ao]|de nome)?\\s*(?i:\\b$primeiro\\b)")
    val m = depois.find(texto) ?: antes.find(texto) ?: return null
    val tipo = Regex(TERMO_NAO_HUMANO).find(m.value)?.value ?: "uma IA"
    val p = nome.substringBefore(' ')
    return "$p não é uma pessoa: é $tipo. Nunca mostre $p como um ser humano; mostre como existe no mundo " +
        "(por exemplo, a interface, o avatar ou o rosto digital numa tela de celular, computador ou painel, " +
        "ou o corpo de máquina, se for um robô)."
}

/** Arquivo do retrato de alguém (pra mostrar o rosto na cena e na lista), se já existe. */
fun MundoRepository.retrato(mundoId: String, nome: String): String? = retratoDe(mundoId, nome)

internal fun MundoRepository.retratoDe(mundoId: String, nome: String): String? {
    val primeiro = nome.substringBefore(' ')
    return celular(mundoId).retratos.entries.firstOrNull { it.key.substringBefore(' ').equals(primeiro, ignoreCase = true) }
        ?.value?.takeIf { File(it).exists() }
}

internal fun MundoRepository.dataUrl(caminho: String): String? = runCatching {
    val bytes = File(caminho).readBytes()
    "data:image/png;base64," + android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
}.getOrNull()

internal suspend fun MundoRepository.gerarESalvar(prompt: String, proporcao: String, referencias: List<String>, nome: String): String? {
    val pasta = pastaFotos() ?: return null
    val bytes = runCatching {
        kotlinx.coroutines.withTimeoutOrNull(90_000) {
            OpenRouterClient.gerarImagem(
                PrefsRepository.roleplayChaveOpenRouter(), PrefsRepository.roleplayModeloImagem.value, prompt, proporcao, referencias,
            )
        }
    }.getOrNull() ?: return null
    PrefsRepository.contarRoleplayImagem()
    val f = File(pasta, "$nome.img")
    return runCatching { f.writeBytes(bytes); f.absolutePath }.getOrNull()
}

internal fun MundoRepository.gerarImagemDaFoto(mundoId: String, foto: Foto) {
    if (!podeGerarImagem()) return
    val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return
    val e = _estados.value[mundoId] ?: Estado()
    val prompt = buildString {
        append("Foto realista tirada com a câmera de um celular: enquadramento casual, luz natural do ambiente, ")
        append("sem texto, legenda ou marca d'água. ")
        append("O que aparece: ").append(foto.descricao).append(". ")
        val lugar = foto.local.ifBlank { lugarCurto(e.local) }
        if (lugar.isNotBlank()) append("Lugar: ").append(lugar).append(". ")
        if (foto.hora.isNotBlank() || e.clima.isNotBlank()) append("Momento: ").append(listOf(foto.hora, e.clima).filter { it.isNotBlank() }.joinToString(", ")).append(". ")
        if (foto.deQuem.isNotBlank()) {
            append("Foi ").append(foto.deQuem).append(" que tirou. ")
            val ap = aparenciaDe(mundo, foto.deQuem)
            if (ap.isNotBlank()) append("Se ").append(foto.deQuem.substringBefore(' ')).append(" aparecer, é assim: ").append(ap.take(500)).append(" ")
        }
    }
    // Quem aparece: cada um com o rosto da foto de perfil (referência) e a aparência por escrito.
    val refs = mutableListOf<String>()
    val prompt2 = buildString {
        append(prompt)
        val quem = foto.pessoas.ifEmpty { listOfNotNull(foto.deQuem.takeIf { it.isNotBlank() }) }
        if (quem.isNotEmpty()) {
            append("\nQuem aparece na foto, e só essas pessoas em destaque:")
            quem.forEach { n ->
                val voce = n == VOCE_NA_FOTO
                val nome = if (voce) celular(mundoId).aparencia.nomeDono.ifBlank { "o dono do celular" } else n
                append("\n- ").append(nome).append(if (voce) " (o dono do celular)" else "").append(": ")
                val estranho = if (voce) null else naoHumano(mundo, n)
                if (estranho != null) {
                    append(estranho)
                } else {
                    val ap = if (voce) aparenciaDoUsuario(mundo) else aparenciaDe(mundo, n)
                    if (ap.isNotBlank()) append(ap.take(350)).append(" ")
                    val ref = retratoDe(mundoId, if (voce) celular(mundoId).aparencia.nomeDono.ifBlank { n } else n)
                        ?.takeIf { refs.size < 4 }?.let { dataUrl(it) }
                    if (ref != null) {
                        refs += ref
                        append("O rosto é o da imagem de referência ${refs.size}: mantenha exatamente o mesmo rosto, cabelo e tom de pele.")
                    }
                }
            }
        }
    }
    _gerandoFotos.update { it + foto.id }
    scope.launch {
        val caminho = gerarESalvar(prompt2, "3:4", refs, foto.id)
        _gerandoFotos.update { it - foto.id }
        if (caminho != null) {
            _celulares.update { m ->
                val c = m[mundoId] ?: return@update m
                m + (mundoId to c.copy(fotos = c.fotos.map { if (it.id == foto.id) it.copy(arquivo = caminho) else it }))
            }
            gravar()
        }
    }
}

/** Gera de novo a imagem de uma foto que ficou só na descrição. */
fun MundoRepository.gerarImagemDeNovo(mundoId: String, fotoId: String) {
    celular(mundoId).fotos.firstOrNull { it.id == fotoId }?.let { gerarImagemDaFoto(mundoId, it) }
}

/** Foto de perfil de alguém: vira o rosto de referência das fotos que a pessoa mandar. */
fun MundoRepository.gerarRetrato(mundoId: String, nome: String) {
    if (!podeGerarImagem()) return
    val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return
    val k = "retrato|$nome"
    if (k in _gerandoFotos.value) return
    val dono = celular(mundoId).aparencia.nomeDono
    val ehVoce = dono.isNotBlank() && mesmaPessoa(dono, nome)
    val ap = (if (ehVoce) aparenciaDoUsuario(mundo) else aparenciaDe(mundo, nome)).ifBlank { perfil(mundoId, nome).sobre }
    val estranho = if (ehVoce) null else naoHumano(mundo, nome)
    val prompt = if (estranho != null) {
        "Imagem de perfil de $nome, sem texto. $estranho " + ap.take(500) + " Contexto do mundo: " + mundo.premissa.take(300)
    } else {
        "Foto de perfil realista, estilo selfie de rede social, rosto bem visível, luz natural, fundo simples e " +
            "desfocado, sem texto. A pessoa: $nome. " + ap.take(700) +
            " Contexto do mundo: " + mundo.premissa.take(300)
    }
    _gerandoFotos.update { it + k }
    scope.launch {
        val caminho = gerarESalvar(prompt, "1:1", emptyList(), "retrato_" + novaId())
        _gerandoFotos.update { it - k }
        if (caminho != null) {
            _celulares.update { m ->
                val c = m[mundoId] ?: Celular()
                c.retratos[nome]?.let { velho -> runCatching { File(velho).delete() } }
                m + (mundoId to c.copy(retratos = c.retratos + (nome to caminho)))
            }
            gravar()
        }
    }
}

fun MundoRepository.mandarFoto(mundoId: String, contato: String, foto: Foto) {
    registrarMsg(mundoId, contato, MsgCel(true, "📷 Foto: ${foto.descricao}", _estados.value[mundoId]?.hora.orEmpty(), fotoId = foto.id), naoLida = false)
    gravar()
    responderPeloCelular(mundoId, contato)
}

fun MundoRepository.salvarAparencia(mundoId: String, a: Aparencia) {
    _celulares.update { m -> m + (mundoId to celular(mundoId).copy(aparencia = a)) }
    gravar()
}

/** O que o jogo sabe de uma pessoa, pra tela de perfil. */
fun MundoRepository.perfil(mundoId: String, nome: String): Perfil {
    val mundo = _mundos.value.firstOrNull { it.id == mundoId }
    val primeiro = nome.split(' ').first()
    // Palavra inteira: «sem» não pode achar «sem rascunho» na ficha de outra pessoa.
    val ehEla = Regex("(?i)(?<![\\p{L}])" + Regex.escape(primeiro) + "(?![\\p{L}])")
    val nomeOk = nomeDeContatoValido(nome) && primeiro.length >= 2
    val p = RoleplayRepository.personagens.value.firstOrNull {
        mundo != null && it.id in mundo.elenco && it.nome.split(' ').first().equals(primeiro, ignoreCase = true)
    }
    val mem = _memorias.value[mundoId]
    val linha = mem?.personagens.orEmpty().firstOrNull { nomeOk && ehEla.containsMatchIn(it.substringBefore(" — ")) }
    val rel = _estados.value[mundoId]?.relacoes.orEmpty().firstOrNull { nomeOk && ehEla.containsMatchIn(it) }
    val m = rel?.let { Regex("^(.+?)\\s*[:—–-]?\\s*(\\d{1,3})\\b\\s*[:—–-]?\\s*(.*)$").find(it.trim()) }
    val sobre = linha?.substringAfter(" — ", linha)?.trim()
        ?: p?.persona?.let { RoleplayRepository.primeiraFrase(it) ?: it.take(240) }.orEmpty()
    val d = if (nomeOk) pessoa(mundoId, nome) else null
    val fatos = ((d?.fatos.orEmpty().reversed()) + fatosDe(mundoId, nome) + mem?.fatos.orEmpty().filter { nomeOk && ehEla.containsMatchIn(it) })
        .distinctBy { it.lowercase() }.take(12)
    return Perfil(
        nome, d?.quem?.ifBlank { null } ?: sobre, m?.groupValues?.get(2)?.toIntOrNull(),
        d?.relacao?.ifBlank { null } ?: m?.groupValues?.get(3)?.trim().orEmpty(), fatos,
    )
}

fun MundoRepository.enviarEmail(mundoId: String, para: String, assunto: String, corpo: String) {
    if (para.isBlank() || corpo.isBlank()) return
    val email = Email(novaId(), true, para.trim(), assunto.trim().ifBlank { "(sem assunto)" }, corpo.trim(), _estados.value[mundoId]?.hora.orEmpty())
    _celulares.update { m -> m + (mundoId to celular(mundoId).let { it.copy(emails = it.emails + email) }) }
    gravar()
    responderEmail(mundoId, email)
}

fun MundoRepository.marcarEmailLido(mundoId: String, emailId: String) {
    val c = celular(mundoId)
    if (c.emails.none { it.id == emailId && !it.lido }) return
    _celulares.update { it + (mundoId to c.copy(emails = c.emails.map { e -> if (e.id == emailId) e.copy(lido = true) else e })) }
    gravar()
}

fun MundoRepository.salvarNotas(mundoId: String, texto: String) {
    val c = celular(mundoId)
    if (c.notas == texto) return
    _celulares.update { it + (mundoId to c.copy(notas = texto)) }
    gravar()
}

internal fun MundoRepository.fatosDe(mundoId: String, contato: String): List<String> {
    val primeiro = contato.substringBefore(' ')
    return celular(mundoId).fatosContato.entries
        .filter { it.key.substringBefore(' ').equals(primeiro, ignoreCase = true) }
        .flatMap { it.value }
}

/** Guarda o que a pessoa estabeleceu na conversa ([lembrar: …]); a versão nova de algo substitui a antiga. */
internal fun MundoRepository.lembrarFato(mundoId: String, contato: String, fato: String) {
    val f = fato.trim().trimEnd('.').take(200).ifBlank { return }
    mexerPessoa(mundoId, contato) { p -> if (p.fatos.any { it.equals(f, ignoreCase = true) }) p else p.copy(fatos = (p.fatos + f).takeLast(40)) }
    gravarPessoas()
    val c = celular(mundoId)
    val chave = c.fatosContato.keys.firstOrNull { it.equals(contato, ignoreCase = true) } ?: contato
    val antes = c.fatosContato[chave].orEmpty()
    val palavras = f.lowercase().split(' ').filter { it.length > 4 }.toSet()
    // Se o fato novo fala quase da mesma coisa que um antigo, é atualização: tira o antigo.
    val semVelho = antes.filterNot { velho ->
        velho.equals(f, ignoreCase = true) ||
            (palavras.size >= 2 && velho.lowercase().split(' ').count { it.length > 4 && it in palavras } >= (palavras.size * 0.6).toInt().coerceAtLeast(2))
    }
    _celulares.update { it + (mundoId to c.copy(fatosContato = c.fatosContato + (chave to (semVelho + f).takeLast(20)))) }
}

/** Quem é essa pessoa, pelo que o mundo sabe dela. */
internal fun MundoRepository.quemE(mundo: Mundo, contato: String, sabe: Set<Long>? = null): String {
    val biblioteca = RoleplayRepository.personagens.value
    val p = biblioteca.firstOrNull { it.id in mundo.elenco && it.nome.split(' ').first().equals(contato.split(' ').first(), ignoreCase = true) }
    val mem = _memorias.value[mundo.id]?.personagens.orEmpty().firstOrNull { it.contains(contato.split(' ').first(), ignoreCase = true) }
    val rel = _estados.value[mundo.id]?.relacoes.orEmpty().firstOrNull { it.contains(contato.split(' ').first(), ignoreCase = true) }
    val doss = pessoa(mundo.id, contato)?.let { d -> if (sabe == null) d else d.copy(fatos = semValoresQueNaoSabe(d.fatos, sabe)) }
    return buildString {
        if (doss != null) append("Seu dossiê (é a verdade sobre você nesta história):\n").append(dossie(doss)).append("\n\n")
        if (p != null && p.persona.isNotBlank()) append(p.persona.take(1500))
        if (mem != null && (sabe == null || semValoresQueNaoSabe(listOf(mem), sabe).isNotEmpty())) append("\nO que se sabe: ").append(mem)
        if (rel != null) append("\nComo está com o usuário (0-100): ").append(rel)
        if (isBlank()) append("Alguém do mundo abaixo. Deduza quem é pelo contexto e seja coerente com isso.")
    }
}

/**
 * A pessoa está na mesma cena que o usuário agora? (Aparece na última narração ou num gesto depois dela.)
 * Aí a mensagem vira papo escondido: ela lê ali do lado e reage com o corpo também.
 */
fun MundoRepository.pertoDeVoce(mundoId: String, contato: String): Boolean {
    val primeiro = contato.trim().substringBefore(' ').ifBlank { return false }
    val re = Regex("\\b" + Regex.escape(primeiro) + "\\b", RegexOption.IGNORE_CASE)
    // O narrador marca quem está com o usuário: essa lista manda (nada de adivinhar pelo texto).
    _estados.value[mundoId]?.presentes?.let { lista ->
        return lista.any { it.trim().substringBefore(' ').equals(primeiro, ignoreCase = true) }
    }
    val falas = _sessoes.value[mundoId].orEmpty()
    val iUlt = falas.indexOfLast { ehNarracao(it) }
    if (iUlt < 0) return false
    // Mensagem de celular citada na narração não põe ninguém do lado.
    val ult = semEstado(falas[iUlt].texto).lines().filterNot { it.trimStart().startsWith("📱") }.joinToString("\n")
    // Saiu de cena no fim da narração? («Isabella vai embora», «se despede»)
    val fim = ult.takeLast(400)
    val saiu = re.containsMatchIn(fim) && Regex("(vai embora|foi embora|se despede|sai da sala|saiu|se afasta|desaparece)", RegexOption.IGNORE_CASE).containsMatchIn(fim)
    return !saiu && (re.containsMatchIn(ult) || falas.drop(iUlt + 1).any { it.falanteId == GESTO && re.containsMatchIn(it.texto) })
}

/** Nome do contato (como está no celular) a partir do primeiro nome; senão o próprio nome. */
fun MundoRepository.contatoPorNome(mundoId: String, primeiro: String): String {
    val c = celular(mundoId)
    return (c.conversas.keys + c.contatos).firstOrNull { it.substringBefore(' ').equals(primeiro, ignoreCase = true) } ?: primeiro
}

/** Narração de verdade: não é fala sua, nem gesto, nem registro de mensagem de celular. */
fun MundoRepository.ehNarracao(f: Fala): Boolean = !f.doUsuario && f.falanteId != GESTO && f.falanteId != CELULAR

/** Uma linha da fala [CELULAR]: «📱 [hora] Você → Isabella: texto». */
internal fun MundoRepository.linhaCelular(contato: String, deMim: Boolean, texto: String, hora: String): String =
    "📱 " + (if (hora.isNotBlank()) "[$hora] " else "") +
        (if (deMim) "Você → $contato" else "$contato → você") + ": " +
        texto.replace('\n', ' ').trim().take(400)

/** Lê uma linha de [linhaCelular]: (contato, foi você que mandou, texto). */
fun MundoRepository.lerLinhaCelular(linha: String): Triple<String, Boolean, String>? {
    val m = LINHA_CELULAR.find(linha.trim()) ?: return null
    val de = m.groupValues[1].trim()
    val minha = de.equals("Você", ignoreCase = true)
    return Triple(if (minha) m.groupValues[2].trim() else de, minha, m.groupValues[3].trim())
}

/** Rótulo de uma fala no texto que vai pros modelos de memória. */
internal fun MundoRepository.rotulo(f: Fala): String = when {
    f.doUsuario -> "[Usuário]: "
    f.falanteId == CELULAR -> "[Celular]: "
    else -> "[Narrador]: "
}

/**
 * O que uma pessoa do celular precisa saber da história pra responder: a última cena em que ela
 * ESTAVA (com o que o usuário disse e fez logo antes e depois) e, do fim da história, só o que ela
 * presenciou. Ser citada não é estar lá: o que o usuário falou dela pra outra pessoa, longe dela,
 * ela não sabe. Entram as falas do usuário, não só a narração. Mensagens de celular ficam de fora
 * (cada conversa é privada; a dela já vai como histórico). Devolve o texto e a primeira fala usada.
 */
internal fun MundoRepository.trechoParaContato(falas: List<Fala>, contato: String, orcamento: Int = 5000): Pair<String, Int> {
    val primeiro = contato.trim().substringBefore(' ')
    if (falas.isEmpty() || primeiro.isBlank()) return "" to falas.size
    val nomeRe = Regex("\\b" + Regex.escape(primeiro) + "\\b", RegexOption.IGNORE_CASE)
    val ouv = Conhecimento.ouvintes(trechos(falas), listOf(contato))
    fun estava(i: Int) = Conhecimento.presenciou(ouv.getOrNull(i).orEmpty(), contato)
    val iPresenca = falas.indices.lastOrNull { ehNarracao(falas[it]) && estava(it) } ?: -1
    val indices = sortedSetOf<Int>()
    if (iPresenca >= 0) ((iPresenca - 1)..(iPresenca + 1)).filter { it in falas.indices }.forEach { indices += it }
    ((falas.size - 4).coerceAtLeast(0) until falas.size).filter { estava(it) }.forEach { indices += it }
    fun texto(i: Int): String? {
        val f = falas[i]
        val t = when {
            f.falanteId == CELULAR -> return null
            f.doUsuario -> "[O usuário]: " + f.texto.trim().take(800)
            else -> {
                val n = MSG_NA_NARRACAO.replace(Sistema.semAvisos(semEstado(f.texto)), "").trim()
                if (n.length <= 1800) n else {
                    // Narração longa: o pedaço em volta dela, se ela aparece; senão o fim.
                    val k = nomeRe.find(n)?.range?.first
                    if (k == null) n.takeLast(1800) else n.substring((k - 600).coerceAtLeast(0), (k + 1200).coerceAtMost(n.length))
                }
            }
        }
        return t.takeIf { it.isNotBlank() }
    }
    // Do mais novo pro mais velho, até o orçamento: o agora sempre entra.
    val escolhidos = ArrayList<Pair<Int, String>>()
    var total = 0
    for (i in indices.toList().asReversed()) {
        val t = texto(i) ?: continue
        if (total + t.length > orcamento && escolhidos.isNotEmpty()) break
        total += t.length
        escolhidos += i to t
    }
    escolhidos.reverse()
    if (escolhidos.isEmpty()) return "" to falas.size
    val saida = StringBuilder()
    escolhidos.forEachIndexed { k, (i, t) ->
        if (k > 0) saida.append(if (i - escolhidos[k - 1].first > 1) "\n\n[…mais tarde…]\n\n" else "\n\n")
        saida.append(t)
    }
    return saida.toString() to escolhidos.first().first
}

internal fun MundoRepository.contextoDoContato(mundo: Mundo, contato: String, email: Boolean, lembra: String = ""): String {
    val e = _estados.value[mundo.id] ?: Estado()
    val falasMundo = _sessoes.value[mundo.id].orEmpty()
    val narracoes = falasMundo.filter { ehNarracao(it) }
    // A última cena com ela e o fim da história, com o que o usuário disse e fez (não só o narrador).
    val (recentes, inicioRecentes) = trechoParaContato(falasMundo, contato)
    val primeiro = contato.substringBefore(' ')
    val nomeRe = Regex("\\b" + Regex.escape(primeiro) + "\\b", RegexOption.IGNORE_CASE)
    // Cenas mais antigas em que essa pessoa apareceu de verdade (as recentes já vão inteiras abaixo).
    val (trs, ouv) = testemunhas(mundo.id, falasMundo)
    val cenas = falasMundo.take(inicioRecentes).withIndex()
        .filter { (i, f) -> ehNarracao(f) && Conhecimento.presenciou(ouv.getOrNull(i).orEmpty(), contato) }.takeLast(3)
        .joinToString("\n…\n") { (_, f) ->
            val t = Conhecimento.vistoPor(Conhecimento.Trecho(Conhecimento.Tipo.NARRACAO, Sistema.semAvisos(semEstado(f.texto))), contato)
            val i = nomeRe.find(t)?.range?.first ?: 0
            t.substring((i - 350).coerceAtLeast(0), (i + 550).coerceAtMost(t.length))
        }
    val historico = celular(mundo.id).conversas.entries.firstOrNull { it.key.equals(contato, ignoreCase = true) }?.value.orEmpty()
    val primeiraVez = historico.none { !it.deMim }
    // O que ela tem como saber de valores: o que viu, ouviu e trocou com o usuário. Fato da memória que só CITA
    // o nome dela (ex.: quanto o usuário vai doar pra ela, dito a outra pessoa) sai se tem valor que ela não ouviu.
    val sabe = Conhecimento.valoresQueSabe(trs, ouv, contato, extrasDe(mundo.id, contato))
    val fatos = fatosDe(mundo.id, contato) +
        semValoresQueNaoSabe(_memorias.value[mundo.id]?.fatos.orEmpty().filter { Conhecimento.cita(it, contato) }, sabe).take(6)
    return buildString {
        append("Você é ").append(contato).append(", ")
        append(
            when {
                !mundo.temCelular -> "escrevendo uma carta ou bilhete pro usuário. É a época da premissa: não existe " +
                    "celular, e-mail nem foto. Escreva como se escreve à mão nessa época (saudação, o assunto, despedida), " +
                    "curto, no seu jeito, em português claro de hoje. Dinheiro na moeda da época (${moedaDaEpoca(mundo)})."
                email -> "respondendo um e-mail do usuário."
                else -> "trocando mensagens de celular com o usuário."
            },
        )
        append("\n\nQuem você é:\n").append(quemE(mundo, contato, sabe))
        if (mundo.temCelular && !email) {
            append("\n\nSeu jeito de digitar (mantenha sempre, é o que te diferencia dos outros contatos): ")
            append(PapoRegras.jeitoDeDigitar(contato))
            append(" Se o jeito de falar na ficha disser outra coisa, a ficha vale.")
        }
        // Mesma pessoa da história: o que a ficha fixa diz dela e como ela fala nas cenas.
        _fichas.value[mundo.id]?.texto?.lines()?.filter { nomeRe.containsMatchIn(it) }?.take(4)?.let { linhas ->
            if (linhas.isNotEmpty()) append("\n\nFicha fixa (vale sempre):\n").append(linhas.joinToString("\n"))
        }
        _fichas.value[mundo.id]?.texto?.lines()?.firstOrNull { it.trim().startsWith("JOGADOR", ignoreCase = true) }?.let {
            append("\nO usuário: ").append(it.substringAfter(':').trim())
        }
        val falasNaCena = narracoes.flatMap { f ->
            Regex("\\*\\*" + Regex.escape(primeiro) + "[^*\\n]{0,30}:\\*\\*\\s*(.+)", RegexOption.IGNORE_CASE)
                .findAll(semEstado(f.texto)).map { it.groupValues[1].trim().take(220) }.toList()
        }.takeLast(6)
        if (falasNaCena.isNotEmpty()) {
            append("\n\nComo você fala e age na história (é você mesmo; mantenha o mesmo jeito, humor e vocabulário):")
            falasNaCena.forEach { append("\n- ").append(it) }
        }
        if (cenas.isNotBlank()) append("\n\nCenas da história em que você apareceu (aconteceram assim; não contradiga):\n").append(cenas)
        val gruposJuntos = Cidade.de(mundo.id).grupos.filter { g -> g.membros.any { it.substringBefore(' ').equals(primeiro, ignoreCase = true) } }
        if (!email && mundo.temCelular && gruposJuntos.isNotEmpty()) {
            append("\n\nGRUPOS em que você e o usuário estão (o que foi dito LÁ, na frente de todo mundo):")
            gruposJuntos.take(3).forEach { g ->
                append("\n- «").append(g.nome).append("»: ")
                append(g.msgs.takeLast(5).joinToString(" / ") { (it.autor.ifBlank { "usuário" }) + ": " + it.texto.take(90) })
            }
            append("\nESTA conversa é PRIVADA, só você e o usuário. Não responda aqui o que foi dito no grupo como se estivesse ")
            append("no grupo (nada de falar com a turma, marcar outras pessoas ou continuar o papo coletivo). Se quiser comentar ")
            append("algo do grupo, fale como conversa particular («vi o que você mandou no grupo…»).")
        }
        if (lembra.isNotBlank()) {
            append("\n\nO que você lembra e tem a ver com esta conversa (você viveu ou ficou sabendo; o resto você NÃO sabe):\n")
            append(lembra)
        }
        noticiasDe(mundo.id, contato).takeIf { it.isNotEmpty() }?.let { sabe ->
            append("\n\nAcontecimentos que você sabe (e como soube). De outros acontecimentos com o usuário que não ")
            append("estão aqui nem nas cenas acima, você NÃO sabe:")
            sabe.takeLast(6).forEach { (n, como) -> append("\n- ").append(n.fato).append(" (").append(como).append(")") }
        }
        muralParaContexto(mundo.id, contato).takeIf { it.isNotEmpty() }?.let { l ->
            append("\n\nNo Mural (a rede social), o que você viu ou fez (pode comentar se fizer sentido):")
            l.forEach { append("\n- ").append(it) }
        }
        if (fatos.isNotEmpty()) {
            append("\n\nO que já ficou estabelecido (é verdade nesta história; não contradiga, só mude se algo na ")
            append("história der motivo):")
            fatos.forEach { append("\n- ").append(it) }
        }
        if (!email && primeiraVez) {
            append("\n\nIMPORTANTE: esta é a PRIMEIRA vez que vocês trocam mensagens. Não existe conversa anterior ")
            append("entre vocês. Aja de acordo com o que aconteceu de fato nas cenas: se mal se conhecem, seja como ")
            append("alguém que mal conhece (pode estranhar, perguntar quem é, ser mais formal). Nunca finja ")
            append("intimidade, apelidos, piadas internas ou papos antigos que não aconteceram.")
        }
        append("\n\nO mundo: ").append(mundo.titulo).append("\n").append(mundo.premissa.take(1500))
        if (mundo.voce.isNotBlank()) append("\n\nQuem é o usuário: ").append(mundo.voce.take(500))
        if (e.hora.isNotBlank()) append("\n\nAgora na história: ").append(e.hora)
        append(MundoVivo.paraContato(mundo.id, contato, dia(e.hora), minutos(e.hora)))
        if (!email && !pertoDeVoce(mundo.id, contato)) {
            append("\n\nVOCÊS NÃO ESTÃO NO MESMO LUGAR. ")
            if (e.local.isNotBlank()) append("O usuário está agora em: ").append(e.local).append(". ")
            append("Você está ").append(MundoVivo.ondeEsta(mundo.id, contato, dia(e.hora), minutos(e.hora)) ?: "em outro lugar, cuidando da sua vida")
            append(". Lugares e encontros de dias atrás já passaram: não diga que está com ele nem num lugar de uma cena antiga.")
        }
        if (!email && pertoDeVoce(mundo.id, contato)) {
            append("\n\nAGORA VOCÊS ESTÃO NO MESMO LUGAR")
            if (e.local.isNotBlank()) append(" (").append(e.local).append(")")
            append(". O usuário está aí do seu lado e escolheu mandar mensagem em vez de falar em voz alta: é um papo ")
            append("discreto, escondido de quem está em volta. Você sabe que ele está te vendo. Responda por mensagem ")
            append("(pode ser cúmplice, provocar, mandar ele prestar atenção, rir da situação), e diga o que você faz com o ")
            append("corpo, numa linha só: [gesto: o que os outros veriam você fazer, em terceira pessoa, presente, sem o seu ")
            append("nome no começo, ex.: «pega o celular por baixo da mesa, lê e segura o riso, sem olhar pra você»]. ")
            append("Às vezes o gesto basta (um olhar, um chute de leve no pé, um bilhete), sem mensagem nenhuma. ")
            append("Se fizer mais sentido falar baixinho em vez de digitar, use o gesto pra isso (ex.: «se inclina e cochicha: …»).")
            append(" Tudo o que você FALA em voz alta pra quem está ali (cumprimentar quem chegou, pedir comida, ")
            append("brincar com a mesa) é cena, não mensagem: vai dentro do gesto (ex.: «chega na mesa e diz: ai, que bom ver ")
            append("vocês»). Nas linhas de mensagem, só o que você digitaria no celular escondido. Se agora faz mais sentido ")
            append("falar pessoalmente do que digitar, responda só com o gesto.")
        }
        if (recentes.isNotBlank()) {
            append("\n\nO que aconteceu na história, em ordem, até agora. «[O usuário]» é o que ele disse e fez na cena. ")
            append("Se você aparece num trecho, você estava lá: lembra do que viu e ouviu e pode falar disso com naturalidade ")
            append("(quando ele fala «o que rolou agora há pouco», é disso). Do que aconteceu longe de você, você não sabe, a não ser que ")
            append("tenham te contado:\n").append(recentes)
        }
        if (mundo.adulto) append("\n").append(REGRA_ADULTO)
        append("\n\nComo escrever:")
        if (email) {
            append("\n- Escreva só o corpo do e-mail de resposta, no tom de quem você é (professor e trabalho: ")
            append("formal e direto; amigo: solto). Saudação e assinatura curtas. Até 120 palavras.")
        } else {
            append("\n- Como gente escreve no celular: curto, natural, no seu jeito de falar. De 1 a 3 mensagens, ")
            append("uma por linha. Gírias e abreviações se forem do seu jeito; emoji só se combinar com você.")
            append("\n- Nada de narração, aspas, ações entre asteriscos (nem *pausa*, *ri*) ou seu nome antes da mensagem. ")
            append("O «(respondendo à mensagem…)» na conversa é só o app mostrando a citação: nunca escreva isso.")
            append("\n- Se estiver ocupado(a), sem vontade, ou se for algo que você deixaria no vácuo, responda só [visualizou].")
            append("\n- Se o usuário mandou um Pix (💸) ou uma foto (📷), reaja de forma natural.")
            append("\n- Se fizer sentido mandar uma foto, escreva numa linha só: [foto: o que aparece nela].")
            append("\n- Você pode reagir à última mensagem do usuário com um emoji, numa linha só: [reage: 😂] ")
            append("(use ❤️ 😂 😮 😢 👍 🙏 🔥 ou 😡). Às vezes a reação basta, sem texto; às vezes vem junto com a resposta.")
            append("\n- Pra responder uma mensagem específica (útil quando o usuário mandou várias), comece a linha com ")
            append("[re: algumas palavras exatas daquela mensagem] e depois o texto. Use isso de vez em quando, não sempre.")
            append("\n- Se o usuário respondeu uma mensagem específica ou reagiu a algo, leve isso em conta.")
            append("\n- NUNCA repita nem reformule mensagens que você já mandou (estão no histórico). Responda só ao que ")
            append("é novo e siga a conversa pra frente.")
            append("\n- Continuidade: não invente um passado de vocês que não está acima. Pode criar coisas novas ")
            append("(um plano, um detalhe da sua vida, um lugar, um horário), e aí elas viram verdade: registre cada ")
            append("uma numa linha só, no fim: [lembrar: o fato, curto e concreto]. Se algo já estabelecido mudar, ")
            append("registre a versão nova. Essas linhas não aparecem pro usuário.")
            append("\n- Se vocês combinarem de se encontrar ou fazer algo com dia e hora, registre também numa linha só: ")
            append("[combinado: dia da semana e hora — o quê e onde] (ex.: [combinado: sábado 15:00 — café com Lívia no Bean]).")
        }
        append("\n- As mensagens entre vocês são EXATAMENTE as do histórico desta conversa, todas mandadas pelo próprio ")
        append("usuário. Nunca suspeite de impostor, celular clonado ou «alguém fingindo ser ele»; se algo parecer não bater, ")
        append("é só confusão normal: pergunte de boa.")
        append("\n- Português do Brasil, sem palavras em inglês soltas.")
    }
}

/**
 * Mensagem do contato que cita um valor dito longe dele (o usuário contou pra outra pessoa): a linha sai.
 * Se só sobrava ela, fica (melhor do que sumir a resposta) e o deslize é anotado na conferência.
 */
internal fun MundoRepository.semValoresVazados(mundoId: String, contato: String, linhas: List<String>): List<String> = runCatching {
    if (linhas.none { Conhecimento.valoresGrandes(it).isNotEmpty() }) return@runCatching linhas
    val (trs, ouv) = testemunhas(mundoId, _sessoes.value[mundoId].orEmpty())
    val sabe = Conhecimento.valoresQueSabe(trs, ouv, contato, extrasDe(mundoId, contato))
    val naHistoria = trs.flatMap { t -> Conhecimento.valores(t.texto).map { it.centavos } }.toSet()
    fun vaza(l: String) = Conhecimento.valoresGrandes(l).filter { it.centavos in naHistoria && it.centavos !in sabe }
    val ruins = linhas.filter { vaza(it).isNotEmpty() }
    if (ruins.isEmpty()) return@runCatching linhas
    ruins.forEach { l ->
        FichaDoTurno.registrar(mundoId, "vazamento", "$contato ia mandar ${vaza(l).joinToString { it.texto }} no celular sem ter como saber")
    }
    linhas.filterNot { it in ruins }.ifEmpty { linhas }
}.getOrDefault(linhas)

internal fun MundoRepository.anotarSemResposta(k: String, motivo: String?) {
    _semResposta.update { if (motivo == null) it - k else it + (k to motivo) }
    if (motivo != null) android.util.Log.w("OrbitMundo", "Sem resposta no celular ($k): $motivo")
}

/** Pede de novo a resposta da pessoa pra última mensagem (depois de um erro ou de um vácuo). */
fun MundoRepository.tentarDeNovo(mundoId: String, contato: String) {
    anotarSemResposta("$mundoId|$contato", null)
    responderPeloCelular(mundoId, contato, deNovoAgora = true)
}
/** Texto pra comparar repetição: minúsculo, sem pontuação nem emoji. */
internal fun MundoRepository.praComparar(t: String): String =
    t.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()

internal fun MundoRepository.repetida(nova: String, antigas: List<String>): Boolean {
    val a = praComparar(nova)
    if (a.isBlank()) return false
    val pa = a.split(' ').toSet()
    return antigas.any { velha ->
        val b = praComparar(velha)
        if (a == b) return@any true
        val pb = b.split(' ').toSet()
        pa.size >= 4 && pb.size >= 4 && (pa intersect pb).size.toDouble() / (pa union pb).size >= 0.75
    }
}

internal fun MundoRepository.responderPeloCelular(
    mundoId: String,
    contato: String,
    iniciativa: Boolean = false,
    deNovoAgora: Boolean = false,
    /** Compromisso com essa pessoa que passou da hora sem o usuário aparecer. */
    furou: String? = null,
    /** O que acabou de acontecer na rotina da pessoa (ex.: saiu da aula), pra iniciativa ter motivo. */
    momento: String? = null,
) {
    val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return
    val chave = PrefsRepository.roleplayChave()
    val modelo = PrefsRepository.roleplayModelo.value
    val k = "$mundoId|$contato"
    if (chave.isBlank() || modelo.isBlank()) {
        if (!iniciativa) anotarSemResposta(k, "falta a chave do OpenRouter ou o modelo em Configurar")
        return
    }
    if (!iniciativa) anotarSemResposta(k, null)
    // Época sem celular: a carta viaja. A resposta só sai quando o tempo da viagem passar no relógio do jogo.
    if (!mundo.temCelular && !iniciativa && !deNovoAgora && furou == null) {
        val atraso = 1440 * (1 + random.nextInt(2)) + random.nextInt(600)
        MundoVivo.enviarCarta(mundoId, contato, agoraAbsoluto(mundoId), atraso)
        _aviso.value = "Carta enviada pra $contato. A resposta leva uns dias."
        return
    }
    // Presença: ocupada (aula, trabalho) ou dormindo, a pessoa só responde quando sair dali, no relógio do jogo.
    if (!iniciativa && !deNovoAgora && furou == null && !pertoDeVoce(mundoId, contato)) {
        val hora = _estados.value[mundoId]?.hora.orEmpty()
        val agora = agoraAbsoluto(mundoId)
        val pendente = MundoVivo.respostaPendente(mundoId, contato)
        if (pendente != null && pendente.chegaEm > agora) return
        val min = minutos(hora)
        val p = MundoVivo.presenca(mundoId, contato, dia(hora), min)
        val atraso = if (min == null) 0 else MundoVivo.atrasoDaResposta(p, min, random.nextInt(100))
        if (atraso >= 5) {
            val chega = agora + atraso
            val nome = contato.substringBefore(' ')
            MundoVivo.agendarResposta(mundoId, contato, chega, "$nome: ${p.rotulo}")
            return
        }
        MundoVivo.cancelarResposta(mundoId, contato)
    }
    // Uma resposta por vez: se já está respondendo, só anota que tem mensagem nova.
    val ocupado = synchronized(respondendoAgora) {
        if (k in respondendoAgora) { if (!iniciativa) deNovo += k; true } else { respondendoAgora += k; false }
    }
    if (ocupado) return
    scope.launch {
        try {
        kotlinx.coroutines.delay(1200L + random.nextInt(2500))
        if (!iniciativa) esperarUsuarioTerminar(k)
    val historico = celular(mundoId).conversas[contato].orEmpty().takeLast(24)
    val lembra = runCatching {
        val falasMundo = _sessoes.value[mundoId].orEmpty()
        val ouv = testemunhas(mundoId, falasMundo).second
        // Lembrança de cena só se ela estava lá (o modelo de memória às vezes põe quem foi só citado).
        val achadas = Lembrancas.buscar(mundoId, historico.takeLast(4).joinToString("\n") { it.texto }.ifBlank { contato }, 8, soDe = contato)
            .filter { sabeDaLembranca(it, contato, ouv) }.take(6)
        val cena = cenasOriginais(falasMundo, achadas, falasMundo.size, 1, soDe = contato)
        Lembrancas.texto(achadas) + (if (cena.isNotBlank()) "\n\nComo foi (você estava lá):\n$cena" else "")
    }.getOrDefault("")
    // Iniciativa só se a última mensagem não for dela (nada de mandar mensagem atrás de mensagem).
    if (iniciativa && furou == null && historico.lastOrNull()?.deMim == false) return@launch
    // Nada novo do usuário pra responder (ex.: duas chamadas pra mesma mensagem).
    if (!iniciativa && !deNovoAgora && historico.lastOrNull()?.deMim != true) return@launch
    val novidades = if (iniciativa) novidadesPara(mundoId, contato) else emptyList()
    val msgs = buildList {
        add(ChatMessage("system", contextoDoContato(mundo, contato, email = false, lembra = lembra)))
        val fotos = celular(mundoId).fotos
        historico.forEach { m -> add(ChatMessage(if (m.deMim) "user" else "assistant", msgParaModelo(m, fotos))) }
        if (!iniciativa && pertoDeVoce(mundoId, contato)) {
            add(
                ChatMessage(
                    "user",
                    "[Lembrete: vocês estão no mesmo lugar agora. O que você diria em voz alta vai em [gesto: …]; " +
                        "mensagem é só o que você digitaria no celular, escondido de quem está em volta.]",
                ),
            )
        }
        if (novidades.isNotEmpty()) {
            add(
                ChatMessage(
                    "user",
                    "[Você ficou sabendo há pouco: " + novidades.joinToString("; ") { (n, como) -> "${n.fato} (${como})" } +
                        ". Se tiver a ver com você, puxe esse assunto do seu jeito: curiosidade, provocação, preocupação, " +
                        "ciúme, o que combinar com quem você é e com a relação de vocês.]",
                ),
            )
        }
        if (furou != null) {
            val hora = _estados.value[mundoId]?.hora.orEmpty()
            add(
                ChatMessage(
                    "user",
                    "[Vocês tinham combinado: «$furou». Agora é $hora, já passou da hora e o usuário não apareceu nem avisou. " +
                        "Mande mensagem como você mandaria de verdade, do seu jeito e conforme a relação de vocês: cobrando, " +
                        "preocupada, chateada, irônica, perguntando se ainda vem. Uma ou duas mensagens curtas.]",
                ),
            )
        } else if (iniciativa) {
            val hora = _estados.value[mundoId]?.hora.orEmpty()
            add(
                ChatMessage(
                    "user",
                    "[O usuário não escreveu nada. Agora é $hora." + (momento?.let { " Na sua rotina: $it." } ?: "") +
                        " Se fizer sentido pra você, mande uma mensagem por " +
                        "iniciativa própria: algo natural pro momento, pro que está rolando na sua vida ou pra algo que ficou " +
                        "pendente entre vocês. Nada de «oi sumido» genérico. Se não tiver motivo real pra escrever agora, " +
                        "responda só [nada].]",
                ),
            )
        }
    }.fold(mutableListOf<ChatMessage>()) { acc, m ->
        val ult = acc.lastOrNull()
        if (ult != null && ult.role == m.role) acc[acc.lastIndex] = ChatMessage(m.role, ult.content + "\n" + m.content) else acc += m
        acc
    }
        // «Visto» na hora em que ela lê; se a resposta falhar, volta a «Enviada».
        val vistas = if (iniciativa) emptySet() else celular(mundoId).conversas[contato].orEmpty()
            .filter { it.deMim && !it.vista }.map { it.id }.toSet()
        if (vistas.isNotEmpty()) {
            marcarVistas(mundoId, contato)
            gravar()
        }
        _digitando.update { it + k }
        var erro: String? = null
        val resposta = try {
            kotlinx.coroutines.withTimeoutOrNull(90_000) {
                OpenRouterClient.chatComChave(
                    chave, modelo, msgs, temperatura = 0.85,
                    extras = mapOf("max_tokens" to 300, "reasoning" to RoleplayRepository.semRaciocinio()),
                )
            } ?: run { erro = "o modelo demorou demais pra responder"; "" }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            erro = "o modelo deu erro (${(e.message ?: e.javaClass.simpleName).take(160)})"
            ""
        }
        val falhou = erro != null || resposta.isBlank()
        if (falhou && vistas.isNotEmpty()) {
            mexerNaConversa(mundoId, contato) { l -> l.map { if (it.id in vistas) it.copy(vista = false) else it } }
            gravar()
        }
        val todas = RoleplayRepository.semOutrosAlfabetos(resposta).lines()
            .map { it.trim().removePrefix("$contato:").trim().trim('"', '“', '”').trim() }
            .filter { it.isNotBlank() && !it.startsWith("*") }
        todas.forEach { l -> LEMBRAR.findAll(l).forEach { lembrarFato(mundoId, contato, it.groupValues[1]) } }
        todas.forEach { l -> COMBINADO.findAll(l).forEach { adicionarCompromisso(mundoId, it.groupValues[1]) } }
        // Reações: aplicadas na última mensagem minha, sem virar texto.
        val reacao = Regex("^\\[reage:\\s*(.+?)\\]$", RegexOption.IGNORE_CASE)
        todas.firstNotNullOfOrNull { reacao.find(it)?.groupValues?.get(1)?.trim()?.take(8) }?.let { emoji ->
            mexerNaConversa(mundoId, contato) { l ->
                val alvo = l.lastOrNull { it.deMim }?.id
                l.map { if (it.id == alvo) it.copy(reacao = emoji) else it }
            }
            gravar()
        }
        // [gesto: …] → o que ela faz na cena; entra na história como uma linha curta.
        val gestoRe = Regex("\\[gesto:\\s*(.+?)\\]", RegexOption.IGNORE_CASE)
        todas.firstNotNullOfOrNull { gestoRe.find(it)?.groupValues?.get(1)?.trim() }?.takeIf { it.isNotBlank() }?.let { g ->
            val nome = contato.substringBefore(' ')
            val frase = g.trim().trimEnd('.').let { if (it.startsWith(nome, ignoreCase = true)) it else "$nome ${it.replaceFirstChar { c -> c.lowercase() }}" }
            _sessoes.update { s -> s + (mundoId to s[mundoId].orEmpty() + Fala(novaId(), false, "*$frase.*", falanteId = GESTO)) }
            _aviso.value = "$frase."
            gravar()
        }
        val jaMandou = celular(mundoId).conversas[contato].orEmpty().filter { !it.deMim }.takeLast(12).map { it.texto }
        val linhas = todas.map { limparTextoDeMensagem(gestoRe.replace(COMBINADO.replace(LEMBRAR.replace(it, ""), ""), "")) }
            .filter { it.isNotBlank() && !reacao.matches(it) }
            // Nada de repetir o que já mandou, nem a mesma linha duas vezes.
            .fold(mutableListOf<String>()) { acc, l -> if (!repetida(l, jaMandou + acc)) acc += l; acc }
            .take(4)
            .let { semValoresVazados(mundoId, contato, it) }
        if (linhas.isEmpty() || (linhas.first().startsWith("[") &&
                !FOTO_EM_TEXTO.containsMatchIn(linhas.first()) && !linhas.first().startsWith("[re:", ignoreCase = true))
        ) {
            _digitando.update { it - k }
            // Iniciativa que não rendeu nada é normal; resposta que some, não: diz o porquê.
            if (!iniciativa) {
                val nome = contato.substringBefore(' ')
                val gesto = todas.firstNotNullOfOrNull { gestoRe.find(it)?.groupValues?.get(1)?.trim() }
                val reagiu = todas.any { reacao.matches(it) }
                anotarSemResposta(
                    k,
                    when {
                        erro != null -> erro
                        resposta.isBlank() -> "o modelo devolveu uma resposta vazia (se continuar, troque o modelo em Configurar)"
                        !gesto.isNullOrBlank() -> "$nome respondeu na cena em vez de digitar"
                        reagiu -> "$nome só reagiu à mensagem"
                        todas.any { it.contains("visualizou", ignoreCase = true) } -> "$nome viu e preferiu não responder agora"
                        else -> "a resposta repetia o que $nome já tinha mandado e foi descartada"
                    },
                )
            }
            return@launch
        }
        linhas.forEachIndexed { i, linha ->
            // [re: trecho] texto → resposta citando aquela mensagem.
            val re = Regex("^\\[re:\\s*(.+?)\\]\\s*(.*)$", RegexOption.IGNORE_CASE).find(linha)
            val l = re?.groupValues?.get(2)?.ifBlank { null } ?: if (re != null) return@forEachIndexed else linha
            val citada = re?.groupValues?.get(1)?.let { trecho ->
                celular(mundoId).conversas[contato].orEmpty().lastOrNull { it.texto.contains(trecho.trim(), ignoreCase = true) }
                    ?: celular(mundoId).conversas[contato].orEmpty().lastOrNull { m ->
                        trecho.split(' ').filter { it.length > 3 }.count { m.texto.contains(it, ignoreCase = true) } >= 2
                    }
            }
            if (i > 0) {
                _digitando.update { it + k }
                kotlinx.coroutines.delay((600L + l.length * 35L).coerceAtMost(3500))
            }
            _digitando.update { it - k }
            val hora = _estados.value[mundoId]?.hora.orEmpty()
            // «[foto: …]» é tratado no registrarMsg (vira foto e, se ligado, imagem).
            registrarMsg(
                mundoId, contato,
                MsgCel(
                    false, l, hora,
                    citacao = citada?.texto?.take(160).orEmpty(), citacaoDeMim = citada?.deMim == true,
                ),
                naoLida = true,
            )
            gravar()
        }
        if (novidades.isNotEmpty()) marcarReagiu(mundoId, contato, novidades.map { it.first.id })
        // A troca vira lembrança (só a pessoa e o usuário sabem).
        run {
            val minhas = historico.takeLastWhile { it.deMim }.joinToString(" / ") { it.texto.take(160) }
            val dela = linhas.joinToString(" / ") { it.take(160) }
            if (minhas.isNotBlank() || dela.isNotBlank()) {
                val hora = _estados.value[mundoId]?.hora.orEmpty()
                val txt = "Por mensagem, " + (if (minhas.isNotBlank()) "o usuário escreveu pra $contato: «$minhas»; " else "") +
                    "$contato respondeu: «$dela»"
                Lembrancas.guardar(
                    mundoId,
                    listOf(Lembrancas.nova(txt, listOf(contato), hora, 2, _sessoes.value[mundoId].orEmpty().size, tipo = "celular")),
                )
            }
        }
        } finally {
            val outraVez = synchronized(respondendoAgora) { respondendoAgora -= k; deNovo.remove(k) }
            // Chegou mensagem nova enquanto respondia: responde de novo, agora vendo tudo.
            if (outraVez) responderPeloCelular(mundoId, contato, deNovoAgora = true)
        }
    }
}

internal fun MundoRepository.responderEmail(mundoId: String, enviado: Email) {
    val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return
    val chave = PrefsRepository.roleplayChave()
    val modelo = PrefsRepository.roleplayModelo.value
    if (chave.isBlank() || modelo.isBlank()) return
    val fio = celular(mundoId).emails.filter { it.contato.equals(enviado.contato, ignoreCase = true) }.takeLast(6)
    val msgs = buildList {
        add(ChatMessage("system", contextoDoContato(mundo, enviado.contato, email = true)))
        fio.forEach { m -> add(ChatMessage(if (m.deMim) "user" else "assistant", "Assunto: ${m.assunto}\n\n${m.corpo}")) }
    }
    scope.launch {
        kotlinx.coroutines.delay(4000L + random.nextInt(6000))
        val resposta = runCatching {
            kotlinx.coroutines.withTimeoutOrNull(60_000) {
                OpenRouterClient.chatComChave(
                    chave, modelo, msgs, temperatura = 0.7,
                    extras = mapOf("max_tokens" to 450, "reasoning" to RoleplayRepository.semRaciocinio()),
                )
            }
        }.getOrNull().orEmpty()
        val bruto = RoleplayRepository.semOutrosAlfabetos(resposta)
        LEMBRAR.findAll(bruto).forEach { lembrarFato(mundoId, enviado.contato, it.groupValues[1]) }
        val corpo = LEMBRAR.replace(bruto, "").trim()
            .removePrefix("Assunto:").let { if (it.startsWith(" ")) it.substringAfter('\n') else it }.trim()
        if (corpo.isBlank()) return@launch
        val assunto = if (enviado.assunto.startsWith("Re:", ignoreCase = true)) enviado.assunto else "Re: " + enviado.assunto
        val novo = Email(novaId(), false, enviado.contato, assunto, corpo, _estados.value[mundoId]?.hora.orEmpty(), lido = false)
        _celulares.update { m -> m + (mundoId to celular(mundoId).let { it.copy(emails = it.emails + novo) }) }
        _aviso.value = "Novo e-mail de ${enviado.contato}"
        gravar()
    }
}

/** Pula o tempo até perto de um compromisso da agenda. */
fun MundoRepository.esperarAte(mundoId: String, compromisso: String) {
    enviar(mundoId, "*Deixo o tempo passar até um pouco antes disto: $compromisso.*")
}

/** Nomes das relações («Derek 70 amigo» → «Derek»), pra lista de contatos. */
fun MundoRepository.nomesDasRelacoes(e: Estado): List<String> = e.relacoes.mapNotNull { r ->
    Regex("^(.+?)\\s*[:—–-]?\\s*\\d{1,3}\\b").find(r.trim())?.groupValues?.get(1)?.trim()?.trimEnd(':', '-', '—')?.takeIf { it.isNotBlank() }
}

/** «Isabella: tá onde?» → (Isabella, tá onde?). */
fun MundoRepository.lerMensagem(linha: String): Pair<String, String>? {
    val l = linha.replace("**", "").trim().trimStart('-', '•', ' ')
    val i = l.indexOf(':')
    if (i <= 0 || i > 40) return null
    val nome = l.substring(0, i).trim()
    val texto = l.substring(i + 1).trim().trim('"', '“', '”', '«', '»').trim()
    return if (nome.isBlank() || texto.isBlank()) null else nome to texto
}

/** Acertos num teste dão experiência no atributo usado; a cada 3, sobe um ponto. */
internal fun MundoRepository.ganharXp(mundoId: String, teste: String) {
    val nome = jogador(mundoId).nomes.sortedByDescending { it.length }.firstOrNull { a -> semAcento(teste).contains(semAcento(a), ignoreCase = true) } ?: return
    val total = Regex("=\\s*(\\d{1,2})").find(teste)?.groupValues?.get(1)?.toIntOrNull()
        ?: Regex("(\\d{1,2})\\s*/\\s*20").find(teste)?.groupValues?.get(1)?.toIntOrNull()
        ?: return
    if (total < 11) return
    val j = jogador(mundoId)
    val xp = (j.xp[nome] ?: 0) + 1
    val novo = if (xp >= XP_POR_NIVEL && j.valor(nome) < ATRIBUTO_MAX) {
        _aviso.value = "$nome subiu para +${j.valor(nome) + 1}"
        j.copy(atributos = j.atributos + (nome to j.valor(nome) + 1), xp = j.xp + (nome to 0))
    } else {
        j.copy(xp = j.xp + (nome to xp.coerceAtMost(XP_POR_NIVEL)))
    }
    _jogadores.update { it + (mundoId to novo) }
}

internal fun MundoRepository.semAcento(x: String) = java.text.Normalizer.normalize(x, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

// ───────────── Presença e respostas que demoram ─────────────

/** Como o contato está agora pro celular (pela rotina e pela hora do jogo). */
fun MundoRepository.presencaDe(mundoId: String, contato: String): MundoVivo.Presenca {
    val hora = _estados.value[mundoId]?.hora.orEmpty()
    return MundoVivo.presenca(mundoId, contato, dia(hora), minutos(hora))
}

/** Resposta que ainda vai chegar (a pessoa está ocupada ou dormindo), ou null. */
fun MundoRepository.respostaAguardando(mundoId: String, contato: String): MundoVivo.Resposta? =
    MundoVivo.respostaPendente(mundoId, contato)?.takeIf { it.chegaEm > agoraAbsoluto(mundoId) }

/** «07:40»: a hora do jogo em que a resposta chega. */
fun MundoRepository.horaDaResposta(r: MundoVivo.Resposta): String =
    "%02d:%02d".format((r.chegaEm % 1440 / 60).toInt(), (r.chegaEm % 60).toInt())

/** Deixa o tempo passar na história até a resposta chegar (vira uma narração curta). */
fun MundoRepository.esperarResposta(mundoId: String, contato: String) {
    val r = MundoVivo.respostaPendente(mundoId, contato) ?: return
    passarTempo(mundoId, "até umas ${horaDaResposta(r)}, esperando a resposta de ${contato.substringBefore(' ')} no celular")
}

/** Respostas atrasadas cuja hora chegou no relógio do jogo: a pessoa responde agora. */
internal fun MundoRepository.entregarRespostas(mundoId: String) {
    MundoVivo.respostasQueChegaram(mundoId, agoraAbsoluto(mundoId)).forEach { responderPeloCelular(mundoId, it, deNovoAgora = true) }
}
