package com.ethan.orbitlab.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import com.ethan.orbitlab.data.artefato.SaborCallout
import com.ethan.orbitlab.ui.theme.OrbitFills
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.ui.theme.orbitPressable

/**
 * Markdown da Luna — um sistema só.
 *
 * Fluxo contínuo: tipografia próxima, pouca caixa.
 * Quote = só trilho; código = inset leve. Sem “cards” competindo dentro do balão.
 */
/**
 * Duas peles do mesmo motor:
 * - [Chat]: fluxo contínuo dentro do balão, tipografia próxima, pouca caixa.
 * - [Documento]: pele "premium" da estante — hierarquia de verdade, mais ar,
 *   e o quote vira card de destaque. Nunca vaza pro chat (é escolhido por quem chama).
 */
enum class LunaMarkdownVariante { Chat, Documento }

private val LocalMdVariante = staticCompositionLocalOf { LunaMarkdownVariante.Chat }

private object Md {
    val gap = 3.dp
    val gapTitulo = 10.dp
    val rail = 2.dp
    val radius = 6.dp
    val body = 15.sp
    val bodyLine = 21.sp
    val mono = 13.sp
    val monoLine = 18.sp
}

/** Medidas da pele "documento" — mais generosas, feitas pra leitura longa. */
private object MdDoc {
    val gap = 7.dp
    val gapTitulo = 20.dp
    val body = 16.sp
    val bodyLine = 25.sp
}

/**
 * Parte o Markdown em blocos completos — usado no streaming.
 */
fun fatiarMarkdown(fonte: String): List<String> =
    parseBlocosMarkdown(fonte).map { serializarBloco(it) }

private fun serializarBloco(bloco: BlocoMd): String = when (bloco) {
    is BlocoMd.Titulo -> "${"#".repeat(bloco.nivel)} ${bloco.texto}"
    is BlocoMd.Paragrafo -> bloco.texto
    is BlocoMd.Quote -> "> ${bloco.texto}"
    is BlocoMd.Callout -> "> [!${bloco.sabor}] ${bloco.texto}"
    is BlocoMd.Lista -> bloco.itens.mapIndexed { i, item ->
        if (bloco.ordenada) "${i + 1}. $item" else "- $item"
    }.joinToString("\n")
    is BlocoMd.Checklist -> bloco.itens.joinToString("\n") {
        "- [${if (it.marcado) "x" else " "}] ${it.texto}"
    }
    is BlocoMd.Codigo -> {
        val lang = bloco.linguagem.orEmpty()
        "```$lang\n${bloco.texto}\n```"
    }
    is BlocoMd.Tabela -> buildString {
        append("| ").append(bloco.cabecalho.joinToString(" | ")).append(" |\n")
        append("| ").append(bloco.cabecalho.joinToString(" | ") { "---" }).append(" |")
        bloco.linhas.forEach { linha ->
            append("\n| ").append(linha.joinToString(" | ")).append(" |")
        }
    }
    is BlocoMd.Divisor -> bloco.rotulo?.let { "--- $it ---" } ?: "---"
}

/**
 * Cache incremental: em append (stream), reutiliza blocos fechados e só troca a cauda.
 */
private class MdIncrementalCache {
    private var cached = ""
    private var blocos: List<BlocoMd> = emptyList()

    fun update(content: String): List<BlocoMd> {
        if (content == cached) return blocos
        if (content.startsWith(cached) && cached.isNotEmpty() && blocos.isNotEmpty()) {
            val fechados = (blocos.size - 1).coerceAtLeast(0)
            if (fechados > 0) {
                val novo = parseBlocosMarkdown(content)
                val prefixo = blocos.take(fechados)
                if (novo.size >= fechados && novo.take(fechados) == prefixo) {
                    // Mantém instâncias dos fechados (Compose skip) + cauda nova.
                    blocos = List(fechados) { i -> blocos[i] } + novo.drop(fechados)
                    cached = content
                    return blocos
                }
            }
        }
        cached = content
        blocos = parseBlocosMarkdown(content)
        return blocos
    }
}

