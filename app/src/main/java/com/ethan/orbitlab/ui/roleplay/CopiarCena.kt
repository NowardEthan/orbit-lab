package com.ethan.orbitlab.ui.roleplay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ethan.orbitlab.ui.chat.avisarCopiado
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.ui.theme.orbitPressable

/**
 * Texto limpo pra colar num leitor de voz (ElevenReader etc.): sem asteriscos, sublinhados,
 * crases, riscados, «>» de pensamento nem «#» de título — só as palavras.
 */
internal fun textoParaOuvir(md: String): String =
    md.replace("\r", "")
        .lines()
        .joinToString("\n") { linha ->
            linha.trimStart()
                .replace(Regex("^#{1,6}\\s*"), "")
                .replace(Regex("^>\\s?"), "")
                .replace(Regex("^(-{3,}|\\*{3,}|_{3,})$"), "")
        }
        .replace("**", "")
        .replace("~~", "")
        .replace("`", "")
        .replace("*", "")
        .replace(Regex("(?<![\\p{L}\\d])_|_(?![\\p{L}\\d])"), "")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()

/** Toque longo numa fala: copiar (pra ouvir em outro app), editar à mão ou apagar. */
@Composable
internal fun DialogoFala(
    texto: String,
    rotuloApagar: String,
    onApagar: () -> Unit,
    onFechar: () -> Unit,
    onEditar: ((String) -> Unit)? = null,
    /** Só na sua última jogada: troca o texto e narra de novo dali. */
    onEditarERenarrar: ((String) -> Unit)? = null,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var editando by remember { mutableStateOf(false) }
    var rascunho by remember(texto) { mutableStateOf(texto) }
    if (editando && onEditar != null) {
        AlertDialog(
            onDismissRequest = onFechar,
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Editar", color = OrbitTokens.textHiN) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Campo("Texto", rascunho, { rascunho = it }, "", linhas = 6)
                }
            },
            confirmButton = {
                if (onEditarERenarrar != null) {
                    TextButton(onClick = {
                        if (rascunho.isNotBlank()) onEditarERenarrar(rascunho)
                        onFechar()
                    }) { Text("Salvar e narrar de novo", color = Perola) }
                } else {
                    TextButton(onClick = {
                        if (rascunho.isNotBlank()) onEditar(rascunho)
                        onFechar()
                    }) { Text("Salvar", color = Perola) }
                }
            },
            dismissButton = {
                if (onEditarERenarrar != null) {
                    TextButton(onClick = {
                        if (rascunho.isNotBlank()) onEditar(rascunho)
                        onFechar()
                    }) { Text("Só salvar", color = OrbitTokens.textHiN) }
                } else {
                    TextButton(onClick = onFechar) { Text("Cancelar", color = OrbitTokens.textHiN) }
                }
            },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onFechar,
        containerColor = OrbitTokens.graphiteRaised,
        title = null,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OpcaoFala(Icons.Rounded.ContentCopy, "Copiar texto", OrbitTokens.textHiN) {
                    clipboard.setText(AnnotatedString(textoParaOuvir(texto)))
                    avisarCopiado(context)
                    onFechar()
                }
                if (onEditar != null) {
                    OpcaoFala(Icons.Rounded.Edit, if (onEditarERenarrar != null) "Editar jogada" else "Editar texto", OrbitTokens.textHiN) { editando = true }
                }
                OpcaoFala(Icons.Rounded.Delete, rotuloApagar, Color(0xFFE8968A)) {
                    onApagar()
                    onFechar()
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onFechar) { Text("Cancelar", color = OrbitTokens.textHiN) }
        },
    )
}

/**
 * Ajuste pontual com a IA: você diz o que mudar e ela mexe só nisso. [aplicar] devolve null
 * quando deu certo, ou a mensagem de erro.
 */
@Composable
internal fun CartaoAjuste(
    titulo: String,
    dica: String,
    exemplo: String,
    podeDesfazer: Boolean,
    onDesfazer: () -> Unit,
    aplicar: suspend (String) -> String?,
) {
    var pedido by remember { mutableStateOf("") }
    var trabalhando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val forma = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .fundoIA(forma)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TituloIA(titulo)
        Text(dica, color = OrbitTokens.textMidN, fontSize = 13.sp)
        Campo("O que mudar", pedido, { pedido = it }, exemplo, linhas = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                BotaoPilula(if (trabalhando) "Ajustando…" else "Aplicar", cheio = false) {
                    if (trabalhando || pedido.isBlank()) return@BotaoPilula
                    trabalhando = true
                    aviso = null
                    scope.launch {
                        val erro = aplicar(pedido)
                        aviso = erro ?: "Pronto. Confira os campos e salve."
                        if (erro == null) pedido = ""
                        trabalhando = false
                    }
                }
            }
            if (podeDesfazer && !trabalhando) {
                Box(Modifier.weight(1f)) {
                    BotaoPilula("Desfazer", cheio = false) {
                        onDesfazer()
                        aviso = "Voltou como estava."
                    }
                }
            }
        }
        aviso?.let { Text(it, color = OrbitTokens.textMidN, fontSize = 13.sp) }
    }
}

@Composable
private fun OpcaoFala(icone: ImageVector, rotulo: String, cor: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icone, contentDescription = null, tint = cor, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(rotulo, color = cor, fontSize = 16.sp)
    }
}
