package com.ethan.orbitlab.ui.roleplay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.ethan.orbitlab.data.PrefsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
    data object Contatos : TelaCel
    data class Perfil(val nome: String) : TelaCel
    data object Emails : TelaCel
    data class LerEmail(val id: String) : TelaCel
    data class Escrever(val para: String = "", val assunto: String = "") : TelaCel
    data object Banco : TelaCel
    data class Pix(val contato: String? = null) : TelaCel
    data object Transferir : TelaCel
    data object AjustarSaldo : TelaCel
    data object Agenda : TelaCel
    data object Notas : TelaCel
    data object Mapa : TelaCel
    data object Galeria : TelaCel
    data class VerFoto(val id: String) : TelaCel
    data object Ajustes : TelaCel
}

private val Coral = Color(0xFFE8968A)
private val TintaEscura = Color(0xFF111112)

/** Papéis de parede: nome e degradê. */
private val PAPEIS = listOf(
    "Grafite" to listOf(Color(0xFF1C1E24), Color(0xFF0B0C0F)),
    "Noite" to listOf(Color(0xFF1C2747), Color(0xFF0A0C15)),
    "Âmbar" to listOf(Color(0xFF3B2B1B), Color(0xFF0F0C0A)),
    "Musgo" to listOf(Color(0xFF1F3128), Color(0xFF0A0F0C)),
    "Vinho" to listOf(Color(0xFF3A1B2C), Color(0xFF0E0A0D)),
    "Aurora" to listOf(Color(0xFF2B2050), Color(0xFF10363A)),
)

/** Um app: nome, ícone, cor do ícone (quando colorido) e a tela. */
private data class App(val nome: String, val icone: ImageVector, val cores: List<Color>, val tela: TelaCel)

private val APPS = listOf(
    App("Mensagens", Icons.Rounded.Chat, listOf(Color(0xFF4FB07A), Color(0xFF2E7A50)), TelaCel.Mensagens),
    App("E-mail", Icons.Rounded.Mail, listOf(Color(0xFF5B8FD9), Color(0xFF2F5C9E)), TelaCel.Emails),
    App("Banco", Icons.Rounded.AccountBalance, listOf(Color(0xFF8A6AE0), Color(0xFF4E3699)), TelaCel.Banco),
    App("Contatos", Icons.Rounded.Contacts, listOf(Color(0xFF8C98A8), Color(0xFF55606E)), TelaCel.Contatos),
    App("Galeria", Icons.Rounded.PhotoLibrary, listOf(Color(0xFFE0896A), Color(0xFFB0476E)), TelaCel.Galeria),
    App("Agenda", Icons.Rounded.CalendarMonth, listOf(Color(0xFFE07A6A), Color(0xFFA9423A)), TelaCel.Agenda),
    App("Notas", Icons.Rounded.EditNote, listOf(Color(0xFFE8C25A), Color(0xFFB58A26)), TelaCel.Notas),
    App("Mapa", Icons.Rounded.Map, listOf(Color(0xFF52B5A6), Color(0xFF2A7A70)), TelaCel.Mapa),
    App("Ajustes", Icons.Rounded.Settings, listOf(Color(0xFF7A7F88), Color(0xFF474B52)), TelaCel.Ajustes),
)

/**
 * O celular do personagem, em tela cheia, com apps de verdade. Mensagens e e-mails vão direto
 * pra pessoa (sem narrador); o banco tem saldo exato e extrato; dá pra ver perfis, fotos e
 * personalizar o papel de parede e os ícones.
 */
@Composable
internal fun CelularJogo(
    mundoId: String,
    estado: MundoRepository.Estado,
    celular: MundoRepository.Celular,
    contatos: List<String>,
    lugares: List<String>,
    bateria: MundoRepository.Bateria?,
    justo: Boolean,
    inicial: String?,
    podeJogar: Boolean,
    onIr: (String) -> Unit,
    onFechar: () -> Unit,
) {
    var tela by remember { mutableStateOf<TelaCel>(if (inicial.isNullOrBlank()) TelaCel.Inicio else TelaCel.Conversa(inicial)) }
    val semBateria = bateria != null && bateria.inteiro <= 0
    val ap = celular.aparencia
    val voltar: () -> Unit = {
        tela = when (val t = tela) {
            TelaCel.Inicio -> { onFechar(); TelaCel.Inicio }
            is TelaCel.Conversa -> TelaCel.Mensagens
            is TelaCel.Perfil -> TelaCel.Contatos
            is TelaCel.LerEmail, is TelaCel.Escrever -> TelaCel.Emails
            is TelaCel.Pix, TelaCel.Transferir, TelaCel.AjustarSaldo -> TelaCel.Banco
            is TelaCel.VerFoto -> TelaCel.Galeria
            else -> TelaCel.Inicio
        }
    }
    BackHandler { if (semBateria) onFechar() else voltar() }

    CompositionLocalProvider(LocalRetratos provides celular.retratos, LocalMoeda provides MundoRepository.moeda(mundoId)) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0C0F))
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
                            if (targetState !is TelaCel.Inicio) {
                                (fadeIn(tween(220)) + scaleIn(tween(240), initialScale = 0.94f)) togetherWith fadeOut(tween(150))
                            } else {
                                fadeIn(tween(200)) togetherWith (fadeOut(tween(150)) + slideOutHorizontally(tween(200)) { it / 6 })
                            }
                        },
                        label = "celular",
                    ) { t ->
                        when (t) {
                            TelaCel.Inicio -> InicioCelular(estado, celular) { tela = it }
                            TelaCel.Mensagens -> AppMensagens(celular, contatos, onVoltar = voltar) { tela = TelaCel.Conversa(it) }
                            is TelaCel.Conversa -> AppConversa(
                                mundoId, t.contato, celular, onVoltar = voltar,
                                onPerfil = { tela = TelaCel.Perfil(t.contato) },
                                onPix = { tela = TelaCel.Pix(t.contato) },
                            )
                            TelaCel.Contatos -> AppContatos(mundoId, contatos, justo, onVoltar = voltar) { tela = TelaCel.Perfil(it) }
                            is TelaCel.Perfil -> AppPerfil(
                                mundoId, t.nome, celular, onVoltar = voltar,
                                onMensagem = { tela = TelaCel.Conversa(t.nome) },
                                onPix = { tela = TelaCel.Pix(t.nome) },
                                onEmail = { tela = TelaCel.Escrever(t.nome) },
                            )
                            TelaCel.Emails -> AppEmails(celular, onVoltar = voltar, onLer = { tela = TelaCel.LerEmail(it) }, onEscrever = { tela = TelaCel.Escrever() })
                            is TelaCel.LerEmail -> AppLerEmail(mundoId, celular.emails.firstOrNull { it.id == t.id }, onVoltar = voltar) { para, assunto ->
                                tela = TelaCel.Escrever(para, assunto)
                            }
                            is TelaCel.Escrever -> AppEscrever(t.para, t.assunto, contatos, onVoltar = voltar) { para, assunto, corpo ->
                                MundoRepository.enviarEmail(mundoId, para, assunto, corpo)
                                tela = TelaCel.Emails
                            }
                            TelaCel.Banco -> AppBanco(
                                mundoId, celular, justo, nomeDono = ap.nomeDono, onVoltar = voltar,
                                onPix = { tela = TelaCel.Pix() },
                                onTransferir = { tela = TelaCel.Transferir },
                                onAjustar = { tela = TelaCel.AjustarSaldo },
                            )
                            is TelaCel.Pix -> AppPix(mundoId, celular, contatos, t.contato, onVoltar = voltar)
                            TelaCel.Transferir -> AppTransferir(mundoId, celular, onVoltar = voltar)
                            TelaCel.AjustarSaldo -> AppAjustarSaldo(mundoId, celular, onVoltar = voltar)
                            TelaCel.Agenda -> AppAgenda(estado, onVoltar = voltar)
                            TelaCel.Notas -> AppNotas(mundoId, celular.notas, onVoltar = voltar)
                            TelaCel.Mapa -> AppMapa(estado, lugares, podeJogar, onVoltar = voltar) { onIr(it); onFechar() }
                            TelaCel.Galeria -> AppGaleria(mundoId, celular, onVoltar = voltar) { tela = TelaCel.VerFoto(it) }
                            is TelaCel.VerFoto -> AppVerFoto(mundoId, celular.fotos.firstOrNull { it.id == t.id }, contatos, onVoltar = voltar) {
                                tela = TelaCel.Galeria
                            }
                            TelaCel.Ajustes -> AppAjustes(mundoId, ap, onVoltar = voltar)
                        }
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .orbitPressable(onClick = { if (tela == TelaCel.Inicio || semBateria) onFechar() else tela = TelaCel.Inicio })
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.width(110.dp).height(4.dp).clip(RoundedCornerShape(99.dp)).background(OrbitTokens.textMidN))
            }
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
        Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(horaCurta(hora), color = OrbitTokens.textHiN, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.SignalCellularAlt, contentDescription = null, tint = OrbitTokens.textHiN, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Rounded.Wifi, contentDescription = null, tint = OrbitTokens.textHiN, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(8.dp))
        if (bateria != null) {
            val baixa = bateria.inteiro <= 15 && !bateria.carregando
            if (bateria.carregando) Icon(Icons.Rounded.Bolt, contentDescription = "Carregando", tint = Perola, modifier = Modifier.size(13.dp))
            Text("${bateria.inteiro}%", color = if (baixa) Coral else OrbitTokens.textHiN, fontSize = 12.sp)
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
                        .background(if (baixa) Coral else OrbitTokens.textHiN),
                )
            }
        }
    }
}