@Composable
fun LunaMarkdown(
    content: String,
    modifier: Modifier = Modifier,
    variante: LunaMarkdownVariante = LunaMarkdownVariante.Chat,
    /**
     * Ligado só no leitor de artefato: recebe o índice GLOBAL da checkbox tocada (a k-ésima do
     * texto inteiro) pra quem chama reescrever a fonte e salvar. Nulo = checkboxes só de leitura
     * (o caso do chat).
     */
    onToggleCheck: ((Int) -> Unit)? = null,
    /**
     * Ligado só no leitor de artefato: reporta as coordenadas de cada TÍTULO conforme ele é medido,
     * pra o índice conseguir rolar até a seção certa. Nulo = ninguém observa (o caso do chat).
     */
    onTituloPosicionado: ((texto: String, coords: LayoutCoordinates) -> Unit)? = null,
    /**
     * Resposta chegando (stream): o parágrafo do fim revela cada palavra nova com fade e um
     * brilho de luar que se apaga, em vez de ela aparecer seca. Desligado = texto estático.
     */
    aoVivo: Boolean = false,
) {
    val cache = remember { MdIncrementalCache() }
    val blocos = remember(content) { cache.update(content) }
    val doc = variante == LunaMarkdownVariante.Documento
    val gap = if (doc) MdDoc.gap else Md.gap
    val gapTitulo = if (doc) MdDoc.gapTitulo else Md.gapTitulo

    // Índice global da PRIMEIRA checkbox de cada bloco — pra mapear um toque de volta à fonte.
    val baseCheck = remember(blocos) {
        var acc = 0
        blocos.map { b -> if (b is BlocoMd.Checklist) acc.also { acc += b.itens.size } else -1 }
    }

    CompositionLocalProvider(LocalMdVariante provides variante) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            blocos.forEachIndexed { index, bloco ->
                val anterior = blocos.getOrNull(index - 1)
                val isTail = index == blocos.lastIndex
                key(if (isTail) "tail-$index" else "blk-$index-${bloco.hashCode()}") {
                    if (bloco is BlocoMd.Titulo && index > 0 && anterior !is BlocoMd.Titulo) {
                        Spacer(Modifier.height(gapTitulo - gap))
                    }
                    when (bloco) {
                        is BlocoMd.Titulo -> MdTitulo(
                            bloco,
                            modifier = if (onTituloPosicionado != null) {
                                Modifier.onGloballyPositioned { onTituloPosicionado(bloco.texto, it) }
                            } else {
                                Modifier
                            },
                        )
                        is BlocoMd.Paragrafo ->
                            if (aoVivo && isTail) MdTextoVivo(bloco.texto) else MdTexto(bloco.texto)
                        is BlocoMd.Quote -> MdQuote(bloco.texto)
                        is BlocoMd.Callout -> MdCallout(bloco.sabor, bloco.texto)
                        is BlocoMd.Lista -> MdLista(bloco)
                        is BlocoMd.Checklist -> MdChecklist(bloco, baseCheck[index], onToggleCheck)
                        is BlocoMd.Codigo -> MdCodigo(bloco)
                        is BlocoMd.Tabela -> MdTabela(bloco)
                        is BlocoMd.Divisor -> MdDivisor(bloco.rotulo)
                    }
                }
            }
        }
    }
}

@Composable
private fun MdTitulo(bloco: BlocoMd.Titulo, modifier: Modifier = Modifier) {
    val doc = LocalMdVariante.current == LunaMarkdownVariante.Documento
    val styled = remember(bloco.texto) { estiloInline(bloco.texto) }
    if (doc) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = styled,
                color = OrbitTokens.textHigh,
                fontSize = when (bloco.nivel) {
                    1 -> 25.sp
                    2 -> 19.sp
                    else -> 16.sp
                },
                fontWeight = if (bloco.nivel == 1) FontWeight.Bold else FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
                lineHeight = when (bloco.nivel) {
                    1 -> 31.sp
                    2 -> 25.sp
                    else -> 22.sp
                },
            )
            // Nível 1 ganha um filete de acento curto — dá o ar de "abertura de seção".
            if (bloco.nivel == 1) {
                Box(
                    Modifier
                        .padding(top = 1.dp)
                        .width(34.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(OrbitFills.accent.brush),
                )
            }
        }
        return
    }
    Text(
        text = styled,
        modifier = modifier,
        color = OrbitTokens.textHigh,
        fontSize = when (bloco.nivel) {
            1 -> 17.sp
            2 -> 16.sp
            else -> 14.sp
        },
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.15).sp,
        lineHeight = when (bloco.nivel) {
            1 -> 23.sp
            else -> 21.sp
        },
    )
}

