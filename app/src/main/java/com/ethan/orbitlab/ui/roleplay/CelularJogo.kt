package com.ethan.orbitlab.ui.roleplay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ethan.orbitlab.data.roleplay.MundoRepository
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.ui.theme.orbitPressable

/** Telas do celular do jogo. */
private sealed interface TelaCel {
    data object Inicio : TelaCel
    data object Mensagens : TelaCel
    data class Conversa(val contato: String) : TelaCel
    data object Emails : TelaCel
    data class LerEmail(val id: String) : TelaCel
    data class Escrever(val para: String = "", val assunto: String = "") : TelaCel
    data object Banco : TelaCel
    data object Agenda : TelaCel
    data object Notas : TelaCel
    data object Mapa : TelaCel
}

private val Coral = Color(0xFFE8968A)

/**
 * O celular do personagem, em tela cheia: apps de verdade (Mensagens, E-mail, Banco, Agenda,
 * Notas, Mapa). Mensagens e e-mails vão direto pra pessoa, que responde sem o narrador.
 */
@Composable
internal fun CelularJogo(
    mundoId: String,
    estado: MundoRepository.Estado,
    celular: MundoRepository.Celular,
    contatos: List<String>,
    lugares: List<String>,
    bateria: MundoRepository.Bateria?,
    inicial: String?,
    podeJogar: Boolean,
    onIr: (String) -> Unit,
    onFechar: () -> Unit,
) {
    var tela by remember { mutableStateOf<TelaCel>(if (inicial.isNullOrBlank()) TelaCel.Inicio else TelaCel.Conversa(inicial)) }
    val semBateria = bateria != null && bateria.inteiro <= 0
    val voltar: () -> Unit = {
        tela = when (val t = tela) {
            TelaCel.Inicio -> { onFechar(); TelaCel.Inicio }
            is TelaCel.Conversa -> TelaCel.Mensagens
            is TelaCel.LerEmail, is TelaCel.Escrever -> TelaCel.Emails
            else -> TelaCel.Inicio
        }
    }
    BackHandler { if (semBateria) onFechar() else voltar() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0C0F))
            // Segura os toques: nada atravessa pro chat de baixo.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Column(Modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
            BarraDoCelular(estado.hora, bateria)
            Box(Modifier.weight(1f)) {
                if (semBateria) {
                    TelaSemBateria()
                } else {
                    AnimatedContent(
                        targetState = tela,
                        transitionSpec = {
                            val entrandoNoApp = targetState !is TelaCel.Inicio
                            if (entrandoNoApp) {
                                (fadeIn(tween(220)) + scaleIn(tween(240), initialScale = 0.94f)) togetherWith fadeOut(tween(160))
                            } else {
                                fadeIn(tween(200)) togetherWith (fadeOut(tween(160)) + slideOutHorizontally(tween(200)) { it / 6 })
                            }
                        },
                        label = "celular",
                    ) { t ->
                        when (t) {
                            TelaCel.Inicio -> InicioCelular(estado, celular) { tela = it }
                            TelaCel.Mensagens -> AppMensagens(celular, contatos, onVoltar = voltar) { tela = TelaCel.Conversa(it) }
                            is TelaCel.Conversa -> AppConversa(mundoId, t.contato, celular, onVoltar = voltar)
                            TelaCel.Emails -> AppEmails(celular, onVoltar = voltar, onLer = { tela = TelaCel.LerEmail(it) }, onEscrever = { tela = TelaCel.Escrever() })
                            is TelaCel.LerEmail -> AppLerEmail(mundoId, celular.emails.firstOrNull { it.id == t.id }, onVoltar = voltar) { para, assunto ->
                                tela = TelaCel.Escrever(para, assunto)
                            }
                            is TelaCel.Escrever -> AppEscrever(t.para, t.assunto, contatos, onVoltar = voltar) { para, assunto, corpo ->
                                MundoRepository.enviarEmail(mundoId, para, assunto, corpo)
                                tela = TelaCel.Emails
                            }
                            TelaCel.Banco -> AppBanco(mundoId, estado, contatos, onVoltar = voltar)
                            TelaCel.Agenda -> AppAgenda(estado, onVoltar = voltar)
                            TelaCel.Notas -> AppNotas(mundoId, celular.notas, onVoltar = voltar)
                            TelaCel.Mapa -> AppMapa(estado, lugares, podeJogar, onVoltar = voltar) { onIr(it); onFechar() }
                        }
                    }
                }
            }
            // Barra de gesto: toque pra guardar o celular.
            Box(
                Modifier
                    .fillMaxWidth()
                    .orbitPressable(onClick = onFechar)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .width(110.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(OrbitTokens.textMidN),
                )
            }
        }
    }
}