@Composable
private fun TelaSemBateria() {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = OrbitTokens.textLowN, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(14.dp))
        Text("Sem bateria", color = OrbitTokens.textMidN, fontSize = 16.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            "Coloque pra carregar (painel → Vida → toque no celular) e deixe o tempo passar.",
            color = OrbitTokens.textLowN,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 40.dp),
        )
    }
}

// ───────────── Tela inicial ─────────────

@Composable
private fun InicioCelular(estado: MundoRepository.Estado, celular: MundoRepository.Celular, abrir: (TelaCel) -> Unit) {
    val ap = celular.aparencia
    val papel = PAPEIS.getOrElse(ap.papel) { PAPEIS[0] }.second
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(papel))
            .padding(horizontal = 22.dp),
    ) {
        Spacer(Modifier.height(30.dp))
        Text(horaCurta(estado.hora), color = OrbitTokens.textHiN, fontSize = 68.sp, fontWeight = FontWeight.Light)
        val dia = estado.hora.substringBefore(',').takeIf { estado.hora.contains(',') }?.trim()?.replaceFirstChar { it.uppercase() }
        Text(
            listOfNotNull(dia, estado.clima.takeIf { it.isNotBlank() }).joinToString(" · ").ifBlank { " " },
            color = OrbitTokens.textMidN,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Widget: próximo compromisso.
        MundoRepository.proximoCompromisso(estado)?.let { c ->
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = OrbitTokens.textMidN, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(c, color = OrbitTokens.textHiN, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(30.dp))
        APPS.chunked(4).forEach { linha ->
            Row(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
                linha.forEach { app ->
                    val badge = when (app.tela) {
                        TelaCel.Mensagens -> celular.mensagensNaoLidas
                        TelaCel.Emails -> celular.emailsNaoLidos
                        else -> 0
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        IconeApp(app, ap.coloridos, badge) { abrir(app.tela) }
                    }
                }
                repeat(4 - linha.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun IconeApp(app: App, colorido: Boolean, badge: Int, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Box(
                Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(if (colorido) Brush.linearGradient(app.cores) else SolidColor(OrbitTokens.graphiteRaised))
                    .then(if (colorido) Modifier else Modifier.border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(17.dp)))
                    .orbitPressable(onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(app.icone, contentDescription = null, tint = if (colorido) Color.White else Perola, modifier = Modifier.size(27.dp))
            }
            if (badge > 0) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(20.dp).clip(CircleShape).background(Coral),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (badge > 9) "9+" else "$badge", color = TintaEscura, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(app.nome, color = OrbitTokens.textHiN, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun TopoApp(titulo: String, onVoltar: () -> Unit, sub: String? = null, acao: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onVoltar) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = OrbitTokens.textHiN)
        }
        Column(Modifier.weight(1f)) {
            if (titulo.isNotBlank()) {
                Text(titulo, color = OrbitTokens.textHiN, fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (sub != null) Text(sub, color = Perola, fontSize = 12.sp)
        }
        acao?.invoke()
    }
}

// ───────────── Mensagens ─────────────

@Composable
private fun AppMensagens(celular: MundoRepository.Celular, contatos: List<String>, onVoltar: () -> Unit, abrir: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopoApp("Mensagens", onVoltar)
        val ordem = (celular.conversas.keys + contatos).distinctBy { it.lowercase() }
            .sortedByDescending { c -> celular.conversas[c]?.size ?: 0 }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp)) {
            if (ordem.isEmpty()) {
                item {
                    Text(
                        "Nenhum contato ainda. Pegue o número de alguém na história e a pessoa aparece aqui.",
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
                    AvatarContato(nome, 46)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                nome,
                                color = OrbitTokens.textHiN,
                                fontSize = 15.sp,
                                fontWeight = if (nl > 0) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                            )
                            ultima?.hora?.let { Text(horaCurta(it), color = if (nl > 0) Perola else OrbitTokens.textLowN, fontSize = 11.sp) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                ultima?.let { (if (it.deMim) "Você: " else "") + it.texto } ?: "Toque pra conversar",
                                color = if (nl > 0) OrbitTokens.textHiN else OrbitTokens.textLowN,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (nl > 0) {
                                Spacer(Modifier.width(8.dp))
                                Box(Modifier.size(20.dp).clip(CircleShape).background(Perola), contentAlignment = Alignment.Center) {
                                    Text("$nl", color = TintaEscura, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppConversa(
    mundoId: String,
    contato: String,
    celular: MundoRepository.Celular,
    onVoltar: () -> Unit,
    onPerfil: () -> Unit,
    onPix: () -> Unit,
) {
    val msgs = celular.conversas.entries.firstOrNull { it.key.equals(contato, ignoreCase = true) }?.value.orEmpty()
    val digitando by MundoRepository.digitando.collectAsState()
    val escrevendo = "$mundoId|$contato" in digitando
    val semResposta by MundoRepository.semResposta.collectAsState()
    val motivoSemResposta = semResposta["$mundoId|$contato"]?.takeIf { !escrevendo }
    val sessoes by MundoRepository.sessoes.collectAsState()
    val falasMundo = sessoes[mundoId].orEmpty()
    val perto = remember(falasMundo.size, contato) { MundoRepository.pertoDeVoce(mundoId, contato) }
    // Último gesto dela na cena (depois da última narração), pra ver a reação ali do lado.
    val gesto = remember(falasMundo.size, contato) {
        falasMundo.takeLastWhile { it.falanteId == MundoRepository.GESTO || it.falanteId == MundoRepository.CELULAR }
            .filter { it.falanteId == MundoRepository.GESTO }
            .lastOrNull { it.texto.contains(contato.substringBefore(' '), ignoreCase = true) }
            ?.texto?.trim('*', ' ')
    }
    var texto by remember { mutableStateOf("") }
    var anexo by remember { mutableStateOf(false) }
    var escolherFoto by remember { mutableStateOf(false) }
    var respondendo by remember { mutableStateOf<MundoRepository.MsgCel?>(null) }
    var menuDe by remember { mutableStateOf<MundoRepository.MsgCel?>(null) }
    val escopo = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val primeiroNome = contato.substringBefore(' ')
    val ultimaMinha = msgs.lastOrNull { it.deMim }?.id
    val lista = rememberLazyListState()
    LaunchedEffect(msgs.size) { MundoRepository.marcarLidas(mundoId, contato) }
    LaunchedEffect(msgs.size, escrevendo, motivoSemResposta) {
        val total = msgs.size + (if (escrevendo) 1 else 0) + (if (motivoSemResposta != null) 1 else 0)
        if (total > 0) lista.animateScrollToItem(total - 1)
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onVoltar) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = OrbitTokens.textHiN)
            }
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).orbitPressable(onClick = onPerfil).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvatarContato(contato, 38)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(contato, color = OrbitTokens.textHiN, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            escrevendo -> "digitando…"
                            perto -> "aqui do seu lado · conversa discreta"
                            else -> "toque pra ver o perfil"
                        },
                        color = if (escrevendo) Perola else OrbitTokens.textLowN,
                        fontSize = 12.sp,
                    )
                }
            }
        }
        if (perto && gesto != null) {
            Text(
                gesto,
                color = OrbitTokens.textMidN,
                fontSize = 12.sp,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                lineHeight = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(OrbitTokens.graphiteSurf)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        LazyColumn(
            state = lista,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (msgs.isEmpty()) {
                item {
                    Text(
                        "Comece a conversa. ${contato.substringBefore(' ')} responde no próprio tempo e jeito.",
                        color = OrbitTokens.textLowN,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            items(msgs.size, key = { msgs[it].id }) { i ->
                val m = msgs[i]
                BolhaCel(
                    m,
                    juntaComAnterior = msgs.getOrNull(i - 1)?.deMim == m.deMim,
                    nomeContato = primeiroNome,
                    status = if (m.id == ultimaMinha) (if (m.vista) "Visto" else "Enviada") else null,
                    onResponder = { respondendo = m },
                    onMenu = { menuDe = m },
                    onCurtir = { if (!m.deMim) MundoRepository.reagir(mundoId, contato, m.id, "❤️") },
                    fotoReal = m.fotoId.takeIf { it.isNotBlank() }?.let { id -> celular.fotos.firstOrNull { it.id == id } },
                    onCitacao = {
                        val alvo = msgs.indexOfLast { it.texto.startsWith(m.citacao.take(40)) }
                        if (alvo >= 0) escopo.launch { lista.animateScrollToItem(alvo) }
                    },
                )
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
            if (motivoSemResposta != null) {
                item(key = "sem-resposta") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(OrbitTokens.graphiteSurf)
                            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Sem resposta: $motivoSemResposta.",
                            color = OrbitTokens.textMidN,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.weight(1f),
                        )
                        androidx.compose.material3.TextButton(onClick = { MundoRepository.tentarDeNovo(mundoId, contato) }) {
                            Text("Tentar de novo", color = Perola, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
        AnimatedVisibility(visible = anexo) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BotaoAnexo(Icons.Rounded.PhotoLibrary, "Foto") { anexo = false; escolherFoto = true }
                BotaoAnexo(Icons.Rounded.AccountBalance, if (LocalMoeda.current == "R$") "Pix" else "Dinheiro") { anexo = false; onPix() }
            }
        }
        AnimatedVisibility(visible = respondendo != null) {
            val r = respondendo
            if (r != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(OrbitTokens.graphiteRaised)
                        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(3.dp).height(34.dp).clip(RoundedCornerShape(2.dp)).background(Perola))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (r.deMim) "Respondendo a você" else "Respondendo a $primeiroNome",
                            color = Perola, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                        )
                        Text(r.texto, color = OrbitTokens.textMidN, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { respondendo = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancelar resposta", tint = OrbitTokens.textMidN, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp)) {
            IconButton(onClick = { anexo = !anexo }) {
                Icon(Icons.Rounded.Add, contentDescription = "Anexar", tint = if (anexo) Perola else OrbitTokens.textMidN)
            }
            Box(Modifier.weight(1f)) {
                LinhaEscrever(texto, { texto = it }, "Mensagem", habilitado = true) {
                    MundoRepository.conversarPeloCelular(mundoId, contato, texto, respondendo)
                    texto = ""
                    respondendo = null
                }
            }
        }
    }
    menuDe?.let { m ->
        MenuMensagem(
            m,
            onFechar = { menuDe = null },
            onReagir = { e -> MundoRepository.reagir(mundoId, contato, m.id, e); menuDe = null },
            onResponder = { respondendo = m; menuDe = null },
            onCopiar = { clipboard.setText(AnnotatedString(m.texto)); menuDe = null },
            onApagar = { MundoRepository.apagarMensagem(mundoId, contato, m.id); menuDe = null },
        )
    }
    if (escolherFoto) {
        AlertDialog(
            onDismissRequest = { escolherFoto = false },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Mandar uma foto", color = OrbitTokens.textHiN) },
            text = {
                if (celular.fotos.isEmpty()) {
                    Text("Sua galeria está vazia. Tire fotos pelo app Galeria.", color = OrbitTokens.textMidN)
                } else {
                    LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(celular.fotos.asReversed(), key = { it.id }) { f ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).orbitPressable(onClick = {
                                    escolherFoto = false
                                    MundoRepository.mandarFoto(mundoId, contato, f)
                                }),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(52.dp)) { MiniFoto(f) }
                                Spacer(Modifier.width(10.dp))
                                Text(f.descricao, color = OrbitTokens.textHiN, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { escolherFoto = false }) { Text("Fechar", color = OrbitTokens.textHiN) } },
        )
    }
}

@Composable
private fun BotaoAnexo(icone: ImageVector, texto: String, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(OrbitTokens.graphiteRaised)
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icone, contentDescription = null, tint = Perola, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(texto, color = OrbitTokens.textHiN, fontSize = 13.sp)
    }
}

private val REACOES = listOf("❤️", "😂", "😮", "😢", "👍", "🙏", "🔥")

@Composable
private fun BolhaCel(
    m: MundoRepository.MsgCel,
    juntaComAnterior: Boolean,
    nomeContato: String,
    status: String?,
    onResponder: () -> Unit,
    onMenu: () -> Unit,
    onCurtir: () -> Unit,
    onCitacao: () -> Unit,
    fotoReal: MundoRepository.Foto? = null,
) {
    val pix = m.texto.startsWith("💸")
    val foto = m.texto.startsWith("📷")
    val forma = RoundedCornerShape(
        topStart = 18.dp, topEnd = 18.dp,
        bottomStart = if (m.deMim) 18.dp else 6.dp,
        bottomEnd = if (m.deMim) 6.dp else 18.dp,
    )
    val arraste = remember { Animatable(0f) }
    val escopo = rememberCoroutineScope()
    val limite = 160f
    Column(
        Modifier.fillMaxWidth().padding(top = if (juntaComAnterior) 0.dp else 6.dp),
        horizontalAlignment = if (m.deMim) Alignment.End else Alignment.Start,
    ) {
        Box(
            Modifier.fillMaxWidth(),
            contentAlignment = if (m.deMim) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            // Ícone de responder que aparece ao arrastar a bolha pro lado.
            if (arraste.value > 8f) {
                Icon(
                    Icons.AutoMirrored.Rounded.Reply,
                    contentDescription = null,
                    tint = Perola.copy(alpha = (arraste.value / limite).coerceIn(0f, 1f)),
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp).size(20.dp),
                )
            }
            Box(
                Modifier
                    .offset { IntOffset(arraste.value.roundToInt(), 0) }
                    .padding(bottom = if (m.reacao.isNotBlank()) 14.dp else 0.dp)
                    .pointerInput(m) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (arraste.value >= limite * 0.6f) onResponder()
                                escopo.launch { arraste.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                            },
                            onDragCancel = { escopo.launch { arraste.animateTo(0f) } },
                        ) { change, dx ->
                            change.consume()
                            escopo.launch { arraste.snapTo((arraste.value + dx * 0.6f).coerceIn(0f, limite)) }
                        }
                    }
                    .pointerInput(m) {
                        detectTapGestures(onLongPress = { onMenu() }, onDoubleTap = { onCurtir() })
                    },
            ) {
                Column(
                    Modifier
                        .widthIn(max = 290.dp)
                        .clip(forma)
                        .background(if (m.deMim) Color(0xFF2E3036) else OrbitTokens.graphiteRaised)
                        .then(if (pix) Modifier.border(1.dp, Perola.copy(alpha = 0.5f), forma) else Modifier)
                        .padding(horizontal = if (foto) 6.dp else 13.dp, vertical = if (foto) 6.dp else 8.dp),
                ) {
                    if (m.citacao.isNotBlank()) {
                        Row(
                            Modifier
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black.copy(alpha = 0.22f))
                                .clickable(onClick = onCitacao)
                                .padding(end = 10.dp),
                        ) {
                            Box(Modifier.width(3.dp).height(38.dp).background(Perola.copy(alpha = 0.8f)))
                            Column(Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp)) {
                                Text(
                                    if (m.citacaoDeMim) "Você" else nomeContato,
                                    color = Perola, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                )
                                Text(m.citacao, color = OrbitTokens.textMidN, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (foto) {
                        val desc = m.texto.removePrefix("📷").trim().removePrefix("Foto:").trim()
                        Box(Modifier.width(220.dp).aspectRatio(4f / 3f)) {
                            MiniFoto(fotoReal ?: MundoRepository.Foto("", desc, m.hora, ""), mostrarTexto = true)
                        }
                    } else if (pix) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Perola, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(m.texto.removePrefix("💸").trim(), color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                    } else {
                        Text(m.texto, color = OrbitTokens.textHiN, fontSize = 15.sp, lineHeight = 20.sp)
                    }
                    if (m.hora.isNotBlank()) {
                        Text(
                            horaCurta(m.hora),
                            color = OrbitTokens.textLowN,
                            fontSize = 10.sp,
                            modifier = Modifier.align(Alignment.End).padding(end = if (foto) 6.dp else 0.dp, top = 2.dp),
                        )
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = m.reacao.isNotBlank(),
                    enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(if (m.deMim) Alignment.BottomStart else Alignment.BottomEnd)
                        .offset(y = 14.dp),
                ) {
                    Box(
                        Modifier
                            .padding(horizontal = 6.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(OrbitTokens.graphiteSurf)
                            .border(1.5.dp, Color(0xFF0B0C0F), RoundedCornerShape(99.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) { Text(m.reacao, fontSize = 13.sp) }
                }
            }
        }
        if (status != null) {
            Row(Modifier.padding(top = 3.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (status == "Visto") Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = Perola, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(3.dp))
                Text(status, color = OrbitTokens.textLowN, fontSize = 11.sp)
            }
        }
    }
}

/** Menu de segurar a mensagem: reações rápidas e ações. */
@Composable
private fun MenuMensagem(
    m: MundoRepository.MsgCel,
    onFechar: () -> Unit,
    onReagir: (String) -> Unit,
    onResponder: () -> Unit,
    onCopiar: () -> Unit,
    onApagar: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onFechar),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(horizontal = 24.dp),
            horizontalAlignment = if (m.deMim) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!m.deMim) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(OrbitTokens.graphiteRaised)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    REACOES.forEach { e ->
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (m.reacao == e) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                                .orbitPressable(onClick = { onReagir(e) }),
                            contentAlignment = Alignment.Center,
                        ) { Text(e, fontSize = 22.sp) }
                    }
                }
            }
            Box(
                Modifier
                    .widthIn(max = 290.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (m.deMim) Color(0xFF2E3036) else OrbitTokens.graphiteRaised)
                    .padding(horizontal = 13.dp, vertical = 9.dp),
            ) {
                Text(m.texto, color = OrbitTokens.textHiN, fontSize = 15.sp, maxLines = 8, overflow = TextOverflow.Ellipsis)
            }
            Column(
                Modifier
                    .width(210.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(OrbitTokens.graphiteRaised),
            ) {
                ItemMenuMsg(Icons.AutoMirrored.Rounded.Reply, "Responder", onResponder)
                ItemMenuMsg(Icons.Rounded.ContentCopy, "Copiar", onCopiar)
                ItemMenuMsg(Icons.Rounded.Delete, "Apagar pra mim", onApagar, perigo = true)
            }
        }
    }
}

@Composable
private fun ItemMenuMsg(icone: ImageVector, texto: String, onClick: () -> Unit, perigo: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().orbitPressable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, color = if (perigo) Coral else OrbitTokens.textHiN, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Icon(icone, contentDescription = null, tint = if (perigo) Coral else OrbitTokens.textMidN, modifier = Modifier.size(18.dp))
    }
}

/** Campo do celular com botão de enviar redondo. */
@Composable
private fun LinhaEscrever(
    texto: String,
    onTexto: (String) -> Unit,
    dica: String,
    habilitado: Boolean,
    teclado: KeyboardType = KeyboardType.Text,
    onEnviar: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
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
                keyboardOptions = KeyboardOptions(keyboardType = teclado),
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
            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Enviar", tint = if (ativo) TintaEscura else OrbitTokens.textLowN, modifier = Modifier.size(20.dp))
        }
    }
}

// ───────────── Contatos e perfil ─────────────

@Composable
private fun AppContatos(mundoId: String, contatos: List<String>, justo: Boolean, onVoltar: () -> Unit, abrir: (String) -> Unit) {
    var novo by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopoApp("Contatos", onVoltar, sub = if (contatos.size == 1) "1 contato" else "${contatos.size} contatos") {
            if (!justo) IconButton(onClick = { novo = "" }) { Icon(Icons.Rounded.Add, contentDescription = "Salvar número", tint = Perola) }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp)) {
            if (contatos.isEmpty()) {
                item {
                    Text(
                        "Sua agenda está vazia. Quando você trocar número com alguém na história, a pessoa é salva aqui.",
                        color = OrbitTokens.textMidN,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            }
            val grupos = contatos.sortedBy { it.lowercase() }.groupBy { it.firstOrNull()?.uppercaseChar() ?: '#' }
            grupos.forEach { (letra, nomes) ->
                item(key = "l$letra") {
                    Text("$letra", color = Perola, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                }
                items(nomes, key = { it }) { n ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).orbitPressable(onClick = { abrir(n) }).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AvatarContato(n, 40)
                        Spacer(Modifier.width(12.dp))
                        Text(n, color = OrbitTokens.textHiN, fontSize = 15.sp)
                    }
                }
            }
        }
    }
    novo?.let { n ->
        AlertDialog(
            onDismissRequest = { novo = null },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Salvar número", color = OrbitTokens.textHiN) },
            text = { Campo("Nome", n, { novo = it }, "Alguém que já te passou o número") },
            confirmButton = {
                TextButton(onClick = { MundoRepository.salvarContato(mundoId, n); novo = null }, enabled = n.isNotBlank()) {
                    Text("Salvar", color = Perola)
                }
            },
            dismissButton = { TextButton(onClick = { novo = null }) { Text("Cancelar", color = OrbitTokens.textHiN) } },
        )
    }
}

@Composable
private fun AppPerfil(
    mundoId: String,
    nome: String,
    celular: MundoRepository.Celular,
    onVoltar: () -> Unit,
    onMensagem: () -> Unit,
    onPix: () -> Unit,
    onEmail: () -> Unit,
) {
    val p = remember(nome) { MundoRepository.perfil(mundoId, nome) }
    val fotos = celular.fotos.filter { it.deQuem.equals(nome, ignoreCase = true) }
    Column(Modifier.fillMaxSize()) {
        TopoApp("", onVoltar)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AvatarContato(nome, 110)
            Text(nome, color = OrbitTokens.textHiN, fontSize = 24.sp, fontFamily = FontFamily.Serif)
            val modeloImagem by PrefsRepository.roleplayModeloImagem.collectAsState()
            val gerando by MundoRepository.gerandoFotos.collectAsState()
            if (modeloImagem.isNotBlank()) {
                if ("retrato|$nome" in gerando) {
                    Text("Gerando foto de perfil…", color = Perola, fontSize = 12.sp)
                } else {
                    Chip(if (retratoDoContato(LocalRetratos.current, nome) == null) "Gerar foto de perfil" else "Nova foto de perfil") {
                        MundoRepository.gerarRetrato(mundoId, nome)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AcaoPerfil(Icons.Rounded.Chat, "Mensagem", onMensagem)
                AcaoPerfil(Icons.Rounded.AccountBalance, if (LocalMoeda.current == "R$") "Pix" else "Enviar", onPix)
                AcaoPerfil(Icons.Rounded.Mail, "E-mail", onEmail)
            }
            if (p.relacao != null) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row {
                        Text("Vocês dois", color = OrbitTokens.textMidN, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("${p.relacao}/100", color = OrbitTokens.textMidN, fontSize = 13.sp)
                    }
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)).background(OrbitTokens.graphiteHair)) {
                        Box(Modifier.fillMaxWidth(p.relacao.coerceIn(0, 100) / 100f).height(6.dp).clip(RoundedCornerShape(99.dp)).background(Perola))
                    }
                    if (p.comoEsta.isNotBlank()) Text(p.comoEsta, color = OrbitTokens.textHiN, fontSize = 14.sp)
                }
            }
            if (p.sobre.isNotBlank()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TituloSecao("Sobre")
                    Text(p.sobre, color = OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 21.sp)
                }
            }
            if (p.fatos.isNotEmpty()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TituloSecao("O que você sabe")
                    p.fatos.forEach { Text("• $it", color = OrbitTokens.textHiN, fontSize = 13.sp, lineHeight = 19.sp) }
                }
            }
            if (fotos.isNotEmpty()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TituloSecao("Fotos que mandou")
                    GradeFotos(fotos.asReversed()) {}
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun AcaoPerfil(icone: ImageVector, texto: String, onClick: () -> Unit) {
    Column(
        Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(OrbitTokens.graphiteRaised)
            .orbitPressable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icone, contentDescription = null, tint = Perola, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(texto, color = OrbitTokens.textHiN, fontSize = 12.sp)
    }
}

// ───────────── E-mail ─────────────

@Composable
private fun AppEmails(celular: MundoRepository.Celular, onVoltar: () -> Unit, onLer: (String) -> Unit, onEscrever: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopoApp("Caixa de entrada", onVoltar, sub = if (celular.emailsNaoLidos > 0) "${celular.emailsNaoLidos} não lidos" else null) {
            IconButton(onClick = onEscrever) { Icon(Icons.Rounded.Edit, contentDescription = "Escrever", tint = Perola) }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp)) {
            if (celular.emails.isEmpty()) {
                item {
                    Text(
                        "Caixa vazia. E-mails da faculdade, do trabalho ou de quem quer que seja chegam aqui.",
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
                    MonogramaPersonagem(if (e.deMim) "Você" else e.contato, tamanho = 38)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (e.deMim) "Para: ${e.contato}" else e.contato,
                                color = OrbitTokens.textHiN,
                                fontSize = 15.sp,
                                fontWeight = if (!e.lido) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(horaCurta(e.hora), color = if (!e.lido) Perola else OrbitTokens.textLowN, fontSize = 11.sp)
                        }
                        Text(
                            e.assunto,
                            color = OrbitTokens.textHiN,
                            fontSize = 13.sp,
                            fontWeight = if (!e.lido) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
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
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(e.assunto, color = OrbitTokens.textHiN, fontSize = 21.sp, fontFamily = FontFamily.Serif)
            Row(verticalAlignment = Alignment.CenterVertically) {
                MonogramaPersonagem(if (e.deMim) "Você" else e.contato, tamanho = 38)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (e.deMim) "Você" else e.contato, color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        (if (e.deMim) "para ${e.contato}" else "para mim") + " · " + e.hora,
                        color = OrbitTokens.textLowN,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(OrbitTokens.graphiteHair))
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
private fun AppEscrever(paraInicial: String, assuntoInicial: String, contatos: List<String>, onVoltar: () -> Unit, onEnviar: (String, String, String) -> Unit) {
    var para by remember { mutableStateOf(paraInicial) }
    var assunto by remember { mutableStateOf(assuntoInicial) }
    var corpo by remember { mutableStateOf("") }
    val pode = para.isNotBlank() && corpo.isNotBlank()
    Column(Modifier.fillMaxSize()) {
        TopoApp("Novo e-mail", onVoltar) {
            TextButton(onClick = { onEnviar(para, assunto, corpo) }, enabled = pode) {
                Text("Enviar", color = if (pode) Perola else OrbitTokens.textLowN)
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CampoLinha("Para", para) { para = it }
            if (para.isBlank() && contatos.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    contatos.take(4).forEach { c -> Chip(c) { para = c } }
                }
            }
            CampoLinha("Assunto", assunto) { assunto = it }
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
private fun CampoLinha(rotulo: String, valor: String, teclado: KeyboardType = KeyboardType.Text, onMudar: (String) -> Unit) {
    Column {
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(rotulo, color = OrbitTokens.textLowN, fontSize = 14.sp, modifier = Modifier.width(80.dp))
            BasicTextField(
                value = valor,
                onValueChange = onMudar,
                singleLine = true,
                textStyle = TextStyle(color = OrbitTokens.textHiN, fontSize = 15.sp),
                cursorBrush = SolidColor(Perola),
                keyboardOptions = KeyboardOptions(keyboardType = teclado),
                modifier = Modifier.weight(1f),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(OrbitTokens.graphiteHair))
    }
}

// ───────────── Banco ─────────────

private val RoxoBanco = listOf(Color(0xFF6B4FD0), Color(0xFF3B2A86))

@Composable
private fun AppBanco(
    mundoId: String,
    celular: MundoRepository.Celular,
    justo: Boolean,
    nomeDono: String,
    onVoltar: () -> Unit,
    onPix: () -> Unit,
    onTransferir: () -> Unit,
    onAjustar: () -> Unit,
) {
    val moeda = LocalMoeda.current
    val ap = celular.aparencia
    val esconder = ap.esconderSaldo
    val buscando by MundoRepository.buscandoSaldo.collectAsState()
    LaunchedEffect(Unit) { MundoRepository.atualizarBancoPelaHistoria(mundoId) }
    fun valor(c: Long) = if (esconder) "$moeda ••••" else MundoRepository.emReais(c, moeda)
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(RoxoBanco))
                    .padding(bottom = 22.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onVoltar) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = Color.White)
                    }
                    Text(
                        "Olá" + (if (nomeDono.isNotBlank()) ", ${nomeDono.substringBefore(' ')}" else ""),
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { MundoRepository.salvarAparencia(mundoId, ap.copy(esconderSaldo = !esconder)) }) {
                        Icon(
                            if (esconder) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (esconder) "Mostrar saldo" else "Esconder saldo",
                            tint = Color.White,
                        )
                    }
                }
                Column(Modifier.padding(horizontal = 22.dp)) {
                    Text("Saldo total", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
                    AnimatedContent(targetState = valor(celular.saldoTotal), label = "saldo") { v ->
                        Text(v, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                AcaoBanco(Icons.Rounded.AccountBalance, if (moeda == "R$") "Pix" else "Enviar", onPix)
                AcaoBanco(Icons.Rounded.SwapHoriz, "Transferir", onTransferir)
                if (!justo) AcaoBanco(Icons.Rounded.Tune, "Ajustar", onAjustar)
            }
        }
        item {
            Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TituloSecao("Contas")
                if (celular.contas.isEmpty() && mundoId in buscando) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = Perola, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Conferindo seu saldo na história…", color = OrbitTokens.textMidN, fontSize = 13.sp)
                    }
                } else if (celular.contas.isEmpty()) {
                    Text(
                        if (justo) "Nenhuma conta ainda. Ela aparece quando a história mostrar seu dinheiro."
                        else "Nenhuma conta ainda. Toque em «Ajustar» pra criar e definir o saldo exato.",
                        color = OrbitTokens.textMidN,
                        fontSize = 13.sp,
                    )
                }
                celular.contas.forEach { c ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(OrbitTokens.graphiteSurf)
                            .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(c.nome, color = OrbitTokens.textMidN, fontSize = 14.sp)
                            if (MundoRepository.ehLimite(c.nome)) Text("limite, não entra no saldo", color = OrbitTokens.textLowN, fontSize = 11.sp)
                        }
                        Text(valor(c.centavos), color = OrbitTokens.textHiN, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(Modifier.height(10.dp))
                TituloSecao("Extrato")
                if (celular.extrato.isEmpty()) {
                    Text("Sem movimentações ainda.", color = OrbitTokens.textMidN, fontSize = 13.sp)
                }
            }
        }
        items(celular.extrato.asReversed().take(60), key = { it.id }) { m ->
            val entrada = m.centavos > 0
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(OrbitTokens.graphiteRaised),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (entrada) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        tint = if (entrada) Perola else OrbitTokens.textMidN,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(m.descricao, color = OrbitTokens.textHiN, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOf(m.conta, m.hora).filter { it.isNotBlank() }.joinToString(" · "),
                        color = OrbitTokens.textLowN,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    if (esconder) "••••" else (if (entrada) "+ " else "− ") + MundoRepository.emReais(kotlin.math.abs(m.centavos), moeda),
                    color = if (entrada) Perola else OrbitTokens.textHiN,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AcaoBanco(icone: ImageVector, texto: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(OrbitTokens.graphiteRaised).orbitPressable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icone, contentDescription = null, tint = Perola, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(texto, color = OrbitTokens.textHiN, fontSize = 12.sp)
    }
}

/** Campo grande de valor em reais, como nos apps de banco. */
@Composable
private fun CampoValor(valor: String, onMudar: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(LocalMoeda.current + " ", color = OrbitTokens.textMidN, fontSize = 28.sp)
        Box(Modifier.weight(1f)) {
            if (valor.isEmpty()) Text("0,00", color = OrbitTokens.textLowN, fontSize = 36.sp, fontWeight = FontWeight.Light)
            BasicTextField(
                value = valor,
                onValueChange = { v -> onMudar(v.filter { it.isDigit() || it == ',' || it == '.' }.take(12)) },
                singleLine = true,
                textStyle = TextStyle(color = OrbitTokens.textHiN, fontSize = 36.sp, fontWeight = FontWeight.Light),
                cursorBrush = SolidColor(Perola),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Comprovante(titulo: String, linhas: List<String>, onOk: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AnimatedVisibility(
            visibleState = remember { MutableTransitionState(false).apply { targetState = true } },
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Perola, modifier = Modifier.size(72.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(titulo, color = OrbitTokens.textHiN, fontSize = 22.sp, fontFamily = FontFamily.Serif)
        Spacer(Modifier.height(10.dp))
        linhas.forEach { Text(it, color = OrbitTokens.textMidN, fontSize = 14.sp, textAlign = TextAlign.Center) }
        Spacer(Modifier.height(24.dp))
        BotaoPilula("Ok", cheio = true, onClick = onOk)
    }
}

@Composable
private fun AppPix(mundoId: String, celular: MundoRepository.Celular, contatos: List<String>, contatoInicial: String?, onVoltar: () -> Unit) {
    val moeda = LocalMoeda.current
    var para by remember { mutableStateOf(contatoInicial) }
    var valor by remember { mutableStateOf("") }
    var mensagem by remember { mutableStateOf("") }
    val contasPix = celular.contas.filter { it.nome != "Carteira" }
    var conta by remember { mutableStateOf(contasPix.firstOrNull()?.nome) }
    var erro by remember { mutableStateOf<String?>(null) }
    var feito by remember { mutableStateOf<List<String>?>(null) }
    val nomePix = if (moeda == "R$") "Pix" else "Transferência"
    feito?.let { Comprovante("$nomePix enviado", it, onVoltar); return }
    Column(Modifier.fillMaxSize()) {
        TopoApp(nomePix, onVoltar)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (para == null) {
                TituloSecao("Pra quem?")
                contatos.forEach { c ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).orbitPressable(onClick = { para = c }).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MonogramaPersonagem(c, tamanho = 38)
                        Spacer(Modifier.width(12.dp))
                        Text(c, color = OrbitTokens.textHiN, fontSize = 15.sp)
                    }
                }
                if (contatos.isEmpty()) Text("Sem contatos ainda.", color = OrbitTokens.textMidN, fontSize = 13.sp)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MonogramaPersonagem(para!!, tamanho = 44)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Pix pra", color = OrbitTokens.textLowN, fontSize = 12.sp)
                        Text(para!!, color = OrbitTokens.textHiN, fontSize = 17.sp)
                    }
                    if (contatoInicial == null) TextButton(onClick = { para = null }) { Text("Trocar", color = Perola) }
                }
                CampoValor(valor) { valor = it; erro = null }
                if (contasPix.size > 1) {
                    TituloSecao("Sai de")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        contasPix.forEach { c -> ChipEscolha(c.nome, marcado = conta == c.nome) { conta = c.nome } }
                    }
                }
                contasPix.firstOrNull { it.nome == conta }?.let {
                    Text("Disponível: ${MundoRepository.emReais(it.centavos, moeda)}", color = OrbitTokens.textLowN, fontSize = 12.sp)
                }
                CampoLinha("Mensagem", mensagem) { mensagem = it }
                erro?.let { Text(it, color = Coral, fontSize = 13.sp) }
            }
        }
        if (para != null) {
            Box(Modifier.fillMaxWidth().padding(16.dp)) {
                BotaoPilula("Enviar", cheio = true) {
                    val e = MundoRepository.fazerPix(mundoId, para!!, valor, conta, mensagem)
                    if (e == null) {
                        val v = MundoRepository.centavosDe(valor) ?: 0
                        feito = listOf(MundoRepository.emReais(v, moeda) + " pra " + para, "de " + (conta ?: "sua conta"))
                    } else {
                        erro = e
                    }
                }
            }
        }
    }
}

@Composable
private fun AppTransferir(mundoId: String, celular: MundoRepository.Celular, onVoltar: () -> Unit) {
    val moeda = LocalMoeda.current
    var de by remember { mutableStateOf(celular.contas.firstOrNull()?.nome) }
    var para by remember { mutableStateOf(celular.contas.getOrNull(1)?.nome) }
    var valor by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    var feito by remember { mutableStateOf<List<String>?>(null) }
    feito?.let { Comprovante("Transferência feita", it, onVoltar); return }
    Column(Modifier.fillMaxSize()) {
        TopoApp("Transferir entre contas", onVoltar)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (celular.contas.size < 2) {
                Text("Você precisa de pelo menos duas contas (a carteira conta).", color = OrbitTokens.textMidN, fontSize = 14.sp)
            } else {
                TituloSecao("De")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    celular.contas.forEach { c -> ChipEscolha(c.nome, marcado = de == c.nome) { de = c.nome } }
                }
                TituloSecao("Para")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    celular.contas.forEach { c -> ChipEscolha(c.nome, marcado = para == c.nome) { para = c.nome } }
                }
                CampoValor(valor) { valor = it; erro = null }
                erro?.let { Text(it, color = Coral, fontSize = 13.sp) }
            }
        }
        if (celular.contas.size >= 2) {
            Box(Modifier.fillMaxWidth().padding(16.dp)) {
                BotaoPilula("Transferir", cheio = true) {
                    val e = MundoRepository.transferir(mundoId, de.orEmpty(), para.orEmpty(), valor)
                    if (e == null) {
                        feito = listOf(MundoRepository.emReais(MundoRepository.centavosDe(valor) ?: 0, moeda), "de $de pra $para")
                    } else {
                        erro = e
                    }
                }
            }
        }
    }
}

@Composable
private fun AppAjustarSaldo(mundoId: String, celular: MundoRepository.Celular, onVoltar: () -> Unit) {
    val moeda = LocalMoeda.current
    var editando by remember { mutableStateOf<String?>(null) }
    var nome by remember { mutableStateOf("") }
    var valor by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    var novo by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        TopoApp("Ajustar saldo", onVoltar, sub = "valores exatos, em centavos")
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "Defina quanto você tem em cada conta. O narrador passa a usar esses números.",
                color = OrbitTokens.textMidN,
                fontSize = 13.sp,
            )
            celular.contas.forEach { c ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OrbitTokens.graphiteSurf)
                        .orbitPressable(onClick = {
                            editando = c.nome; novo = false; nome = c.nome
                            valor = MundoRepository.emReais(c.centavos, "").trim().removePrefix("−").trim()
                            erro = null
                        })
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(c.nome, color = OrbitTokens.textHiN, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text(MundoRepository.emReais(c.centavos, moeda), color = OrbitTokens.textMidN, fontSize = 14.sp)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.Edit, contentDescription = "Editar", tint = OrbitTokens.textLowN, modifier = Modifier.size(16.dp))
                }
            }
            Chip("Nova conta") { editando = ""; novo = true; nome = ""; valor = ""; erro = null }
        }
    }
    editando?.let { atual ->
        AlertDialog(
            onDismissRequest = { editando = null },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text(if (novo) "Nova conta" else "Editar conta", color = OrbitTokens.textHiN) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Campo("Nome", nome, { nome = it }, "Ex.: Conta principal, Poupança, Carteira")
                    Campo("Saldo exato (R$)", valor, { v -> valor = v.filter { it.isDigit() || it == ',' || it == '.' } }, "Ex.: 1.234,56")
                    erro?.let { Text(it, color = Coral, fontSize = 13.sp) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val e = MundoRepository.ajustarConta(mundoId, if (novo) null else atual, nome, valor)
                    if (e == null) editando = null else erro = e
                }) { Text("Salvar", color = Perola) }
            },
            dismissButton = {
                Row {
                    if (!novo) {
                        TextButton(onClick = { MundoRepository.apagarConta(mundoId, atual); editando = null }) {
                            Text("Apagar", color = Coral)
                        }
                    }
                    TextButton(onClick = { editando = null }) { Text("Cancelar", color = OrbitTokens.textHiN) }
                }
            },
        )
    }
}

