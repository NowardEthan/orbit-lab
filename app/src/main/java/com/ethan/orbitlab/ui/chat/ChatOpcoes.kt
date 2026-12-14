package com.ethan.orbitlab.ui.chat

import android.content.Context
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.WrapText
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.ethan.orbitlab.data.ChatRepository
import com.ethan.orbitlab.data.Mensagem
import com.ethan.orbitlab.data.billing.PlanosNav
import com.ethan.orbitlab.data.billing.UsageRepository
import com.ethan.orbitlab.data.billing.UsageSnapshot
import com.ethan.orbitlab.data.billing.formatarReset
import com.ethan.orbitlab.data.billing.planoPorId
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.ui.theme.orbitPressable
import java.util.Locale
import java.util.UUID

/** Pérola da lua — o mesmo tom da marca da tela inicial e do ícone. */
private val Perola = Color(0xFFE8E4DA)
private val PerigoSuave = Color(0xFFE8968A)

// ───────────────────────────── Topo do chat ─────────────────────────────

/**
 * Topo do chat em tela inteira: ☰ (gaveta) · lua + título · anel de uso · ⋮.
 * O título vira campo de texto ao renomear; o anel abre o painel «Seu uso».
 */
@Composable
internal fun ChatTopo(
    titulo: String,
    onAbrirGaveta: () -> Unit,
    onNovaConversa: () -> Unit,
    onRenomear: (String) -> Unit,
    onBuscar: () -> Unit,
    onExportar: () -> Unit,
    onApagar: () -> Unit,
) {
    val tituloExibido = if (titulo.equals("Nova conversa", ignoreCase = true)) "Luna" else titulo
    var renomeando by remember { mutableStateOf(false) }
    var usoAberto by remember { mutableStateOf(false) }
    var menuAberto by remember { mutableStateOf(false) }
    val usage by UsageRepository.usage.collectAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BotaoRedondoTopo(descricao = "Abrir menu", onClick = onAbrirGaveta) {
            Canvas(Modifier.size(18.dp)) {
                val traco = 1.8.dp.toPx()
                drawLine(Perola, Offset(0f, size.height * 0.33f), Offset(size.width, size.height * 0.33f), traco, StrokeCap.Round)
                drawLine(Perola, Offset(0f, size.height * 0.67f), Offset(size.width * 0.62f, size.height * 0.67f), traco, StrokeCap.Round)
            }
        }
        Spacer(Modifier.width(12.dp))
        LuaPequena(Modifier.size(18.dp))
        Spacer(Modifier.width(9.dp))
        Box(Modifier.weight(1f)) {
            if (renomeando) {
                CampoRenomear(
                    inicial = titulo,
                    onSalvar = { novo ->
                        renomeando = false
                        if (novo.isNotBlank() && novo != titulo) onRenomear(novo)
                    },
                )
            } else {
                Text(
                    tituloExibido,
                    color = OrbitTokens.textHiN,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    letterSpacing = (-0.1).sp,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box {
            BotaoRedondoTopo(
                descricao = descricaoUso(usage),
                onClick = { menuAberto = false; usoAberto = true },
            ) { AnelUso(usage) }
            if (usoAberto) {
                Popup(
                    popupPositionProvider = AbaixoDoAnchor(LocalDensity.current.run { 8.dp.roundToPx() }),
                    onDismissRequest = { usoAberto = false },
                    properties = PopupProperties(focusable = true),
                ) {
                    EntradaPop(origem = TransformOrigin(1f, 0f)) {
                        PainelUso(usage, onVerPlanos = { usoAberto = false; PlanosNav.abrir() })
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Box {
            BotaoRedondoTopo(descricao = "Opções da conversa", onClick = { usoAberto = false; menuAberto = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = Perola, modifier = Modifier.size(20.dp))
            }
            if (menuAberto) {
                Popup(
                    popupPositionProvider = AbaixoDoAnchor(LocalDensity.current.run { 8.dp.roundToPx() }),
                    onDismissRequest = { menuAberto = false },
                    properties = PopupProperties(focusable = true),
                ) {
                    EntradaPop(origem = TransformOrigin(1f, 0f)) {
                        MenuFlutuante(
                            itens = listOf(
                                ItemMenu(IconesChat.Nova, "Nova conversa") { onNovaConversa() },
                                ItemMenu(IconesChat.Editar, "Renomear") { renomeando = true },
                                ItemMenu(IconesChat.Buscar, "Buscar na conversa") { onBuscar() },
                                ItemMenu(IconesChat.Compartilhar, "Exportar conversa") { onExportar() },
                                ItemMenu(IconesChat.Apagar, "Apagar conversa", perigo = true) { onApagar() },
                            ),
                            onEscolher = { menuAberto = false },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BotaoRedondoTopo(
    descricao: String,
    onClick: () -> Unit,
    conteudo: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(OrbitTokens.graphiteSurf)
            .orbitPressable(onClick = onClick)
            .semantics {
                contentDescription = descricao
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) { conteudo() }
}

@Composable
private fun LuaPequena(modifier: Modifier) {
    val fundo = OrbitTokens.graphiteBg
    Canvas(modifier) {
        val r = size.minDimension / 2f
        drawCircle(Perola, radius = r)
        drawCircle(fundo, radius = r * 1.09f, center = Offset(center.x - r * 0.64f, center.y - r * 0.27f))
    }
}

@Composable
private fun CampoRenomear(inicial: String, onSalvar: (String) -> Unit) {
    var texto by remember { mutableStateOf(inicial) }
    var jaFocou by remember { mutableStateOf(false) }
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { foco.requestFocus() }
    BasicTextField(
        value = texto,
        onValueChange = { texto = it.take(48) },
        singleLine = true,
        textStyle = TextStyle(color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium),
        cursorBrush = SolidColor(Perola),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSalvar(texto.trim()) }),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(foco)
            .onFocusChanged {
                if (it.isFocused) jaFocou = true
                else if (jaFocou) onSalvar(texto.trim())
            }
            .semantics { contentDescription = "Nome da conversa" },
        decorationBox = { campo ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(OrbitTokens.graphiteSurf)
                    .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) { campo() }
        },
    )
}

// ───────────────────────────── Uso ─────────────────────────────

private fun descricaoUso(u: UsageSnapshot): String = when {
    u.loading -> "Seu uso"
    u.ilimitado -> "Seu uso: sem limite"
    else -> "Seu uso: ${u.pct}% do limite"
}

/** Anel com a porcentagem usada no meio — lê como uso, não como carregando. */
@Composable
private fun AnelUso(u: UsageSnapshot) {
    val alvo = if (u.loading || u.ilimitado) 0f else u.pct / 100f
    val frac by animateFloatAsState(alvo, tween(600, easing = FastOutSlowInEasing), label = "anelUso")
    val trilho = OrbitTokens.graphiteRaised
    val cor = if (!u.ilimitado && u.pct >= 90) OrbitTokens.warning else Perola
    Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(30.dp)) {
            val traco = 2.4.dp.toPx()
            val inset = traco / 2f
            val area = Size(size.width - traco, size.height - traco)
            drawArc(trilho, 0f, 360f, false, Offset(inset, inset), area, style = Stroke(traco))
            if (frac > 0f) {
                drawArc(cor, -90f, 360f * frac, false, Offset(inset, inset), area, style = Stroke(traco, cap = StrokeCap.Round))
            }
        }
        Text(
            when {
                u.loading -> "…"
                u.ilimitado -> "∞"
                else -> "${u.pct}%"
            },
            color = OrbitTokens.textHiN,
            fontSize = if (u.ilimitado) 13.sp else 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp,
        )
    }
}

@Composable
private fun PainelUso(u: UsageSnapshot, onVerPlanos: () -> Unit) {
    val plano = planoPorId(u.planId)
    val agora = System.currentTimeMillis()
    Column(
        Modifier
            .width(300.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(OrbitTokens.graphiteRaised)
            .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(26.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Seu uso",
                color = OrbitTokens.textHiN,
                fontSize = 20.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.weight(1f),
            )
            Text(
                plano.nome,
                color = Color(0xFF111112),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(Perola)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        when {
            u.loading -> Text("Carregando…", color = OrbitTokens.textMidN, fontSize = 14.sp)
            u.ilimitado -> Text("Sem limite no seu plano.", color = OrbitTokens.textMidN, fontSize = 14.sp)
            else -> {
                val rotulo = when {
                    u.cycle == "monthly" -> "Este mês"
                    u.windowHours != null -> "Últimas ${u.windowHours}h"
                    else -> "Agora"
                }
                LinhaLimite(
                    nome = rotulo,
                    pct = u.pct,
                    renova = u.resetsAtMs?.let { "Renova ${formatarReset(it - agora)}" },
                )
                u.weeklyTokens?.takeIf { it.limit > 0 }?.let { w ->
                    val pctSemana = ((w.used.toDouble() / w.limit) * 100).toInt().coerceIn(0, 100)
                    LinhaLimite(
                        nome = "Esta semana",
                        pct = pctSemana,
                        renova = w.resetsAtMs?.let { "Renova ${formatarReset(it - agora)}" },
                    )
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(99.dp))
                .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(99.dp))
                .orbitPressable(onClick = onVerPlanos)
                .semantics { role = Role.Button },
            contentAlignment = Alignment.Center,
        ) {
            Text("Ver planos", color = OrbitTokens.textHiN, fontSize = 15.sp)
        }
    }
}

@Composable
private fun LinhaLimite(nome: String, pct: Int, renova: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            Text(nome, color = OrbitTokens.textHiN, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text("$pct% usado", color = OrbitTokens.textMidN, fontSize = 14.sp)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(OrbitTokens.graphiteSurf)
                .semantics { contentDescription = "$nome: $pct% usado" },
        ) {
            Box(
                Modifier
                    .fillMaxWidth(pct / 100f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (pct >= 90) OrbitTokens.warning else Perola),
            )
        }
        if (renova != null) Text(renova, color = OrbitTokens.textLowN, fontSize = 12.sp)
    }
}

// ───────────────────────────── Menu flutuante ─────────────────────────────

internal data class ItemMenu(
    val icone: ImageVector,
    val rotulo: String,
    val perigo: Boolean = false,
    val onClick: () -> Unit,
)

/** Caixa arredondada com ícone + texto por linha — o mesmo menu da mensagem e da conversa. */
@Composable
internal fun MenuFlutuante(itens: List<ItemMenu>, onEscolher: () -> Unit) {
    Column(
        Modifier
            .widthIn(min = 236.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(OrbitTokens.graphiteRaised)
            .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(24.dp))
            .padding(6.dp),
    ) {
        itens.forEach { item ->
            val cor = if (item.perigo) PerigoSuave else OrbitTokens.textHiN
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .orbitPressable(onClick = { onEscolher(); item.onClick() })
                    .semantics { role = Role.Button }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(item.icone, contentDescription = null, tint = cor, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(14.dp))
                Text(item.rotulo, color = cor, fontSize = 15.5.sp)
            }
        }
    }
}

/** Entrada do pop: cresce um pouco a partir do canto de onde veio. */
@Composable
internal fun EntradaPop(origem: TransformOrigin, conteudo: @Composable () -> Unit) {
    val anima = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anima.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 700f)) }
    Box(
        Modifier.graphicsLayer {
            val v = anima.value
            alpha = v.coerceIn(0f, 1f)
            scaleX = 0.88f + 0.12f * v
            scaleY = 0.88f + 0.12f * v
            transformOrigin = origem
        },
    ) { conteudo() }
}

/** Abaixo do botão, alinhado pela direita (anel / ⋮ do topo). */
private class AbaixoDoAnchor(private val margem: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = (anchorBounds.right - popupContentSize.width)
            .coerceIn(margem, (windowSize.width - popupContentSize.width - margem).coerceAtLeast(margem))
        return IntOffset(x, anchorBounds.bottom + margem)
    }
}

/**
 * Menu da mensagem colado nela: embaixo se couber, senão em cima. Sua mensagem alinha pela
 * direita; a da Luna, pela esquerda.
 */
internal class PosicaoMenuMensagem(
    private val alinharDireita: Boolean,
    private val margem: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val xBruto = if (alinharDireita) anchorBounds.right - popupContentSize.width else anchorBounds.left
        val x = xBruto.coerceIn(margem, (windowSize.width - popupContentSize.width - margem).coerceAtLeast(margem))
        val abaixo = anchorBounds.bottom + margem
        val acima = anchorBounds.top - margem - popupContentSize.height
        val y = when {
            abaixo + popupContentSize.height <= windowSize.height - margem -> abaixo
            acima >= margem -> acima
            else -> (windowSize.height - popupContentSize.height - margem).coerceAtLeast(margem)
        }
        return IntOffset(x, y)
    }
}

/**
 * O que aparece no menu ao segurar uma mensagem. Da Luna: copiar, selecionar, refazer,
 * continuar (só a última), ouvir, referenciar. Sua: copiar, selecionar, referenciar,
 * editar e reenviar, reenviar.
 */
internal fun itensMenuMensagem(
    m: Mensagem,
    ehUltima: Boolean,
    lendo: Boolean,
    onCopiar: () -> Unit,
    onSelecionar: () -> Unit,
    onRefazer: () -> Unit,
    onContinuar: () -> Unit,
    onOuvir: () -> Unit,
    onReferenciar: () -> Unit,
    onReferenciarMidia: (ComposerAttachment) -> Unit,
    onEditarReenviar: () -> Unit,
    onReenviar: () -> Unit,
): List<ItemMenu> = buildList {
    val temTexto = m.texto.isNotBlank()
    if (temTexto) {
        add(ItemMenu(IconesChat.Copiar, "Copiar mensagem", onClick = onCopiar))
        add(ItemMenu(IconesChat.Selecionar, "Selecionar texto", onClick = onSelecionar))
    }
    if (m.isLuna && !m.erro) {
        add(ItemMenu(IconesChat.Refazer, "Refazer resposta", onClick = onRefazer))
        if (ehUltima && temTexto) add(ItemMenu(IconesChat.Continuar, "Continuar escrevendo", onClick = onContinuar))
        if (temTexto) {
            add(
                ItemMenu(
                    if (lendo) IconesChat.PararLeitura else IconesChat.Ouvir,
                    if (lendo) "Parar leitura" else "Ouvir",
                    onClick = onOuvir,
                ),
            )
        }
    }
    if (temTexto || m.attachments.isNotEmpty()) {
        add(ItemMenu(IconesChat.Referenciar, "Referenciar mensagem", onClick = onReferenciar))
    }
    m.attachments
        .filter { it.kind == AttachmentKind.IMAGE || it.kind == AttachmentKind.VIDEO }
        .forEach { att ->
            val rotulo = if (att.kind == AttachmentKind.VIDEO) "Referenciar vídeo" else "Referenciar imagem"
            add(ItemMenu(IconesChat.Imagem, rotulo, onClick = { onReferenciarMidia(att) }))
        }
    if (!m.isLuna) {
        add(ItemMenu(IconesChat.Editar, "Editar e reenviar", onClick = onEditarReenviar))
        add(ItemMenu(IconesChat.Refazer, "Reenviar", onClick = onReenviar))
    }
}

// ───────────────────────────── Ações da resposta ─────────────────────────────

/**
 * Fileira discreta embaixo da resposta da Luna: copiar · refazer · continuar · ouvir · ⋯
 * e, quando ela foi refeita, ‹ 2/3 › pra ir e voltar entre as versões.
 */
@Composable
internal fun LinhaAcoesResposta(
    podeRefazer: Boolean,
    podeContinuar: Boolean,
    lendo: Boolean,
    versoes: ChatRepository.VersoesResposta?,
    onCopiar: () -> Unit,
    onRefazer: () -> Unit,
    onContinuar: () -> Unit,
    onOuvir: () -> Unit,
    onMais: () -> Unit,
    onVersao: (Int) -> Unit,
) {
    Row(
        Modifier
            // Puxa pra esquerda o respiro do botão: o 1º ícone alinha com o texto da Luna.
            .offset(x = (-9).dp)
            .semantics { contentDescription = "Ações da resposta" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AcaoPequena(Icons.Rounded.ContentCopy, "Copiar", onCopiar)
        if (podeRefazer) AcaoPequena(Icons.Rounded.Refresh, "Refazer resposta", onRefazer)
        if (podeContinuar) AcaoPequena(Icons.AutoMirrored.Rounded.WrapText, "Continuar escrevendo", onContinuar)
        AcaoPequena(
            if (lendo) Icons.Rounded.StopCircle else Icons.AutoMirrored.Rounded.VolumeUp,
            if (lendo) "Parar leitura" else "Ouvir",
            onOuvir,
            tint = if (lendo) Perola else OrbitTokens.textLowN,
        )
        AcaoPequena(Icons.Rounded.MoreHoriz, "Mais opções", onMais)
        if (versoes != null && versoes.textos.size > 1) {
            Spacer(Modifier.width(4.dp))
            val n = versoes.textos.size
            val i = versoes.atual
            AcaoPequena(
                Icons.Rounded.ChevronLeft,
                "Versão anterior",
                { if (i > 0) onVersao(i - 1) },
                tint = if (i > 0) OrbitTokens.textMidN else OrbitTokens.graphiteRaised,
            )
            Text(
                "${i + 1}/$n",
                color = OrbitTokens.textMidN,
                fontSize = 12.5.sp,
                modifier = Modifier.semantics { contentDescription = "Versão ${i + 1} de $n" },
            )
            AcaoPequena(
                Icons.Rounded.ChevronRight,
                "Próxima versão",
                { if (i < n - 1) onVersao(i + 1) },
                tint = if (i < n - 1) OrbitTokens.textMidN else OrbitTokens.graphiteRaised,
            )
        }
    }
}

@Composable
private fun AcaoPequena(
    icone: ImageVector,
    descricao: String,
    onClick: () -> Unit,
    tint: Color = OrbitTokens.textLowN,
) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .orbitPressable(onClick = onClick)
            .semantics {
                contentDescription = descricao
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icone, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
    }
}

// ───────────────────────────── Selecionar texto ─────────────────────────────

/** Texto em tela cheia pra escolher um trecho (segura e arrasta), com «Copiar tudo». */
@Composable
internal fun SelecionarTextoTela(texto: String, onCopiarTudo: () -> Unit, onFechar: () -> Unit) {
    Dialog(
        onDismissRequest = onFechar,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(OrbitTokens.graphiteBg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BotaoRedondoTopo(descricao = "Fechar", onClick = onFechar) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = Perola, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    "Selecionar texto",
                    color = OrbitTokens.textHiN,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(Perola)
                        .orbitPressable(onClick = onCopiarTudo)
                        .semantics { role = Role.Button }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text("Copiar tudo", color = Color(0xFF111112), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
            SelectionContainer(Modifier.weight(1f)) {
                Text(
                    texto,
                    color = OrbitTokens.textHiN,
                    fontSize = 17.sp,
                    lineHeight = 27.sp,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 16.dp),
                )
            }
            Text(
                "Segure e arraste para escolher um trecho",
                color = OrbitTokens.textLowN,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
            )
        }
    }
}

// ───────────────────────────── Ouvir (voz do sistema) ─────────────────────────────

/** Lê respostas em voz alta com o TTS do aparelho, em pt-BR. Uma de cada vez. */
@Stable
internal class LeitorVoz(context: Context) {
    var lendoId by mutableStateOf<String?>(null)
        private set
    private var pronto = false
    private var pendente: Pair<String, String>? = null
    private val tts: TextToSpeech

    init {
        tts = TextToSpeech(context.applicationContext) { status -> aoIniciar(status) }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { if (lendoId == utteranceId?.substringBefore('#')) lendoId = null }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { lendoId = null }
        })
    }

    private fun aoIniciar(status: Int) {
        pronto = status == TextToSpeech.SUCCESS
        if (pronto) {
            tts.language = Locale("pt", "BR")
            pendente?.let { (id, t) -> falar(id, t) }
        } else {
            lendoId = null
        }
        pendente = null
    }

    fun alternar(id: String, texto: String) {
        if (lendoId == id) { parar(); return }
        lendoId = id
        if (!pronto) { pendente = id to texto; return }
        falar(id, texto)
    }

    private fun falar(id: String, texto: String) {
        tts.stop()
        tts.speak(textoParaFala(texto), TextToSpeech.QUEUE_FLUSH, null, "$id#${UUID.randomUUID()}")
    }

    fun parar() {
        tts.stop()
        lendoId = null
    }

    fun desligar() {
        tts.stop()
        tts.shutdown()
    }
}

@Composable
internal fun rememberLeitorVoz(): LeitorVoz {
    val context = LocalContext.current
    val leitor = remember { LeitorVoz(context) }
    DisposableEffect(leitor) { onDispose { leitor.desligar() } }
    return leitor
}

/** Tira a marcação do markdown pra voz não ler asterisco, cerquilha e afins. */
internal fun textoParaFala(md: String): String =
    md.replace(Regex("```[\\s\\S]*?```"), " ")
        .replace(Regex("`([^`]*)`"), "$1")
        .replace(Regex("!?\\[([^\\]]*)\\]\\([^)]*\\)"), "$1")
        .replace(Regex("(?m)^\\s{0,3}(#{1,6}|>|[-*+]|\\d+\\.)\\s+"), "")
        .replace(Regex("[*_~]{1,3}"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

/** «Copiado» — só onde o próprio Android não mostra aviso ao copiar (antes do 13). */
internal fun avisarCopiado(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, "Copiado", Toast.LENGTH_SHORT).show()
    }
}

/** Ícones das opções do chat num lugar só. */
internal object IconesChat {
    val Copiar get() = Icons.Rounded.ContentCopy
    val Refazer get() = Icons.Rounded.Refresh
    val Continuar get() = Icons.AutoMirrored.Rounded.WrapText
    val Ouvir get() = Icons.AutoMirrored.Rounded.VolumeUp
    val PararLeitura get() = Icons.Rounded.StopCircle
    val Nova get() = Icons.Rounded.Add
    val Editar get() = Icons.Rounded.Edit
    val Buscar get() = Icons.Rounded.Search
    val Compartilhar get() = Icons.Rounded.IosShare
    val Apagar get() = Icons.Rounded.DeleteOutline
    val Selecionar get() = Icons.Rounded.TextFields
    val Referenciar get() = Icons.Rounded.FormatQuote
    val Imagem get() = Icons.Rounded.Image
}
