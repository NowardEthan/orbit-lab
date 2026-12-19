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
import androidx.compose.ui.platform.LocalUriHandler
import coil.compose.AsyncImage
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.AccountBalanceWallet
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
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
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
import com.ethan.orbitlab.data.roleplay.Cidade
import com.ethan.orbitlab.data.roleplay.PapoRegras
import com.ethan.orbitlab.data.roleplay.MundoVivo
import com.ethan.orbitlab.data.roleplay.esperarResposta
import com.ethan.orbitlab.data.roleplay.horaDaResposta
import com.ethan.orbitlab.data.roleplay.respostaAguardando
import com.ethan.orbitlab.data.roleplay.presencaDe
import com.ethan.orbitlab.data.roleplay.Lojas
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.ui.theme.orbitPressable
import com.ethan.orbitlab.data.roleplay.abrirMural
import com.ethan.orbitlab.data.roleplay.atualizarMural
import com.ethan.orbitlab.data.roleplay.comentarNoMural
import com.ethan.orbitlab.data.roleplay.curtirPost
import com.ethan.orbitlab.data.roleplay.gerarFotoDoPost
import com.ethan.orbitlab.data.roleplay.marcarMuralVisto
import com.ethan.orbitlab.data.roleplay.perfilMural
import com.ethan.orbitlab.data.roleplay.postarNoMural
import com.ethan.orbitlab.data.roleplay.seguirNoMural
import com.ethan.orbitlab.data.roleplay.usuarioDono
import com.ethan.orbitlab.data.roleplay.buscar
import com.ethan.orbitlab.data.roleplay.criarGrupo
import com.ethan.orbitlab.data.roleplay.explorarRegiao
import com.ethan.orbitlab.data.roleplay.falarNoGrupo
import com.ethan.orbitlab.data.roleplay.guardarPista
import com.ethan.orbitlab.data.roleplay.historicoDoPerfil
import com.ethan.orbitlab.data.roleplay.mostrarPost
import com.ethan.orbitlab.data.roleplay.postPerto
import com.ethan.orbitlab.data.roleplay.abrirLoja
import com.ethan.orbitlab.data.roleplay.abrirLojas
import com.ethan.orbitlab.data.roleplay.cancelarPedido
import com.ethan.orbitlab.data.roleplay.pagarCarrinho
import com.ethan.orbitlab.data.roleplay.procurarLojas
import com.ethan.orbitlab.data.roleplay.abrirAnexo
import com.ethan.orbitlab.data.roleplay.abrirGrupo
import com.ethan.orbitlab.data.roleplay.atualizarCelularPelaHistoria
import com.ethan.orbitlab.data.roleplay.enviarEmail
import com.ethan.orbitlab.data.roleplay.gerarImagemDeNovo
import com.ethan.orbitlab.data.roleplay.gerarRetrato
import com.ethan.orbitlab.data.roleplay.mandarFoto
import com.ethan.orbitlab.data.roleplay.marcarEmailLido
import com.ethan.orbitlab.data.roleplay.perfil
import com.ethan.orbitlab.data.roleplay.pertoDeVoce
import com.ethan.orbitlab.data.roleplay.salvarAparencia
import com.ethan.orbitlab.data.roleplay.salvarNotas
import com.ethan.orbitlab.data.roleplay.tentarDeNovo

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
    data object Camera : TelaCel
    data object Ajustes : TelaCel
    data object Mural : TelaCel
    data class MuralPerfil(val usuario: String) : TelaCel
    data class MuralPost(val id: String) : TelaCel
    data class MuralNovo(val fotoId: String? = null) : TelaCel
    data object PorPerto : TelaCel
    data object Busca : TelaCel
    data object Pistas : TelaCel
    data class Grupo(val id: String) : TelaCel
    data class InfoGrupo(val id: String) : TelaCel
    data object Lojas : TelaCel
    data class Loja(val id: String) : TelaCel
    data object Pedidos : TelaCel
    data object NovoGrupo : TelaCel
}

private val Coral = Color(0xFFE8968A)
private val TintaEscura = Color(0xFF111112)

/** Cor de destaque de cada app, sobre o fundo grafite. */
private val VerdeMsg = Color(0xFF4CC98A)
private val BolhaMinha = Color(0xFF1F4D36)
private val CitacaoMinha = Color(0xFF7FE0AE)
private val AzulVisto = Color(0xFF6FB8FF)
private val AzulEmail = Color(0xFF6FA2EE)
private val LilasBanco = Color(0xFFB9A6FF)
private val VermelhoAgenda = Color(0xFFFF8A7A)
private val AmareloNotas = Color(0xFFF4D46B)
private val CampoCel = Color(0xFF1E2024)
private val BarraCel = Color(0xFF16171A)

/** Papel de parede: um fundo escuro com dois brilhos suaves. */
private data class Papel(val nome: String, val base: Color, val brilho1: Color, val brilho2: Color)

private val PAPEIS = listOf(
    Papel("Grafite", Color(0xFF0E0F12), Color(0xFF2E323B), Color(0xFF1B1D22)),
    Papel("Noite", Color(0xFF0E1020), Color(0xFF3A3F78), Color(0xFF1D4B57)),
    Papel("Âmbar", Color(0xFF100C09), Color(0xFF5E3D1F), Color(0xFF2B1D12)),
    Papel("Musgo", Color(0xFF0A0F0C), Color(0xFF2E4A3A), Color(0xFF1B3A40)),
    Papel("Vinho", Color(0xFF0E0A0D), Color(0xFF5A2440), Color(0xFF2B1B3A)),
    Papel("Aurora", Color(0xFF0D0B1C), Color(0xFF4A3590), Color(0xFF1A5A5A)),
)

private fun Modifier.papelDeParede(p: Papel) = this.drawBehind {
    drawRect(p.base)
    drawRect(Brush.radialGradient(listOf(p.brilho1, Color.Transparent), center = Offset(size.width * 0.85f, size.height * 0.08f), radius = size.width * 1.15f))
    drawRect(Brush.radialGradient(listOf(p.brilho2, Color.Transparent), center = Offset(0f, size.height * 0.72f), radius = size.width * 0.95f))
}

/** Cartão de vidro da tela inicial (widgets e dock). */
private fun Modifier.vidro(raio: Int = 24) = this
    .clip(RoundedCornerShape(raio.dp))
    .background(Color.White.copy(alpha = 0.08f))
    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(raio.dp))

/** Um app: nome, ícone, cor do ícone (quando colorido) e a tela. */
private data class App(val nome: String, val icone: ImageVector, val cores: List<Color>, val tela: TelaCel)

private val APPS = listOf(
    App("Papo", Icons.Rounded.Chat, listOf(Color(0xFF4FB07A), Color(0xFF2E7A50)), TelaCel.Mensagens),
    App("E-mail", Icons.Rounded.Mail, listOf(Color(0xFF5B8FD9), Color(0xFF2F5C9E)), TelaCel.Emails),
    App("Banco", Icons.Rounded.AccountBalance, listOf(Color(0xFF8A6AE0), Color(0xFF4E3699)), TelaCel.Banco),
    App("Contatos", Icons.Rounded.Contacts, listOf(Color(0xFF8C98A8), Color(0xFF55606E)), TelaCel.Contatos),
    App("Mural", Icons.Rounded.Favorite, listOf(Color(0xFFF0567E), Color(0xFFE0803C)), TelaCel.Mural),
    App("Galeria", Icons.Rounded.PhotoLibrary, listOf(Color(0xFFE0896A), Color(0xFFB0476E)), TelaCel.Galeria),
    App("Agenda", Icons.Rounded.CalendarMonth, listOf(Color(0xFFE07A6A), Color(0xFFA9423A)), TelaCel.Agenda),
    App("Notas", Icons.Rounded.EditNote, listOf(Color(0xFFE8C25A), Color(0xFFB58A26)), TelaCel.Notas),
    App("Mapa", Icons.Rounded.Map, listOf(Color(0xFF52B5A6), Color(0xFF2A7A70)), TelaCel.Mapa),
    App("Lojas", Icons.Rounded.ShoppingBag, listOf(Color(0xFFF2A65A), Color(0xFFC0602A)), TelaCel.Lojas),
    App("Por perto", Icons.Rounded.Storefront, listOf(Color(0xFF6CC3E0), Color(0xFF2F7FA0)), TelaCel.PorPerto),
    App("Busca", Icons.Rounded.TravelExplore, listOf(Color(0xFF7D8CF0), Color(0xFF4552B0)), TelaCel.Busca),
    App("Pistas", Icons.Rounded.PushPin, listOf(Color(0xFFE0B05A), Color(0xFFA0702A)), TelaCel.Pistas),
    App("Ajustes", Icons.Rounded.Settings, listOf(Color(0xFF8A8F98), Color(0xFF3F434A)), TelaCel.Ajustes),
)

/** Apps fixos na barra de baixo; o resto fica na grade. */
private val DOCK = listOf(
    APPS[0],
    APPS[1],
    APPS[5],
    App("Câmera", Icons.Rounded.PhotoCamera, listOf(Color(0xFF3A3D44), Color(0xFF1D1F24)), TelaCel.Camera),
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
    /** Época sem celular (histórica, medieval): vira a «bolsa» com cartas, moedas e diário. */
    antigo: Boolean = false,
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
            is TelaCel.MuralPerfil, is TelaCel.MuralPost, is TelaCel.MuralNovo -> TelaCel.Mural
            is TelaCel.Grupo, TelaCel.NovoGrupo -> TelaCel.Mensagens
            is TelaCel.InfoGrupo -> TelaCel.Grupo(t.id)
            is TelaCel.Loja, TelaCel.Pedidos -> TelaCel.Lojas
            else -> TelaCel.Inicio
        }
    }
    BackHandler { if (semBateria) onFechar() else voltar() }

    CompositionLocalProvider(LocalRetratos provides celular.retratos, LocalMoeda provides MundoRepository.moeda(mundoId), LocalEpocaAntiga provides antigo) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0C0F))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Column(Modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
            if (antigo) Spacer(Modifier.statusBarsPadding().height(8.dp)) else BarraDoCelular(estado.hora, bateria)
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
                            TelaCel.Inicio -> if (antigo) InicioBolsa(estado, celular) { tela = it } else InicioCelular(mundoId, estado, celular) { tela = it }
                            TelaCel.Mensagens -> AppMensagens(
                                mundoId, celular, contatos, onVoltar = voltar,
                                onGrupo = { tela = TelaCel.Grupo(it) }, onNovoGrupo = { tela = TelaCel.NovoGrupo },
                            ) { tela = TelaCel.Conversa(it) }
                            is TelaCel.Grupo -> AppGrupo(
                                mundoId, t.id, onVoltar = voltar,
                                onInfo = { tela = TelaCel.InfoGrupo(t.id) },
                                onMensagem = { tela = TelaCel.Conversa(it) },
                                onPerfil = { tela = TelaCel.Perfil(it) },
                            )
                            is TelaCel.InfoGrupo -> AppInfoGrupo(
                                mundoId, t.id, contatos, onVoltar = voltar,
                                onMensagem = { tela = TelaCel.Conversa(it) },
                                onPerfil = { tela = TelaCel.Perfil(it) },
                                onSaiu = { tela = TelaCel.Mensagens },
                            )
                            TelaCel.NovoGrupo -> AppNovoGrupo(contatos, onVoltar = voltar) { nome, membros ->
                                tela = TelaCel.Grupo(MundoRepository.criarGrupo(mundoId, nome, membros))
                            }
                            TelaCel.Lojas -> AppLojas(mundoId, onVoltar = voltar, onLoja = { tela = TelaCel.Loja(it) }, onPedidos = { tela = TelaCel.Pedidos })
                            is TelaCel.Loja -> AppLoja(mundoId, t.id, celular, onVoltar = voltar, onPedidos = { tela = TelaCel.Pedidos })
                            TelaCel.Pedidos -> AppPedidos(mundoId, onVoltar = voltar)
                            TelaCel.PorPerto -> AppPorPerto(mundoId, estado, podeJogar, onVoltar = voltar) { onIr(it); onFechar() }
                            TelaCel.Busca -> AppBusca(mundoId, onVoltar = voltar) { tela = TelaCel.MuralPerfil(it) }
                            TelaCel.Pistas -> AppPistas(mundoId, onVoltar = voltar)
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
                                onRenomeado = { tela = TelaCel.Perfil(it) },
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
                            TelaCel.Camera -> AppGaleria(mundoId, celular, onVoltar = voltar, cameraInicial = true) { tela = TelaCel.VerFoto(it) }
                            is TelaCel.VerFoto -> AppVerFoto(mundoId, celular.fotos.firstOrNull { it.id == t.id }, contatos, onVoltar = voltar) {
                                tela = TelaCel.Galeria
                            }
                            TelaCel.Ajustes -> AppAjustes(mundoId, ap, onVoltar = voltar)
                            TelaCel.Mural -> AppMural(
                                mundoId, onVoltar = voltar,
                                onPerfil = { tela = TelaCel.MuralPerfil(it) },
                                onPost = { tela = TelaCel.MuralPost(it) },
                                onNovo = { tela = TelaCel.MuralNovo() },
                            )
                            is TelaCel.MuralPerfil -> AppPerfilMural(
                                mundoId, t.usuario, contatos, onVoltar = voltar,
                                onPost = { tela = TelaCel.MuralPost(it) },
                                onMensagem = { tela = TelaCel.Conversa(it) },
                                onNovo = { tela = TelaCel.MuralNovo() },
                            )
                            is TelaCel.MuralPost -> AppPostMural(mundoId, t.id, contatos, onVoltar = voltar) { tela = TelaCel.MuralPerfil(it) }
                            is TelaCel.MuralNovo -> AppNovoPost(mundoId, celular, contatos, t.fotoId, onVoltar = voltar) { tela = TelaCel.Mural }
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
            "Coloque pra carregar no painel (Vida → toque no celular). Na tomada enche em cerca de 1h30.",
            color = OrbitTokens.textLowN,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 40.dp),
        )
    }
}

// ───────────── Tela inicial ─────────────

@Composable
private fun InicioCelular(mundoId: String, estado: MundoRepository.Estado, celular: MundoRepository.Celular, abrir: (TelaCel) -> Unit) {
    val ap = celular.aparencia
    val papel = PAPEIS.getOrElse(ap.papel) { PAPEIS[0] }
    val murais by MundoRepository.murais.collectAsState()
    val cidade by Cidade.dados.collectAsState()
    fun badge(t: TelaCel) = when (t) {
        TelaCel.Mural -> murais[mundoId]?.novidades ?: 0
        TelaCel.Mensagens -> celular.mensagensNaoLidas + (cidade[mundoId]?.grupos?.count { it.naoLidas > 0 } ?: 0)
        TelaCel.Emails -> celular.emailsNaoLidos
        else -> 0
    }
    Column(Modifier.fillMaxSize().papelDeParede(papel)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(26.dp))
            val dia = estado.hora.substringBefore(',').takeIf { estado.hora.contains(',') }?.trim()?.replaceFirstChar { it.uppercase() }
            if (dia != null) {
                Text(dia, color = Color.White.copy(alpha = 0.78f), fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 4.dp))
            }
            Text(
                horaCurta(estado.hora),
                color = Color.White,
                fontSize = 84.sp,
                fontWeight = FontWeight.ExtraLight,
                letterSpacing = (-3).sp,
                lineHeight = 90.sp,
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                WidgetClima(estado, Modifier.weight(1f))
                WidgetHoje(estado, Modifier.weight(1f)) { abrir(TelaCel.Agenda) }
            }
            WidgetMensagens(celular) { abrir(TelaCel.Conversa(it)) }
            Spacer(Modifier.height(24.dp))
            APPS.filter { a -> DOCK.none { it.tela == a.tela } }.chunked(4).forEach { linha ->
                Row(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
                    linha.forEach { app ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            IconeApp(app, ap.coloridos, badge(app.tela)) { abrir(app.tela) }
                        }
                    }
                    repeat(4 - linha.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        // Dock: os apps de sempre, sem nome, numa barra de vidro.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .vidro(30)
                .padding(vertical = 12.dp),
        ) {
            DOCK.forEach { app ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    IconeApp(app, ap.coloridos, badge(app.tela), mostrarNome = false) { abrir(app.tela) }
                }
            }
        }
    }
}

/** Ícone do tempo pelo texto do clima. */
private fun iconeDoClima(clima: String, hora: String): ImageVector {
    val c = clima.lowercase()
    val h = Regex("(\\d{1,2})\\s*[:h]").find(hora)?.groupValues?.get(1)?.toIntOrNull()
    return when {
        c.contains("chuv") || c.contains("garoa") || c.contains("tempest") -> Icons.Rounded.Umbrella
        c.contains("neve") || c.contains("gelo") -> Icons.Rounded.AcUnit
        h != null && (h >= 19 || h < 6) -> Icons.Rounded.NightsStay
        c.contains("sol") || c.contains("limp") || c.contains("calor") -> Icons.Rounded.WbSunny
        else -> Icons.Rounded.Cloud
    }
}