private fun horaCurta(hora: String): String =
    Regex("(\\d{1,2})\\s*[:h]\\s*(\\d{2})?").find(hora)?.let { m ->
        m.groupValues[1].padStart(2, '0') + ":" + m.groupValues[2].ifBlank { "00" }
    } ?: "--:--"

@Composable
private fun BarraDoCelular(hora: String, bateria: MundoRepository.Bateria?) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(horaCurta(hora), color = OrbitTokens.textHiN, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (bateria != null) {
            if (bateria.carregando) Icon(Icons.Rounded.Bolt, contentDescription = "Carregando", tint = Perola, modifier = Modifier.size(13.dp))
            Text(
                "${bateria.inteiro}%",
                color = if (bateria.inteiro <= 15 && !bateria.carregando) Coral else OrbitTokens.textHiN,
                fontSize = 12.sp,
            )
            Spacer(Modifier.width(5.dp))
            Box(
                Modifier
                    .width(22.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .border(1.dp, OrbitTokens.textMidN, RoundedCornerShape(3.dp))
                    .padding(1.5.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(bateria.inteiro / 100f)
                        .height(7.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (bateria.inteiro <= 15 && !bateria.carregando) Coral else OrbitTokens.textHiN),
                )
            }
        }
    }
}

@Composable
private fun TelaSemBateria() {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = OrbitTokens.textLowN, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(14.dp))
        Text("Sem bateria", color = OrbitTokens.textMidN, fontSize = 16.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            "Coloque pra carregar (painel → Vida → toque no celular) e deixe o tempo passar.",
            color = OrbitTokens.textLowN,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 40.dp),
        )
    }
}

// ───────────── Tela inicial ─────────────

@Composable
private fun InicioCelular(estado: MundoRepository.Estado, celular: MundoRepository.Celular, abrir: (TelaCel) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1A1C22), Color(0xFF0B0C0F))))
            .padding(horizontal = 26.dp),
    ) {
        Spacer(Modifier.height(36.dp))
        Text(horaCurta(estado.hora), color = OrbitTokens.textHiN, fontSize = 64.sp, fontWeight = FontWeight.Light)
        Text(
            estado.hora.substringBefore(',').takeIf { it != estado.hora }?.trim()?.replaceFirstChar { it.uppercase() }
                ?: estado.clima.ifBlank { " " },
            color = OrbitTokens.textMidN,
            fontSize = 15.sp,
        )
        if (estado.clima.isNotBlank() && estado.hora.contains(',')) {
            Text(estado.clima, color = OrbitTokens.textLowN, fontSize = 13.sp)
        }
        Spacer(Modifier.height(40.dp))
        val apps = listOf(
            Triple("Mensagens", Icons.Rounded.ChatBubble, TelaCel.Mensagens) to celular.mensagensNaoLidas,
            Triple("E-mail", Icons.Rounded.Mail, TelaCel.Emails) to celular.emailsNaoLidos,
            Triple("Banco", Icons.Rounded.AccountBalance, TelaCel.Banco) to 0,
            Triple("Agenda", Icons.Rounded.CalendarMonth, TelaCel.Agenda) to estado.compromissos.size.coerceAtMost(0),
            Triple("Notas", Icons.Rounded.EditNote, TelaCel.Notas) to 0,
            Triple("Mapa", Icons.Rounded.Map, TelaCel.Mapa) to 0,
        )
        apps.chunked(3).forEach { linha ->
            Row(Modifier.fillMaxWidth().padding(bottom = 22.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                linha.forEach { (app, badge) -> IconeApp(app.first, app.second, badge) { abrir(app.third) } }
            }
        }
    }
}

