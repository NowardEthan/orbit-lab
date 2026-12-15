package com.ethan.orbitlab.ui.roleplay

import androidx.compose.foundation.layout.Arrangement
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

/** Toque longo numa fala: copiar (pra ouvir em outro app) ou apagar. */
@Composable
internal fun DialogoFala(texto: String, rotuloApagar: String, onApagar: () -> Unit, onFechar: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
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
