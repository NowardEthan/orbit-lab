package com.ethan.orbitlab.ui.roleplay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ethan.orbitlab.data.ModeloSalvo
import com.ethan.orbitlab.data.PrefsRepository
import com.ethan.orbitlab.ui.theme.OrbitMetrics
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.ui.theme.orbitPressable

private val CorGroq = Color(0xFFF2A65A)
private val CorOpenRouter = Color(0xFF8FB8F0)

/** Etiqueta pequena com o provedor do modelo: cinza, com um ponto de cor como detalhe. */
@Composable
internal fun EtiquetaProvedor(groq: Boolean) {
    Row(
        Modifier
            .clip(RoundedCornerShape(99.dp))
            .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(99.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(if (groq) CorGroq else CorOpenRouter))
        Spacer(Modifier.width(5.dp))
        Text(if (groq) "Groq" else "OpenRouter", color = OrbitTokens.textMidN, fontSize = 10.5.sp)
    }
}

/**
 * Botão do topo da cena/mundo: abre a lista do catálogo pra trocar o modelo na hora,
 * sem sair da conversa. A troca vale pra próxima resposta.
 */
@Composable
internal fun BotaoTrocarModelo() {
    var aberto by remember { mutableStateOf(false) }
    IconButton(onClick = { aberto = true }) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Trocar modelo", tint = OrbitTokens.textHiN)
    }
    if (aberto) FolhaTrocarModelo(onFechar = { aberto = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolhaTrocarModelo(onFechar: () -> Unit) {
    val catalogo by PrefsRepository.roleplayCatalogo.collectAsState()
    val atual by PrefsRepository.roleplayModelo.collectAsState()
    val memoria by PrefsRepository.roleplayModeloMemoria.collectAsState()
    val temGroq by PrefsRepository.roleplayTemChaveGroq.collectAsState()
    val temOr by PrefsRepository.roleplayTemChaveOpenRouter.collectAsState()
    ModalBottomSheet(onDismissRequest = onFechar, containerColor = OrbitTokens.graphiteRaised) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = OrbitMetrics.pagePadding, end = OrbitMetrics.pagePadding, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Modelo", color = OrbitTokens.textHiN, fontSize = 22.sp, fontFamily = FontFamily.Serif)
            if (catalogo.isEmpty()) {
                Text(
                    "Nenhum modelo salvo ainda. Adicione em Ajustes do roleplay → Meus modelos.",
                    color = OrbitTokens.textMidN,
                    fontSize = 13.sp,
                )
            } else {
                TituloSecao("Narração e personagens")
                CartaoGrupo {
                    catalogo.forEach { m ->
                        val semChave = if (m.groq) !temGroq else !temOr
                        LinhaModelo(m, escolhido = m.id == atual, semChave = semChave) {
                            PrefsRepository.salvarRoleplayModelo(m.id)
                        }
                    }
                }
                TituloSecao("Memória")
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PilulaEscolha("Igual à narração", memoria.isBlank()) { PrefsRepository.salvarRoleplayModeloMemoria("") }
                    catalogo.forEach { m ->
                        PilulaEscolha(m.nome, memoria == m.id) { PrefsRepository.salvarRoleplayModeloMemoria(m.id) }
                    }
                }
                Text(
                    "Vale a partir da próxima resposta. Pra adicionar ou renomear, vá em Ajustes do roleplay.",
                    color = OrbitTokens.textLowN,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

/** Uma linha do catálogo: nome, id, provedor e o check de escolhido. */
@Composable
internal fun LinhaModelo(
    m: ModeloSalvo,
    escolhido: Boolean,
    semChave: Boolean = false,
    acao: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    m.nome,
                    color = OrbitTokens.textHiN,
                    fontSize = 15.sp,
                    fontWeight = if (escolhido) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                EtiquetaProvedor(m.groq)
            }
            Text(
                if (semChave) "Falta a chave desse provedor" else m.id,
                color = if (semChave) OrbitTokens.textMidN else OrbitTokens.textLowN,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (escolhido) {
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.size(22.dp).clip(CircleShape).background(Perola),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Check, contentDescription = "Em uso", tint = Color(0xFF111112), modifier = Modifier.size(15.dp)) }
        }
        acao?.let { Spacer(Modifier.width(4.dp)); it() }
    }
}

@Composable
internal fun PilulaEscolha(texto: String, escolhida: Boolean, onClick: () -> Unit) {
    val forma = RoundedCornerShape(99.dp)
    Text(
        texto,
        color = if (escolhida) Color(0xFF111112) else OrbitTokens.textHiN,
        fontSize = 12.5.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(forma)
            .then(if (escolhida) Modifier.background(Perola) else Modifier.border(1.dp, OrbitTokens.graphiteHair, forma))
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}