@Composable
private fun IconeApp(nome: String, icone: ImageVector, badge: Int, onClick: () -> Unit) {
    Column(Modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Box(
                Modifier
                    .size(62.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(OrbitTokens.graphiteRaised)
                    .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(18.dp))
                    .orbitPressable(onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icone, contentDescription = null, tint = Perola, modifier = Modifier.size(28.dp))
            }
            if (badge > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 0.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Coral),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (badge > 9) "9+" else "$badge", color = Color(0xFF111112), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(nome, color = OrbitTokens.textHiN, fontSize = 12.sp)
    }
}

@Composable
private fun TopoApp(titulo: String, onVoltar: () -> Unit, sub: String? = null, acao: (@Composable () -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onVoltar) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = OrbitTokens.textHiN)
        }
        Column(Modifier.weight(1f)) {
            Text(titulo, color = OrbitTokens.textHiN, fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, color = Perola, fontSize = 12.sp)
        }
        acao?.invoke()
    }
}

// ───────────── Mensagens ─────────────

@Composable
private fun AppMensagens(celular: MundoRepository.Celular, contatos: List<String>, onVoltar: () -> Unit, abrir: (String) -> Unit) {
    var novo by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        TopoApp("Mensagens", onVoltar)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp)) {
            val ordem = contatos.sortedByDescending { c -> celular.conversas[c]?.size ?: 0 }
            if (ordem.isEmpty()) {
                item {
                    Text(
                        "Ninguém aqui ainda. Quem você conhece na história aparece nos contatos.",
                        color = OrbitTokens.textMidN,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            }
            items(ordem, key = { it }) { nome ->
                val ultima = celular.conversas[nome]?.lastOrNull()
                val nl = celular.naoLidas[nome] ?: 0
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .orbitPressable(onClick = { abrir(nome) })
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MonogramaPersonagem(nome, tamanho = 44)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                nome,
                                color = OrbitTokens.textHiN,
                                fontSize = 15.sp,
                                fontWeight = if (nl > 0) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f),
                            )
                            ultima?.hora?.let { Text(horaCurta(it), color = OrbitTokens.textLowN, fontSize = 11.sp) }
                        }
                        Text(
                            ultima?.let { (if (it.deMim) "Você: " else "") + it.texto } ?: "Toque pra conversar",
                            color = if (nl > 0) OrbitTokens.textHiN else OrbitTokens.textLowN,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (nl > 0) {
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.size(20.dp).clip(CircleShape).background(Perola), contentAlignment = Alignment.Center) {
                            Text("$nl", color = Color(0xFF111112), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        LinhaEscrever(novo, { novo = it }, "Nova conversa: nome da pessoa", habilitado = true) {
            if (novo.isNotBlank()) abrir(novo.trim())
            novo = ""
        }
    }
}

@Composable
private fun AppConversa(mundoId: String, contato: String, celular: MundoRepository.Celular, onVoltar: () -> Unit) {
    val msgs = celular.conversas.entries.firstOrNull { it.key.equals(contato, ignoreCase = true) }?.value.orEmpty()
    val digitando by MundoRepository.digitando.collectAsState()
    val escrevendo = "$mundoId|$contato" in digitando
    var texto by remember { mutableStateOf("") }
    val lista = rememberLazyListState()
    LaunchedEffect(msgs.size) { MundoRepository.marcarLidas(mundoId, contato) }
    LaunchedEffect(msgs.size, escrevendo) {
        val total = msgs.size + if (escrevendo) 1 else 0
        if (total > 0) lista.animateScrollToItem(total - 1)
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onVoltar) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = OrbitTokens.textHiN)
            }
            MonogramaPersonagem(contato, tamanho = 36)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(contato, color = OrbitTokens.textHiN, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                AnimatedVisibility(visible = escrevendo) {
                    Text("digitando…", color = Perola, fontSize = 12.sp)
                }
            }
        }
        LazyColumn(
            state = lista,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (msgs.isEmpty()) {
                item {
                    Text(
                        "Comece a conversa. ${contato.substringBefore(' ')} responde no tempo e no jeito dela(e).",
                        color = OrbitTokens.textLowN,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            items(msgs.size) { i ->
                val m = msgs[i]
                val anteriorMesmo = msgs.getOrNull(i - 1)?.deMim == m.deMim
                BolhaCel(m, juntaComAnterior = anteriorMesmo)
            }
            if (escrevendo) {
                item(key = "digitando") {
                    Box(
                        Modifier
                            .padding(top = 6.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(OrbitTokens.graphiteRaised)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) { PontosEscrevendo() }
                }
            }
        }
        LinhaEscrever(texto, { texto = it }, "Mensagem", habilitado = true) {
            MundoRepository.conversarPeloCelular(mundoId, contato, texto)
            texto = ""
        }
    }
}

@Composable
private fun BolhaCel(m: MundoRepository.MsgCel, juntaComAnterior: Boolean) {
    val pix = m.texto.startsWith("💸")
    val forma = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (m.deMim) 18.dp else 6.dp,
        bottomEnd = if (m.deMim) 6.dp else 18.dp,
    )
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = if (juntaComAnterior) 0.dp else 6.dp),
        contentAlignment = if (m.deMim) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Column(
            Modifier
                .widthIn(max = 290.dp)
                .clip(forma)
                .background(
                    when {
                        pix -> OrbitTokens.graphiteSurf
                        m.deMim -> Color(0xFF2E3036)
                        else -> OrbitTokens.graphiteRaised
                    },
                )
                .then(if (pix) Modifier.border(1.dp, Perola.copy(alpha = 0.5f), forma) else Modifier)
                .padding(horizontal = 13.dp, vertical = 8.dp),
        ) {
            Text(m.texto, color = OrbitTokens.textHiN, fontSize = 15.sp, lineHeight = 20.sp)
            if (m.hora.isNotBlank()) {
                Text(horaCurta(m.hora), color = OrbitTokens.textLowN, fontSize = 10.sp, modifier = Modifier.align(Alignment.End))
            }
        }
    }
}