// ───────────── Galeria ─────────────

/** «Foto» em texto: um degradê próprio de cada foto, com a descrição por cima. */
@Composable
private fun MiniFoto(f: MundoRepository.Foto, mostrarTexto: Boolean = false) {
    val h = ((f.descricao.hashCode() % 360) + 360) % 360
    val c1 = Color.hsv(h.toFloat(), 0.32f, 0.42f)
    val c2 = Color.hsv(((h + 50) % 360).toFloat(), 0.38f, 0.2f)
    val gerando by MundoRepository.gerandoFotos.collectAsState()
    val imagem = imagemDoArquivo(f.arquivo)
    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(c1, c2))),
        contentAlignment = Alignment.Center,
    ) {
        if (imagem != null) {
            Image(imagem, contentDescription = f.descricao, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else if (f.id.isNotBlank() && f.id in gerando) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Color.White.copy(alpha = 0.8f), strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                if (mostrarTexto) {
                    Spacer(Modifier.height(8.dp))
                    Text("revelando…", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                }
            }
        } else if (mostrarTexto) {
            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(6.dp))
                Text(f.descricao, color = Color.White, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(18.dp))
        }
    }
}

private val LocalRetratos = compositionLocalOf<Map<String, String>> { emptyMap() }
private val LocalMoeda = compositionLocalOf { "R$" }