@Composable
private fun MdTexto(texto: String, italico: Boolean = false) {
    val doc = LocalMdVariante.current == LunaMarkdownVariante.Documento
    val styled = remember(texto) { estiloInline(texto) }
    Text(
        text = styled,
        color = OrbitTokens.textHigh,
        fontSize = if (doc) MdDoc.body else Md.body,
        lineHeight = if (doc) MdDoc.bodyLine else Md.bodyLine,
        fontStyle = if (italico) FontStyle.Italic else FontStyle.Normal,
    )
}

/** Quanto dura a entrada de uma palavra: fade até a cor normal e o brilho se apagando. */
private const val ENTRADA_PALAVRA_NS = 520_000_000L
private val BrilhoLuar = Color(0xFFFFF8E8)

/**
 * Parágrafo que está sendo escrito agora: cada palavra nova entra com fade (transparente → cor
 * do texto) e nasce com um halo de luar que some em ~0,5 s. As que já assentaram ficam normais.
 * O relógio só roda enquanto há palavra entrando.
 */
@Composable
private fun MdTextoVivo(texto: String) {
    val doc = LocalMdVariante.current == LunaMarkdownVariante.Documento
    val styled = remember(texto) { estiloInline(texto) }
    // Início (índice no texto visível) → instante em que a palavra apareceu.
    val nascimentos = remember { LinkedHashMap<Int, Long>() }
    // Quanto do texto já foi visto (holder simples: não é estado, não dispara recomposição).
    val visto = remember { intArrayOf(0) }
    var agora by remember { mutableLongStateOf(System.nanoTime()) }

    val visivel = styled.text
    if (visivel.length < visto[0]) {
        // Texto encolheu (novo stream, correção): recomeça a contagem.
        nascimentos.clear()
        visto[0] = 0
    }
    if (visivel.length > visto[0]) {
        val t = System.nanoTime()
        for (i in visto[0] until visivel.length) {
            if (!visivel[i].isWhitespace() && (i == 0 || visivel[i - 1].isWhitespace())) {
                nascimentos.putIfAbsent(i, t)
            }
        }
        visto[0] = visivel.length
    }

    val algumEntrando = nascimentos.values.any { agora - it < ENTRADA_PALAVRA_NS }
    LaunchedEffect(visivel.length, algumEntrando) {
        while (nascimentos.values.any { System.nanoTime() - it < ENTRADA_PALAVRA_NS }) {
            withFrameNanos { agora = System.nanoTime() }
        }
        agora = System.nanoTime()
    }

    val base = OrbitTokens.textHigh
    val anotado = remember(styled, agora) {
        AnnotatedString.Builder(styled).apply {
            nascimentos.forEach { (ini, nasceu) ->
                val idade = (agora - nasceu).coerceAtLeast(0L)
                if (idade >= ENTRADA_PALAVRA_NS) return@forEach
                val t = idade.toFloat() / ENTRADA_PALAVRA_NS
                var fim = ini
                while (fim < visivel.length && !visivel[fim].isWhitespace()) fim++
                val entra = FastOutSlowInEasing.transform((t / 0.7f).coerceAtMost(1f))
                val brilho = 1f - FastOutSlowInEasing.transform(t)
                addStyle(
                    SpanStyle(
                        color = lerp(BrilhoLuar, base, entra).copy(alpha = entra),
                        shadow = Shadow(
                            color = BrilhoLuar.copy(alpha = 0.55f * brilho),
                            blurRadius = 2f + 12f * brilho,
                        ),
                    ),
                    ini,
                    fim,
                )
            }
            // Só guarda quem ainda está entrando.
            nascimentos.entries.removeAll { agora - it.value >= ENTRADA_PALAVRA_NS * 2 }
        }.toAnnotatedString()
    }
    Text(
        text = anotado,
        color = base,
        fontSize = if (doc) MdDoc.body else Md.body,
        lineHeight = if (doc) MdDoc.bodyLine else Md.bodyLine,
    )
}

/**
 * Quote:
 * - Chat: só o trilho, sem card/borda (não compete dentro do balão).
 * - Documento: vira card de destaque — fundo suave, filete de acento, cantos redondos.
 */