/** Campo de texto do celular, com botão de enviar redondo. */
@Composable
private fun LinhaEscrever(texto: String, onTexto: (String) -> Unit, dica: String, habilitado: Boolean, onEnviar: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(OrbitTokens.graphiteRaised)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            if (texto.isEmpty()) Text(dica, color = OrbitTokens.textLowN, fontSize = 15.sp)
            BasicTextField(
                value = texto,
                onValueChange = onTexto,
                textStyle = TextStyle(color = OrbitTokens.textHiN, fontSize = 15.sp),
                cursorBrush = SolidColor(Perola),
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.width(8.dp))
        val ativo = habilitado && texto.isNotBlank()
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (ativo) Perola else OrbitTokens.graphiteRaised)
                .orbitPressable(onClick = { if (ativo) onEnviar() }),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.Send,
                contentDescription = "Enviar",
                tint = if (ativo) Color(0xFF111112) else OrbitTokens.textLowN,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

// ───────────── E-mail ─────────────

@Composable
private fun AppEmails(celular: MundoRepository.Celular, onVoltar: () -> Unit, onLer: (String) -> Unit, onEscrever: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopoApp("E-mail", onVoltar, sub = if (celular.emailsNaoLidos > 0) "${celular.emailsNaoLidos} não lidos" else null) {
            IconButton(onClick = onEscrever) { Icon(Icons.Rounded.Edit, contentDescription = "Escrever", tint = Perola) }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp)) {
            if (celular.emails.isEmpty()) {
                item {
                    Text(
                        "Caixa de entrada vazia. E-mails da faculdade, do trabalho ou de quem quer que seja chegam aqui.",
                        color = OrbitTokens.textMidN,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            }
            items(celular.emails.asReversed(), key = { it.id }) { e ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .orbitPressable(onClick = { onLer(e.id) })
                        .padding(vertical = 12.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        Modifier
                            .padding(top = 6.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (!e.lido) Perola else Color.Transparent),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row {
                            Text(
                                if (e.deMim) "Para: ${e.contato}" else e.contato,
                                color = OrbitTokens.textHiN,
                                fontSize = 15.sp,
                                fontWeight = if (!e.lido) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(horaCurta(e.hora), color = OrbitTokens.textLowN, fontSize = 11.sp)
                        }
                        Text(e.assunto, color = OrbitTokens.textHiN, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(e.corpo.replace('\n', ' '), color = OrbitTokens.textLowN, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppLerEmail(mundoId: String, e: MundoRepository.Email?, onVoltar: () -> Unit, onResponder: (String, String) -> Unit) {
    if (e == null) {
        TopoApp("E-mail", onVoltar)
        return
    }
    LaunchedEffect(e.id) { MundoRepository.marcarEmailLido(mundoId, e.id) }
    Column(Modifier.fillMaxSize()) {
        TopoApp("", onVoltar)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(e.assunto, color = OrbitTokens.textHiN, fontSize = 21.sp, fontFamily = FontFamily.Serif)
            Row(verticalAlignment = Alignment.CenterVertically) {
                MonogramaPersonagem(if (e.deMim) "Você" else e.contato, tamanho = 36)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (e.deMim) "Você" else e.contato, color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        (if (e.deMim) "para ${e.contato}" else "para você") + " · " + e.hora,
                        color = OrbitTokens.textLowN,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(e.corpo, color = OrbitTokens.textHiN, fontSize = 15.sp, lineHeight = 23.sp)
            Spacer(Modifier.height(8.dp))
        }
        if (!e.deMim) {
            Box(Modifier.fillMaxWidth().padding(16.dp)) {
                BotaoPilula("Responder", cheio = true) {
                    onResponder(e.contato, if (e.assunto.startsWith("Re:", true)) e.assunto else "Re: ${e.assunto}")
                }
            }
        }
    }
}

@Composable
private fun AppEscrever(
    paraInicial: String,
    assuntoInicial: String,
    contatos: List<String>,
    onVoltar: () -> Unit,
    onEnviar: (String, String, String) -> Unit,
) {
    var para by remember { mutableStateOf(paraInicial) }
    var assunto by remember { mutableStateOf(assuntoInicial) }
    var corpo by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        TopoApp("Novo e-mail", onVoltar) {
            TextButton(onClick = { onEnviar(para, assunto, corpo) }, enabled = para.isNotBlank() && corpo.isNotBlank()) {
                Text("Enviar", color = if (para.isNotBlank() && corpo.isNotBlank()) Perola else OrbitTokens.textLowN)
            }
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CampoLinha("Para", para, { para = it })
            if (para.isBlank() && contatos.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    contatos.take(4).forEach { c -> Chip(c) { para = c } }
                }
            }
            CampoLinha("Assunto", assunto, { assunto = it })
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().heightIn(min = 220.dp)) {
                if (corpo.isEmpty()) Text("Escreva o e-mail…", color = OrbitTokens.textLowN, fontSize = 15.sp)
                BasicTextField(
                    value = corpo,
                    onValueChange = { corpo = it },
                    textStyle = TextStyle(color = OrbitTokens.textHiN, fontSize = 15.sp, lineHeight = 22.sp),
                    cursorBrush = SolidColor(Perola),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun CampoLinha(rotulo: String, valor: String, onMudar: (String) -> Unit) {
    Column {
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(rotulo, color = OrbitTokens.textLowN, fontSize = 14.sp, modifier = Modifier.width(72.dp))
            BasicTextField(
                value = valor,
                onValueChange = onMudar,
                singleLine = true,
                textStyle = TextStyle(color = OrbitTokens.textHiN, fontSize = 15.sp),
                cursorBrush = SolidColor(Perola),
                modifier = Modifier.weight(1f),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(OrbitTokens.graphiteHair))
    }
}

// ───────────── Banco ─────────────

@Composable
private fun AppBanco(mundoId: String, estado: MundoRepository.Estado, contatos: List<String>, onVoltar: () -> Unit) {
    var pixPara by remember { mutableStateOf<String?>(null) }
    var valor by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    var ok by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopoApp("Banco", onVoltar)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val contas = estado.dinheiro.split(';').map { it.trim() }.filter { it.isNotBlank() }
            if (contas.isEmpty()) {
                Text("Nenhum saldo apareceu no jogo ainda.", color = OrbitTokens.textMidN, fontSize = 14.sp)
            }
            contas.forEach { c ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF26282E), Color(0xFF17181C))))
                        .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(20.dp))
                        .padding(18.dp),
                ) {
                    val valorTexto = Regex("R\\$\\s*[\\d.,]+").find(c)?.value ?: c
                    val nome = c.replace(valorTexto, "").trim().trim('(', ')', '-', '—', ' ').ifBlank { "Saldo" }
                    Text(nome.replaceFirstChar { it.uppercase() }, color = OrbitTokens.textMidN, fontSize = 13.sp)
                    Text(valorTexto, color = OrbitTokens.textHiN, fontSize = 28.sp, fontWeight = FontWeight.Light)
                }
            }
            TituloSecao("Pix")
            if (contatos.isEmpty()) {
                Text("Sem contatos ainda.", color = OrbitTokens.textMidN, fontSize = 13.sp)
            }
            contatos.forEach { c ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .orbitPressable(onClick = { pixPara = c; valor = ""; erro = null })
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MonogramaPersonagem(c, tamanho = 34)
                    Spacer(Modifier.width(12.dp))
                    Text(c, color = OrbitTokens.textHiN, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text("Enviar", color = Perola, fontSize = 13.sp)
                }
            }
            ok?.let { Text(it, color = Perola, fontSize = 13.sp) }
        }
    }
    pixPara?.let { c ->
        AlertDialog(
            onDismissRequest = { pixPara = null },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Pix pra $c", color = OrbitTokens.textHiN) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Campo("Valor em R$", valor, { v -> valor = v.filter { it.isDigit() || it == ',' || it == '.' } }, "Ex.: 50")
                    erro?.let { Text(it, color = Coral, fontSize = 13.sp) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val e = MundoRepository.fazerPix(mundoId, c, valor)
                    if (e == null) {
                        ok = "Pix de R$ $valor enviado pra $c."
                        pixPara = null
                    } else {
                        erro = e
                    }
                }, enabled = valor.isNotBlank()) { Text("Enviar", color = Perola) }
            },
            dismissButton = { TextButton(onClick = { pixPara = null }) { Text("Cancelar", color = OrbitTokens.textHiN) } },
        )
    }
}