private fun retratoDoContato(retratos: Map<String, String>, nome: String): String? {
    val primeiro = nome.substringBefore(' ')
    return retratos.entries.firstOrNull { it.key.substringBefore(' ').equals(primeiro, ignoreCase = true) }?.value
}

private val cacheImagens = android.util.LruCache<String, ImageBitmap>(48)

/** Lê a imagem do aparelho (fora da thread de UI), com cache. */
@Composable
private fun imagemDoArquivo(caminho: String): ImageBitmap? {
    if (caminho.isBlank()) return null
    val estado by produceState(cacheImagens.get(caminho), caminho) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val opcoes = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeFile(caminho, opcoes)?.asImageBitmap()
                }.getOrNull()
            }?.also { cacheImagens.put(caminho, it) }
        }
    }
    return estado
}

/** Foto de perfil gerada, ou a inicial de sempre. */
@Composable
private fun AvatarContato(nome: String, tamanho: Int) {
    val img = imagemDoArquivo(retratoDoContato(LocalRetratos.current, nome).orEmpty())
    if (img != null) {
        Image(img, contentDescription = nome, contentScale = ContentScale.Crop, modifier = Modifier.size(tamanho.dp).clip(CircleShape))
    } else {
        MonogramaPersonagem(nome, tamanho = tamanho)
    }
}

