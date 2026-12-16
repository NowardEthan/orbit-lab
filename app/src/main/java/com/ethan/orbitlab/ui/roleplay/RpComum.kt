package com.ethan.orbitlab.ui.roleplay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.ui.theme.orbitPressable

// Peças visuais repetidas nas telas do roleplay (editor, personagem, memória, ajustes).

internal val VermelhoSuave = Color(0xFFE8968A)

/** Fundo dos cartões da IA: grafite com um leve tom violeta no canto. */
internal fun Modifier.fundoIA(forma: RoundedCornerShape = RoundedCornerShape(18.dp)): Modifier = this
    .clip(forma)
    .background(Brush.linearGradient(listOf(Color(0xFF1C1B24), OrbitTokens.graphiteSurf)))
    .border(1.dp, OrbitTokens.graphiteHair, forma)

/** Título de cartão da IA, com a faísca. */
@Composable
internal fun TituloIA(texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Perola, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(texto, color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/** «Salvar» compacto no canto do topo. */
@Composable
internal fun BotaoTopo(texto: String, onClick: () -> Unit) {
    Box(
        Modifier
            .padding(end = 8.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(Perola)
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(texto, color = Color(0xFF111112), fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

/** Ação destrutiva discreta: só texto, centralizado. */
@Composable
internal fun TextoApagar(texto: String, onClick: () -> Unit) {
    Text(
        texto,
        color = VermelhoSuave,
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .orbitPressable(onClick = onClick)
            .padding(vertical = 12.dp),
    )
}

/** Cartão que agrupa linhas (interruptores, modelos…), separadas por um fio. */
@Composable
internal fun CartaoGrupo(conteudo: @Composable ColumnScope.() -> Unit) {
    val forma = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma),
        content = conteudo,
    )
}

@Composable
internal fun FioGrupo() {
    Box(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(OrbitTokens.graphiteHair),
    )
}

/** Interruptor dentro de um [CartaoGrupo]. [recuo] marca uma opção que depende da de cima. */
@Composable
internal fun LinhaRegra(titulo: String, dica: String, marcado: Boolean, recuo: Boolean = false, onMudar: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .orbitPressable(onClick = { onMudar(!marcado) })
            .padding(start = if (recuo) 30.dp else 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(titulo, color = OrbitTokens.textHiN, fontSize = if (recuo) 14.sp else 15.sp, fontWeight = FontWeight.Medium)
            Text(dica, color = OrbitTokens.textMidN, fontSize = 12.5.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.width(12.dp))
        androidx.compose.material3.Switch(
            checked = marcado,
            onCheckedChange = onMudar,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF111112),
                checkedTrackColor = Perola,
                uncheckedThumbColor = OrbitTokens.textMidN,
                uncheckedTrackColor = OrbitTokens.graphiteRaised,
                uncheckedBorderColor = OrbitTokens.graphiteHair,
            ),
        )
    }
}

/** Botão redondo de lápis. */
@Composable
internal fun BotaoLapis(onClick: () -> Unit) {
    Box(
        Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(OrbitTokens.graphiteRaised)
            .orbitPressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Edit, contentDescription = "Editar", tint = OrbitTokens.textMidN, modifier = Modifier.size(14.dp))
    }
}

/** Abas em pílula (segmentado). */
@Composable
internal fun AbasPilula(abas: List<String>, atual: Int, onAba: (Int) -> Unit) {
    val forma = RoundedCornerShape(99.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        abas.forEachIndexed { i, nome ->
            val sel = i == atual
            Text(
                nome,
                color = if (sel) OrbitTokens.textHiN else OrbitTokens.textMidN,
                fontSize = 13.sp,
                fontWeight = if (sel) FontWeight.Medium else FontWeight.Normal,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .clip(forma)
                    .then(if (sel) Modifier.background(OrbitTokens.graphiteRaised) else Modifier)
                    .orbitPressable(onClick = { onAba(i) })
                    .padding(vertical = 8.dp),
            )
        }
    }
}

/** Campo que mostra o texto pronto pra ler e abre a edição num toque (o rótulo fica em cima). */
@Composable
internal fun CampoLeitura(
    rotulo: String,
    valor: String,
    vazio: String,
    linhasMax: Int = 4,
    onEditar: () -> Unit,
) {
    val forma = RoundedCornerShape(14.dp)
    var aberto by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .orbitPressable(onClick = onEditar)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (rotulo.isNotBlank()) Text(rotulo, color = OrbitTokens.textLowN, fontSize = 11.5.sp)
        Text(
            valor.ifBlank { vazio },
            color = if (valor.isBlank()) OrbitTokens.textLowN else OrbitTokens.textHiN,
            fontSize = 14.5.sp,
            lineHeight = 21.sp,
            maxLines = if (aberto) Int.MAX_VALUE else linhasMax,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        if (valor.length > linhasMax * 45) {
            Text(
                if (aberto) "Ver menos" else "Ver tudo · ${valor.length} caracteres",
                color = OrbitTokens.textMidN,
                fontSize = 12.sp,
                modifier = Modifier.orbitPressable(onClick = { aberto = !aberto }).padding(top = 3.dp),
            )
        }
    }
}

/** Diálogo pra editar um texto (um item, um parágrafo). [onApagar] null = sem botão de apagar. */
@Composable
internal fun DialogoEditarTexto(
    titulo: String,
    inicial: String,
    dica: String,
    linhas: Int = 3,
    onSalvar: (String) -> Unit,
    onApagar: (() -> Unit)? = null,
    onFechar: () -> Unit,
) {
    var texto by remember { mutableStateOf(inicial) }
    AlertDialog(
        onDismissRequest = onFechar,
        containerColor = OrbitTokens.graphiteRaised,
        title = { Text(titulo, color = OrbitTokens.textHiN, fontSize = 18.sp) },
        text = { Campo("", texto, { texto = it }, dica, linhas = linhas) },
        confirmButton = {
            TextButton(onClick = { onSalvar(texto); onFechar() }) { Text("Salvar", color = Perola) }
        },
        dismissButton = {
            Row {
                if (onApagar != null) {
                    TextButton(onClick = { onApagar(); onFechar() }) { Text("Apagar", color = VermelhoSuave) }
                }
                TextButton(onClick = onFechar) { Text("Cancelar", color = OrbitTokens.textHiN) }
            }
        },
    )
}