// ───────────── Agenda, Notas, Mapa ─────────────

@Composable
private fun AppAgenda(estado: MundoRepository.Estado, onVoltar: () -> Unit) {
    val atrasados = MundoRepository.situacaoAgenda(estado).first
    Column(Modifier.fillMaxSize()) {
        TopoApp("Agenda", onVoltar, sub = estado.hora.ifBlank { null })
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (estado.compromissos.isEmpty()) {
                Text("Nada marcado. Compromissos combinados na história aparecem aqui.", color = OrbitTokens.textMidN, fontSize = 14.sp)
            }
            estado.compromissos.forEach { c ->
                val atrasado = c in atrasados
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OrbitTokens.graphiteSurf)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(3.dp).height(32.dp).clip(RoundedCornerShape(2.dp)).background(if (atrasado) Coral else Perola))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(c, color = OrbitTokens.textHiN, fontSize = 14.sp)
                        if (atrasado) Text("já passou da hora", color = Coral, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppNotas(mundoId: String, notas: String, onVoltar: () -> Unit) {
    var texto by remember { mutableStateOf(notas) }
    DisposableEffect(Unit) { onDispose { MundoRepository.salvarNotas(mundoId, texto) } }
    Column(Modifier.fillMaxSize()) {
        TopoApp("Notas", onVoltar, sub = "só você vê")
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            if (texto.isEmpty()) Text("Anote o que quiser: ideias, pistas, lista de compras…", color = OrbitTokens.textLowN, fontSize = 15.sp)
            BasicTextField(
                value = texto,
                onValueChange = { texto = it },
                textStyle = TextStyle(color = OrbitTokens.textHiN, fontSize = 15.sp, lineHeight = 22.sp),
                cursorBrush = SolidColor(Perola),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AppMapa(estado: MundoRepository.Estado, lugares: List<String>, podeJogar: Boolean, onVoltar: () -> Unit, onIr: (String) -> Unit) {
    val aqui = MundoRepository.lugarCurto(estado.local)
    Column(Modifier.fillMaxSize()) {
        TopoApp("Mapa", onVoltar)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp)) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(OrbitTokens.graphiteSurf)
                        .border(1.dp, Perola.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Place, contentDescription = null, tint = Perola, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Você está aqui", color = OrbitTokens.textLowN, fontSize = 11.sp)
                        Text(estado.local.ifBlank { "—" }, color = OrbitTokens.textHiN, fontSize = 14.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            items(lugares.filterNot { it.equals(aqui, ignoreCase = true) }.asReversed(), key = { it }) { l ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .orbitPressable(onClick = { if (podeJogar) onIr(l) })
                        .padding(vertical = 12.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Place, contentDescription = null, tint = OrbitTokens.textMidN, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(l, color = OrbitTokens.textHiN, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    if (podeJogar) Text("Ir", color = Perola, fontSize = 13.sp)
                }
            }
        }
    }
}