@Composable
private fun MdQuote(texto: String) {
    val doc = LocalMdVariante.current == LunaMarkdownVariante.Documento
    val styled = remember(texto) { estiloInline(texto) }
    if (doc) {
        // Card sólido (não tingido) + trilho em gradiente: contraste firme, sem "UI de opacidade".
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(RoundedCornerShape(12.dp))
                .background(OrbitTokens.surface)
                .border(1.dp, OrbitTokens.borderSoft, RoundedCornerShape(12.dp)),
        ) {
            Box(
                Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(OrbitFills.accent.brush),
            )
            Text(
                text = styled,
                color = OrbitTokens.textHigh,
                fontSize = MdDoc.body,
                lineHeight = MdDoc.bodyLine,
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
            )
        }
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
    ) {
        Box(
            Modifier
                .width(Md.rail)
                .fillMaxHeight()
                .clip(RoundedCornerShape(1.dp))
                .background(OrbitFills.accent.brush),
        )
        Text(
            text = styled,
            color = OrbitTokens.textMid,
            fontSize = Md.body,
            lineHeight = Md.bodyLine,
            fontStyle = FontStyle.Italic,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** A cor semântica de cada sabor de callout — toda dos tokens (nada de palheta solta). */
internal fun corDoSabor(s: SaborCallout): Color = when (s) {
    SaborCallout.dica -> OrbitTokens.gold
    SaborCallout.atencao -> OrbitTokens.warning
    SaborCallout.feito -> OrbitTokens.online
    SaborCallout.duvida -> OrbitTokens.violet
    SaborCallout.fixado -> OrbitTokens.bluePastel
    SaborCallout.info -> OrbitTokens.accentText
}

/**
 * Callout com sabor — card sólido (contraste, não opacidade), trilho e rótulo na cor do sabor,
 * emoji como âncora visual. 💡 dica · ⚠️ atenção · ✅ feito · ❓ dúvida · 📌 fixado · ℹ️ nota.
 */
@Composable
private fun MdCallout(sabor: String, texto: String) {
    val s = SaborCallout.from(sabor)
    val cor = corDoSabor(s)
    val doc = LocalMdVariante.current == LunaMarkdownVariante.Documento
    val styled = remember(texto) { estiloInline(texto) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(12.dp))
            .background(OrbitTokens.surface)
            .border(1.dp, cor.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
    ) {
        Box(
            Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(cor),
        )
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(text = s.emoji, fontSize = if (doc) 15.sp else 13.sp)
                Text(
                    text = s.rotulo.uppercase(),
                    color = cor,
                    fontSize = if (doc) 12.sp else 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                )
            }
            Text(
                text = styled,
                color = OrbitTokens.textHigh,
                fontSize = if (doc) MdDoc.body else Md.body,
                lineHeight = if (doc) MdDoc.bodyLine else Md.bodyLine,
            )
        }
    }
}

