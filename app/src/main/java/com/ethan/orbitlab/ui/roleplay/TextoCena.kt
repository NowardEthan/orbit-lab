package com.ethan.orbitlab.ui.roleplay

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.data.roleplay.retrato

/** Cores da cena: narração em pérola, ação recuada, fala acesa. */
internal object CoresCena {
    val Perola = Color(0xFFE8E4DA)
    val Narracao = Color(0xFFD9D5CC)
    val Acao = Color(0xFFA9A49A)
    val Fala = Color(0xFFF6F2E8)
    val Pensamento = Color(0xFF9C9890)
}

private sealed interface BlocoCena {
    data class Paragrafo(val texto: String) : BlocoCena
    data class Citacao(val texto: String) : BlocoCena
    data class Item(val texto: String, val marcador: String) : BlocoCena
    data class Titulo(val texto: String) : BlocoCena
    data object Divisor : BlocoCena
}

private fun blocos(md: String): List<BlocoCena> {
    val saida = mutableListOf<BlocoCena>()
    val paragrafo = StringBuilder()
    fun fechar() {
        if (paragrafo.isNotBlank()) saida += BlocoCena.Paragrafo(paragrafo.toString().trim())
        paragrafo.clear()
    }
    md.replace("\r", "").lines().forEach { bruta ->
        val linha = bruta.trimEnd()
        val t = linha.trimStart()
        when {
            t.isEmpty() -> fechar()
            Regex("^(-{3,}|\\*{3,}|_{3,})$").matches(t) -> { fechar(); saida += BlocoCena.Divisor }
            t.startsWith("#") -> { fechar(); saida += BlocoCena.Titulo(t.trimStart('#').trim()) }
            t.startsWith(">") -> { fechar(); saida += BlocoCena.Citacao(t.removePrefix(">").trim()) }
            Regex("^[-+•*]\\s+.*").matches(t) -> { fechar(); saida += BlocoCena.Item(t.drop(1).trim(), "•") }
            Regex("^\\d+[.)]\\s+.*").matches(t) -> {
                fechar()
                val n = t.takeWhile { it.isDigit() }
                saida += BlocoCena.Item(t.dropWhile { it.isDigit() }.drop(1).trim(), "$n.")
            }
            else -> {
                if (paragrafo.isNotEmpty()) paragrafo.append('\n')
                paragrafo.append(linha)
            }
        }
    }
    fechar()
    return saida
}

/**
 * Inline de roleplay: `*ação*` / `_ação_` em itálico recuado, `**negrito**`, `***os dois***`,
 * `~~riscado~~`, `` `código` ``, e falas entre aspas ("…", “…”, «…») acesas.
 */
internal fun inlineCena(texto: String, base: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    var dentroFala = false
    var fechaFala = '"'
    // Fala sempre em pé, mesmo quando o modelo põe a fala dentro dos *asteriscos* da ação.
    fun estiloFala() = SpanStyle(color = CoresCena.Fala, fontStyle = FontStyle.Normal)
    while (i < texto.length) {
        val c = texto[i]
        // Marcadores de ênfase: procura o fechamento igual; sem fechamento, é texto comum
        // (importante no stream, quando o fechamento ainda não chegou).
        val marcador = when {
            texto.startsWith("***", i) -> "***"
            texto.startsWith("**", i) -> "**"
            texto.startsWith("~~", i) -> "~~"
            c == '*' || c == '`' -> c.toString()
            c == '_' && (i == 0 || !texto[i - 1].isLetterOrDigit()) -> "_"
            else -> null
        }
        if (marcador != null) {
            val fim = texto.indexOf(marcador, i + marcador.length)
            if (fim > i) {
                val miolo = texto.substring(i + marcador.length, fim)
                val estilo = when (marcador) {
                    "***" -> SpanStyle(fontWeight = FontWeight.SemiBold, fontStyle = FontStyle.Italic)
                    "**" -> SpanStyle(fontWeight = FontWeight.SemiBold, color = CoresCena.Fala)
                    "~~" -> SpanStyle(textDecoration = TextDecoration.LineThrough)
                    "`" -> SpanStyle(fontFamily = FontFamily.Monospace, background = OrbitTokens.graphiteRaised)
                    else -> SpanStyle(fontStyle = FontStyle.Italic, color = CoresCena.Acao)
                }
                withStyle(estilo) { append(inlineCena(miolo, base)) }
                i = fim + marcador.length
                continue
            }
        }
        val abreAspas = c == '"' || c == '“' || c == '«'
        if (!dentroFala && abreAspas) {
            fechaFala = when (c) { '“' -> '”'; '«' -> '»'; else -> '"' }
            dentroFala = true
            pushStyle(estiloFala())
            append(c)
        } else if (dentroFala && c == fechaFala) {
            append(c)
            pop()
            dentroFala = false
        } else {
            append(c)
        }
        i++
    }
    if (dentroFala) pop()
}

