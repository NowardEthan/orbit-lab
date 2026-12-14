package com.ethan.orbitlab.ui.inicio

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ethan.orbitlab.BuildConfig
import com.ethan.orbitlab.data.AuthRepository
import com.ethan.orbitlab.data.ChatRepository
import com.ethan.orbitlab.data.UserProfileRepository
import com.ethan.orbitlab.data.updates.ApkInstaller
import com.ethan.orbitlab.data.updates.UpdatesRepository
import com.ethan.orbitlab.data.updates.compareVersions
import com.ethan.orbitlab.data.updates.isNewer
import com.ethan.orbitlab.ui.theme.OrbitMetrics
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.ui.theme.orbitPressable
import java.util.Calendar

/** Pérola de luar: a única cor da tela, só na marca da Luna. */
private val Luar = Color(0xFFE8E4DA)

/**
 * Início "direto no chat" (L1): uma folha grafite por cima do fundo, a lua da Luna no centro,
 * a saudação em serifa e a caixa de mensagem embaixo. Sem painel, sem gradiente.
 * Escrever aqui abre uma conversa nova já com o texto; o "+" abre uma conversa em branco
 * (onde ficam anexos, câmera e áudio).
 */
@Composable
fun InicioScreen(
    onAbrirConversa: (String) -> Unit = {},
    onNovaConversa: () -> Unit = {},
    onNovaConversaComTexto: (String) -> Unit = {},
    onAbrirFinancas: () -> Unit = {},
    onAbrirEstante: () -> Unit = {},
    idleAtivo: Boolean = true,
) {
    val context = LocalContext.current
    val session by AuthRepository.session.collectAsState()
    val profile by UserProfileRepository.profile.collectAsState()
    val manifest by UpdatesRepository.manifest.collectAsState()
    val updateAvailable = remember(manifest) {
        val m = manifest ?: return@remember false
        val latestCode = m.latestVersionCode
        if (latestCode != null) latestCode > BuildConfig.VERSION_CODE
        else isNewer(m.latestVersion, BuildConfig.VERSION_NAME)
    }
    val apkUrl = manifest?.apkUrl
    val mandatory = remember(manifest, updateAvailable) {
        val m = manifest ?: return@remember false
        if (!updateAvailable) return@remember false
        if (m.mandatory) return@remember true
        val min = m.minSupportedVersion ?: return@remember false
        compareVersions(BuildConfig.VERSION_NAME, min) < 0
    }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    val nomeCompleto = profile.displayName.ifBlank { session?.displayName.orEmpty() }
    val nome = nomeCompleto.substringBefore(' ').ifBlank { nomeCompleto }
    val saudacao = remember { saudacaoDoDia() }
    val titulo = if (nome.isBlank()) "$saudacao." else "$saudacao, $nome."

    val folha = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    Box(
        Modifier
            .fillMaxSize()
            .padding(top = 10.dp)
            .clip(folha)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, folha)
            .imePadding(),
    ) {
        if (updateAvailable && !apkUrl.isNullOrBlank()) {
            UpdateBanner(
                version = manifest?.latestVersion,
                mandatory = mandatory,
                downloading = downloading,
                progress = progress,
                onUpdate = {
                    if (downloading) return@UpdateBanner
                    downloading = true
                    progress = 0f
                    ChatRepository.launch {
                        try {
                            ApkInstaller.downloadAndInstall(context, apkUrl) { progress = it }
                        } catch (_: Exception) {
                            ApkInstaller.openInBrowser(context, apkUrl)
                        } finally {
                            downloading = false
                            progress = 0f
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(OrbitMetrics.pagePadding),
            )
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = OrbitMetrics.pagePadding)
                .padding(bottom = 16.dp),
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                MarcaLuna()
                Spacer(Modifier.height(18.dp))
                Text(
                    titulo,
                    color = OrbitTokens.textHiN,
                    fontFamily = FontFamily.Serif,
                    fontSize = 29.sp,
                    lineHeight = 36.sp,
                    textAlign = TextAlign.Center,
                )
            }
            ComposerInicio(
                onEnviar = onNovaConversaComTexto,
                onNovaConversa = onNovaConversa,
            )
        }
    }
}

/** Lua crescente desenhada (não é ícone de sistema): pérola com a sombra da própria folha. */
@Composable
private fun MarcaLuna() {
    val fundo = OrbitTokens.graphiteSurf
    Canvas(
        Modifier
            .size(44.dp)
            .semantics { contentDescription = "Luna" },
    ) {
        val r = size.minDimension / 2f
        drawCircle(Luar, radius = r)
        drawCircle(
            fundo,
            radius = r * 1.09f,
            center = Offset(center.x - r * 0.64f, center.y - r * 0.27f),
        )
    }
}

@Composable
private fun ComposerInicio(
    onEnviar: (String) -> Unit,
    onNovaConversa: () -> Unit,
) {
    var texto by remember { mutableStateOf("") }
    val temTexto = texto.isNotBlank()
    val keyboard = LocalSoftwareKeyboardController.current
    val enviar = {
        val t = texto.trim()
        if (t.isNotEmpty()) {
            texto = ""
            keyboard?.hide()
            onEnviar(t)
        } else {
            onNovaConversa()
        }
    }
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(OrbitTokens.graphiteRaised)
            .border(1.dp, OrbitTokens.graphiteHair, shape)
            .padding(start = 18.dp, end = 10.dp, top = 16.dp, bottom = 10.dp),
    ) {
        BasicTextField(
            value = texto,
            onValueChange = { texto = it },
            modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(
                color = OrbitTokens.textHiN,
                fontSize = 17.sp,
                lineHeight = 23.sp,
            ),
            cursorBrush = SolidColor(Luar),
            maxLines = 6,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Send,
            ),
            keyboardActions = KeyboardActions(onSend = { enviar() }),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (texto.isEmpty()) {
                        Text("Fala com a Luna", color = OrbitTokens.textMidN, fontSize = 17.sp)
                    }
                    inner()
                }
            },
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .border(1.dp, OrbitTokens.graphiteHair, CircleShape)
                    .orbitPressable(onClick = onNovaConversa),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = "Nova conversa",
                    tint = OrbitTokens.textHiN,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (temTexto) OrbitTokens.textHiN else OrbitTokens.graphiteHair)
                    .orbitPressable(onClick = enviar),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.ArrowUpward,
                    contentDescription = if (temTexto) "Enviar" else "Nova conversa",
                    tint = if (temTexto) OrbitTokens.graphiteBg else OrbitTokens.textHiN,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** "Boa segunda", "Bom sábado"… — o dia da semana com o gênero certo. */
private fun saudacaoDoDia(): String =
    when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
        Calendar.SUNDAY -> "Bom domingo"
        Calendar.MONDAY -> "Boa segunda"
        Calendar.TUESDAY -> "Boa terça"
        Calendar.WEDNESDAY -> "Boa quarta"
        Calendar.THURSDAY -> "Boa quinta"
        Calendar.FRIDAY -> "Boa sexta"
        else -> "Bom sábado"
    }