@Composable
private fun GradeFotos(fotos: List<MundoRepository.Foto>, onAbrir: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        fotos.chunked(3).forEach { linha ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                linha.forEach { f ->
                    Box(Modifier.weight(1f).aspectRatio(1f).orbitPressable(onClick = { onAbrir(f.id) })) { MiniFoto(f) }
                }
                repeat(3 - linha.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AppGaleria(mundoId: String, celular: MundoRepository.Celular, onVoltar: () -> Unit, onAbrir: (String) -> Unit) {
    var tirar by remember { mutableStateOf(false) }
    var desc by remember { mutableStateOf("") }
    var escolhidas by remember { mutableStateOf<Set<String>?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopoApp("Galeria", onVoltar, sub = "${celular.fotos.size} fotos") {
            IconButton(onClick = { tirar = true; desc = ""; escolhidas = null }) { Icon(Icons.Rounded.PhotoCamera, contentDescription = "Tirar foto", tint = Perola) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            if (celular.fotos.isEmpty()) {
                Text(
                    "Nenhuma foto ainda. Toque na câmera pra tirar uma, ou receba de alguém.",
                    color = OrbitTokens.textMidN,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(8.dp),
                )
            }
            GradeFotos(celular.fotos.asReversed(), onAbrir)
        }
    }
    if (tirar) {
        AlertDialog(
            onDismissRequest = { tirar = false },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Tirar foto", color = OrbitTokens.textHiN) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Campo("Do quê?", desc, { desc = it }, "Ex.: eu, Lívia e Isabella no Rock Burguer")
                    val opcoes = remember(celular.retratos, celular.contatos) { MundoRepository.pessoasParaFoto(mundoId) }
                    val auto = remember(desc) { MundoRepository.pessoasNaDescricao(mundoId, desc).toSet() }
                    val marcadas = escolhidas ?: auto
                    Text("Quem aparece", color = OrbitTokens.textMidN, fontSize = 12.sp)
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        opcoes.take(14).forEach { n ->
                            ChipEscolha(n.substringBefore(' '), marcado = n in marcadas) {
                                escolhidas = if (n in marcadas) marcadas - n else marcadas + n
                            }
                        }
                    }
                    Text(
                        "Quem tem foto de perfil sai com o mesmo rosto. Crie a foto de perfil no contato pra manter a aparência.",
                        color = OrbitTokens.textLowN, fontSize = 11.sp, lineHeight = 15.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        MundoRepository.tirarFoto(mundoId, desc, (escolhidas ?: MundoRepository.pessoasNaDescricao(mundoId, desc).toSet()).toList())
                        tirar = false
                    },
                    enabled = desc.isNotBlank(),
                ) {
                    Text("Tirar", color = Perola)
                }
            },
            dismissButton = { TextButton(onClick = { tirar = false }) { Text("Cancelar", color = OrbitTokens.textHiN) } },
        )
    }
}

@Composable
private fun AppVerFoto(mundoId: String, f: MundoRepository.Foto?, contatos: List<String>, onVoltar: () -> Unit, onApagada: () -> Unit) {
    if (f == null) {
        TopoApp("Foto", onVoltar)
        return
    }
    var enviar by remember { mutableStateOf(false) }
    var enviada by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopoApp("", onVoltar) {
            IconButton(onClick = { MundoRepository.apagarFoto(mundoId, f.id); onApagada() }) {
                Icon(Icons.Rounded.Delete, contentDescription = "Apagar", tint = OrbitTokens.textMidN)
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f)) { MiniFoto(f, mostrarTexto = f.arquivo.isBlank()) }
            if (f.arquivo.isNotBlank()) Text(f.descricao, color = OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 20.sp)
            val modeloImagem by PrefsRepository.roleplayModeloImagem.collectAsState()
            val gerando by MundoRepository.gerandoFotos.collectAsState()
            if (f.arquivo.isBlank() && modeloImagem.isNotBlank() && f.id !in gerando) {
                Chip("Gerar imagem") { MundoRepository.gerarImagemDeNovo(mundoId, f.id) }
            }
            Text(
                listOf(if (f.deQuem.isNotBlank()) "De ${f.deQuem}" else null, f.local.ifBlank { null }, f.hora.ifBlank { null })
                    .filterNotNull().joinToString(" · "),
                color = OrbitTokens.textLowN,
                fontSize = 12.sp,
            )
            enviada?.let { Text("Enviada pra $it.", color = Perola, fontSize = 13.sp) }
            Chip("Mandar pra alguém") { enviar = true }
        }
    }
    if (enviar) {
        AlertDialog(
            onDismissRequest = { enviar = false },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Mandar pra…", color = OrbitTokens.textHiN) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (contatos.isEmpty()) Text("Sem contatos ainda.", color = OrbitTokens.textMidN)
                    contatos.forEach { c ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).orbitPressable(onClick = {
                                MundoRepository.mandarFoto(mundoId, c, f)
                                enviada = c
                                enviar = false
                            }).padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MonogramaPersonagem(c, tamanho = 32)
                            Spacer(Modifier.width(10.dp))
                            Text(c, color = OrbitTokens.textHiN, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { enviar = false }) { Text("Fechar", color = OrbitTokens.textHiN) } },
        )
    }
}