@Composable
private fun WidgetClima(estado: MundoRepository.Estado, modifier: Modifier) {
    val temp = Regex("-?\\d{1,2}(?=\\s*°)").find(estado.clima)?.value
    val desc = estado.clima.replace(Regex("-?\\d{1,2}\\s*°\\s*[CF]?"), "").trim(' ', ',', '·', '-', '—')
        .replaceFirstChar { it.uppercase() }
    Column(modifier.height(150.dp).vidro().padding(16.dp)) {
        Text(
            MundoRepository.lugarCurto(estado.local).ifBlank { "Agora" },
            color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(if (temp != null) "$temp°" else "—", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.weight(1f))
        Icon(iconeDoClima(estado.clima, estado.hora), contentDescription = null, tint = Color(0xFFCFD8FF), modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(desc.ifBlank { "Sem previsão" }, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun WidgetHoje(estado: MundoRepository.Estado, modifier: Modifier, onClick: () -> Unit) {
    val cores = listOf(VermelhoAgenda, Color(0xFF8FA8FF))
    Column(
        modifier.height(150.dp).vidro().orbitPressable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("HOJE", color = VermelhoAgenda, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        if (estado.compromissos.isEmpty()) {
            Text("Nada marcado", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        }
        estado.compromissos.take(2).forEachIndexed { i, c ->
            Row(Modifier.height(IntrinsicSize.Min)) {
                Box(Modifier.width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(cores[i]))
                Spacer(Modifier.width(8.dp))
                Text(c, color = Color.White, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Notificações: as conversas com mensagem nova, como na tela de bloqueio. */
@Composable
private fun WidgetMensagens(celular: MundoRepository.Celular, abrir: (String) -> Unit) {
    val novas = celular.conversas.entries
        .filter { (k, v) -> (celular.naoLidas[k] ?: 0) > 0 && v.isNotEmpty() }
        .toList().asReversed().take(2)
    if (novas.isEmpty()) return
    Spacer(Modifier.height(12.dp))
    Column(Modifier.fillMaxWidth().vidro()) {
        novas.forEachIndexed { i, (nome, msgs) ->
            if (i > 0) Box(Modifier.padding(horizontal = 14.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
            val m = msgs.last()
            Row(
                Modifier.fillMaxWidth().orbitPressable(onClick = { abrir(nome) }).padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvatarContato(nome, 34)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(nome.substringBefore(' '), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        if (m.hora.isNotBlank()) Text(" · " + horaCurta(m.hora), color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    }
                    Text(
                        previaDaMensagem(m),
                        color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Texto curto da mensagem pra listas e notificações. */
private fun previaDaMensagem(m: MundoRepository.MsgCel): String = when {
    m.texto.startsWith("📷") -> "📷 Foto"
    else -> m.texto.replace('\n', ' ')
}

@Composable
private fun IconeApp(app: App, colorido: Boolean, badge: Int, mostrarNome: Boolean = true, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Box(
                Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (colorido) Brush.linearGradient(app.cores) else SolidColor(OrbitTokens.graphiteRaised))
                    .border(1.dp, if (colorido) Color.White.copy(alpha = 0.12f) else OrbitTokens.graphiteHair, RoundedCornerShape(18.dp))
                    .orbitPressable(onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(app.icone, contentDescription = app.nome, tint = if (colorido) Color.White else Perola, modifier = Modifier.size(28.dp))
            }
            if (badge > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 5.dp, y = (-5).dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF5A4E)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (badge > 9) "9+" else "$badge", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (mostrarNome) {
            Spacer(Modifier.height(7.dp))
            Text(app.nome, color = Color.White, fontSize = 11.5.sp, maxLines = 1)
        }
    }
}

/** Cabeçalho dos apps: voltar em cima e o título grande embaixo, como nos celulares de hoje. */
@Composable
private fun CabecalhoApp(
    titulo: String,
    onVoltar: () -> Unit,
    sub: String? = null,
    corSub: Color = OrbitTokens.textLowN,
    acao: (@Composable () -> Unit)? = null,
) {
    val titulo = if (LocalEpocaAntiga.current) NOMES_ANTIGOS[titulo] ?: titulo else titulo
    Column(Modifier.fillMaxWidth().padding(start = 6.dp, end = 14.dp, top = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onVoltar) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = OrbitTokens.textHiN)
            }
            Spacer(Modifier.weight(1f))
            acao?.invoke()
        }
        Text(
            titulo,
            color = OrbitTokens.textHiN,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 14.dp),
        )
        if (sub != null) Text(sub, color = corSub, fontSize = 13.sp, modifier = Modifier.padding(start = 14.dp, top = 1.dp))
    }
}

/** Botão redondo de ação no topo dos apps. */
@Composable
private fun BotaoTopo(icone: ImageVector, descricao: String, cor: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(CampoCel).orbitPressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icone, contentDescription = descricao, tint = cor, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun CampoBusca(texto: String, onTexto: (String) -> Unit, dica: String) {
    Row(
        Modifier
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CampoCel)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = OrbitTokens.textLowN, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (texto.isEmpty()) Text(dica, color = OrbitTokens.textLowN, fontSize = 15.sp)
            BasicTextField(
                value = texto,
                onValueChange = onTexto,
                singleLine = true,
                textStyle = TextStyle(color = OrbitTokens.textHiN, fontSize = 15.sp),
                cursorBrush = SolidColor(Perola),
                modifier = Modifier.fillMaxWidth(),
            )
        }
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

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun AppMensagens(
    mundoId: String,
    celular: MundoRepository.Celular,
    contatos: List<String>,
    onVoltar: () -> Unit,
    onGrupo: (String) -> Unit = {},
    onNovoGrupo: () -> Unit = {},
    abrir: (String) -> Unit,
) {
    var busca by remember { mutableStateOf("") }
    var soNaoLidas by remember { mutableStateOf(false) }
    var soGrupos by remember { mutableStateOf(false) }
    val cidade by Cidade.dados.collectAsState()
    val grupos = cidade[mundoId]?.grupos.orEmpty()
    val digitando by MundoRepository.digitando.collectAsState()
    val sessoes by MundoRepository.sessoes.collectAsState()
    val nFalas = sessoes[mundoId]?.size ?: 0
    val todos = (celular.conversas.keys + contatos).distinctBy { it.lowercase() }.filter { MundoRepository.nomeDeContatoValido(it) }
    val perto = remember(nFalas, todos) { todos.filter { MundoRepository.pertoDeVoce(mundoId, it) } }
    fun naoLidas(n: String) = celular.naoLidas[n] ?: 0
    val totalNaoLidas = todos.count { naoLidas(it) > 0 } + grupos.count { it.naoLidas > 0 }
    val andando by MundoRepository.cidadeAndando.collectAsState()
    val atualizando = "$mundoId|atualizar" in andando
    var confirmarAtualizar by remember { mutableStateOf(false) }
    var novaConversa by remember { mutableStateOf(false) }
    if (novaConversa) {
        EscolherPessoa(mundoId, contatos, "Nova conversa", { novaConversa = false }) { novaConversa = false; abrir(it) }
    }
    val gruposVisiveis = grupos
        .filter { busca.isBlank() || it.nome.contains(busca.trim(), ignoreCase = true) || it.membros.any { m -> m.contains(busca.trim(), ignoreCase = true) } }
        .filter { !soNaoLidas || it.naoLidas > 0 }
        .sortedWith(compareByDescending<Cidade.Grupo> { it.naoLidas > 0 }.thenByDescending { maxOf(it.ultimaVez, it.msgs.lastOrNull()?.quando ?: -1) }.thenByDescending { it.msgs.size })
    if (confirmarAtualizar) {
        AlertDialog(
            onDismissRequest = { confirmarAtualizar = false },
            containerColor = OrbitTokens.graphiteRaised,
            icon = { Icon(Icons.Rounded.Sync, contentDescription = null, tint = VerdeMsg) },
            title = { Text("Atualizar pela história", color = OrbitTokens.textHiN) },
            text = {
                Text(
                    "Relê a história e a memória e arruma o Papo: cria os grupos em que você entrou (com quem está neles e as mensagens que apareceram), " +
                        "salva os contatos que você tem de verdade e tira as conversas que eram grupo ou pedaço de frase. Usa o modelo da memória.",
                    color = OrbitTokens.textMidN, fontSize = 14.sp, lineHeight = 20.sp,
                )
            },
            confirmButton = { TextButton(onClick = { confirmarAtualizar = false; MundoRepository.atualizarCelularPelaHistoria(mundoId) }) { Text("Atualizar", color = VerdeMsg) } },
            dismissButton = { TextButton(onClick = { confirmarAtualizar = false }) { Text("Cancelar", color = OrbitTokens.textMidN) } },
        )
    }
    // Mais recente primeiro (minuto do jogo da última mensagem); conversas antigas, sem registro, pelo tamanho.
    fun fixada(chave: String) = celular.fixadas.any { it.equals(chave, ignoreCase = true) }
    fun silenciada(chave: String) = celular.silenciadas.any { it.equals(chave, ignoreCase = true) }
    var opcoesDe by remember { mutableStateOf<String?>(null) }
    opcoesDe?.let { chave ->
        val nomeMostrado = grupos.firstOrNull { it.id == chave }?.nome ?: chave
        AlertDialog(
            onDismissRequest = { opcoesDe = null },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text(nomeMostrado, color = OrbitTokens.textHiN, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    ItemMenuMsg(Icons.Rounded.PushPin, if (fixada(chave)) "Desafixar" else "Fixar no topo", {
                        MundoRepository.alternarFixada(mundoId, chave); opcoesDe = null
                    })
                    ItemMenuMsg(Icons.Rounded.NotificationsOff, if (silenciada(chave)) "Ativar avisos" else "Silenciar", {
                        MundoRepository.alternarSilenciada(mundoId, chave); opcoesDe = null
                    })
                }
            },
            confirmButton = { TextButton(onClick = { opcoesDe = null }) { Text("Fechar", color = OrbitTokens.textMidN) } },
        )
    }
    fun recenteContato(n: String): Long = celular.conversas[n]?.lastOrNull()?.quando ?: -1
    fun recenteGrupo(g: Cidade.Grupo): Long = maxOf(g.ultimaVez, g.msgs.lastOrNull()?.quando ?: -1)
    val ordem = todos
        .sortedWith(
            compareByDescending<String> { naoLidas(it) > 0 }
                .thenByDescending { recenteContato(it) }
                .thenByDescending { celular.conversas[it]?.size ?: 0 },
        )
        .filter { busca.isBlank() || it.contains(busca.trim(), ignoreCase = true) }
        .filter { !soNaoLidas || naoLidas(it) > 0 }
    Column(Modifier.fillMaxSize().background(Color(0xFF111214))) {
        CabecalhoApp("Papo", onVoltar, sub = if (atualizando) "Relendo a história…" else null, corSub = VerdeMsg) {
            if (atualizando) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = VerdeMsg, strokeWidth = 2.dp, modifier = Modifier.size(18.dp)) }
            } else {
                BotaoTopo(Icons.Rounded.Sync, "Atualizar pela história", VerdeMsg) { confirmarAtualizar = true }
            }
        }
        CampoBusca(busca, { busca = it }, "Buscar")
        Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 88.dp)) {
            if (perto.isNotEmpty() && busca.isBlank()) {
                item(key = "perto") {
                    Column(Modifier.padding(top = 8.dp)) {
                        Text("POR PERTO AGORA", color = OrbitTokens.textLowN, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            perto.forEach { n ->
                                Column(
                                    Modifier.width(64.dp).clip(RoundedCornerShape(12.dp)).orbitPressable(onClick = { abrir(n) }),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(Modifier.border(2.dp, VerdeMsg, CircleShape).padding(4.dp)) { AvatarContato(n, 50) }
                                    Spacer(Modifier.height(5.dp))
                                    Text(n.substringBefore(' '), color = OrbitTokens.textMidN, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
            item(key = "filtros") {
                Row(Modifier.padding(top = 14.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FiltroCel("Todas", !soNaoLidas && !soGrupos) { soNaoLidas = false; soGrupos = false }
                    FiltroCel(if (totalNaoLidas > 0) "Não lidas · $totalNaoLidas" else "Não lidas", soNaoLidas) { soNaoLidas = true; soGrupos = false }
                    val gn = grupos.sumOf { it.naoLidas }
                    FiltroCel(if (gn > 0) "Grupos · $gn" else "Grupos", soGrupos) { soGrupos = true; soNaoLidas = false }
                }
            }
            if (soGrupos) {
                item(key = "novo-grupo") {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).orbitPressable(onClick = onNovoGrupo).padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(54.dp).clip(CircleShape).background(CampoCel), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = VerdeMsg, modifier = Modifier.size(24.dp))
                        }
                        Spacer(Modifier.width(13.dp))
                        Text("Novo grupo", color = OrbitTokens.textHiN, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (gruposVisiveis.isEmpty()) {
                    item(key = "sem-grupos") {
                        Column(Modifier.padding(vertical = 12.dp)) {
                            Text("Nenhum grupo ainda.", color = OrbitTokens.textMidN, fontSize = 14.sp)
                            Text(
                                "Se a história disse que você entrou num grupo e ele não está aqui, toque em «Atualizar pela história».",
                                color = OrbitTokens.textLowN, fontSize = 13.sp, lineHeight = 18.sp,
                            )
                            Spacer(Modifier.height(10.dp))
                            FiltroCel(if (atualizando) "Relendo a história…" else "Atualizar pela história", true) { if (!atualizando) confirmarAtualizar = true }
                        }
                    }
                }
                items(gruposVisiveis, key = { "g" + it.id }) { g ->
                    LinhaGrupo(g, "$mundoId|grupo|${g.id}" in andando, onLongClick = { opcoesDe = g.id }) { onGrupo(g.id) }
                }
            } else {
            // «Todas»: grupos e pessoas na mesma lista, quem falou por último em cima.
            val misturada: List<Any> = PapoRegras.ordenar(
                gruposVisiveis.map { PapoRegras.Linha<Any>(it, it.naoLidas, recenteGrupo(it), it.msgs.size, fixada(it.id)) } +
                    ordem.map { PapoRegras.Linha<Any>(it, naoLidas(it), recenteContato(it), celular.conversas[it]?.size ?: 0, fixada(it)) },
            )
            if (ordem.isEmpty() && gruposVisiveis.isEmpty()) {
                item {
                    Text(
                        when {
                            todos.isEmpty() -> "Nenhum contato ainda. Pegue o número de alguém na história e a pessoa aparece aqui."
                            soNaoLidas -> "Tudo lido."
                            else -> "Ninguém com esse nome."
                        },
                        color = OrbitTokens.textMidN,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            }
            items(misturada, key = { if (it is Cidade.Grupo) "tg" + it.id else "c" + it }) { item ->
                if (item is Cidade.Grupo) {
                    LinhaGrupo(item, "$mundoId|grupo|${item.id}" in andando, onLongClick = { opcoesDe = item.id }) { onGrupo(item.id) }
                    return@items
                }
                val nome = item as String
                val ultima = celular.conversas[nome]?.lastOrNull()
                val nl = naoLidas(nome)
                val escrevendo = "$mundoId|$nome" in digitando
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .combinedClickable(onClick = { abrir(nome) }, onLongClick = { opcoesDe = nome })
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarContato(nome, 54)
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                nome,
                                color = OrbitTokens.textHiN,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            ultima?.hora?.takeIf { it.isNotBlank() }?.let {
                                Text(
                                    horaCurta(it),
                                    color = if (nl > 0) VerdeMsg else OrbitTokens.textLowN,
                                    fontSize = 12.sp,
                                    fontWeight = if (nl > 0) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (escrevendo) {
                                Text(
                                    "digitando…",
                                    color = VerdeMsg,
                                    fontSize = 14.sp,
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                if (ultima?.deMim == true) {
                                    Icon(
                                        if (ultima.vista) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                                        contentDescription = if (ultima.vista) "Visto" else "Enviada",
                                        tint = if (ultima.vista) AzulVisto else OrbitTokens.textLowN,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    ultima?.let { (if (it.deMim) "Você: " else "") + previaDaMensagem(it) } ?: "Toque pra conversar",
                                    color = if (nl > 0) OrbitTokens.textHiN else OrbitTokens.textLowN,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (silenciada(nome)) {
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Rounded.NotificationsOff, contentDescription = "Silenciada", tint = OrbitTokens.textLowN, modifier = Modifier.size(15.dp))
                            }
                            if (fixada(nome) && nl == 0) {
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Rounded.PushPin, contentDescription = "Fixada", tint = OrbitTokens.textLowN, modifier = Modifier.size(15.dp))
                            }
                            if (nl > 0) {
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    Modifier.height(22.dp).widthIn(min = 22.dp).clip(CircleShape)
                                        .background(if (silenciada(nome)) OrbitTokens.textLowN else VerdeMsg).padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(if (nl > 99) "99+" else "$nl", color = Color(0xFF0C1A12), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            }
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(20.dp).size(56.dp).clip(RoundedCornerShape(18.dp)).background(VerdeMsg)
                .orbitPressable(onClick = { novaConversa = true }),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Edit, contentDescription = "Nova conversa", tint = TintaEscura, modifier = Modifier.size(24.dp)) }
        }
    }
}

@Composable
private fun FiltroCel(texto: String, marcado: Boolean, onClick: () -> Unit) {
    Text(
        texto,
        color = if (marcado) Color(0xFF111214) else OrbitTokens.textMidN,
        fontSize = 13.sp,
        fontWeight = if (marcado) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(if (marcado) OrbitTokens.textHiN else CampoCel)
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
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
    val vivo by MundoVivo.dados.collectAsState()
    val estadosJogo by MundoRepository.estados.collectAsState()
    val horaJogo = estadosJogo[mundoId]?.hora.orEmpty()
    val presenca = remember(horaJogo, vivo, contato) { MundoRepository.presencaDe(mundoId, contato) }
    val aguardando = remember(horaJogo, vivo, contato) { MundoRepository.respostaAguardando(mundoId, contato) }
    val gerandoCena by MundoRepository.gerando.collectAsState()
    // Último gesto dela na cena (depois da última narração), pra ver a reação ali do lado.
    val gesto = remember(falasMundo.size, contato) {
        falasMundo.takeLastWhile { it.falanteId == MundoRepository.GESTO || it.falanteId == MundoRepository.CELULAR }
            .filter { it.falanteId == MundoRepository.GESTO }
            .lastOrNull { it.texto.contains(contato.substringBefore(' '), ignoreCase = true) }
            ?.texto?.trim('*', ' ')
    }
    var texto by rememberSaveable(contato) { mutableStateOf("") }
    var anexo by remember { mutableStateOf(false) }
    var escolherFoto by remember { mutableStateOf(false) }
    var respondendo by remember { mutableStateOf<MundoRepository.MsgCel?>(null) }
    var menuDe by remember { mutableStateOf<MundoRepository.MsgCel?>(null) }
    var pedirRefazer by remember { mutableStateOf<MundoRepository.MsgCel?>(null) }
    val escopo = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val primeiroNome = contato.substringBefore(' ')
    val lista = rememberLazyListState()
    // Quantas estavam sem ler quando a conversa abriu: marca onde começam as novas.
    val novasAoAbrir = remember(contato) {
        celular.naoLidas.entries.firstOrNull { it.key.equals(contato, ignoreCase = true) }?.value ?: 0
    }
    val inicioDasNovas = if (novasAoAbrir > 0) (msgs.size - novasAoAbrir).coerceAtLeast(0) else -1
    LaunchedEffect(msgs.size) { MundoRepository.marcarLidas(mundoId, contato) }
    LaunchedEffect(msgs.size, escrevendo, motivoSemResposta, aguardando) {
        val total = msgs.size + (if (escrevendo) 1 else 0) + (if (motivoSemResposta != null) 1 else 0) +
            (if (aguardando != null && !escrevendo) 1 else 0)
        if (total > 0) lista.animateScrollToItem(total - 1)
    }
    Column(Modifier.fillMaxSize().fundoPapo()) {
        Row(Modifier.fillMaxWidth().background(BarraCel).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onVoltar) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = OrbitTokens.textHiN)
            }
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).orbitPressable(onClick = onPerfil).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvatarContato(contato, 40)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(contato, color = OrbitTokens.textHiN, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            escrevendo -> "digitando…"
                            perto -> "aqui do seu lado · conversa discreta"
                            presenca.tipo == MundoVivo.Presenca.Tipo.DORMINDO -> "provavelmente dormindo"
                            presenca.tipo == MundoVivo.Presenca.Tipo.OCUPADA -> "ocupado agora · ${presenca.rotulo}"
                            else -> msgs.lastOrNull { !it.deMim }?.hora?.let { horaCurtaOuVazia(it) }?.takeIf { it.isNotBlank() }
                                ?.let { "visto por último às $it" } ?: "toque pra ver o perfil"
                        },
                        color = if (escrevendo || perto) VerdeMsg else OrbitTokens.textLowN,
                        fontSize = 12.sp,
                    )
                }
            }
            IconButton(onClick = onPix) {
                Icon(Icons.Rounded.AccountBalance, contentDescription = "Mandar dinheiro", tint = OrbitTokens.textMidN, modifier = Modifier.size(21.dp))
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
                val diaAqui = MundoRepository.rotuloDoDia(mundoId, m.quando)
                val diaAntes = msgs.getOrNull(i - 1)?.let { MundoRepository.rotuloDoDia(mundoId, it.quando) }
                val mudouDia = diaAqui != null && diaAqui != diaAntes
                if (mudouDia) SeparadorCel(diaAqui.orEmpty())
                if (i == inicioDasNovas && i > 0) SeparadorCel(if (novasAoAbrir == 1) "1 mensagem não lida" else "$novasAoAbrir mensagens não lidas", destaque = true)
                BolhaCel(
                    m,
                    juntaComAnterior = !mudouDia && i != inicioDasNovas && msgs.getOrNull(i - 1)?.deMim == m.deMim,
                    nomeContato = primeiroNome,
                    status = null,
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
                            .background(Color(0xFF24262B))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) { PontosEscrevendo() }
                }
            }
            if (aguardando != null && !escrevendo) {
                item(key = "aguardando") {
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
                            "${aguardando.motivo}. Deve responder por volta das ${MundoRepository.horaDaResposta(aguardando)}.",
                            color = OrbitTokens.textMidN,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.weight(1f),
                        )
                        androidx.compose.material3.TextButton(
                            onClick = { MundoRepository.esperarResposta(mundoId, contato) },
                            enabled = gerandoCena == null,
                        ) {
                            Text("Esperar", color = Perola, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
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
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().background(BarraCel).padding(start = 6.dp)) {
            IconButton(onClick = { anexo = !anexo }) {
                Icon(Icons.Rounded.Add, contentDescription = "Anexar", tint = if (anexo) VerdeMsg else OrbitTokens.textMidN)
            }
            Box(Modifier.weight(1f)) {
                LinhaEscrever(texto, { texto = it; if (it.isNotBlank()) MundoRepository.usuarioMexeu(mundoId, contato) }, "Mensagem", habilitado = true, cor = VerdeMsg) {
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
            onRefazer = { pedirRefazer = m; menuDe = null },
            onPista = {
                MundoRepository.guardarPista(mundoId, m.texto, "mensagem " + (if (m.deMim) "sua pra " else "de ") + contato.substringBefore(' '))
                menuDe = null
            },
        )
    }
    pedirRefazer?.let { m ->
        AlertDialog(
            onDismissRequest = { pedirRefazer = null },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text(if (m.deMim) "Continuar daqui?" else "Refazer daqui?", color = OrbitTokens.textHiN) },
            text = {
                Text(
                    if (m.deMim) "As mensagens depois desta somem e ${contato.substringBefore(' ')} responde de novo a partir dela."
                    else "Esta mensagem e as que vieram depois somem, e ${contato.substringBefore(' ')} responde de novo.",
                    color = OrbitTokens.textMidN,
                )
            },
            confirmButton = {
                TextButton(onClick = { MundoRepository.refazerDaqui(mundoId, contato, m.id); pedirRefazer = null }) { Text("Refazer", color = VerdeMsg) }
            },
            dismissButton = { TextButton(onClick = { pedirRefazer = null }) { Text("Cancelar", color = OrbitTokens.textMidN) } },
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

/** Pílula no meio da conversa: «Hoje», «Ontem», «3 mensagens não lidas». */
@Composable
internal fun SeparadorCel(texto: String, destaque: Boolean = false) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(
            texto,
            color = if (destaque) VerdeMsg else OrbitTokens.textMidN,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .background(OrbitTokens.graphiteRaised)
                .padding(horizontal = 12.dp, vertical = 5.dp),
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
                        .background(if (m.deMim) BolhaMinha else Color(0xFF24262B))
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
                            val corCitacao = if (m.citacaoDeMim) CitacaoMinha else Perola
                            Box(Modifier.width(3.dp).height(38.dp).background(corCitacao))
                            Column(Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp)) {
                                Text(
                                    if (m.citacaoDeMim) "Você" else nomeContato,
                                    color = corCitacao, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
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
                    if (m.hora.isNotBlank() || m.deMim) {
                        Row(
                            Modifier.align(Alignment.End).padding(end = if (foto) 6.dp else 0.dp, top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (m.hora.isNotBlank()) Text(horaCurta(m.hora), color = OrbitTokens.textHiN.copy(alpha = 0.55f), fontSize = 11.sp)
                            if (m.deMim) {
                                Spacer(Modifier.width(3.dp))
                                Icon(
                                    if (m.vista) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                                    contentDescription = if (m.vista) "Visto" else "Enviada",
                                    tint = if (m.vista) AzulVisto else OrbitTokens.textHiN.copy(alpha = 0.55f),
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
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
    onRefazer: () -> Unit,
    onPista: () -> Unit = {},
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
                    .background(if (m.deMim) BolhaMinha else Color(0xFF24262B))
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
                ItemMenuMsg(Icons.Rounded.PushPin, "Guardar como pista", onPista)
                ItemMenuMsg(Icons.Rounded.Refresh, if (m.deMim) "Continuar daqui" else "Refazer daqui", onRefazer)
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
    cor: Color = Perola,
    onEnviar: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF24262B))
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            if (texto.isEmpty()) Text(dica, color = OrbitTokens.textLowN, fontSize = 15.sp)
            BasicTextField(
                value = texto,
                onValueChange = onTexto,
                textStyle = TextStyle(color = OrbitTokens.textHiN, fontSize = 15.sp),
                cursorBrush = SolidColor(cor),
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
                .background(if (ativo) cor else Color(0xFF24262B))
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
        CabecalhoApp("Contatos", onVoltar, sub = if (contatos.size == 1) "1 contato" else "${contatos.size} contatos") {
            if (!justo) BotaoTopo(Icons.Rounded.Add, "Salvar número", Perola) { novo = "" }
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
    onRenomeado: (String) -> Unit,
) {
    val p = remember(nome) { MundoRepository.perfil(mundoId, nome) }
    var renomeando by remember { mutableStateOf(false) }
    var novoNome by remember(nome) { mutableStateOf(nome) }
    if (renomeando) {
        AlertDialog(
            onDismissRequest = { renomeando = false },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Nome do contato", color = OrbitTokens.textHiN) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("A conversa e as fotos vão junto. Se já existir alguém com esse nome, as conversas se juntam.", color = OrbitTokens.textMidN, fontSize = 13.sp)
                    CampoLinha("Nome", novoNome) { novoNome = it }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = MundoRepository.nomeDeContatoValido(novoNome.trim()),
                    onClick = {
                        val n = novoNome.trim()
                        MundoRepository.renomearContato(mundoId, nome, n)
                        renomeando = false
                        onRenomeado(n)
                    },
                ) { Text("Salvar", color = VerdeMsg) }
            },
            dismissButton = { TextButton(onClick = { renomeando = false }) { Text("Cancelar", color = OrbitTokens.textMidN) } },
        )
    }
    val fotos = celular.fotos.filter { it.deQuem.equals(nome, ignoreCase = true) }
    Column(Modifier.fillMaxSize()) {
        TopoApp("", onVoltar)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AvatarContato(nome, 110)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(nome, color = OrbitTokens.textHiN, fontSize = 24.sp, fontFamily = FontFamily.Serif)
                IconButton(onClick = { novoNome = nome; renomeando = true }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Editar nome", tint = OrbitTokens.textMidN, modifier = Modifier.size(18.dp))
                }
            }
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
    var busca by remember { mutableStateOf("") }
    val lista = celular.emails.asReversed().filter { e ->
        busca.isBlank() || listOf(e.contato, e.assunto, e.corpo).any { it.contains(busca.trim(), ignoreCase = true) }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF111214))) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(CampoCel)
                    .padding(end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onVoltar) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = OrbitTokens.textMidN)
                }
                Box(Modifier.weight(1f)) {
                    if (busca.isEmpty()) Text("Buscar no e-mail", color = OrbitTokens.textLowN, fontSize = 15.sp)
                    BasicTextField(
                        value = busca,
                        onValueChange = { busca = it },
                        singleLine = true,
                        textStyle = TextStyle(color = OrbitTokens.textHiN, fontSize = 15.sp),
                        cursorBrush = SolidColor(AzulEmail),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
                Text("Caixa de entrada", color = OrbitTokens.textHiN, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                if (celular.emailsNaoLidos > 0) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (celular.emailsNaoLidos == 1) "1 novo" else "${celular.emailsNaoLidos} novos",
                        color = AzulEmail, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 96.dp)) {
                if (lista.isEmpty()) {
                    item {
                        Text(
                            if (celular.emails.isEmpty()) "Caixa vazia. E-mails da faculdade, do trabalho ou de quem quer que seja chegam aqui."
                            else "Nenhum e-mail com isso.",
                            color = OrbitTokens.textMidN,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }
                items(lista, key = { it.id }) { e ->
                    val novo = !e.lido
                    Column(Modifier.fillMaxWidth().orbitPressable(onClick = { onLer(e.id) })) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.Top) {
                            AvatarContato(if (e.deMim) "Você" else e.contato, 42)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (e.deMim) "Para: ${e.contato}" else e.contato,
                                        color = if (novo) OrbitTokens.textHiN else OrbitTokens.textMidN,
                                        fontSize = 15.sp,
                                        fontWeight = if (novo) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        horaCurta(e.hora),
                                        color = if (novo) AzulEmail else OrbitTokens.textLowN,
                                        fontSize = 12.sp,
                                        fontWeight = if (novo) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                }
                                Text(
                                    e.assunto.ifBlank { "(sem assunto)" },
                                    color = if (novo) OrbitTokens.textHiN else OrbitTokens.textMidN,
                                    fontSize = 14.sp,
                                    fontWeight = if (novo) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(e.corpo.replace('\n', ' '), color = OrbitTokens.textLowN, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(CampoCel))
                    }
                }
            }
        }
        Row(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF2F4F80))
                .orbitPressable(onClick = onEscrever)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color(0xFFE8F0FF), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Escrever", color = Color(0xFFE8F0FF), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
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
    val nomeDono = nomeDono.ifBlank { remember(mundoId) { MundoRepository.nomeDoJogador(mundoId) } }
    val propostas by MundoRepository.propostasBanco.collectAsState()
    val proposta = propostas[mundoId]
    val moeda = LocalMoeda.current
    val ap = celular.aparencia
    val esconder = ap.esconderSaldo
    val buscando by MundoRepository.buscandoSaldo.collectAsState()
    LaunchedEffect(Unit) { MundoRepository.atualizarBancoPelaHistoria(mundoId) }
    fun valor(c: Long) = if (esconder) "$moeda ••••" else MundoRepository.emReais(c, moeda)
    val limite = celular.contas.firstOrNull { MundoRepository.ehLimite(it.nome) }
    val finais = remember(mundoId) { ((mundoId.hashCode() and 0x7fffffff) % 9000 + 1000).toString() }
    if (proposta != null) {
        var digitado by remember { mutableStateOf("") }
        val principal = celular.contas.firstOrNull { it.nome != "Carteira" && !MundoRepository.ehLimite(it.nome) }
        val valorDigitado = MundoRepository.centavosDe(digitado)
        AlertDialog(
            onDismissRequest = { MundoRepository.descartarPropostaBanco(mundoId) },
            containerColor = OrbitTokens.graphiteRaised,
            icon = { Icon(Icons.Rounded.Sync, contentDescription = null, tint = LilasBanco) },
            title = { Text("Quanto você tem?", color = OrbitTokens.textHiN) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (proposta.opcoes.isEmpty()) "A história não deixa um valor claro. Digite o certo abaixo."
                        else "Toque no valor certo. Se nenhum for, digite abaixo (aceita «10 bi», «2,5 mi»).",
                        color = OrbitTokens.textMidN, fontSize = 13.sp, lineHeight = 18.sp,
                    )
                    proposta.opcoes.forEach { o ->
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CampoCel)
                                .orbitPressable(onClick = { MundoRepository.aplicarPropostaBanco(mundoId, o.conta) }).padding(12.dp),
                        ) {
                            Text(o.conta.nome, color = OrbitTokens.textLowN, fontSize = 12.sp)
                            Text(MundoRepository.emReais(o.conta.centavos, moeda), color = OrbitTokens.textHiN, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            if (o.deOnde.isNotBlank()) Text(o.deOnde, color = OrbitTokens.textMidN, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                    }
                    CampoLinha("Outro valor (${principal?.nome ?: "Conta principal"})", digitado) { digitado = it }
                    if (valorDigitado != null) Text("= " + MundoRepository.emReais(valorDigitado, moeda), color = LilasBanco, fontSize = 13.sp)
                    Text("A diferença entra no extrato como «Ajuste pela história».", color = OrbitTokens.textLowN, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(enabled = valorDigitado != null, onClick = {
                    valorDigitado?.let { MundoRepository.aplicarPropostaBanco(mundoId, MundoRepository.Conta(principal?.nome ?: "Conta principal", it)) }
                }) { Text("Usar o digitado", color = if (valorDigitado != null) LilasBanco else OrbitTokens.textLowN) }
            },
            dismissButton = { TextButton(onClick = { MundoRepository.descartarPropostaBanco(mundoId) }) { Text("Deixar como está", color = OrbitTokens.textMidN) } },
        )
    }
    var movAberto by remember { mutableStateOf<MundoRepository.Movimento?>(null) }
    movAberto?.let { m ->
        AlertDialog(
            onDismissRequest = { movAberto = null },
            containerColor = OrbitTokens.graphiteRaised,
            title = {
                Text(
                    (if (m.centavos > 0) "+ " else "− ") + MundoRepository.emReais(kotlin.math.abs(m.centavos), moeda),
                    color = if (m.centavos > 0) VerdeMsg else OrbitTokens.textHiN,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(descricaoDoMovimento(m.descricao), color = OrbitTokens.textHiN, fontSize = 15.sp, lineHeight = 21.sp)
                    Text(listOf(m.conta, horaDoMovimento(m.hora)).filter { it.isNotBlank() }.joinToString(" · "), color = OrbitTokens.textMidN, fontSize = 13.sp)
                    if (descricaoDoMovimento(m.descricao) == MundoRepository.ACERTO_DA_HISTORIA) {
                        Text(
                            "A história mudou o saldo sem dizer em quê. Se estiver errado, use Atualizar pela história ou Ajustar.",
                            color = OrbitTokens.textLowN, fontSize = 12.sp, lineHeight = 17.sp,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { movAberto = null }) { Text("Fechar", color = OrbitTokens.textHiN) } },
        )
    }
    LazyColumn(Modifier.fillMaxSize().background(Color(0xFF111214))) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onVoltar) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = OrbitTokens.textHiN)
                }
                Text(
                    "Olá" + (if (nomeDono.isNotBlank()) ", ${nomeDono.substringBefore(' ')}" else ""),
                    color = OrbitTokens.textMidN,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f),
                )
                BotaoTopo(
                    if (esconder) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    if (esconder) "Mostrar saldo" else "Esconder saldo",
                    OrbitTokens.textMidN,
                ) { MundoRepository.salvarAparencia(mundoId, ap.copy(esconderSaldo = !esconder)) }
                Spacer(Modifier.width(8.dp))
                if (mundoId in buscando) {
                    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = LilasBanco, strokeWidth = 2.dp, modifier = Modifier.size(18.dp)) }
                } else {
                    BotaoTopo(Icons.Rounded.Sync, "Atualizar pela história", LilasBanco) { MundoRepository.lerSaldoDaHistoria(mundoId) }
                }
                Spacer(Modifier.width(8.dp))
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                Text("Saldo disponível", color = OrbitTokens.textLowN, fontSize = 13.sp)
                AnimatedContent(targetState = valor(celular.saldoTotal), label = "saldo") { v ->
                    // Valor grande (milhões, bilhões) encolhe pra caber numa linha só.
                    val tam = when {
                        v.length <= 13 -> 36.sp
                        v.length <= 16 -> 31.sp
                        v.length <= 19 -> 27.sp
                        v.length <= 22 -> 23.sp
                        else -> 20.sp
                    }
                    Text(v, color = OrbitTokens.textHiN, fontSize = tam, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp, maxLines = 1, softWrap = false)
                }
                if (!esconder && kotlin.math.abs(celular.saldoTotal) >= 1_000_000_00L) {
                    val c = kotlin.math.abs(celular.saldoTotal) / 100.0
                    val curto = when {
                        c >= 1e12 -> "%.1f tri".format(c / 1e12)
                        c >= 1e9 -> "%.1f bi".format(c / 1e9)
                        else -> "%.1f mi".format(c / 1e6)
                    }.replace(".0 ", " ").replace('.', ',')
                    Text("≈ $moeda $curto", color = OrbitTokens.textLowN, fontSize = 13.sp)
                }
            }
        }
        item {
            // O cartão do banco, como no app de verdade.
            Column(
                Modifier
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .fillMaxWidth()
                    .height(184.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF6A4FD0), Color(0xFF3B2A86), Color(0xFF211A4A))))
                    .drawBehind {
                        drawCircle(Color.White.copy(alpha = 0.08f), radius = size.height * 0.62f, center = Offset(size.width * 0.92f, size.height * 0.05f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
                        drawCircle(Color.White.copy(alpha = 0.06f), radius = size.height * 0.62f, center = Offset(size.width * 1.02f, size.height * 0.2f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
                    }
                    .padding(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        (celular.contas.firstOrNull { !MundoRepository.ehLimite(it.nome) }?.nome ?: "Conta").uppercase(),
                        color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    Text(if (limite != null) "crédito" else "débito", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
                }
                Spacer(Modifier.height(20.dp))
                Box(Modifier.size(width = 38.dp, height = 28.dp).clip(RoundedCornerShape(6.dp)).background(Brush.linearGradient(listOf(Color(0xFFE9D39A), Color(0xFFA98A4A)))))
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text("•••• $finais", color = Color.White, fontSize = 14.sp, letterSpacing = 1.5.sp)
                        Text(
                            nomeDono.ifBlank { "Seu nome" }.uppercase(),
                            color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (limite != null) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text("limite livre", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                            Text(valor(limite.centavos), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                AcaoBanco(Icons.Rounded.ArrowUpward, if (moeda == "R$") "Pix" else "Enviar", onPix)
                AcaoBanco(Icons.Rounded.SwapHoriz, "Transferir", onTransferir)
                if (!justo) AcaoBanco(Icons.Rounded.Tune, "Ajustar", onAjustar)
            }
        }
        item { SecaoInvestimentos(mundoId, LocalEpocaAntiga.current, esconder) }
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
        val lista = celular.extrato.asReversed().take(80)
        itemsIndexed(lista, key = { _, m -> m.id }) { n, m ->
            val entrada = m.centavos > 0
            val dia = diaDoMovimento(m.hora)
            if (dia.isNotBlank() && (n == 0 || diaDoMovimento(lista[n - 1].hora) != dia)) {
                Text(
                    dia.replaceFirstChar { it.uppercase() },
                    color = OrbitTokens.textLowN,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = if (n == 0) 2.dp else 14.dp, bottom = 2.dp),
                )
            }
            Row(
                Modifier.fillMaxWidth().orbitPressable(onClick = { movAberto = m }).padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(CampoCel),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (entrada) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        tint = if (entrada) VerdeMsg else OrbitTokens.textMidN,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(descricaoDoMovimento(m.descricao), color = OrbitTokens.textHiN, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOf(m.conta, horaDoMovimento(m.hora)).filter { it.isNotBlank() }.joinToString(" · "),
                        color = OrbitTokens.textLowN,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    if (esconder) "••••" else (if (entrada) "+ " else "− ") + MundoRepository.emReais(kotlin.math.abs(m.centavos), moeda),
                    color = if (entrada) VerdeMsg else OrbitTokens.textHiN,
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
    Column(Modifier.width(76.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(CampoCel).orbitPressable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icone, contentDescription = null, tint = LilasBanco, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(7.dp))
        Text(texto, color = OrbitTokens.textMidN, fontSize = 12.sp)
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
private fun MiniFoto(f: MundoRepository.Foto, mostrarTexto: Boolean = false, canto: Int = 10) {
    val h = ((f.descricao.hashCode() % 360) + 360) % 360
    val c1 = Color.hsv(h.toFloat(), 0.32f, 0.42f)
    val c2 = Color.hsv(((h + 50) % 360).toFloat(), 0.38f, 0.2f)
    val gerando by MundoRepository.gerandoFotos.collectAsState()
    val imagem = imagemDoArquivo(f.arquivo)
    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(canto.dp)).background(Brush.linearGradient(listOf(c1, c2))),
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

/** Época sem celular: os apps viram coisas da bolsa. */
private val LocalEpocaAntiga = compositionLocalOf { false }

private val NOMES_ANTIGOS = mapOf(
    "Mensagens" to "Cartas",
    "Papo" to "Cartas",
    "Contatos" to "Conhecidos",
    "Agenda" to "Diário",
    "Notas" to "Anotações",
    "Banco" to "Bolsa de moedas",
    "Mural" to "Boatos da praça",
)

/** Tela inicial numa época sem celular: o que a pessoa leva consigo (cartas, moedas, diário). */
@Composable
private fun InicioBolsa(estado: MundoRepository.Estado, celular: MundoRepository.Celular, abrir: (TelaCel) -> Unit) {
    val ouro = Color(0xFFD3B37C)
    val itens = listOf(
        Triple(Icons.Rounded.Mail, "Cartas", TelaCel.Mensagens),
        Triple(Icons.Rounded.AccountBalanceWallet, "Bolsa de moedas", TelaCel.Banco),
        Triple(Icons.Rounded.Contacts, "Conhecidos", TelaCel.Contatos),
        Triple(Icons.Rounded.CalendarMonth, "Diário", TelaCel.Agenda),
        Triple(Icons.Rounded.EditNote, "Anotações", TelaCel.Notas),
        Triple(Icons.Rounded.Map, "Mapa", TelaCel.Mapa),
        Triple(Icons.Rounded.Campaign, "Boatos da praça", TelaCel.Mural),
    )
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1C1712), Color(0xFF0E0C0A))))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text("Sua bolsa", color = Color(0xFFF1E6D2), fontSize = 32.sp, fontFamily = FontFamily.Serif)
        val quando = listOf(estado.hora, estado.clima).filter { it.isNotBlank() }.joinToString(" · ")
        if (quando.isNotBlank()) Text(quando, color = Color(0xFFB8A88E), fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        val saldo = estado.dinheiro.substringBefore(';').trim()
        if (saldo.isNotBlank()) {
            Text(saldo, color = ouro, fontSize = 15.sp, modifier = Modifier.padding(top = 10.dp))
        }
        Spacer(Modifier.height(22.dp))
        itens.forEach { (icone, nome, t) ->
            val badge = if (t == TelaCel.Mensagens) celular.mensagensNaoLidas else 0
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(1.dp, Color(0x33D3B37C), RoundedCornerShape(18.dp))
                    .orbitPressable(onClick = { abrir(t) })
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icone, contentDescription = null, tint = ouro, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(14.dp))
                Text(nome, color = Color(0xFFF1E6D2), fontSize = 16.sp, fontFamily = FontFamily.Serif, modifier = Modifier.weight(1f))
                if (badge > 0) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(ouro),
                        contentAlignment = Alignment.Center,
                    ) { Text("$badge", color = Color(0xFF1C1712), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
        Text(
            "Cartas levam tempo pra chegar e pra voltar. Moedas, só as que você leva ou guardou.",
            color = Color(0xFF8C7F6A),
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 6.dp, bottom = 20.dp),
        )
    }
}

private fun retratoDoContato(retratos: Map<String, String>, nome: String): String? {
    val primeiro = nome.substringBefore(' ')
    return retratos.entries.firstOrNull { it.key.substringBefore(' ').equals(primeiro, ignoreCase = true) }?.value
}

private val cacheImagens = android.util.LruCache<String, ImageBitmap>(48)

/** Lê a imagem do aparelho (fora da thread de UI), com cache. */
@Composable
internal fun imagemDoArquivo(caminho: String): ImageBitmap? {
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
        AvatarInicial(nome, tamanho)
    }
}

private val CORES_AVATAR = listOf(
    Color(0xFF7A2F50), Color(0xFF2F4F8A), Color(0xFF2E6A50), Color(0xFF7A5A2A),
    Color(0xFF4E3699), Color(0xFF2A6A70), Color(0xFF7A3A2F), Color(0xFF55606E),
)

/** Bolinha com a inicial, numa cor fixa por nome (como a agenda de um celular). */
@Composable
private fun AvatarInicial(nome: String, tamanho: Int) {
    val base = CORES_AVATAR[(nome.lowercase().hashCode() and 0x7fffffff) % CORES_AVATAR.size]
    Box(
        Modifier
            .size(tamanho.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(lerp(base, Color.White, 0.28f), base))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            nome.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?",
            color = Color.White,
            fontSize = (tamanho * 0.38f).sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun GradeFotos(fotos: List<MundoRepository.Foto>, colado: Boolean = false, onAbrir: (String) -> Unit) {
    val espaco = if (colado) 2.dp else 4.dp
    Column(verticalArrangement = Arrangement.spacedBy(espaco)) {
        fotos.chunked(3).forEach { linha ->
            Row(horizontalArrangement = Arrangement.spacedBy(espaco)) {
                linha.forEach { f ->
                    Box(Modifier.weight(1f).aspectRatio(1f).orbitPressable(onClick = { onAbrir(f.id) })) { MiniFoto(f, canto = if (colado) 0 else 10) }
                }
                repeat(3 - linha.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AppGaleria(
    mundoId: String,
    celular: MundoRepository.Celular,
    onVoltar: () -> Unit,
    cameraInicial: Boolean = false,
    onAbrir: (String) -> Unit,
) {
    var tirar by remember { mutableStateOf(cameraInicial) }
    var desc by remember { mutableStateOf("") }
    var escolhidas by remember { mutableStateOf<Set<String>?>(null) }
    Column(Modifier.fillMaxSize().background(Color(0xFF0B0C0E))) {
        CabecalhoApp("Fotos", onVoltar, sub = if (celular.fotos.size == 1) "1 foto" else "${celular.fotos.size} fotos") {
            Row(
                Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(CampoCel)
                    .orbitPressable(onClick = { tirar = true; desc = ""; escolhidas = null })
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = Color(0xFFF2B84B), modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text("Câmera", color = OrbitTokens.textHiN, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (celular.fotos.isEmpty()) {
                Text(
                    "Nenhuma foto ainda. Toque na câmera pra tirar uma, ou receba de alguém.",
                    color = OrbitTokens.textMidN,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(8.dp),
                )
            }
            GradeFotos(celular.fotos.asReversed(), colado = true, onAbrir = onAbrir)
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
        CabecalhoApp("Agenda", onVoltar, sub = estado.hora.ifBlank { null }, corSub = VermelhoAgenda)
        Spacer(Modifier.height(14.dp))
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (estado.compromissos.isEmpty()) {
                Text("Nada marcado. Compromissos combinados na história aparecem aqui.", color = OrbitTokens.textMidN, fontSize = 14.sp)
            }
            estado.compromissos.forEach { c ->
                val atrasado = c in atrasados
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CampoCel).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(3.dp).height(32.dp).clip(RoundedCornerShape(2.dp)).background(if (atrasado) Coral else AzulEmail))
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
        CabecalhoApp("Notas", onVoltar, sub = "só você vê", corSub = AmareloNotas)
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF1F1C15))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            if (texto.isEmpty()) Text("Anote o que quiser: ideias, pistas, lista de compras…", color = OrbitTokens.textLowN, fontSize = 15.sp)
            BasicTextField(
                value = texto,
                onValueChange = { texto = it },
                textStyle = TextStyle(color = Color(0xFFEDE6D2), fontSize = 15.sp, lineHeight = 22.sp),
                cursorBrush = SolidColor(AmareloNotas),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AppMapa(estado: MundoRepository.Estado, lugares: List<String>, podeJogar: Boolean, onVoltar: () -> Unit, onIr: (String) -> Unit) {
    val aqui = MundoRepository.lugarCurto(estado.local)
    Column(Modifier.fillMaxSize()) {
        CabecalhoApp("Mapa", onVoltar)
        Spacer(Modifier.height(14.dp))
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
        CabecalhoApp("Ajustes", onVoltar)
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TituloSecao("Papel de parede")
            PAPEIS.chunked(3).forEachIndexed { li, linha ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    linha.forEachIndexed { ci, papel ->
                        val nomePapel = papel.nome
                        val i = li * 3 + ci
                        val sel = ap.papel == i
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.6f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .papelDeParede(papel)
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

// ───────────── Mural (rede social do jogo) ─────────────

private val RosaMural = Color(0xFFF0567E)
private val LaranjaMural = Color(0xFFF4A04C)
private val AnelMural = Brush.linearGradient(listOf(RosaMural, LaranjaMural))

private fun nomeNoMural(mundoId: String, usuario: String): String =
    if (usuario == MundoRepository.VOCE_MURAL) MundoRepository.usuarioDono(mundoId) else usuario

private fun numeroCurto(n: Int): String = when {
    n >= 1_000_000 -> String.format(java.util.Locale("pt", "BR"), "%.1f mi", n / 1_000_000.0).replace(",0", "")
    n >= 10_000 -> "${n / 1000} mil"
    else -> String.format(java.util.Locale("pt", "BR"), "%,d", n).replace(',', '.')
}

/** Foto do perfil: quem é da história usa o retrato gerado; gente de fora, a inicial. */
@Composable
private fun AvatarMural(mundoId: String, perfil: MundoRepository.PerfilMural?, tamanho: Int, anel: Boolean = false) {
    val conteudo: @Composable () -> Unit = {
        when {
            perfil == null -> AvatarInicial("?", tamanho)
            perfil.usuario == MundoRepository.VOCE_MURAL -> AvatarContato(perfil.nome, tamanho)
            perfil.pessoa.isNotBlank() -> AvatarContato(perfil.pessoa, tamanho)
            else -> AvatarInicial(perfil.nome, tamanho)
        }
    }
    if (!anel) { conteudo(); return }
    Box(Modifier.clip(CircleShape).background(AnelMural).padding(2.5.dp)) {
        Box(Modifier.clip(CircleShape).background(Color(0xFF0E0F11)).padding(2.dp)) { conteudo() }
    }
}

@Composable
private fun AppMural(
    mundoId: String,
    onVoltar: () -> Unit,
    onPerfil: (String) -> Unit,
    onPost: (String) -> Unit,
    onNovo: () -> Unit,
) {
    val murais by MundoRepository.murais.collectAsState()
    val andando by MundoRepository.muralAndando.collectAsState()
    val mural = murais[mundoId] ?: MundoRepository.Mural()
    LaunchedEffect(mundoId) { MundoRepository.abrirMural(mundoId) }
    DisposableEffect(mundoId) { onDispose { MundoRepository.marcarMuralVisto(mundoId) } }
    var soPerto by remember { mutableStateOf(false) }
    val todos = mural.posts.asReversed()
    val posts = if (soPerto) todos.filter { MundoRepository.postPerto(mundoId, it) } else todos
    val autoresRecentes = todos.map { it.autor }.filter { it != MundoRepository.VOCE_MURAL }.distinct().take(12)
    Column(Modifier.fillMaxSize().background(Color(0xFF0E0F11))) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 12.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = OrbitTokens.textHiN) }
            Text("Mural", color = OrbitTokens.textHiN, fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp, modifier = Modifier.weight(1f))
            if (mundoId in andando) {
                CircularProgressIndicator(color = RosaMural, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(14.dp))
            } else {
                IconButton(onClick = { MundoRepository.atualizarMural(mundoId, forcar = true) }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Atualizar o feed", tint = OrbitTokens.textHiN)
                }
            }
            IconButton(onClick = onNovo) { Icon(Icons.Rounded.AddBox, contentDescription = "Novo post", tint = OrbitTokens.textHiN) }
        }
        LazyColumn(Modifier.weight(1f)) {
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val voce = MundoRepository.perfilMural(mundoId, MundoRepository.VOCE_MURAL)
                    Column(Modifier.width(70.dp).orbitPressable(onClick = { onPerfil(MundoRepository.VOCE_MURAL) }), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box {
                            Box(Modifier.clip(CircleShape).background(Color(0xFF33363C)).padding(2.5.dp)) {
                                Box(Modifier.clip(CircleShape).background(Color(0xFF0E0F11)).padding(2.dp)) { AvatarMural(mundoId, voce, 58) }
                            }
                            Box(
                                Modifier.align(Alignment.BottomEnd).size(22.dp).clip(CircleShape).background(RosaMural)
                                    .border(2.dp, Color(0xFF0E0F11), CircleShape).orbitPressable(onClick = onNovo),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.Add, contentDescription = "Novo post", tint = Color.White, modifier = Modifier.size(14.dp)) }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text("Você", color = OrbitTokens.textMidN, fontSize = 12.sp, maxLines = 1)
                    }
                    autoresRecentes.forEach { u ->
                        val p = mural.perfis.firstOrNull { it.usuario == u }
                        val temNovo = posts.any { it.autor == u && it.novo }
                        Column(Modifier.width(70.dp).orbitPressable(onClick = { onPerfil(u) }), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (temNovo) {
                                AvatarMural(mundoId, p, 58, anel = true)
                            } else {
                                Box(Modifier.clip(CircleShape).background(Color(0xFF33363C)).padding(2.5.dp)) {
                                    Box(Modifier.clip(CircleShape).background(Color(0xFF0E0F11)).padding(2.dp)) { AvatarMural(mundoId, p, 58) }
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(u, color = OrbitTokens.textMidN, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1A1B1E)))
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FiltroCel("Tudo", !soPerto) { soPerto = false }
                    FiltroCel("Perto de você", soPerto) { soPerto = true }
                }
            }
            if (soPerto && posts.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (mundoId in andando) "Vendo o que rola por aqui…" else "Nada postado daqui ainda.",
                            color = OrbitTokens.textLowN, fontSize = 14.sp, textAlign = TextAlign.Center,
                        )
                        if (mundoId !in andando) {
                            Spacer(Modifier.height(12.dp))
                            FiltroCel("Ver o que rola aqui", true) { MundoRepository.atualizarMural(mundoId, forcar = true, perto = true) }
                        }
                    }
                }
            } else if (posts.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (mundoId in andando) "Carregando o que o pessoal anda postando…" else "Ninguém postou ainda. Toque em atualizar ou poste algo.",
                            color = OrbitTokens.textLowN, fontSize = 14.sp, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            items(posts, key = { it.id }) { p ->
                CartaoPost(mundoId, p, mural.perfis, onPerfil = onPerfil, onComentarios = { onPost(p.id) })
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun CartaoPost(
    mundoId: String,
    p: MundoRepository.PostMural,
    perfis: List<MundoRepository.PerfilMural>,
    onPerfil: (String) -> Unit,
    onComentarios: (() -> Unit)?,
    todosComentarios: Boolean = false,
) {
    val perfil = if (p.autor == MundoRepository.VOCE_MURAL) MundoRepository.perfilMural(mundoId, p.autor) else perfis.firstOrNull { it.usuario == p.autor }
    val autor = nomeNoMural(mundoId, p.autor)
    Column(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.orbitPressable(onClick = { onPerfil(p.autor) })) { AvatarMural(mundoId, perfil, 34, anel = p.novo) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).orbitPressable(onClick = { onPerfil(p.autor) })) {
                Text(autor, color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                val sub = listOf(p.local, horaCurtaOuVazia(p.hora)).filter { it.isNotBlank() }.joinToString(" · ")
                if (sub.isNotBlank()) Text(sub, color = OrbitTokens.textLowN, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (p.foto.isNotBlank() || p.arquivo.isNotBlank()) {
            FotoDoPost(mundoId, p)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { MundoRepository.curtirPost(mundoId, p.id) }) {
                Icon(
                    if (p.euCurti) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (p.euCurti) "Descurtir" else "Curtir",
                    tint = if (p.euCurti) RosaMural else OrbitTokens.textHiN,
                )
            }
            if (onComentarios != null) {
                IconButton(onClick = onComentarios) { Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "Comentários", tint = OrbitTokens.textHiN) }
            }
        }
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val conhecidos = (p.curtiram.map { nomeNoMural(mundoId, it) } + (if (p.euCurti) listOf("você") else emptyList())).distinct()
            if (p.curtidas > 0) {
                Text(
                    if (conhecidos.isNotEmpty() && p.curtidas > conhecidos.size) "Curtido por ${conhecidos.take(2).joinToString(", ")} e outras ${numeroCurto(p.curtidas - conhecidos.take(2).size)} pessoas"
                    else if (p.curtidas == 1) "1 curtida" else "${numeroCurto(p.curtidas)} curtidas",
                    color = OrbitTokens.textHiN, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
                )
            }
            if (p.legenda.isNotBlank()) {
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.SemiBold)); append(autor); pop()
                        append("  "); append(p.legenda)
                    },
                    color = Color(0xFFE4E5E8), fontSize = 14.sp, lineHeight = 20.sp,
                )
            }
            val cs = if (todosComentarios) emptyList() else p.comentarios.takeLast(2)
            if (!todosComentarios && p.comentarios.size > 2 && onComentarios != null) {
                Text("Ver os ${p.comentarios.size} comentários", color = OrbitTokens.textLowN, fontSize = 13.sp, modifier = Modifier.orbitPressable(onClick = onComentarios))
            }
            cs.forEach { c -> LinhaComentarioCurta(mundoId, c) }
        }
    }
}

private fun horaCurtaOuVazia(hora: String): String =
    Regex("(\\d{1,2})\\s*[:h]\\s*(\\d{2})?").find(hora)?.let { m -> m.groupValues[1].padStart(2, '0') + ":" + m.groupValues[2].ifBlank { "00" } }.orEmpty()

@Composable
private fun LinhaComentarioCurta(mundoId: String, c: MundoRepository.ComentarioMural) {
    Text(
        androidx.compose.ui.text.buildAnnotatedString {
            pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.SemiBold)); append(nomeNoMural(mundoId, c.autor)); pop()
            append("  "); append(c.texto)
        },
        color = Color(0xFFC9CBD0), fontSize = 13.5.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
}

/** A foto só vira imagem quando a pessoa toca (pra não gastar à toa). */
@Composable
private fun FotoDoPost(mundoId: String, p: MundoRepository.PostMural) {
    val gerando by MundoRepository.gerandoFotos.collectAsState()
    val modeloImagem by PrefsRepository.roleplayModeloImagem.collectAsState()
    val imagem = imagemDoArquivo(p.arquivo)
    val h = ((p.foto.hashCode() % 360) + 360) % 360
    val c1 = Color.hsv(h.toFloat(), 0.30f, 0.36f)
    val c2 = Color.hsv(((h + 40) % 360).toFloat(), 0.35f, 0.14f)
    val podeRevelar = imagem == null && modeloImagem.isNotBlank() && "mural|${p.id}" !in gerando
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(if (imagem != null) 4f / 5f else 1f)
            .background(Brush.linearGradient(listOf(c1, c2)))
            .then(if (podeRevelar) Modifier.clickable { MundoRepository.gerarFotoDoPost(mundoId, p.id) } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        when {
            imagem != null -> Image(imagem, contentDescription = p.foto, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            "mural|${p.id}" in gerando -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Color.White.copy(alpha = 0.85f), strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                Spacer(Modifier.height(10.dp))
                Text("revelando…", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            }
            else -> Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(26.dp))
                Spacer(Modifier.height(10.dp))
                Text(p.foto, color = Color.White, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center, maxLines = 6, overflow = TextOverflow.Ellipsis)
                if (modeloImagem.isNotBlank()) {
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.clip(RoundedCornerShape(99.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Toque pra ver a foto", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppPerfilMural(
    mundoId: String,
    usuario: String,
    contatos: List<String>,
    onVoltar: () -> Unit,
    onPost: (String) -> Unit,
    onMensagem: (String) -> Unit,
    onNovo: () -> Unit,
) {
    val murais by MundoRepository.murais.collectAsState()
    val mural = murais[mundoId] ?: MundoRepository.Mural()
    val ehVoce = usuario == MundoRepository.VOCE_MURAL
    val perfil = if (ehVoce) MundoRepository.perfilMural(mundoId, usuario) else mural.perfis.firstOrNull { it.usuario == usuario }
    val posts = mural.posts.filter { it.autor == usuario }.asReversed()
    val nomeExibido = nomeNoMural(mundoId, usuario)
    LaunchedEffect(usuario) { MundoRepository.historicoDoPerfil(mundoId, usuario) }
    val semente = (usuario.hashCode() and 0x7fffffff)
    Column(Modifier.fillMaxSize().background(Color(0xFF0E0F11))) {
        TopoApp(nomeExibido, onVoltar)
        LazyColumn(Modifier.weight(1f)) {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    AvatarMural(mundoId, perfil, 82, anel = posts.any { it.novo })
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceAround) {
                        NumeroPerfil("${posts.size}", "posts")
                        NumeroPerfil(numeroCurto(if (ehVoce) 120 + semente % 400 else perfil?.seguidores ?: 0), "seguidores")
                        NumeroPerfil(numeroCurto(90 + semente % 700), "seguindo")
                    }
                }
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (ehVoce) "Você" else perfil?.nome.orEmpty(), color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    perfil?.bio?.takeIf { it.isNotBlank() }?.let { Text(it, color = Color(0xFFE4E5E8), fontSize = 13.5.sp, lineHeight = 19.sp) }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (ehVoce) {
                        BotaoPerfilMural("Novo post", Modifier.weight(1f), destaque = true, onClick = onNovo)
                    } else {
                        val segue = perfil?.voceSegue == true
                        BotaoPerfilMural(if (segue) "Seguindo" else "Seguir", Modifier.weight(1f), destaque = !segue) {
                            MundoRepository.seguirNoMural(mundoId, usuario)
                        }
                        val contato = perfil?.pessoa?.takeIf { it.isNotBlank() }?.let { p -> contatos.firstOrNull { it.substringBefore(' ').equals(p.substringBefore(' '), ignoreCase = true) } }
                        if (contato != null) BotaoPerfilMural("Mensagem", Modifier.weight(1f)) { onMensagem(contato) }
                    }
                }
                val pessoa = perfil?.pessoa?.takeIf { it.isNotBlank() && !ehVoce }
                if (pessoa != null) {
                    val rel = remember(pessoa) { MundoRepository.perfil(mundoId, pessoa).relacao }
                    Row(
                        Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF17181B)).border(1.dp, Color(0xFF24262B), RoundedCornerShape(12.dp)).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = LaranjaMural, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "$pessoa está na sua história" + (rel?.let { " · relação $it" } ?: ""),
                            color = Color(0xFFC9CBD0), fontSize = 12.5.sp,
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1A1B1E)))
            }
            if (posts.isEmpty()) {
                item { Text("Nenhum post ainda.", color = OrbitTokens.textLowN, fontSize = 14.sp, modifier = Modifier.fillMaxWidth().padding(36.dp), textAlign = TextAlign.Center) }
            }
            items(posts.chunked(3)) { linha ->
                Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    linha.forEach { p ->
                        Box(Modifier.weight(1f).aspectRatio(1f).orbitPressable(onClick = { onPost(p.id) })) { MiniaturaPost(p) }
                    }
                    repeat(3 - linha.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun NumeroPerfil(valor: String, rotulo: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(valor, color = OrbitTokens.textHiN, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(rotulo, color = OrbitTokens.textLowN, fontSize = 12.sp)
    }
}

@Composable
private fun BotaoPerfilMural(texto: String, modifier: Modifier, destaque: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.height(36.dp).clip(RoundedCornerShape(10.dp)).background(if (destaque) RosaMural else CampoCel).orbitPressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(texto, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun MiniaturaPost(p: MundoRepository.PostMural) {
    val imagem = imagemDoArquivo(p.arquivo)
    val h = ((p.foto.hashCode() % 360) + 360) % 360
    Box(
        Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color.hsv(h.toFloat(), 0.30f, 0.36f), Color.hsv(((h + 40) % 360).toFloat(), 0.35f, 0.14f)))),
        contentAlignment = Alignment.Center,
    ) {
        if (imagem != null) {
            Image(imagem, contentDescription = p.foto, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(
                p.foto.ifBlank { p.legenda }, color = Color.White.copy(alpha = 0.85f), fontSize = 10.5.sp, lineHeight = 14.sp,
                textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(8.dp),
            )
        }
    }
}

@Composable
private fun AppPostMural(mundoId: String, postId: String, contatos: List<String>, onVoltar: () -> Unit, onPerfil: (String) -> Unit) {
    val murais by MundoRepository.murais.collectAsState()
    val mural = murais[mundoId] ?: MundoRepository.Mural()
    val p = mural.posts.firstOrNull { it.id == postId }
    var texto by remember { mutableStateOf("") }
    var mostrando by remember { mutableStateOf(false) }
    if (mostrando && p != null) {
        EscolherPessoa(mundoId, contatos, "Mostrar pra quem?", onFechar = { mostrando = false }) { pessoa ->
            mostrando = false
            MundoRepository.mostrarPost(mundoId, p.id, pessoa)
        }
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF0E0F11))) {
        TopoApp("Post", onVoltar)
        if (p == null) {
            Text("Esse post não existe mais.", color = OrbitTokens.textLowN, modifier = Modifier.padding(24.dp))
            return@Column
        }
        LazyColumn(Modifier.weight(1f)) {
            item { CartaoPost(mundoId, p, mural.perfis, onPerfil = onPerfil, onComentarios = null, todosComentarios = true) }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FiltroCel("Guardar pista", false) {
                        val autor = if (p.autor == MundoRepository.VOCE_MURAL) "você" else "@" + p.autor
                        MundoRepository.guardarPista(
                            mundoId,
                            "$autor postou: «${p.legenda.take(200)}»" + (if (p.foto.isNotBlank()) " [foto: ${p.foto.take(140)}]" else "") +
                                (if (p.local.isNotBlank()) " em ${p.local}" else ""),
                            "Mural",
                        )
                    }
                    FiltroCel("Mostrar pra alguém", false) { mostrando = true }
                }
            }
            item { Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1A1B1E))) }
            if (p.comentarios.isEmpty()) {
                item { Text("Nenhum comentário ainda.", color = OrbitTokens.textLowN, fontSize = 13.5.sp, modifier = Modifier.padding(20.dp)) }
            }
            items(p.comentarios, key = { it.id }) { c ->
                val perfil = if (c.autor == MundoRepository.VOCE_MURAL) MundoRepository.perfilMural(mundoId, c.autor) else mural.perfis.firstOrNull { it.usuario == c.autor }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp)) {
                    Box(Modifier.orbitPressable(onClick = { onPerfil(c.autor) })) { AvatarMural(mundoId, perfil, 32) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            androidx.compose.ui.text.buildAnnotatedString {
                                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.SemiBold)); append(nomeNoMural(mundoId, c.autor)); pop()
                                append("  "); append(c.texto)
                            },
                            color = Color(0xFFE4E5E8), fontSize = 14.sp, lineHeight = 20.sp,
                        )
                        horaCurtaOuVazia(c.hora).takeIf { it.isNotBlank() }?.let { Text(it, color = OrbitTokens.textLowN, fontSize = 12.sp) }
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(Color(0xFF0E0F11)).padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceAround) {
                listOf("❤️", "🙌", "🔥", "👏", "😢", "😍", "😮", "😂").forEach { e ->
                    Text(e, fontSize = 22.sp, modifier = Modifier.orbitPressable(onClick = { texto += e }))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarMural(mundoId, MundoRepository.perfilMural(mundoId, MundoRepository.VOCE_MURAL), 32)
                Spacer(Modifier.width(10.dp))
                Row(
                    Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(21.dp)).border(1.dp, Color(0xFF2A2C31), RoundedCornerShape(21.dp))
                        .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
                        if (texto.isEmpty()) Text("Comente como você…", color = OrbitTokens.textLowN, fontSize = 14.sp)
                        BasicTextField(
                            value = texto, onValueChange = { texto = it },
                            textStyle = TextStyle(color = OrbitTokens.textHiN, fontSize = 14.sp),
                            cursorBrush = SolidColor(RosaMural), modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (texto.isNotBlank()) {
                        TextButton(onClick = { MundoRepository.comentarNoMural(mundoId, p.id, texto); texto = "" }) {
                            Text("Publicar", color = RosaMural, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppNovoPost(
    mundoId: String,
    celular: MundoRepository.Celular,
    contatos: List<String>,
    fotoInicial: String?,
    onVoltar: () -> Unit,
    onPostado: () -> Unit,
) {
    var fotoId by remember { mutableStateOf(fotoInicial ?: celular.fotos.lastOrNull()?.id) }
    var legenda by remember { mutableStateOf("") }
    var marcados by remember { mutableStateOf(emptySet<String>()) }
    val foto = celular.fotos.firstOrNull { it.id == fotoId }
    val pode = foto != null || legenda.isNotBlank()
    Column(Modifier.fillMaxSize().background(Color(0xFF0E0F11))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onVoltar) { Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = OrbitTokens.textHiN) }
            Text("Novo post", color = OrbitTokens.textHiN, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            TextButton(enabled = pode, onClick = {
                MundoRepository.postarNoMural(mundoId, foto?.id, legenda, marcados.toList())
                onPostado()
            }) { Text("Postar", color = if (pode) RosaMural else OrbitTokens.textLowN, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(16.dp)) {
                if (foto != null) {
                    Box(Modifier.width(96.dp).height(120.dp)) { MiniFoto(foto, canto = 10) }
                    Spacer(Modifier.width(12.dp))
                }
                Box(Modifier.weight(1f).heightIn(min = 100.dp)) {
                    if (legenda.isEmpty()) Text("Escreva uma legenda…", color = OrbitTokens.textLowN, fontSize = 15.sp)
                    BasicTextField(
                        value = legenda, onValueChange = { legenda = it.take(500) },
                        textStyle = TextStyle(color = OrbitTokens.textHiN, fontSize = 15.sp, lineHeight = 21.sp),
                        cursorBrush = SolidColor(RosaMural), modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (contatos.isNotEmpty()) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1A1B1E)))
                Text("MARCAR PESSOAS", color = OrbitTokens.textLowN, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    contatos.forEach { c ->
                        val on = c in marcados
                        Box(
                            Modifier.clip(RoundedCornerShape(99.dp)).background(if (on) RosaMural.copy(alpha = 0.22f) else CampoCel)
                                .border(1.dp, if (on) RosaMural else Color.Transparent, RoundedCornerShape(99.dp))
                                .orbitPressable(onClick = { marcados = if (on) marcados - c else marcados + c })
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) { Text(c, color = if (on) Color.White else Color(0xFFC9CBD0), fontSize = 13.sp) }
                    }
                }
            }
            Text("DA SUA GALERIA", color = OrbitTokens.textLowN, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 16.dp, top = 22.dp, bottom = 8.dp))
            if (celular.fotos.isEmpty()) {
                Text("Sem fotos ainda. Tire uma pela Câmera, ou poste só texto.", color = OrbitTokens.textLowN, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp))
            }
            Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                celular.fotos.asReversed().take(24).chunked(4).forEach { linha ->
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        linha.forEach { f ->
                            val sel = f.id == fotoId
                            Box(
                                Modifier.weight(1f).aspectRatio(1f)
                                    .then(if (sel) Modifier.border(2.5.dp, RosaMural) else Modifier)
                                    .orbitPressable(onClick = { fotoId = if (sel) null else f.id }),
                            ) { MiniFoto(f, canto = 0) }
                        }
                        repeat(4 - linha.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Text(
                "Quem te segue na história vai ver. Curtidas e comentários chegam aos poucos, e o narrador fica sabendo do post.",
                color = Color(0xFFC9CBD0), fontSize = 12.5.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF17181B)).padding(14.dp),
            )
        }
    }
}

// ───────────── Por perto, busca, pistas e grupos ─────────────

private val AzulPerto = Color(0xFF6CC3E0)

@Composable
private fun AppPorPerto(mundoId: String, estado: MundoRepository.Estado, podeJogar: Boolean, onVoltar: () -> Unit, onIr: (String) -> Unit) {
    val cidade by Cidade.dados.collectAsState()
    val andando by MundoRepository.cidadeAndando.collectAsState()
    val bairro = remember(cidade, estado.local) { Cidade.bairroDe(mundoId, estado.local) }
    val gerando = "$mundoId|bairro" in andando
    LaunchedEffect(estado.local) { if (bairro == null) MundoRepository.explorarRegiao(mundoId) }
    val minuto = MundoRepository.minutos(estado.hora)
    var tipo by remember { mutableStateOf<String?>(null) }
    var aberto by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        CabecalhoApp("Por perto", onVoltar, sub = bairro?.nome ?: estado.local.ifBlank { null })
        val lugares = bairro?.lugares.orEmpty()
        val tipos = lugares.map { it.tipo.lowercase() }.filter { it.isNotBlank() }.distinct().take(8)
        if (tipos.size > 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FiltroCel("Tudo", tipo == null) { tipo = null }
                tipos.forEach { t -> FiltroCel(t.replaceFirstChar { it.uppercase() }, tipo == t) { tipo = t } }
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
            if (bairro == null) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (gerando) CircularProgressIndicator(color = AzulPerto, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            when {
                                estado.local.isBlank() -> "O celular ainda não sabe onde você está."
                                gerando -> "Procurando o que tem em volta…"
                                else -> "Não deu pra carregar agora."
                            },
                            color = OrbitTokens.textMidN, fontSize = 14.sp, textAlign = TextAlign.Center,
                        )
                        if (!gerando && estado.local.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            FiltroCel("Tentar de novo", true) { MundoRepository.explorarRegiao(mundoId) }
                        }
                    }
                }
            }
            items(lugares.filter { tipo == null || it.tipo.lowercase() == tipo }.sortedBy { it.minutos }, key = { it.id }) { l ->
                val abertoAgora = Cidade.aberto(l, minuto)
                val expandido = aberto == l.id
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(OrbitTokens.graphiteSurf)
                        .orbitPressable(onClick = { aberto = if (expandido) null else l.id })
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(l.nome, color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = AmareloNotas, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("%.1f".format(l.nota), color = OrbitTokens.textMidN, fontSize = 13.sp)
                    }
                    Text(
                        listOf(l.tipo.replaceFirstChar { it.uppercase() }, Cidade.cifroes(l.preco), "${l.minutos} min a pé").filter { it.isNotBlank() }.joinToString(" · "),
                        color = OrbitTokens.textLowN, fontSize = 12.5.sp,
                    )
                    Text(
                        when (abertoAgora) {
                            true -> "Aberto · " + Cidade.horario(l)
                            false -> "Fechado · " + Cidade.horario(l)
                            null -> Cidade.horario(l)
                        },
                        color = when (abertoAgora) { false -> Coral; true -> VerdeMsg; null -> OrbitTokens.textLowN },
                        fontSize = 12.5.sp,
                    )
                    if (expandido) {
                        if (l.descricao.isNotBlank()) Text(l.descricao, color = OrbitTokens.textMidN, fontSize = 13.sp, lineHeight = 18.sp)
                        if (l.endereco.isNotBlank()) Text(l.endereco, color = OrbitTokens.textLowN, fontSize = 12.sp)
                        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (podeJogar) {
                                Row(
                                    Modifier.clip(RoundedCornerShape(99.dp)).background(AzulPerto)
                                        .orbitPressable(onClick = { onIr(l.nome + if (l.endereco.isNotBlank()) " (${l.endereco})" else "") })
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.DirectionsWalk, contentDescription = null, tint = TintaEscura, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Ir", color = TintaEscura, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            FiltroCel("Guardar pista", false) {
                                MundoRepository.guardarPista(mundoId, "${l.nome} (${l.tipo}), ${l.endereco}; ${Cidade.horario(l)}. ${l.descricao}", "Por perto")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppBusca(mundoId: String, onVoltar: () -> Unit, onPerfil: (String) -> Unit) {
    val cidade by Cidade.dados.collectAsState()
    val andando by MundoRepository.cidadeAndando.collectAsState()
    val buscas = cidade[mundoId]?.buscas.orEmpty()
    var texto by remember { mutableStateOf("") }
    var termo by remember { mutableStateOf<String?>(null) }
    val atual = termo?.let { t -> buscas.firstOrNull { it.termo.equals(t, ignoreCase = true) } }
    val gerando = "$mundoId|busca" in andando
    fun pesquisar(t: String) {
        val x = t.trim()
        if (x.isBlank()) return
        termo = x
        texto = x
        MundoRepository.buscar(mundoId, x)
    }
    Column(Modifier.fillMaxSize()) {
        CabecalhoApp("Busca", onVoltar)
        Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { CampoBusca(texto, { texto = it }, "Pessoa, lugar, empresa…") }
            FiltroCel("Buscar", texto.isNotBlank()) { pesquisar(texto) }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
            if (termo == null) {
                if (buscas.isEmpty()) {
                    item {
                        Text(
                            "O que você pesquisar aqui fica salvo, e pesquisar de novo mostra o mesmo.",
                            color = OrbitTokens.textMidN, fontSize = 13.sp, modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                } else {
                    item { TituloSecao("Pesquisas recentes") }
                    items(buscas.asReversed().take(15), key = { "b" + it.termo }) { b ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).orbitPressable(onClick = { termo = b.termo; texto = b.termo }).padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = OrbitTokens.textLowN, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(b.termo, color = OrbitTokens.textHiN, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else if (atual == null) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (gerando) CircularProgressIndicator(color = Perola, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(if (gerando) "Pesquisando…" else "Não deu pra pesquisar agora.", color = OrbitTokens.textMidN, fontSize = 13.sp)
                        if (!gerando) {
                            Spacer(Modifier.height(8.dp))
                            FiltroCel("Tentar de novo", true) { pesquisar(termo.orEmpty()) }
                        }
                    }
                }
            } else {
                items(atual.resultados, key = { "r" + it.titulo }) { r ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(r.fonte, color = OrbitTokens.textLowN, fontSize = 12.sp)
                        Text(r.titulo, color = Color(0xFF9DB4FF), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(r.trecho, color = OrbitTokens.textMidN, fontSize = 13.sp, lineHeight = 18.sp)
                        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FiltroCel("Guardar pista", false) {
                                MundoRepository.guardarPista(mundoId, "${r.titulo}: ${r.trecho}", "busca por «${atual.termo}» (${r.fonte})")
                            }
                            if (r.perfil.isNotBlank()) FiltroCel("Abrir perfil", false) { onPerfil(r.perfil) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppPistas(mundoId: String, onVoltar: () -> Unit) {
    val cidade by Cidade.dados.collectAsState()
    val pistas = cidade[mundoId]?.pistas.orEmpty()
    Column(Modifier.fillMaxSize()) {
        CabecalhoApp("Pistas", onVoltar, sub = if (pistas.isEmpty()) null else "${pistas.size} guardada${if (pistas.size == 1) "" else "s"}")
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
            if (pistas.isEmpty()) {
                item {
                    Text(
                        "Guarde aqui o que achar no Mural, nas mensagens, na Busca ou no Por perto. O narrador passa a saber que você sabe.",
                        color = OrbitTokens.textMidN, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            }
            items(pistas.asReversed(), key = { it.id }) { p ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(14.dp)).background(OrbitTokens.graphiteSurf).padding(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, tint = AmareloNotas, modifier = Modifier.padding(top = 2.dp).size(16.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(p.texto, color = OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 19.sp)
                        Text(listOf(p.origem, horaCurtaOuVazia(p.hora)).filter { it.isNotBlank() }.joinToString(" · "), color = OrbitTokens.textLowN, fontSize = 12.sp)
                    }
                    IconButton(onClick = { Cidade.apagarPista(mundoId, p.id) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Apagar pista", tint = OrbitTokens.textLowN, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

/** Escolher alguém: quem está do lado e os contatos. */
@Composable
private fun EscolherPessoa(mundoId: String, contatos: List<String>, titulo: String, onFechar: () -> Unit, onEscolher: (String) -> Unit) {
    val estados by MundoRepository.estados.collectAsState()
    val presentes = estados[mundoId]?.presentes.orEmpty()
    val gente = (presentes + contatos).distinctBy { it.substringBefore(' ').lowercase() }.filter { MundoRepository.nomeDeContatoValido(it) }
    AlertDialog(
        onDismissRequest = onFechar,
        containerColor = OrbitTokens.graphiteRaised,
        title = { Text(titulo, color = OrbitTokens.textHiN) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (gente.isEmpty()) Text("Ninguém por perto nem nos contatos.", color = OrbitTokens.textMidN, fontSize = 14.sp)
                gente.forEach { n ->
                    val perto = MundoRepository.pertoDeVoce(mundoId, n)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).orbitPressable(onClick = { onEscolher(n) }).padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AvatarContato(n, 34)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(n, color = OrbitTokens.textHiN, fontSize = 15.sp)
                            Text(if (perto) "Do seu lado: mostra na tela" else "Longe: vai por mensagem", color = OrbitTokens.textLowN, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onFechar) { Text("Fechar", color = Perola) } },
    )
}

@Composable
private fun AppNovoGrupo(contatos: List<String>, onVoltar: () -> Unit, onCriar: (String, List<String>) -> Unit) {
    var nome by remember { mutableStateOf("") }
    var marcados by remember { mutableStateOf(setOf<String>()) }
    val validos = contatos.filter { MundoRepository.nomeDeContatoValido(it) }
    Column(Modifier.fillMaxSize()) {
        CabecalhoApp("Novo grupo", onVoltar)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.height(8.dp))
            CampoLinha("Nome do grupo", nome) { nome = it }
            TituloSecao("Quem entra")
            if (validos.isEmpty()) Text("Você ainda não tem contatos.", color = OrbitTokens.textMidN, fontSize = 13.sp)
            validos.forEach { n ->
                val sim = n in marcados
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).orbitPressable(onClick = { marcados = if (sim) marcados - n else marcados + n }).padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarContato(n, 38)
                    Spacer(Modifier.width(12.dp))
                    Text(n, color = OrbitTokens.textHiN, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(if (sim) VerdeMsg else Color.Transparent)
                            .border(1.5.dp, if (sim) VerdeMsg else OrbitTokens.textLowN, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { if (sim) Icon(Icons.Rounded.Done, contentDescription = null, tint = TintaEscura, modifier = Modifier.size(14.dp)) }
                }
            }
        }
        val pode = nome.isNotBlank() && marcados.isNotEmpty()
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            FiltroCel(if (pode) "Criar grupo" else "Dê um nome e escolha quem entra", pode) { if (pode) onCriar(nome, marcados.toList()) }
        }
    }
}

/** Ícone e rótulo do anexo de um grupo. */
private fun iconeDoAnexo(tipo: String): ImageVector = when (tipo.lowercase()) {
    "pdf" -> Icons.Rounded.PictureAsPdf
    "link" -> Icons.Rounded.Link
    "foto", "print", "imagem" -> Icons.Rounded.Image
    "audio", "áudio" -> Icons.Rounded.Mic
    else -> Icons.Rounded.Description
}

private fun rotuloDoAnexo(tipo: String, nome: String): String {
    val semente = (nome.hashCode() and 0x7fffffff)
    return when (tipo.lowercase()) {
        "pdf" -> "PDF · ${2 + semente % 18} páginas"
        "link" -> nome.substringAfter("://").substringBefore('/').ifBlank { "Link" }
        "foto", "print", "imagem" -> "Foto"
        "audio", "áudio" -> "Áudio · 0:${(10 + semente % 49).toString().padStart(2, '0')}"
        else -> nome.substringAfterLast('.', "").uppercase().ifBlank { "Documento" } + " · ${(40 + semente % 900)} KB"
    }
}

private val FundoPapo = Color(0xFF0D1311)

/** Papel de parede das conversas: fundo escuro com desenhinhos bem apagados, como os apps de mensagem. */
private fun Modifier.fundoPapo() = this.drawBehind {
    drawRect(FundoPapo)
    val passo = 46.dp.toPx()
    val tinta = Color.White.copy(alpha = 0.035f)
    var y = 0f
    var linha = 0
    while (y < size.height + passo) {
        var x = if (linha % 2 == 0) 0f else passo / 2
        var i = linha
        while (x < size.width + passo) {
            when (i % 4) {
                0 -> drawCircle(tinta, radius = 5.dp.toPx(), center = Offset(x, y), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()))
                1 -> drawRoundRect(tinta, topLeft = Offset(x - 5.dp.toPx(), y - 4.dp.toPx()), size = androidx.compose.ui.geometry.Size(10.dp.toPx(), 8.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()))
                2 -> drawLine(tinta, Offset(x - 5.dp.toPx(), y + 3.dp.toPx()), Offset(x + 5.dp.toPx(), y - 3.dp.toPx()), strokeWidth = 1.2.dp.toPx())
                else -> drawCircle(tinta, radius = 1.6.dp.toPx(), center = Offset(x, y))
            }
            x += passo
            i++
        }
        y += passo * 0.8f
        linha++
    }
}
private val BolhaDeles = Color(0xFF1C2226)

@Composable
private fun AppGrupo(
    mundoId: String,
    grupoId: String,
    onVoltar: () -> Unit,
    onInfo: () -> Unit = {},
    onMensagem: (String) -> Unit = {},
    onPerfil: (String) -> Unit = {},
) {
    val cidade by Cidade.dados.collectAsState()
    val andando by MundoRepository.cidadeAndando.collectAsState()
    val g = cidade[mundoId]?.grupos?.firstOrNull { it.id == grupoId }
    var texto by rememberSaveable(grupoId) { mutableStateOf("") }
    var apagar by remember { mutableStateOf(false) }
    var membro by remember { mutableStateOf<String?>(null) }
    var anexoAberto by remember { mutableStateOf<String?>(null) }
    val lista = rememberLazyListState()
    LaunchedEffect(grupoId) { MundoRepository.abrirGrupo(mundoId, grupoId) }
    LaunchedEffect(g?.msgs?.size) {
        Cidade.marcarLido(mundoId, grupoId)
        val n = g?.msgs?.size ?: 0
        if (n > 0) lista.animateScrollToItem(n - 1)
    }
    if (g == null) {
        Column(Modifier.fillMaxSize()) {
            TopoApp("Grupo", onVoltar)
            Text("Esse grupo não existe mais.", color = OrbitTokens.textLowN, modifier = Modifier.padding(24.dp))
        }
        return
    }
    val participantes = maxOf(g.total, g.membros.size + 1)
    if (apagar) {
        AlertDialog(
            onDismissRequest = { apagar = false },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Sair e apagar o grupo?", color = OrbitTokens.textHiN) },
            text = { Text("As mensagens do grupo somem do seu celular.", color = OrbitTokens.textMidN) },
            confirmButton = { TextButton(onClick = { apagar = false; Cidade.apagarGrupo(mundoId, grupoId); onVoltar() }) { Text("Sair do grupo", color = Coral) } },
            dismissButton = { TextButton(onClick = { apagar = false }) { Text("Cancelar", color = OrbitTokens.textMidN) } },
        )
    }
    membro?.let { n -> DialogoMembro(mundoId, n, g.nome, { membro = null }, { membro = null; onMensagem(it) }, { membro = null; onPerfil(it) }) }
    anexoAberto?.let { id ->
        val m = g.msgs.firstOrNull { it.id == id }
        LaunchedEffect(id) { MundoRepository.abrirAnexo(mundoId, grupoId, id) }
        if (m != null) {
            AlertDialog(
                onDismissRequest = { anexoAberto = null },
                containerColor = OrbitTokens.graphiteRaised,
                icon = { Icon(iconeDoAnexo(m.anexoTipo), contentDescription = null, tint = VerdeMsg) },
                title = { Text(m.anexoNome, color = OrbitTokens.textHiN, fontSize = 17.sp) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text("Enviado por ${m.autor} · ${horaCurtaOuVazia(m.hora)}", color = OrbitTokens.textLowN, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        if (m.anexoConteudo.isBlank()) {
                            if ("$mundoId|anexo|$id" in andando) CircularProgressIndicator(color = VerdeMsg, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            else Text("Não deu pra abrir agora.", color = OrbitTokens.textMidN, fontSize = 14.sp)
                        } else {
                            Text(m.anexoConteudo, color = OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 20.sp)
                        }
                    }
                },
                confirmButton = {
                    Row {
                        if (m.anexoConteudo.isNotBlank()) {
                            TextButton(onClick = {
                                MundoRepository.guardarPista(mundoId, "${m.anexoNome}: ${m.anexoConteudo.take(300)}", "grupo ${g.nome}")
                            }) { Text("Guardar pista", color = OrbitTokens.textMidN) }
                        }
                        TextButton(onClick = { anexoAberto = null }) { Text("Fechar", color = VerdeMsg) }
                    }
                },
            )
        }
    }
    Column(Modifier.fillMaxSize().fundoPapo()) {
        // Cabeçalho: foto do grupo, nome e participantes (ou quem está digitando).
        Row(
            Modifier.fillMaxWidth().background(BarraCel).padding(start = 4.dp, end = 6.dp, top = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = OrbitTokens.textHiN) }
            Row(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).orbitPressable(onClick = onInfo).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                AvatarGrupo(g.nome, 40)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(g.nome, color = OrbitTokens.textHiN, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val digitando = "$mundoId|grupo|$grupoId" in andando
                    Text(
                        if (digitando) "alguém está digitando…" else (listOf("Você") + g.membros.map { it.substringBefore(' ') }).joinToString(", ") +
                            if (participantes > g.membros.size + 1) " e mais ${participantes - g.membros.size - 1}" else "",
                        color = if (digitando) VerdeMsg else OrbitTokens.textLowN, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        LazyColumn(Modifier.weight(1f), state = lista, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            item {
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Você está no grupo «${g.nome}» · $participantes participantes",
                        color = OrbitTokens.textLowN, fontSize = 12.sp,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF17201C)).padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            itemsIndexed(g.msgs, key = { _, m -> m.id }) { i, m ->
                val minha = m.autor.isBlank()
                val diaAqui = MundoRepository.rotuloDoDia(mundoId, m.quando)
                val mudouDia = diaAqui != null && diaAqui != g.msgs.getOrNull(i - 1)?.let { MundoRepository.rotuloDoDia(mundoId, it.quando) }
                if (mudouDia) SeparadorCel(diaAqui.orEmpty())
                val mesmoAutor = !mudouDia && i > 0 && g.msgs[i - 1].autor == m.autor
                Row(
                    Modifier.fillMaxWidth().padding(top = if (mesmoAutor) 0.dp else 6.dp),
                    horizontalArrangement = if (minha) Arrangement.End else Arrangement.Start,
                    verticalAlignment = Alignment.Top,
                ) {
                    if (!minha) {
                        if (!mesmoAutor) Box(Modifier.clip(CircleShape).orbitPressable(onClick = { membro = m.autor })) { AvatarContato(m.autor, 28) } else Spacer(Modifier.width(28.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    val forma = if (minha) RoundedCornerShape(topStart = 16.dp, topEnd = if (mesmoAutor) 16.dp else 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
                    else RoundedCornerShape(topStart = if (mesmoAutor) 16.dp else 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
                    Column(
                        Modifier.widthIn(max = 280.dp).clip(forma).background(if (minha) BolhaMinha else BolhaDeles).padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        if (!minha && !mesmoAutor) Text(m.autor, color = corDoNome(m.autor), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.orbitPressable(onClick = { membro = m.autor }))
                        if (m.anexoNome.isNotBlank()) {
                            Row(
                                Modifier.padding(vertical = 4.dp).widthIn(min = 200.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.22f))
                                    .orbitPressable(onClick = { anexoAberto = m.id }).padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(iconeDoAnexo(m.anexoTipo), contentDescription = null, tint = if (m.anexoTipo == "pdf") Color(0xFFE8968A) else VerdeMsg, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f, fill = false)) {
                                    Text(m.anexoNome, color = OrbitTokens.textHiN, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(rotuloDoAnexo(m.anexoTipo, m.anexoNome), color = OrbitTokens.textLowN, fontSize = 11.5.sp)
                                }
                            }
                        }
                        if (m.texto.isNotBlank()) Text(m.texto, color = OrbitTokens.textHiN, fontSize = 15.sp, lineHeight = 20.sp)
                        horaCurtaOuVazia(m.hora).takeIf { it.isNotBlank() }?.let {
                            Text(it, color = OrbitTokens.textLowN, fontSize = 10.5.sp, modifier = Modifier.align(Alignment.End))
                        }
                    }
                }
            }
        }
        LinhaEscrever(texto, { texto = it }, "Mensagem", habilitado = true, cor = VerdeMsg) {
            MundoRepository.falarNoGrupo(mundoId, grupoId, texto)
            texto = ""
        }
    }
}

/** Foto do grupo: cor e símbolo próprios, pelo assunto do nome (turma, família, trabalho…), pra reconhecer de longe. */
private fun simboloDoGrupo(nome: String): String {
    val n = nome.lowercase()
    return when {
        Regex("comput|turma|sala|facul|escola|aula|curso|class|20\\d\\d|semestre|prova").containsMatchIn(n) -> "🎓"
        Regex("fam[ií]lia|m[aã]e|pai|primos|tios|vov").containsMatchIn(n) -> "🏡"
        Regex("trabalho|equipe|empresa|loja|plant[aã]o|turno|escrit|time de").containsMatchIn(n) -> "💼"
        Regex("futebol|fut|pelada|treino|academia|gym|corrida").containsMatchIn(n) -> "⚽"
        Regex("jogo|game|gamer|rpg|lol|valorant").containsMatchIn(n) -> "🎮"
        Regex("festa|rol[eê]|balada|churras|niver|anivers").containsMatchIn(n) -> "🎉"
        Regex("condom|pr[eé]dio|vizinh|rua|bairro|rep[uú]blica|casa").containsMatchIn(n) -> "🏢"
        Regex("igreja|c[eé]lula|culto").containsMatchIn(n) -> "⛪"
        Regex("m[uú]sica|banda|ensaio").containsMatchIn(n) -> "🎸"
        Regex("investig|caso|pista|mist[eé]rio|detetive").containsMatchIn(n) -> "🔎"
        Regex("amig|galera|bonde|parceiros|fofoca|resenha").containsMatchIn(n) -> "💬"
        else -> ""
    }
}

@Composable
private fun AvatarGrupo(nome: String, tamanho: Int) {
    val base = CORES_AVATAR[(nome.lowercase().hashCode() and 0x7fffffff) % CORES_AVATAR.size]
    val simbolo = simboloDoGrupo(nome)
    Box(
        Modifier.size(tamanho.dp).clip(CircleShape).background(Brush.linearGradient(listOf(lerp(base, Color.White, 0.22f), lerp(base, Color.Black, 0.25f)))),
        contentAlignment = Alignment.Center,
    ) {
        if (simbolo.isNotBlank()) Text(simbolo, fontSize = (tamanho * 0.44f).sp)
        else Icon(Icons.Rounded.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size((tamanho * 0.5f).dp))
    }
}

/** Linha de grupo nas listas do Papo. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun LinhaGrupo(g: Cidade.Grupo, digitando: Boolean, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val ultima = g.msgs.lastOrNull()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .then(if (onLongClick != null) Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick) else Modifier.orbitPressable(onClick = onClick))
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarGrupo(g.nome, 54)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(g.nome, color = OrbitTokens.textHiN, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                ultima?.hora?.let { horaCurtaOuVazia(it) }?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = if (g.naoLidas > 0) VerdeMsg else OrbitTokens.textLowN, fontSize = 12.sp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        digitando -> "alguém está digitando…"
                        ultima != null -> (if (ultima.autor.isBlank()) "Você" else ultima.autor.substringBefore(' ')) + ": " +
                            ultima.texto.ifBlank { "📎 " + ultima.anexoNome }
                        else -> g.membros.joinToString(", ") { it.substringBefore(' ') }.ifBlank { "Grupo" }
                    },
                    color = if (digitando) VerdeMsg else if (g.naoLidas > 0) OrbitTokens.textHiN else OrbitTokens.textLowN,
                    fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                if (g.naoLidas > 0) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.height(22.dp).widthIn(min = 22.dp).clip(CircleShape).background(VerdeMsg).padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(if (g.naoLidas > 99) "99+" else "${g.naoLidas}", color = Color(0xFF0C1A12), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

/** Toque numa pessoa do grupo: quem é, a bio, e o atalho pra mandar mensagem direto. */
@Composable
private fun DialogoMembro(mundoId: String, nome: String, grupo: String, onFechar: () -> Unit, onMensagem: (String) -> Unit, onPerfil: (String) -> Unit) {
    val p = remember(mundoId, nome) { MundoRepository.perfil(mundoId, nome) }
    AlertDialog(
        onDismissRequest = onFechar,
        containerColor = OrbitTokens.graphiteRaised,
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                AvatarContato(nome, 84)
                Spacer(Modifier.height(10.dp))
                Text(nome, color = OrbitTokens.textHiN, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text("Do grupo $grupo", color = OrbitTokens.textLowN, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CampoCel).padding(12.dp)) {
                    Text("RECADO", color = OrbitTokens.textLowN, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                    Text(p.sobre.ifBlank { "Disponível" }.take(220), color = OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 19.sp)
                    if (p.comoEsta.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Com você: " + p.comoEsta.take(140), color = OrbitTokens.textMidN, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FiltroCel("Mensagem", true) { onMensagem(nome) }
                    FiltroCel("Ver perfil", false) { onPerfil(nome) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onFechar) { Text("Fechar", color = OrbitTokens.textMidN) } },
    )
}

/** Dados do grupo em tela cheia: foto, descrição, arquivos, participantes com recado e sair. */
@Composable
private fun AppInfoGrupo(
    mundoId: String,
    grupoId: String,
    contatos: List<String>,
    onVoltar: () -> Unit,
    onMensagem: (String) -> Unit,
    onPerfil: (String) -> Unit,
    onSaiu: () -> Unit,
) {
    val cidade by Cidade.dados.collectAsState()
    val g = cidade[mundoId]?.grupos?.firstOrNull { it.id == grupoId }
    var membro by remember { mutableStateOf<String?>(null) }
    var sair by remember { mutableStateOf(false) }
    var editar by remember { mutableStateOf(false) }
    var anexoAberto by remember { mutableStateOf<String?>(null) }
    var adicionar by remember { mutableStateOf(false) }
    if (g == null) { LaunchedEffect(Unit) { onSaiu() }; return }
    val participantes = maxOf(g.total, g.membros.size + 1)
    membro?.let { n -> DialogoMembro(mundoId, n, g.nome, { membro = null }, { membro = null; onMensagem(it) }, { membro = null; onPerfil(it) }) }
    if (sair) {
        AlertDialog(
            onDismissRequest = { sair = false },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Sair de «${g.nome}»?", color = OrbitTokens.textHiN) },
            text = { Text("O grupo e as mensagens somem do seu celular.", color = OrbitTokens.textMidN) },
            confirmButton = { TextButton(onClick = { sair = false; Cidade.apagarGrupo(mundoId, grupoId); onSaiu() }) { Text("Sair do grupo", color = Coral) } },
            dismissButton = { TextButton(onClick = { sair = false }) { Text("Cancelar", color = OrbitTokens.textMidN) } },
        )
    }
    if (editar) {
        var t by remember { mutableStateOf(g.sobre) }
        AlertDialog(
            onDismissRequest = { editar = false },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Descrição do grupo", color = OrbitTokens.textHiN) },
            text = { CampoLinha("Sobre o que é o grupo", t) { t = it } },
            confirmButton = { TextButton(onClick = { editar = false; Cidade.mexerGrupo(mundoId, grupoId) { it.copy(sobre = t.trim().take(200)) } }) { Text("Salvar", color = VerdeMsg) } },
            dismissButton = { TextButton(onClick = { editar = false }) { Text("Cancelar", color = OrbitTokens.textMidN) } },
        )
    }
    if (adicionar) {
        EscolherPessoa(mundoId, contatos.filter { c -> g.membros.none { it.equals(c, ignoreCase = true) } }, "Adicionar ao grupo", { adicionar = false }) { n ->
            adicionar = false
            Cidade.mexerGrupo(mundoId, grupoId) { it.copy(membros = (it.membros + n).distinct(), total = if (it.total > 0) it.total + 1 else 0) }
        }
    }
    anexoAberto?.let { id ->
        val m = g.msgs.firstOrNull { it.id == id }
        LaunchedEffect(id) { MundoRepository.abrirAnexo(mundoId, grupoId, id) }
        if (m != null) {
            AlertDialog(
                onDismissRequest = { anexoAberto = null },
                containerColor = OrbitTokens.graphiteRaised,
                icon = { Icon(iconeDoAnexo(m.anexoTipo), contentDescription = null, tint = VerdeMsg) },
                title = { Text(m.anexoNome, color = OrbitTokens.textHiN, fontSize = 17.sp) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text("Enviado por ${m.autor}", color = OrbitTokens.textLowN, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        Text(m.anexoConteudo.ifBlank { "Abrindo…" }, color = OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                },
                confirmButton = { TextButton(onClick = { anexoAberto = null }) { Text("Fechar", color = VerdeMsg) } },
            )
        }
    }
    Column(Modifier.fillMaxSize().background(FundoPapo)) {
        TopoApp("Dados do grupo", onVoltar)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "topo") {
                Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    AvatarGrupo(g.nome, 104)
                    Spacer(Modifier.height(12.dp))
                    Text(g.nome, color = OrbitTokens.textHiN, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 24.dp))
                    Text("Grupo · $participantes participantes", color = OrbitTokens.textLowN, fontSize = 13.sp)
                }
            }
            item(key = "sobre") {
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BarraCel)
                        .orbitPressable(onClick = { editar = true }).padding(14.dp),
                ) {
                    Text(g.sobre.ifBlank { "Adicionar descrição do grupo" }, color = if (g.sobre.isBlank()) VerdeMsg else OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 19.sp)
                    val desde = g.msgs.firstOrNull()?.hora?.let { horaCurtaOuVazia(it) }.orEmpty()
                    if (desde.isNotBlank()) Text("Você entrou às $desde", color = OrbitTokens.textLowN, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            val anexos = g.msgs.filter { it.anexoNome.isNotBlank() }
            if (anexos.isNotEmpty()) {
                item(key = "anexos") {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BarraCel).padding(vertical = 12.dp)) {
                        Text("Arquivos, links e docs · ${anexos.size}", color = OrbitTokens.textMidN, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp))
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            anexos.asReversed().take(12).forEach { m ->
                                Column(
                                    Modifier.width(112.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF232A2E)).orbitPressable(onClick = { anexoAberto = m.id }).padding(10.dp),
                                ) {
                                    Icon(iconeDoAnexo(m.anexoTipo), contentDescription = null, tint = if (m.anexoTipo == "pdf") Color(0xFFE8968A) else VerdeMsg, modifier = Modifier.size(24.dp))
                                    Spacer(Modifier.height(6.dp))
                                    Text(m.anexoNome, color = OrbitTokens.textHiN, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
                                }
                            }
                        }
                    }
                }
            }
            item(key = "gente-titulo") {
                Row(Modifier.padding(start = 30.dp, end = 30.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("$participantes participantes", color = OrbitTokens.textMidN, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text("Adicionar", color = VerdeMsg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(8.dp)).orbitPressable(onClick = { adicionar = true }).padding(6.dp))
                }
            }
            item(key = "voce") {
                Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(CampoCel), contentAlignment = Alignment.Center) {
                        Text("Eu", color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("Você", color = OrbitTokens.textHiN, fontSize = 16.sp, modifier = Modifier.weight(1f))
                }
            }
            items(g.membros, key = { "m$it" }) { n ->
                val bio = remember(mundoId, n) { MundoRepository.perfil(mundoId, n).sobre }
                val ativo = g.msgs.takeLast(30).count { it.autor.equals(n, ignoreCase = true) }
                val salvo = contatos.any { it.substringBefore(' ').equals(n.substringBefore(' '), ignoreCase = true) }
                Row(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).orbitPressable(onClick = { membro = n })
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarContato(n, 44)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(n, color = corDoNome(n), fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(bio.ifBlank { if (salvo) "Nos seus contatos" else "Disponível" }, color = OrbitTokens.textLowN, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (ativo >= 3) {
                        Text("ativo", color = VerdeMsg, fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
            val outros = participantes - g.membros.size - 1
            if (outros > 0) {
                item(key = "outros") {
                    Text(
                        "e mais $outros pessoas que ainda não apareceram na história",
                        color = OrbitTokens.textLowN, fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 30.dp, vertical = 8.dp),
                    )
                }
            }
            item(key = "sair") {
                Text(
                    "Sair do grupo",
                    color = Coral, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BarraCel)
                        .orbitPressable(onClick = { sair = true }).padding(14.dp),
                )
            }
        }
    }
}

// ───────────── Lojas ─────────────

private val LaranjaLojas = Color(0xFFF2A65A)

private fun prazo(min: Int): String = when {
    min < 90 -> "$min min"
    min < 60 * 24 -> "${(min + 30) / 60} h"
    else -> "${(min + 720) / 1440} dia" + if ((min + 720) / 1440 > 1) "s" else ""
}

@Composable
private fun EmojiQuadrado(emoji: String, semente: String, tamanho: Int, raio: Int = 14) {
    val base = CORES_AVATAR[(semente.lowercase().hashCode() and 0x7fffffff) % CORES_AVATAR.size]
    Box(
        Modifier.size(tamanho.dp).clip(RoundedCornerShape(raio.dp)).background(Brush.linearGradient(listOf(lerp(base, Color.White, 0.18f), lerp(base, Color.Black, 0.3f)))),
        contentAlignment = Alignment.Center,
    ) {
        if (emoji.isNotBlank()) Text(emoji, fontSize = (tamanho * 0.46f).sp)
        else Text(semente.trim().firstOrNull()?.uppercase() ?: "?", color = Color.White, fontSize = (tamanho * 0.4f).sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Foto de verdade do produto, se tiver; enquanto carrega (ou se a loja bloquear a foto) fica o emoji. */
@Composable
private fun FotoOuEmoji(imagem: String, emoji: String, semente: String, tamanho: Int, raio: Int = 14) {
    if (imagem.isBlank()) { EmojiQuadrado(emoji, semente, tamanho, raio); return }
    var ok by remember(imagem) { mutableStateOf(false) }
    Box(Modifier.size(tamanho.dp).clip(RoundedCornerShape(raio.dp))) {
        if (!ok) EmojiQuadrado(emoji, semente, tamanho, raio)
        AsyncImage(
            model = imagem, contentDescription = semente, contentScale = ContentScale.Fit,
            onSuccess = { ok = true }, onError = { ok = false },
            modifier = Modifier.matchParentSize().background(if (ok) Color.White else Color.Transparent).padding(if (ok) (tamanho / 16).dp else 0.dp),
        )
    }
}

@Composable
private fun Preco(p: Lojas.Produto, grande: Boolean = false) {
    val moeda = LocalMoeda.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(MundoRepository.emReais(p.centavos, moeda), color = OrbitTokens.textHiN, fontSize = if (grande) 18.sp else 15.sp, fontWeight = FontWeight.SemiBold)
        if (p.antes > p.centavos) {
            Spacer(Modifier.width(6.dp))
            Text(
                MundoRepository.emReais(p.antes, moeda), color = OrbitTokens.textLowN, fontSize = 12.sp,
                textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "-${100 - (p.centavos * 100 / p.antes)}%", color = TintaEscura, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(LaranjaLojas).padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun AppLojas(mundoId: String, onVoltar: () -> Unit, onLoja: (String) -> Unit, onPedidos: () -> Unit) {
    val todos by Lojas.dados.collectAsState()
    val d = todos[mundoId] ?: Lojas.Dados()
    val andando by MundoRepository.cidadeAndando.collectAsState()
    val carregando = "$mundoId|lojas" in andando
    var busca by remember { mutableStateOf("") }
    val moeda = LocalMoeda.current
    LaunchedEffect(mundoId) { MundoRepository.abrirLojas(mundoId) }
    val aCaminho = d.pedidos.filter { !it.entregue }
    val agora = MundoRepository.agoraNoJogo(mundoId)
    Column(Modifier.fillMaxSize().background(Color(0xFF111214))) {
        CabecalhoApp("Lojas", onVoltar, sub = if (carregando) "Abrindo lojas…" else null, corSub = LaranjaLojas) {
            Box {
                BotaoTopo(Icons.Rounded.LocalShipping, "Meus pedidos", LaranjaLojas, onPedidos)
                if (aCaminho.isNotEmpty()) {
                    Box(Modifier.align(Alignment.TopEnd).size(16.dp).clip(CircleShape).background(LaranjaLojas), contentAlignment = Alignment.Center) {
                        Text("${aCaminho.size}", color = TintaEscura, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        CampoBusca(busca, { busca = it }, "Buscar produto ou loja")
        val q = busca.trim()
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (q.isNotBlank()) {
                val achados = d.lojas.flatMap { l -> l.produtos.filter { it.nome.contains(q, true) || it.categoria.contains(q, true) || it.descricao.contains(q, true) }.map { l to it } }
                items(achados.take(30), key = { "a" + it.second.id }) { (l, p) ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).orbitPressable(onClick = { onLoja(l.id) }).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        FotoOuEmoji(p.imagem, p.emoji, p.nome, 50)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.nome, color = OrbitTokens.textHiN, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(l.nome, color = OrbitTokens.textLowN, fontSize = 12.sp)
                        }
                        Preco(p)
                    }
                }
                item(key = "procurar") {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CampoCel)
                            .orbitPressable(onClick = { if (!carregando) MundoRepository.procurarLojas(mundoId, q) }).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.TravelExplore, contentDescription = null, tint = LaranjaLojas, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(if (carregando) "Procurando lojas…" else "Procurar lojas que vendem «$q»", color = OrbitTokens.textHiN, fontSize = 14.sp)
                    }
                }
                return@LazyColumn
            }
            if (aCaminho.isNotEmpty()) {
                item(key = "caminho") {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CampoCel).orbitPressable(onClick = onPedidos).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = LaranjaLojas, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            val p = aCaminho.minByOrNull { it.chegaEm }!!
                            Text(if (aCaminho.size == 1) "Pedido a caminho" else "${aCaminho.size} pedidos a caminho", color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("${p.lojaNome} · chega em ${prazo((p.chegaEm - agora).toInt().coerceAtLeast(1))}", color = OrbitTokens.textMidN, fontSize = 13.sp)
                        }
                    }
                }
            }
            val ofertas = d.lojas.flatMap { l -> l.produtos.filter { it.antes > it.centavos && it.estoque > 0 }.map { l to it } }
            if (ofertas.isNotEmpty()) {
                item(key = "ofertas") {
                    Column {
                        Text("OFERTAS DO DIA", color = OrbitTokens.textLowN, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ofertas.take(10).forEach { (l, p) ->
                                Column(Modifier.width(140.dp).clip(RoundedCornerShape(16.dp)).background(CampoCel).orbitPressable(onClick = { onLoja(l.id) }).padding(10.dp)) {
                                    FotoOuEmoji(p.imagem, p.emoji, p.nome, 120, 12)
                                    Spacer(Modifier.height(8.dp))
                                    Text(p.nome, color = OrbitTokens.textHiN, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
                                    Text(MundoRepository.emReais(p.centavos, moeda), color = LaranjaLojas, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    Text(l.nome, color = OrbitTokens.textLowN, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
            if (d.lojas.isNotEmpty()) {
                item(key = "titulo-lojas") {
                    Text("LOJAS", color = OrbitTokens.textLowN, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 8.dp))
                }
            } else if (!carregando) {
                item(key = "vazio") {
                    Column(Modifier.padding(vertical = 12.dp)) {
                        Text("Nenhuma loja carregada.", color = OrbitTokens.textMidN, fontSize = 14.sp)
                        Spacer(Modifier.height(10.dp))
                        FiltroCel("Carregar lojas", true) { MundoRepository.procurarLojas(mundoId, "") }
                    }
                }
            } else {
                item(key = "carregando") {
                    Row(Modifier.padding(vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = LaranjaLojas, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Montando as lojas do seu mundo…", color = OrbitTokens.textMidN, fontSize = 14.sp)
                    }
                }
            }
            items(d.lojas.sortedByDescending { it.real }, key = { "l" + it.id }) { l ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).orbitPressable(onClick = { onLoja(l.id) }).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EmojiQuadrado(l.emoji, l.nome, 56, 16)
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text(l.nome, color = OrbitTokens.textHiN, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (l.real && l.endereco.isNotBlank()) "${l.tipo} · ${l.endereco}" else l.sobre.ifBlank { l.tipo },
                            color = OrbitTokens.textLowN, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "★ ${"%.1f".format(l.nota)} · ${prazo(l.entrega)} · " + if (l.frete == 0L) "frete grátis" else "frete ${MundoRepository.emReais(l.frete, moeda)}",
                            color = OrbitTokens.textMidN, fontSize = 12.sp,
                        )
                    }
                    if (l.produtos.any { it.antes > it.centavos }) {
                        Text("oferta", color = LaranjaLojas, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (d.lojas.isNotEmpty()) {
                item(key = "mais") {
                    Text(
                        if (carregando) "Procurando…" else "Ver mais lojas",
                        color = LaranjaLojas, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(10.dp))
                            .orbitPressable(onClick = { if (!carregando) MundoRepository.procurarLojas(mundoId, "", mais = true) }).padding(8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Contador(q: Int, max: Int, onMais: () -> Unit, onMenos: () -> Unit) {
    if (q == 0) {
        Text(
            if (max <= 0) "Esgotado" else "Adicionar",
            color = if (max <= 0) OrbitTokens.textLowN else TintaEscura, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(if (max <= 0) CampoCel else LaranjaLojas)
                .orbitPressable(onClick = { if (max > 0) onMais() }).padding(horizontal = 12.dp, vertical = 6.dp),
        )
    } else {
        Row(Modifier.clip(RoundedCornerShape(99.dp)).background(CampoCel), verticalAlignment = Alignment.CenterVertically) {
            Text("−", color = LaranjaLojas, fontSize = 18.sp, modifier = Modifier.orbitPressable(onClick = onMenos).padding(horizontal = 12.dp, vertical = 2.dp))
            Text("$q", color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("+", color = if (q < max) LaranjaLojas else OrbitTokens.textLowN, fontSize = 18.sp, modifier = Modifier.orbitPressable(onClick = { if (q < max) onMais() }).padding(horizontal = 12.dp, vertical = 2.dp))
        }
    }
}

@Composable
private fun AppLoja(mundoId: String, lojaId: String, celular: MundoRepository.Celular, onVoltar: () -> Unit, onPedidos: () -> Unit) {
    val todos by Lojas.dados.collectAsState()
    val d = todos[mundoId] ?: Lojas.Dados()
    val l = d.lojas.firstOrNull { it.id == lojaId }
    val andando by MundoRepository.cidadeAndando.collectAsState()
    val moeda = LocalMoeda.current
    var categoria by remember { mutableStateOf("") }
    var verProduto by remember { mutableStateOf<String?>(null) }
    var carrinho by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(lojaId) { MundoRepository.abrirLoja(mundoId, lojaId) }
    if (l == null) {
        Column(Modifier.fillMaxSize()) { TopoApp("Loja", onVoltar); Text("Essa loja não existe mais.", color = OrbitTokens.textLowN, modifier = Modifier.padding(24.dp)) }
        return
    }
    val noCarrinho = if (d.carrinhoLoja == l.id) d.carrinho else emptyMap()
    val itens = noCarrinho.values.sum()
    val subtotal = l.produtos.sumOf { (noCarrinho[it.id] ?: 0) * it.centavos }
    val conta = celular.contas.firstOrNull { it.nome != "Carteira" && !MundoRepository.ehLimite(it.nome) }
    verProduto?.let { id ->
        val p = l.produtos.firstOrNull { it.id == id }
        if (p != null) {
            AlertDialog(
                onDismissRequest = { verProduto = null },
                containerColor = OrbitTokens.graphiteRaised,
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        FotoOuEmoji(p.imagem, p.emoji, p.nome, 200, 18)
                        Spacer(Modifier.height(12.dp))
                        Text(p.nome, color = OrbitTokens.textHiN, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        if (p.categoria.isNotBlank()) Text(p.categoria, color = OrbitTokens.textLowN, fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        Preco(p, grande = true)
                        Spacer(Modifier.height(8.dp))
                        Text(p.descricao, color = OrbitTokens.textMidN, fontSize = 14.sp, lineHeight = 20.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(if (p.estoque <= 0) "Esgotado" else if (p.estoque <= 3) "Últimas ${p.estoque} unidades" else "Em estoque", color = if (p.estoque <= 3) LaranjaLojas else OrbitTokens.textLowN, fontSize = 12.sp)
                        if (p.link.isNotBlank()) {
                            val abrir = LocalUriHandler.current
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Ver na loja de verdade ↗", color = LaranjaLojas, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).orbitPressable(onClick = { runCatching { abrir.openUri(p.link) } }).padding(vertical = 4.dp),
                            )
                        }
                    }
                },
                confirmButton = {
                    Contador(noCarrinho[p.id] ?: 0, p.estoque, { Lojas.porNoCarrinho(mundoId, l.id, p.id, 1) }, { Lojas.porNoCarrinho(mundoId, l.id, p.id, -1) })
                },
                dismissButton = { TextButton(onClick = { verProduto = null }) { Text("Fechar", color = OrbitTokens.textMidN) } },
            )
        }
    }
    if (carrinho) {
        AlertDialog(
            onDismissRequest = { carrinho = false; erro = null },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Seu carrinho", color = OrbitTokens.textHiN) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    l.produtos.filter { (noCarrinho[it.id] ?: 0) > 0 }.forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FotoOuEmoji(p.imagem, p.emoji, p.nome, 36, 10)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.nome, color = OrbitTokens.textHiN, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(MundoRepository.emReais(p.centavos * (noCarrinho[p.id] ?: 0), moeda), color = OrbitTokens.textMidN, fontSize = 12.sp)
                            }
                            Contador(noCarrinho[p.id] ?: 0, p.estoque, { Lojas.porNoCarrinho(mundoId, l.id, p.id, 1) }, { Lojas.porNoCarrinho(mundoId, l.id, p.id, -1) })
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    LinhaValor("Subtotal", MundoRepository.emReais(subtotal, moeda))
                    LinhaValor("Entrega (${prazo(l.entrega)})", if (l.frete == 0L) "grátis" else MundoRepository.emReais(l.frete, moeda))
                    LinhaValor("Total", MundoRepository.emReais(subtotal + l.frete, moeda), forte = true)
                    Text(
                        conta?.let { "Paga com ${it.nome} · saldo ${MundoRepository.emReais(it.centavos, moeda)}" } ?: "Sem conta no banco ainda",
                        color = OrbitTokens.textLowN, fontSize = 12.sp,
                    )
                    erro?.let { Text(it, color = Coral, fontSize = 13.sp) }
                }
            },
            confirmButton = {
                TextButton(enabled = itens > 0, onClick = {
                    erro = MundoRepository.pagarCarrinho(mundoId)
                    if (erro == null) { carrinho = false; onPedidos() }
                }) { Text("Pagar ${MundoRepository.emReais(subtotal + l.frete, moeda)}", color = LaranjaLojas, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { carrinho = false; erro = null }) { Text("Continuar comprando", color = OrbitTokens.textMidN) } },
        )
    }
    val categorias = l.produtos.map { it.categoria }.filter { it.isNotBlank() }.distinct()
    Column(Modifier.fillMaxSize().background(Color(0xFF111214))) {
        TopoApp(l.nome, onVoltar)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "topo") {
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    EmojiQuadrado(l.emoji, l.nome, 64, 18)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(l.sobre.ifBlank { l.tipo }, color = OrbitTokens.textMidN, fontSize = 13.sp, lineHeight = 18.sp)
                        if (l.real && l.endereco.isNotBlank()) Text("📍 ${l.endereco}", color = OrbitTokens.textLowN, fontSize = 12.sp, lineHeight = 16.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "★ ${"%.1f".format(l.nota)} · chega em ${prazo(l.entrega)} · " + if (l.frete == 0L) "frete grátis" else "frete ${MundoRepository.emReais(l.frete, moeda)}",
                            color = OrbitTokens.textLowN, fontSize = 12.sp,
                        )
                    }
                }
                if ("$mundoId|loja|$lojaId" in andando) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                        CircularProgressIndicator(color = LaranjaLojas, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                l.produtos.isNotEmpty() -> "Chegaram produtos novos, atualizando…"
                                l.real -> "Buscando os produtos de verdade dessa loja…"
                                else -> "Montando o catálogo…"
                            },
                            color = LaranjaLojas, fontSize = 12.sp,
                        )
                    }
                }
            }
            if (l.produtos.isEmpty() && "$mundoId|loja|$lojaId" !in andando) {
                item(key = "sem-catalogo") {
                    Column(Modifier.padding(vertical = 12.dp)) {
                        Text("O catálogo ainda não abriu.", color = OrbitTokens.textMidN, fontSize = 14.sp)
                        Spacer(Modifier.height(10.dp))
                        FiltroCel("Tentar de novo", true) { MundoRepository.abrirLoja(mundoId, lojaId) }
                    }
                }
            }
            if (categorias.size > 1) {
                item(key = "cats") {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FiltroCel("Tudo", categoria.isBlank()) { categoria = "" }
                        categorias.forEach { c -> FiltroCel(c, categoria == c) { categoria = c } }
                    }
                }
            }
            items(l.produtos.filter { categoria.isBlank() || it.categoria == categoria }, key = { it.id }) { p ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).orbitPressable(onClick = { verProduto = p.id }).padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FotoOuEmoji(p.imagem, p.emoji, p.nome, 72, 14)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(p.nome, color = if (p.estoque > 0) OrbitTokens.textHiN else OrbitTokens.textLowN, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(p.descricao, color = OrbitTokens.textLowN, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
                        Preco(p)
                        if (p.estoque in 1..3) Text("Últimas ${p.estoque}", color = LaranjaLojas, fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Contador(noCarrinho[p.id] ?: 0, p.estoque, { Lojas.porNoCarrinho(mundoId, l.id, p.id, 1) }, { Lojas.porNoCarrinho(mundoId, l.id, p.id, -1) })
                }
            }
        }
        if (itens > 0) {
            Row(
                Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(LaranjaLojas).orbitPressable(onClick = { carrinho = true }).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.ShoppingCart, contentDescription = null, tint = TintaEscura, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Ver carrinho · $itens " + if (itens == 1) "item" else "itens", color = TintaEscura, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(MundoRepository.emReais(subtotal, moeda), color = TintaEscura, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LinhaValor(rotulo: String, valor: String, forte: Boolean = false) {
    Row {
        Text(rotulo, color = if (forte) OrbitTokens.textHiN else OrbitTokens.textMidN, fontSize = 14.sp, fontWeight = if (forte) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f))
        Text(valor, color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = if (forte) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun AppPedidos(mundoId: String, onVoltar: () -> Unit) {
    val todos by Lojas.dados.collectAsState()
    val pedidos = todos[mundoId]?.pedidos.orEmpty().asReversed()
    val moeda = LocalMoeda.current
    val estados by MundoRepository.estados.collectAsState()
    val agora = remember(estados[mundoId]?.hora) { MundoRepository.agoraNoJogo(mundoId) }
    var cancelar by remember { mutableStateOf<Lojas.Pedido?>(null) }
    cancelar?.let { p ->
        AlertDialog(
            onDismissRequest = { cancelar = null },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Cancelar o pedido?", color = OrbitTokens.textHiN) },
            text = { Text("O dinheiro (${MundoRepository.emReais(p.centavos, moeda)}) volta pra sua conta.", color = OrbitTokens.textMidN) },
            confirmButton = { TextButton(onClick = { MundoRepository.cancelarPedido(mundoId, p.id); cancelar = null }) { Text("Cancelar pedido", color = Coral) } },
            dismissButton = { TextButton(onClick = { cancelar = null }) { Text("Voltar", color = OrbitTokens.textMidN) } },
        )
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF111214))) {
        CabecalhoApp("Pedidos", onVoltar)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (pedidos.isEmpty()) item { Text("Você ainda não comprou nada.", color = OrbitTokens.textMidN, fontSize = 14.sp) }
            items(pedidos, key = { it.id }) { p ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CampoCel).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.lojaNome, color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(MundoRepository.emReais(p.centavos, moeda), color = OrbitTokens.textHiN, fontSize = 14.sp)
                    }
                    Text(p.itens.joinToString(", "), color = OrbitTokens.textMidN, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (p.entregue) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = VerdeMsg, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Entregue · está no seu inventário", color = VerdeMsg, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        } else {
                            Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = LaranjaLojas, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("A caminho · chega em ${prazo((p.chegaEm - agora).toInt().coerceAtLeast(1))}", color = LaranjaLojas, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text("Cancelar", color = OrbitTokens.textLowN, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).orbitPressable(onClick = { cancelar = p }).padding(4.dp))
                        }
                    }
                }
            }
        }
    }
}


/** «sexta, 07:13» → «sexta». */
private fun diaDoMovimento(hora: String): String = hora.substringBefore(',', "").trim()

/** «quarta, 20h42» → «20:42»; só a hora, o dia vira cabeçalho. */
private fun horaDoMovimento(hora: String): String {
    val h = if (hora.contains(',')) hora.substringAfter(',').trim() else hora.trim()
    return h.replace(Regex("(\\d{1,2})h(\\d{2})"), "$1:$2")
}

/** Descrição como aparece: sem «(Carteira)» repetido e com o nome novo do acerto. */
private fun descricaoDoMovimento(d: String): String =
    if (d == "Movimentação na história") MundoRepository.ACERTO_DA_HISTORIA else MundoRepository.limparDescricao(d)