/** Texto de cena com markdown leve e cores de roleplay. */
@Composable
internal fun TextoCena(
    texto: String,
    modifier: Modifier = Modifier,
    cor: Color = CoresCena.Narracao,
    tamanho: Int = 16,
) {
    val lista = remember(texto) { blocos(texto) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        lista.forEach { b ->
            when (b) {
                is BlocoCena.Paragrafo -> Text(
                    inlineCena(b.texto, cor),
                    color = cor,
                    fontSize = tamanho.sp,
                    lineHeight = (tamanho * 1.6f).sp,
                )
                is BlocoCena.Citacao -> Row {
                    Box(
                        Modifier
                            .width(2.dp)
                            .height((tamanho * 1.6f).dp)
                            .background(OrbitTokens.graphiteHair),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        inlineCena(b.texto, CoresCena.Pensamento),
                        color = CoresCena.Pensamento,
                        fontSize = tamanho.sp,
                        fontStyle = FontStyle.Italic,
                        lineHeight = (tamanho * 1.6f).sp,
                    )
                }
                is BlocoCena.Item -> Row {
                    Text(b.marcador, color = CoresCena.Acao, fontSize = tamanho.sp, modifier = Modifier.width(22.dp))
                    Text(inlineCena(b.texto, cor), color = cor, fontSize = tamanho.sp, lineHeight = (tamanho * 1.6f).sp)
                }
                is BlocoCena.Titulo -> Text(
                    inlineCena(b.texto, CoresCena.Fala),
                    color = CoresCena.Fala,
                    fontSize = (tamanho + 2).sp,
                    fontFamily = FontFamily.Serif,
                )
                BlocoCena.Divisor -> Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, OrbitTokens.graphiteHair, Color.Transparent),
                            ),
                        ),
                )
            }
        }
    }
}

/** Tons suaves pra distinguir quem fala (um por nome, sempre o mesmo). */
private val PaletaNomes = listOf(
    Color(0xFFD08CA2), Color(0xFF8FAAD8), Color(0xFFD3B37C), Color(0xFFA996DA),
    Color(0xFF8CC3A9), Color(0xFFD69C7C), Color(0xFF9DB7CB), Color(0xFFC9A2C2),
)

/** Cor do nome de alguém: mesma pessoa, mesma cor, em qualquer tela. */
internal fun corDoNome(nome: String): Color {
    val chave = nome.trim().substringBefore(' ').lowercase()
    if (chave.isBlank()) return CoresCena.Perola
    return PaletaNomes[Math.floorMod(chave.hashCode(), PaletaNomes.size)]
}

/** Monograma do personagem: inicial em serifa num disco grafite (com um toque da cor da pessoa). */
@Composable
internal fun MonogramaPersonagem(nome: String, tamanho: Int = 36, cor: Color? = null) {
    val inicial = nome.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val topo = cor?.let { androidx.compose.ui.graphics.lerp(Color(0xFF2E2E31), it, 0.45f) } ?: Color(0xFF3A3A3D)
    Box(
        Modifier
            .size(tamanho.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(listOf(topo, Color(0xFF232325))),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(inicial, color = CoresCena.Perola, fontSize = (tamanho * 0.46f).sp, fontFamily = FontFamily.Serif)
    }
}

/** Rosto de alguém da história: o retrato gerado no celular do jogo, ou o monograma na cor da pessoa. */
@Composable
internal fun RostoPessoa(mundoId: String?, nome: String, tamanho: Int = 30) {
    val celulares by com.ethan.orbitlab.data.roleplay.MundoRepository.celulares.collectAsState()
    val caminho = remember(mundoId, nome, celulares[mundoId]?.retratos) {
        mundoId?.let { com.ethan.orbitlab.data.roleplay.MundoRepository.retrato(it, nome) }
    }
    val img = imagemDoArquivo(caminho.orEmpty())
    if (img != null) {
        androidx.compose.foundation.Image(
            img,
            contentDescription = nome,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.size(tamanho.dp).clip(CircleShape),
        )
    } else {
        MonogramaPersonagem(nome, tamanho, corDoNome(nome))
    }
}

/** «Escrevendo…» com três pontos respirando. */
@Composable
internal fun PontosEscrevendo() {
    val t = rememberInfiniteTransition(label = "pontos")
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { n ->
            val a by t.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(520, delayMillis = n * 160), RepeatMode.Reverse),
                label = "ponto$n",
            )
            Box(
                Modifier
                    .size(6.dp)
                    .graphicsLayer { alpha = a }
                    .clip(RoundedCornerShape(99.dp))
                    .background(CoresCena.Perola),
            )
        }
    }
}
