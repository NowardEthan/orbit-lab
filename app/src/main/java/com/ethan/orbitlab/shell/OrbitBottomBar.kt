package com.ethan.orbitlab.shell

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.ui.theme.orbitPressable

/** Os quatro destinos fixos da barra de baixo, na ordem em que aparecem. */
internal enum class DestinoBarra(val rotulo: String, val icone: ImageVector) {
    CHAT("Chat", Icons.Rounded.ChatBubbleOutline),
    FINANCAS("Finanças", Icons.Rounded.AccountBalanceWallet),
    GALERIA("Galeria e artefatos", Icons.Rounded.Description),
    PERFIL("Perfil", Icons.Rounded.Person),
}

private val LarguraSlot = 76.dp
private val AlturaSlot = 52.dp

/**
 * Barra de baixo fixa, sempre visível (inclusive dentro da conversa). O destaque é UMA pílula
 * só (glider) que desliza de um destino ao outro com mola — passa um tiquinho e assenta.
 * Só a pílula se mexe; ícones apenas trocam de cor (nada de escalar a barra inteira).
 */
@Composable
internal fun OrbitBottomBar(
    atual: DestinoBarra,
    onSelecionar: (DestinoBarra) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glider by animateDpAsState(
        targetValue = LarguraSlot * atual.ordinal,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = Spring.StiffnessMediumLow),
        label = "glider",
    )
    Box(
        modifier
            .fillMaxWidth()
            .background(OrbitTokens.graphiteBg)
            .navigationBarsPadding()
            .padding(top = 6.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.width(LarguraSlot * DestinoBarra.entries.size).height(AlturaSlot)) {
            Box(
                Modifier
                    .offset(x = glider)
                    .size(LarguraSlot, AlturaSlot)
                    .clip(RoundedCornerShape(50))
                    .background(OrbitTokens.graphiteRaised),
            )
            Row {
                DestinoBarra.entries.forEach { destino ->
                    val ativo = destino == atual
                    val cor by animateColorAsState(
                        if (ativo) OrbitTokens.textHiN else OrbitTokens.textMidN,
                        label = "cor-${destino.name}",
                    )
                    Box(
                        Modifier
                            .size(LarguraSlot, AlturaSlot)
                            .clip(RoundedCornerShape(50))
                            .semantics {
                                role = Role.Tab
                                selected = ativo
                            }
                            .orbitPressable { onSelecionar(destino) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            destino.icone,
                            contentDescription = destino.rotulo,
                            tint = cor,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