@Composable
private fun MdLista(bloco: BlocoMd.Lista) {
    val doc = LocalMdVariante.current == LunaMarkdownVariante.Documento
    val body = if (doc) MdDoc.body else Md.body
    val bodyLine = if (doc) MdDoc.bodyLine else Md.bodyLine
    Column(verticalArrangement = Arrangement.spacedBy(if (doc) 5.dp else 2.dp)) {
        bloco.itens.forEachIndexed { index, item ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (doc) 10.dp else 7.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier.width(if (doc) 16.dp else 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bloco.ordenada) {
                        Text(
                            text = "${index + 1}.",
                            color = if (doc) OrbitTokens.accentText else OrbitTokens.textLow,
                            fontSize = if (doc) 15.sp else 13.sp,
                            fontWeight = if (doc) FontWeight.SemiBold else FontWeight.Medium,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    } else {
                        Box(
                            Modifier
                                .padding(top = if (doc) 9.dp else 8.dp)
                                .size(if (doc) 4.5.dp else 3.5.dp)
                                .clip(CircleShape)
                                .background(if (doc) OrbitTokens.accent else OrbitTokens.textLow),
                        )
                    }
                }
                val styled = remember(item) { estiloInline(item) }
                Text(
                    text = styled,
                    color = OrbitTokens.textHigh,
                    fontSize = body,
                    lineHeight = bodyLine,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Checklist — os `- [ ]` viram caixinhas. No leitor de artefato ([onToggle] != null) marcar é
 * com o dedo e fica salvo; no chat elas são só de leitura. Cada item conhece seu índice GLOBAL
 * ([base] + posição) pra quem escuta reescrever a fonte certa.
 */
@Composable
private fun MdChecklist(
    bloco: BlocoMd.Checklist,
    base: Int,
    onToggle: ((Int) -> Unit)?,
) {
    val doc = LocalMdVariante.current == LunaMarkdownVariante.Documento
    val body = if (doc) MdDoc.body else Md.body
    val bodyLine = if (doc) MdDoc.bodyLine else Md.bodyLine
    Column(verticalArrangement = Arrangement.spacedBy(if (doc) 6.dp else 3.dp)) {
        bloco.itens.forEachIndexed { i, item ->
            val indiceGlobal = base + i
            val linha = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .let { if (onToggle != null) it.orbitPressable { onToggle(indiceGlobal) } else it }
            Row(
                modifier = linha,
                horizontalArrangement = Arrangement.spacedBy(if (doc) 10.dp else 7.dp),
                verticalAlignment = Alignment.Top,
            ) {
                CaixaCheck(marcado = item.marcado, doc = doc)
                val styled = remember(item.texto) { estiloInline(item.texto) }
                Text(
                    text = styled,
                    color = if (item.marcado) OrbitTokens.textLow else OrbitTokens.textHigh,
                    fontSize = body,
                    lineHeight = bodyLine,
                    textDecoration = if (item.marcado) TextDecoration.LineThrough else null,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * A caixinha da checklist — visual próprio, não o ícone cru do Material.
 * - Vazia: quadrado de cantos redondos, só contorno (fundo transparente).
 * - Marcada: preenchida com o gradiente de acento e um ✓ branco por cima — contraste firme.
 */
@Composable
private fun CaixaCheck(marcado: Boolean, doc: Boolean) {
    val lado = if (doc) 21.dp else 18.dp
    val shape = RoundedCornerShape(if (doc) 7.dp else 6.dp)
    if (marcado) {
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(lado)
                .clip(shape)
                .background(OrbitFills.accent.brush),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = OrbitFills.accent.onFill,
                modifier = Modifier.size(if (doc) 15.dp else 13.dp),
            )
        }
    } else {
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(lado)
                .clip(shape)
                .border(1.5.dp, OrbitTokens.border, shape),
        )
    }
}

@Composable
private fun MdCodigo(bloco: BlocoMd.Codigo) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Md.radius))
            .background(OrbitTokens.ink0.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (bloco.linguagem != null) {
                Text(
                    text = bloco.linguagem,
                    color = OrbitTokens.textLow,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.2.sp,
                    modifier = Modifier.padding(start = 9.dp, top = 6.dp, end = 9.dp),
                )
            }
            Text(
                text = bloco.texto,
                color = OrbitTokens.textHigh.copy(alpha = 0.88f),
                fontSize = Md.mono,
                lineHeight = Md.monoLine,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 9.dp,
                        end = 9.dp,
                        top = if (bloco.linguagem != null) 2.dp else 7.dp,
                        bottom = 7.dp,
                    ),
            )
        }
        // Copiar — discreto no canto; o código costuma ser pra levar embora.
        Icon(
            imageVector = Icons.Rounded.ContentCopy,
            contentDescription = "Copiar código",
            tint = OrbitTokens.textLow,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .clip(RoundedCornerShape(7.dp))
                .orbitPressable {
                    clipboard.setText(AnnotatedString(bloco.texto))
                    Toast.makeText(context, "Código copiado", Toast.LENGTH_SHORT).show()
                }
                .padding(5.dp)
                .size(15.dp),
        )
    }
}

/**
 * Vira a k-ésima checkbox do texto inteiro (`[ ]` ↔ `[x]`), preservando o resto da linha e a
 * indentação. Função pura — quem chama salva o resultado. Se o índice não existe, devolve igual.
 */
fun alternarChecklistNoTexto(fonte: String, indiceGlobal: Int): String {
    var k = -1
    val linhas = fonte.replace("\r\n", "\n").split("\n")
    val novas = linhas.map { linha ->
        if (RE_CHECK.matches(linha.trim())) {
            k++
            if (k == indiceGlobal) {
                val marcada = Regex("""\[[xX]]""").containsMatchIn(linha)
                if (marcada) {
                    linha.replaceFirst(Regex("""\[[xX]]"""), "[ ]")
                } else {
                    linha.replaceFirst("[ ]", "[x]")
                }
            } else {
                linha
            }
        } else {
            linha
        }
    }
    return novas.joinToString("\n")
}

@Composable
private fun MdDivisor(rotulo: String? = null) {
    val doc = LocalMdVariante.current == LunaMarkdownVariante.Documento
    val corLinha = OrbitTokens.borderSoft.copy(alpha = if (doc) 0.5f else 0.35f)
    if (rotulo.isNullOrBlank()) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = if (doc) 6.dp else 2.dp)
                .height(1.dp)
                .background(corLinha),
        )
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (doc) 8.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(corLinha),
        )
        Text(
            text = rotulo,
            color = OrbitTokens.textLow,
            fontSize = if (doc) 12.sp else 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.4.sp,
        )
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(corLinha),
        )
    }
}