// ───────────── Agenda, Notas, Mapa, Ajustes ─────────────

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
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(OrbitTokens.graphiteSurf).padding(14.dp),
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
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp).verticalScroll(rememberScrollState())) {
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
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).orbitPressable(onClick = { if (podeJogar) onIr(l) }).padding(vertical = 12.dp, horizontal = 4.dp),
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

@Composable
private fun AppAjustes(mundoId: String, ap: MundoRepository.Aparencia, onVoltar: () -> Unit) {
    var nome by remember { mutableStateOf(ap.nomeDono) }
    DisposableEffect(Unit) { onDispose { if (nome != ap.nomeDono) MundoRepository.salvarAparencia(mundoId, ap.copy(nomeDono = nome.trim())) } }
    Column(Modifier.fillMaxSize()) {
        TopoApp("Ajustes", onVoltar)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TituloSecao("Papel de parede")
            PAPEIS.chunked(3).forEachIndexed { li, linha ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    linha.forEachIndexed { ci, (nomePapel, cores) ->
                        val i = li * 3 + ci
                        val sel = ap.papel == i
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.6f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.verticalGradient(cores))
                                    .border(if (sel) 2.dp else 1.dp, if (sel) Perola else OrbitTokens.graphiteHair, RoundedCornerShape(14.dp))
                                    .orbitPressable(onClick = { MundoRepository.salvarAparencia(mundoId, ap.copy(papel = i)) }),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(nomePapel, color = if (sel) Perola else OrbitTokens.textMidN, fontSize = 12.sp)
                        }
                    }
                }
            }
            TituloSecao("Ícones")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChipEscolha("Coloridos", marcado = ap.coloridos) { MundoRepository.salvarAparencia(mundoId, ap.copy(coloridos = true)) }
                ChipEscolha("Grafite", marcado = !ap.coloridos) { MundoRepository.salvarAparencia(mundoId, ap.copy(coloridos = false)) }
            }
            TituloSecao("Fotos com IA")
            val modeloImagem by PrefsRepository.roleplayModeloImagem.collectAsState()
            val opcoes = listOf(
                "Desligado" to "",
                "Econômico" to "black-forest-labs/flux-3-image-klein",
                "Qualidade" to "bytedance-seed/seedream-5-0-flash",
                "Rosto fiel" to "google/gemini-nano-banana-2.1",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                opcoes.take(2).forEach { (n, m) -> ChipEscolha(n, marcado = modeloImagem == m) { PrefsRepository.salvarRoleplayModeloImagem(m) } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                opcoes.drop(2).forEach { (n, m) -> ChipEscolha(n, marcado = modeloImagem == m) { PrefsRepository.salvarRoleplayModeloImagem(m) } }
            }
            Text(
                if (modeloImagem.isBlank()) "As fotos ficam só na descrição. Ligue pra gerar imagens com a sua chave do OpenRouter."
                else "Gera a imagem quando você tira uma foto ou alguém te manda uma. Custo aproximado por imagem: " +
                    "Econômico ~US$ 0,01 · Qualidade ~US$ 0,02 · Rosto fiel ~US$ 0,05. " +
                    "Limite de ${PrefsRepository.ROLEPLAY_IMAGENS_POR_DIA} por dia (restam ${PrefsRepository.roleplayImagensRestantes()} hoje).",
                color = OrbitTokens.textMidN,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            TituloSecao("Relógio do mundo")
            val ritmo by PrefsRepository.roleplayRitmo.collectAsState()
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Parado" to 0, "Normal" to 1, "Acelerado" to 5).forEach { (n, r) ->
                    ChipEscolha(n, marcado = ritmo == r) { PrefsRepository.salvarRoleplayRitmo(r) }
                }
            }
            Text(
                when (ritmo) {
                    0 -> "A hora só anda quando a história anda."
                    1 -> "Com a tela aberta, 1 minuto real = 1 minuto no jogo. Bateria, energia e agenda acompanham."
                    else -> "Com a tela aberta, 1 minuto real = $ritmo minutos no jogo. Bateria, energia e agenda acompanham."
                },
                color = OrbitTokens.textMidN,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            val iniciativa by PrefsRepository.roleplayIniciativa.collectAsState()
            LinhaSwitch(
                "Pessoas puxam conversa",
                "Enquanto o tempo passa, seus contatos às vezes mandam mensagem por conta própria.",
                iniciativa,
            ) { PrefsRepository.salvarRoleplayIniciativa(it) }
            TituloSecao("Seu nome no celular")
            Campo("Nome", nome, { nome = it }, "Aparece no banco e nos e-mails")
            Spacer(Modifier.height(12.dp))
        }
    }
}
