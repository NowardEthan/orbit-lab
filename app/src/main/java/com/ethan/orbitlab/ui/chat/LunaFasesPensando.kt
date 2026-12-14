package com.ethan.orbitlab.ui.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Pérola de luar da marca da Luna. */
private val LuarPerola = Color(0xFFE8E4DA)
private val LuarBrilho = Color(0xFFFFF8E8)
private val TextoApagado = Color(0xFF8A8883)

/** Uma batida inteira: lua nova → cheia → nova. Lua, halo e texto seguem o mesmo relógio. */
private const val CICLO_MS = 2400

/**
 * "Luna pensando" (Fases): a lua passa pelas fases enquanto ela pensa, com um halo que cresce
 * quando ela enche, e o rótulo acende junto: um feixe de luar atravessa as palavras no mesmo
 * sentido em que a lua se revela, e na lua cheia o texto ganha um brilho suave.
 * Cada etapa nova (Lendo…/Pensando…/Escrevendo…) entra subindo com fade.
 */
@Composable
internal fun LunaFasesPensando(
    label: String,
    modifier: Modifier = Modifier,
) {
    val relogio = rememberInfiniteTransition(label = "luna-fases")
    val p by relogio.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(CICLO_MS, easing = LinearEasing)),
        label = "ciclo",
    )
    // 0 → 1 → 0 ao longo da batida, suavizado nas pontas (lua "para" um instante na nova e na cheia).
    val cheia = FastOutSlowInEasing.transform(if (p < 0.5f) p * 2f else (1f - p) * 2f)
    // O feixe cruza o texto na primeira metade (enquanto a lua enche) e descansa na segunda.
    val feixe = FastOutSlowInEasing.transform((p * 2f).coerceAtMost(1f))

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LuaEmFase(cheia = cheia, modifier = Modifier.size(26.dp))
        AnimatedContent(
            targetState = label,
            transitionSpec = {
                (fadeIn(tween(320)) + slideInVertically(tween(320)) { it / 3 }) togetherWith
                    (fadeOut(tween(220)) + slideOutVertically(tween(220)) { -it / 3 })
            },
            label = "etapa",
        ) { etapa ->
            TextoLuar(texto = etapa, feixe = feixe, cheia = cheia)
        }
    }
}

/** Lua desenhada: disco pérola menos o disco da sombra, que desliza; halo atrás. */
@Composable
private fun LuaEmFase(cheia: Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val c = center
        // Halo: cresce e acende quando a lua enche.
        val raioHalo = r * (1.25f + 0.85f * cheia)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(LuarBrilho.copy(alpha = 0.12f + 0.38f * cheia), Color.Transparent),
                center = c,
                radius = raioHalo,
            ),
            radius = raioHalo,
            center = c,
        )
        // Sombra: começa cobrindo tudo (nova) e sai pela direita (cheia).
        val rs = r * 1.12f
        val deslocamento = cheia * (2f * r + rs) * 1.02f
        val lua = Path().apply { addOval(Rect(c, r)) }
        val sombra = Path().apply { addOval(Rect(Offset(c.x + deslocamento, c.y), rs)) }
        val iluminada = Path().apply { op(lua, sombra, PathOperation.Difference) }
        // Contorno quase invisível pra lua nova não sumir de vez.
        drawCircle(LuarPerola.copy(alpha = 0.14f), radius = r, center = c)
        drawPath(iluminada, LuarPerola)
    }
}

@Composable
private fun TextoLuar(texto: String, feixe: Float, cheia: Float) {
    var tamanho by remember { mutableStateOf(IntSize.Zero) }
    val largura = tamanho.width.toFloat().coerceAtLeast(1f)
    val faixa = largura * 0.28f
    val centro = -faixa + (largura + faixa * 2f) * feixe
    val brush = Brush.linearGradient(
        colorStops = arrayOf(
            0f to TextoApagado,
            0.5f to LuarBrilho,
            1f to TextoApagado,
        ),
        start = Offset(centro - faixa, 0f),
        end = Offset(centro + faixa, 0f),
    )
    Box {
        Text(
            text = texto,
            style = TextStyle(
                brush = brush,
                fontFamily = FontFamily.Serif,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                shadow = Shadow(
                    color = LuarBrilho.copy(alpha = 0.35f * cheia),
                    blurRadius = 1f + 14f * cheia,
                ),
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { tamanho = it.size },
        )
    }
}