/**
 * Tabela GFM. Cada coluna tem largura própria (estimada pelo texto mais longo dela) e a tabela
 * ROLA na horizontal — em vez de espremer as colunas em peso igual, o que fazia célula com texto
 * comprido quebrar em muitas linhas e a tabela crescer pra baixo. Largura fixa por coluna mantém
 * as linhas alinhadas; a soma vira a largura do bloco que rola dentro do scroll.
 */
@Composable
private fun MdTabela(bloco: BlocoMd.Tabela) {
    val nCols = maxOf(
        bloco.cabecalho.size,
        bloco.linhas.maxOfOrNull { it.size } ?: 0,
    ).coerceAtLeast(1)

    // Largura por coluna: ~7,6dp por caractere do texto mais longo, + folga, presa entre um mínimo
    // e um teto (célula muito longa quebra em vez de virar uma coluna gigante). Heurística — não
    // precisa ser exata, só generosa o bastante pra não quebrar no caso comum.
    val larguras = remember(bloco, nCols) {
        (0 until nCols).map { c ->
            val maxChars = (
                listOf(bloco.cabecalho.getOrElse(c) { "" }) + bloco.linhas.map { it.getOrElse(c) { "" } }
            ).maxOf { it.length }
            (maxChars * 7.6f + 26f).coerceIn(72f, 280f)
        }
    }
    val larguraTotal = larguras.sum() + (nCols - 1) // +1dp por divisor vertical entre colunas

    Box(Modifier.horizontalScroll(rememberScrollState())) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, OrbitTokens.borderSoft, RoundedCornerShape(12.dp)),
        ) {
            Row(
                Modifier
                    .background(OrbitTokens.surface)
                    .height(IntrinsicSize.Min),
            ) {
                for (c in 0 until nCols) {
                    if (c > 0) DivisorVertical()
                    CelulaTabela(bloco.cabecalho.getOrElse(c) { "" }, cabecalho = true, largura = larguras[c].dp)
                }
            }
            bloco.linhas.forEach { linha ->
                Box(
                    Modifier
                        .width(larguraTotal.dp)
                        .height(1.dp)
                        .background(OrbitTokens.borderSoft.copy(alpha = 0.5f)),
                )
                Row(Modifier.height(IntrinsicSize.Min)) {
                    for (c in 0 until nCols) {
                        if (c > 0) DivisorVertical()
                        CelulaTabela(linha.getOrElse(c) { "" }, cabecalho = false, largura = larguras[c].dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CelulaTabela(texto: String, cabecalho: Boolean, largura: Dp) {
    val styled = remember(texto) { estiloInline(texto) }
    Text(
        text = styled,
        color = if (cabecalho) OrbitTokens.textHigh else OrbitTokens.textMid,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = if (cabecalho) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .width(largura)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    )
}

@Composable
private fun DivisorVertical() {
    Box(
        Modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(OrbitTokens.borderSoft.copy(alpha = 0.5f)),
    )
}

private sealed class BlocoMd {
    data class Titulo(val nivel: Int, val texto: String) : BlocoMd()
    data class Paragrafo(val texto: String) : BlocoMd()
    data class Quote(val texto: String) : BlocoMd()
    data class Callout(val sabor: String, val texto: String) : BlocoMd()
    data class Lista(val ordenada: Boolean, val itens: List<String>) : BlocoMd()
    data class Checklist(val itens: List<ItemCheck>) : BlocoMd()
    data class Codigo(val texto: String, val linguagem: String?) : BlocoMd()
    data class Tabela(val cabecalho: List<String>, val linhas: List<List<String>>) : BlocoMd()
    data class Divisor(val rotulo: String? = null) : BlocoMd()
}

data class ItemCheck(val texto: String, val marcado: Boolean)

/** Uma linha vira item de checklist quando é `- [ ] …` ou `- [x] …` (também `*`). */
private val RE_CHECK = Regex("""^[-*]\s+\[([ xX])]\s+(.*)$""")

/** Divisor com rótulo no meio: `--- Parte 2 ---` (traços, asteriscos ou sublinhados). */
private val RE_DIVISOR_ROTULADO = Regex("""^(?:-{3,}|\*{3,}|_{3,})\s+(.+?)\s+(?:-{3,}|\*{3,}|_{3,})$""")

/** Marcador de sabor no começo de um callout: `[!dica]`, `[!atencao]`, etc. */
private val RE_CALLOUT_MARCADOR = Regex("""^\[!\s*([\p{L}]+)\s*]\s?""")

/** A linha-separador de uma tabela GFM: `| --- | :--: | ---: |` (pipes e alinhamento opcionais). */
private val RE_TABELA_SEP = Regex("""^\|?\s*:?-{2,}:?\s*(\|\s*:?-{2,}:?\s*)*\|?$""")

/** Quebra uma linha de tabela em células, tirando os pipes das pontas. */
private fun celulasTabela(linha: String): List<String> =
    linha.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() }

/**
 * Linha inteira em negrito — a Luna usa isso como título de seção (ex.: `**1. finalidade**`),
 * ainda mais no Modo técnico. Sem isto o título grudava no parágrafo seguinte e não respirava.
 * O `(?:(?!\*\*).)+` garante um único span de negrito (não pega `**a** texto **b**`), e o `:?`
 * absorve dois-pontos no fim (`**Resumo:**`).
 */
private val RE_TITULO_NEGRITO = Regex("""^\*\*((?:(?!\*\*).)+?)\*\*:?$""")

private fun parseBlocosMarkdown(fonte: String): List<BlocoMd> {
    val linhas = fonte.replace("\r\n", "\n").lines()
    val out = mutableListOf<BlocoMd>()
    var i = 0

    while (i < linhas.size) {
        val trim = linhas[i].trim()

        when {
            trim.isEmpty() -> i++

            trim == "---" || trim == "***" || trim == "___" -> {
                out += BlocoMd.Divisor()
                i++
            }

            RE_DIVISOR_ROTULADO.matches(trim) -> {
                out += BlocoMd.Divisor(RE_DIVISOR_ROTULADO.find(trim)!!.groupValues[1].trim())
                i++
            }

            trim.startsWith("```") -> {
                val lang = trim.removePrefix("```").trim().ifBlank { null }
                val buf = StringBuilder()
                i++
                while (i < linhas.size && !linhas[i].trim().startsWith("```")) {
                    if (buf.isNotEmpty()) buf.append('\n')
                    buf.append(linhas[i])
                    i++
                }
                if (i < linhas.size) i++
                out += BlocoMd.Codigo(buf.toString(), lang)
            }

            trim.startsWith("### ") -> {
                out += BlocoMd.Titulo(3, trim.removePrefix("### ").trim())
                i++
            }
            trim.startsWith("## ") -> {
                out += BlocoMd.Titulo(2, trim.removePrefix("## ").trim())
                i++
            }
            trim.startsWith("# ") -> {
                out += BlocoMd.Titulo(1, trim.removePrefix("# ").trim())
                i++
            }

            RE_TITULO_NEGRITO.matches(trim) -> {
                val texto = RE_TITULO_NEGRITO.find(trim)!!.groupValues[1].trim()
                out += BlocoMd.Titulo(2, texto)
                i++
            }

            trim.startsWith(">") -> {
                val buf = StringBuilder()
                while (i < linhas.size) {
                    val t = linhas[i].trim()
                    if (!t.startsWith(">")) break
                    val corpo = t.removePrefix(">").trimStart()
                    if (buf.isNotEmpty()) buf.append(' ')
                    buf.append(corpo)
                    i++
                }
                val corpo = buf.toString()
                val marcador = RE_CALLOUT_MARCADOR.find(corpo.trimStart())
                val saborEmoji = SaborCallout.porEmoji(corpo)
                out += when {
                    marcador != null -> BlocoMd.Callout(
                        SaborCallout.from(marcador.groupValues[1]).chave,
                        corpo.trimStart().removeRange(marcador.range).trimStart(),
                    )
                    saborEmoji != null -> BlocoMd.Callout(
                        saborEmoji.chave,
                        corpo.trimStart().removePrefix(saborEmoji.emoji).trimStart(),
                    )
                    else -> BlocoMd.Quote(corpo)
                }
            }

            // Tabela GFM: linha com `|` seguida de uma linha-separador (`| --- | --- |`).
            // A linha-separador é a assinatura — sem ela, um `|` solto continua sendo texto.
            i + 1 < linhas.size && trim.contains("|") &&
                RE_TABELA_SEP.matches(linhas[i + 1].trim()) -> {
                val cabecalho = celulasTabela(trim)
                i += 2 // pula cabeçalho + separador
                val corpo = mutableListOf<List<String>>()
                while (i < linhas.size) {
                    val t = linhas[i].trim()
                    if (t.isEmpty() || !t.contains("|")) break
                    corpo += celulasTabela(t)
                    i++
                }
                out += BlocoMd.Tabela(cabecalho, corpo)
            }

            RE_CHECK.matches(trim) -> {
                val itens = mutableListOf<ItemCheck>()
                while (i < linhas.size) {
                    val m = RE_CHECK.find(linhas[i].trim()) ?: break
                    val marcado = m.groupValues[1].lowercase() == "x"
                    itens += ItemCheck(m.groupValues[2].trim(), marcado)
                    i++
                }
                out += BlocoMd.Checklist(itens)
            }

            trim.matches(Regex("""^[-*]\s+.+""")) || trim.matches(Regex("""^\d+\.\s+.+""")) -> {
                val ordenada = trim.matches(Regex("""^\d+\.\s+.+"""))
                val itens = mutableListOf<String>()
                while (i < linhas.size) {
                    val t = linhas[i].trim()
                    val item = when {
                        t.matches(Regex("""^[-*]\s+.+""")) ->
                            t.replace(Regex("""^[-*]\s+"""), "")
                        t.matches(Regex("""^\d+\.\s+.+""")) ->
                            t.replace(Regex("""^\d+\.\s+"""), "")
                        else -> break
                    }
                    itens += item
                    i++
                }
                out += BlocoMd.Lista(ordenada, itens)
            }

            else -> {
                val buf = StringBuilder(trim)
                i++
                while (i < linhas.size) {
                    val t = linhas[i].trim()
                    if (t.isEmpty()) break
                    if (t == "---" || t == "***" || t == "___") break
                    // Início de tabela: linha com `|` cuja seguinte é a linha-separador.
                    if (t.contains("|") && i + 1 < linhas.size &&
                        RE_TABELA_SEP.matches(linhas[i + 1].trim())
                    ) {
                        break
                    }
                    if (t.startsWith("#") || t.startsWith(">") || t.startsWith("```") ||
                        RE_TITULO_NEGRITO.matches(t) ||
                        t.matches(Regex("""^[-*]\s+.+""")) || t.matches(Regex("""^\d+\.\s+.+"""))
                    ) {
                        break
                    }
                    buf.append(' ').append(t)
                    i++
                }
                out += BlocoMd.Paragrafo(buf.toString())
            }
        }
    }
    return out
}

private fun estiloInline(fonte: String): AnnotatedString {
    val bold = SpanStyle(fontWeight = FontWeight.SemiBold, color = OrbitTokens.textHigh)
    val italic = SpanStyle(fontStyle = FontStyle.Italic)
    val code = SpanStyle(
        fontFamily = FontFamily.Monospace,
        color = OrbitTokens.accentText,
        background = OrbitTokens.ink0.copy(alpha = 0.55f),
        fontSize = 13.sp,
    )
    val strike = SpanStyle(
        textDecoration = TextDecoration.LineThrough,
        color = OrbitTokens.textLow,
    )
    val linkStyle = SpanStyle(
        color = OrbitTokens.accentText,
        textDecoration = TextDecoration.Underline,
        fontWeight = FontWeight.Medium,
    )

    return buildAnnotatedString {
        var rest = fonte
        // Links primeiro; depois bold/italic/code/strike.
        val pattern = Regex(
            """\[(.+?)]\((https?://[^\s)]+)\)|\*\*(.+?)\*\*|\*(.+?)\*|`(.+?)`|~~(.+?)~~""",
        )
        while (rest.isNotEmpty()) {
            val match = pattern.find(rest)
            if (match == null) {
                append(rest)
                break
            }
            if (match.range.first > 0) {
                append(rest.substring(0, match.range.first))
            }
            when {
                match.groupValues[1].isNotEmpty() -> {
                    val label = match.groupValues[1]
                    val url = match.groupValues[2]
                    pushLink(
                        LinkAnnotation.Url(
                            url = url,
                            styles = TextLinkStyles(style = linkStyle),
                        ),
                    )
                    append(label)
                    pop()
                }
                match.groupValues[3].isNotEmpty() -> withStyle(bold) { append(match.groupValues[3]) }
                match.groupValues[4].isNotEmpty() -> withStyle(italic) { append(match.groupValues[4]) }
                match.groupValues[5].isNotEmpty() -> withStyle(code) { append(" ${match.groupValues[5]} ") }
                match.groupValues[6].isNotEmpty() -> withStyle(strike) { append(match.groupValues[6]) }
            }
            rest = rest.substring(match.range.last + 1)
        }
    }
}
