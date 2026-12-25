package com.ethan.orbitlab.ui.roleplay

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ethan.orbitlab.data.roleplay.MundoRepository
import com.ethan.orbitlab.data.roleplay.Vida
import com.ethan.orbitlab.data.roleplay.Corpo
import com.ethan.orbitlab.data.roleplay.Carreira
import com.ethan.orbitlab.ui.theme.OrbitMetrics
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.ui.theme.orbitPressable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import com.ethan.orbitlab.data.roleplay.pertoDeVoce
import com.ethan.orbitlab.data.roleplay.removerAtributo

private val Coral = Color(0xFFE8968A)
private val FundoPainel = Color(0xFF1D1F23)

/**
 * O painel «Você agora»: quatro abas que parecem parte do mundo, não um formulário.
 * Você (hora, energia, agenda, atributos, objetivos), Vida (contas, casa, mochila, trabalho,
 * conquistas), Mapa (lugares desenhados ao redor de você) e Pessoas (quem está perto e a relação).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun PainelEstado(
    mundoId: String,
    e: MundoRepository.Estado,
    jogador: MundoRepository.Jogador,
    progresso: MundoRepository.Progresso,
    baterias: Map<String, MundoRepository.Bateria>,
    justo: Boolean,
    onFechar: () -> Unit,
    onAcao: ((String) -> Unit)?,
    onAtributo: (String, Int) -> Unit,
    onEsperar: ((String) -> Unit)?,
    onMensagem: ((String) -> Unit)? = null,
) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onFechar,
        containerColor = FundoPainel,
    ) {
        var aba by remember { mutableIntStateOf(0) }
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
        ) {
            Row(
                Modifier.padding(horizontal = OrbitMetrics.pagePadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Você agora", color = OrbitTokens.textHiN, fontSize = 22.sp, fontFamily = FontFamily.Serif, modifier = Modifier.weight(1f))
                if (justo) Text("modo justo", color = OrbitTokens.textLowN, fontSize = 11.sp)
            }
            Spacer(Modifier.height(12.dp))
            AbasPainel(aba) { aba = it }
            Spacer(Modifier.height(18.dp))
            AnimatedContent(
                targetState = aba,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
                label = "aba",
            ) { a ->
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = OrbitMetrics.pagePadding),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    when (a) {
                        0 -> AbaVoce(mundoId, e, jogador, onAtributo, onEsperar)
                        1 -> AbaVida(mundoId, e, progresso, baterias, onAcao)
                        2 -> AbaMapa(e, progresso, onAcao)
                        else -> AbaPessoas(mundoId, e, onMensagem)
                    }
                }
            }
        }
    }
}

@Composable
private fun AbasPainel(aba: Int, onAba: (Int) -> Unit) {
    val forma = RoundedCornerShape(99.dp)
    Row(
        Modifier
            .padding(horizontal = OrbitMetrics.pagePadding)
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .padding(4.dp),
    ) {
        listOf("Você", "Vida", "Mapa", "Pessoas").forEachIndexed { i, nome ->
            val marcada = aba == i
            Text(
                nome,
                color = if (marcada) Color(0xFF111112) else OrbitTokens.textMidN,
                fontSize = 13.sp,
                fontWeight = if (marcada) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(forma)
                    .then(if (marcada) Modifier.background(Perola) else Modifier)
                    .orbitPressable(onClick = { onAba(i) })
                    .padding(vertical = 9.dp),
            )
        }
    }
}

// ───────────── Você ─────────────

@Composable
private fun AbaVoce(
    mundoId: String,
    e: MundoRepository.Estado,
    jogador: MundoRepository.Jogador,
    onAtributo: (String, Int) -> Unit,
    onEsperar: ((String) -> Unit)?,
) {
    CartaoAgora(e)
    CorpoDoUsuario(mundoId)
    if (e.mana != null || !e.habilidades.isNullOrEmpty()) PoderesDoUsuario(e)
    if (e.compromissos.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TituloSecao("Agenda")
            LinhaDoTempoAgenda(e, onEsperar)
        }
    }
    SecaoSistema(mundoId)
    var removendo by remember { mutableStateOf<String?>(null) }
    removendo?.let { nome ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { removendo = null },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Tirar $nome?", color = OrbitTokens.textHiN) },
            text = { Text("O atributo e os pontos dele somem. O narrador pode criar de novo se a história pedir.", color = OrbitTokens.textMidN) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { MundoRepository.removerAtributo(mundoId, nome); removendo = null }) { Text("Tirar", color = Coral) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { removendo = null }) { Text("Cancelar", color = OrbitTokens.textHiN) }
            },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TituloSecao(if (jogador.pontos > 0) "Atributos · ${jogador.pontos} pontos pra distribuir" else "Atributos")
        (MundoRepository.ATRIBUTOS + jogador.criados.map { it to jogador.dicas[it].orEmpty().ifBlank { "criado pela história" } }).chunked(2).forEach { par ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                par.forEach { (nome, dica) ->
                    Box(Modifier.weight(1f)) {
                        CartaoAtributo(nome, dica, jogador, onAtributo, onRemover = if (nome in jogador.criados) { { removendo = nome } } else null)
                    }
                }
                if (par.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Text(
            "Somam no dado quando a ação usa aquele atributo. A cada ${MundoRepository.XP_POR_NIVEL} acertos, ele sobe. O bônus no dado vai até +${MundoRepository.ATRIBUTO_MAX}.",
            color = OrbitTokens.textLowN, fontSize = 12.sp, lineHeight = 17.sp,
        )
    }
    if (e.objetivos.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TituloSecao("Objetivos")
            e.objetivos.forEachIndexed { i, o -> CartaoObjetivo(o, principal = i == 0) }
        }
    }
    FiosSoltos(mundoId)
}

/** Mistérios, planos e pendências que a história deixou abertos; o narrador puxa um de vez em quando. */
@Composable
private fun FiosSoltos(mundoId: String) {
    val memorias by MundoRepository.memorias.collectAsState()
    val fios = memorias[mundoId]?.ganchos.orEmpty().filter { it.isNotBlank() }
    if (fios.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TituloSecao("Fios soltos · ${fios.size}")
        fios.forEach { fio ->
            val forma = RoundedCornerShape(14.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(forma)
                    .background(OrbitTokens.graphiteSurf)
                    .border(1.dp, OrbitTokens.graphiteHair, forma)
                    .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("〰", color = Perola.copy(alpha = 0.7f), fontSize = 13.sp)
                Spacer(Modifier.width(10.dp))
                Text(fio, color = OrbitTokens.textHiN, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
                androidx.compose.material3.TextButton(onClick = { MundoRepository.resolverFio(mundoId, fio) }) {
                    Text("Resolvido", color = OrbitTokens.textLowN, fontSize = 12.sp)
                }
            }
        }
        Text(
            "O narrador retoma um destes de vez em quando. Marque como resolvido o que já fechou na história.",
            color = OrbitTokens.textLowN, fontSize = 12.sp, lineHeight = 17.sp,
        )
    }
}

/** «segunda, 09:24» → ("09:24", "segunda"). */
private fun separarHora(hora: String): Pair<String, String> {
    val m = Regex("(\\d{1,2})\\s*[:h]\\s*(\\d{2})").find(hora) ?: return "" to hora
    val hh = m.groupValues[1].padStart(2, '0')
    val resto = hora.removeRange(m.range).trim().trim(',', '·', '-', '—', ' ').replace(Regex("\\s{2,}"), " ")
    return "$hh:${m.groupValues[2]}" to resto
}

/** O topo da aba Você: a hora grande, onde você está, o tempo, o humor e a energia num anel. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CartaoAgora(e: MundoRepository.Estado) {
    val forma = RoundedCornerShape(24.dp)
    val cor = corDaHora(e.hora)
    val (relogio, dia) = separarHora(e.hora)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(Brush.verticalGradient(listOf(cor.copy(alpha = 0.28f), OrbitTokens.graphiteSurf)))
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (dia.isNotBlank()) Text(dia.replaceFirstChar { it.uppercase() }, color = OrbitTokens.textMidN, fontSize = 13.sp)
            if (relogio.isNotBlank()) {
                Text(relogio, color = OrbitTokens.textHiN, fontSize = 48.sp, lineHeight = 52.sp, fontFamily = FontFamily.Serif)
            } else if (e.hora.isBlank()) {
                Text("—", color = OrbitTokens.textHiN, fontSize = 40.sp, fontFamily = FontFamily.Serif)
            }
            if (e.local.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Place, contentDescription = null, tint = Perola, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(e.local, color = OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 19.sp)
                }
            }
            val detalhes = listOfNotNull(
                e.clima.takeIf { it.isNotBlank() }?.let { Icons.Rounded.Cloud to it },
                e.humor.takeIf { it.isNotBlank() }?.let { Icons.Rounded.Mood to it },
            )
            if (detalhes.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    detalhes.forEach { (icone, texto) ->
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color(0x14FFFFFF))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(icone, contentDescription = null, tint = OrbitTokens.textMidN, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(texto, color = OrbitTokens.textHiN, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        e.energia?.let { v ->
            Spacer(Modifier.width(12.dp))
            AnelEnergia(v)
        }
    }
}

@Composable
private fun AnelEnergia(valor: Int, tamanho: Dp = 72.dp) {
    val fracao by animateFloatAsState(valor.coerceIn(0, 100) / 100f, tween(800), label = "anel")
    val cor = if (valor < 25) Coral else Perola
    Box(Modifier.size(tamanho), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val traco = 6.dp.toPx()
            val lado = size.minDimension - traco
            val canto = Offset((size.width - lado) / 2, (size.height - lado) / 2)
            drawArc(Color(0x1FFFFFFF), 0f, 360f, false, canto, Size(lado, lado), style = Stroke(traco))
            drawArc(cor, -90f, 360f * fracao, false, canto, Size(lado, lado), style = Stroke(traco, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$valor", color = OrbitTokens.textHiN, fontSize = 20.sp, fontFamily = FontFamily.Serif, lineHeight = 22.sp)
            Text("energia", color = OrbitTokens.textLowN, fontSize = 9.sp, lineHeight = 10.sp)
        }
    }
}

/** Agenda como linha do tempo: bolinha por compromisso, o atrasado em coral, o próximo aceso. */
@Composable
private fun LinhaDoTempoAgenda(e: MundoRepository.Estado, onEsperar: ((String) -> Unit)?) {
    val (atrasados, logo) = MundoRepository.situacaoAgenda(e)
    val proximo = e.compromissos.firstOrNull { it !in atrasados }
    Column {
        e.compromissos.forEachIndexed { i, c ->
            val atrasado = c in atrasados
            val aceso = c == proximo
            val cor = when {
                atrasado -> Coral
                aceso -> Perola
                else -> OrbitTokens.textLowN
            }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Box(Modifier.width(22.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    if (i < e.compromissos.lastIndex) {
                        Box(Modifier.padding(top = 14.dp).width(1.5.dp).fillMaxHeight().background(OrbitTokens.graphiteHair))
                    }
                    Box(
                        Modifier
                            .padding(top = 5.dp)
                            .size(if (aceso) 12.dp else 9.dp)
                            .clip(CircleShape)
                            .background(if (aceso || atrasado) cor else OrbitTokens.graphiteRaised)
                            .border(1.5.dp, cor, CircleShape),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).padding(bottom = 14.dp)) {
                    val (h, resto) = separarHora(c)
                    Row(verticalAlignment = Alignment.Bottom) {
                        if (h.isNotBlank()) {
                            Text(h, color = cor, fontSize = 15.sp, fontFamily = FontFamily.Serif)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            resto.ifBlank { c },
                            color = if (atrasado) Coral else OrbitTokens.textHiN,
                            fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    when {
                        atrasado -> Text("já passou da hora", color = Coral, fontSize = 11.sp)
                        c in logo -> Text("daqui a pouco", color = Perola, fontSize = 11.sp)
                    }
                    if (onEsperar != null && !atrasado && aceso) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Pular até lá",
                            color = Color(0xFF111112),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(Perola)
                                .orbitPressable(onClick = { onEsperar(c) })
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}


/** Um atributo como cartão: valor grande em serifa, barra de experiência até o próximo nível. */
@Composable
private fun CartaoAtributo(nome: String, dica: String, jogador: MundoRepository.Jogador, onAtributo: (String, Int) -> Unit, onRemover: (() -> Unit)? = null) {
    val forma = RoundedCornerShape(18.dp)
    val valor = jogador.valor(nome)
    val xp = (jogador.xp[nome] ?: 0).coerceIn(0, MundoRepository.XP_POR_NIVEL)
    val livres = jogador.pontos > 0
    Column(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, if (valor > 0) Perola.copy(alpha = 0.25f) else OrbitTokens.graphiteHair, forma)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(nome, color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(
                if (valor >= 0) "+$valor" else "$valor",
                color = if (valor > 0) Perola else OrbitTokens.textMidN,
                fontSize = 24.sp, fontFamily = FontFamily.Serif,
            )
        }
        if (onRemover != null) {
            Text(
                "Tirar", color = OrbitTokens.textLowN, fontSize = 11.sp,
                modifier = Modifier.orbitPressable(onClick = onRemover).padding(vertical = 2.dp),
            )
        }
        Text(dica, color = OrbitTokens.textLowN, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically) {
            BarrinhaEnergia(xp * 100 / MundoRepository.XP_POR_NIVEL, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Text("XP $xp/${MundoRepository.XP_POR_NIVEL}", color = OrbitTokens.textLowN, fontSize = 10.sp)
        }
        if (livres) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = { onAtributo(nome, -1) }, enabled = valor > 0, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Tirar ponto de $nome", tint = OrbitTokens.textMidN, modifier = Modifier.size(16.dp))
                }
                val sobe = valor < MundoRepository.ATRIBUTO_MAX
                IconButton(onClick = { onAtributo(nome, 1) }, enabled = sobe, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = "Pôr ponto em $nome", tint = if (sobe) Perola else OrbitTokens.textLowN, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/** Objetivo como missão: o primeiro fica em destaque. */
@Composable
private fun CartaoObjetivo(texto: String, principal: Boolean) {
    val forma = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(if (principal) Brush.horizontalGradient(listOf(Perola.copy(alpha = 0.10f), OrbitTokens.graphiteSurf)) else Brush.horizontalGradient(listOf(OrbitTokens.graphiteSurf, OrbitTokens.graphiteSurf)))
            .border(1.dp, if (principal) Perola.copy(alpha = 0.3f) else OrbitTokens.graphiteHair, forma)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(10.dp)
                .graphicsLayerRotate45()
                .border(1.5.dp, if (principal) Perola else OrbitTokens.textLowN, RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (principal) Text("AGORA", color = Perola, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
            Text(texto, color = OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 19.sp)
        }
    }
}

private fun Modifier.graphicsLayerRotate45(): Modifier = this.then(Modifier.rotate(45f))

// ───────────── Vida ─────────────

private val VALOR = Regex("(R\\$|US\\$|€|£|\\$)\\s?-?[\\d.,]+(?:\\s?(?:mil|milhões|milhoes|bilhões|bilhoes|mi|bi))?", RegexOption.IGNORE_CASE)

/** «Banco principal: US$ 7.655,00» → ("Banco principal", "US$ 7.655,00"). */
private fun separarConta(parte: String): Pair<String, String> {
    val m = VALOR.find(parte) ?: return parte.trim() to ""
    val nome = parte.removeRange(m.range).trim()
        .trim(':', '—', '-', '–', '(', ')', ',', '·', ' ')
        .replace(Regex("^(no|na|em|de)\\s+", RegexOption.IGNORE_CASE), "")
        .trim()
    return nome.ifBlank { "Saldo" }.replaceFirstChar { it.uppercase() } to m.value.trim()
}

private val CORES_CARTAO = listOf(
    listOf(Color(0xFF3A3833), Color(0xFF26251F)),
    listOf(Color(0xFF2B3442), Color(0xFF1C222C)),
    listOf(Color(0xFF3D2C33), Color(0xFF261D21)),
    listOf(Color(0xFF2D3A33), Color(0xFF1D2621)),
)

@Composable
private fun AbaVida(
    mundoId: String,
    e: MundoRepository.Estado,
    progresso: MundoRepository.Progresso,
    baterias: Map<String, MundoRepository.Bateria>,
    onAcao: ((String) -> Unit)?,
) {
    val contas = e.dinheiro.split(';').map { it.trim() }.filter { it.isNotBlank() }.map(::separarConta)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TituloSecao("Dinheiro")
        if (contas.isEmpty()) {
            Text("A história ainda não disse quanto você tem.", color = OrbitTokens.textMidN, fontSize = 13.sp)
        } else {
            PilhaDeCartoes(contas)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val vidas by Vida.vidas.collectAsState()
        val vida = vidas[mundoId] ?: Vida.EstadoVida()
        TituloSecao("Trabalho · dia ${vida.dia}")
        CartaoTrabalho(e.trabalho, vida, MundoRepository.moeda(mundoId), onAcao)
        if (vida.custos.isNotEmpty()) CartaoCustos(vida.custos, MundoRepository.moeda(mundoId), vida)
    }
    CarreiraEVagas(mundoId, Vida.vidas.collectAsState().value[mundoId] ?: Vida.EstadoVida())
    if (e.bens.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TituloSecao("Seus lugares e coisas")
            e.bens.forEach { b -> CartaoPosse(b, onAcao) }
        }
    }
    if (e.inventario.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TituloSecao("Mochila · ${e.inventario.size}")
            e.inventario.chunked(3).forEach { linha ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    linha.forEach { item ->
                        Box(Modifier.weight(1f)) {
                            CartaoItem(item, baterias[MundoRepository.nomeDoItem(item).lowercase()], onAcao, mundoId)
                        }
                    }
                    repeat(3 - linha.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (onAcao != null) Text("Toque num item pra usar.", color = OrbitTokens.textLowN, fontSize = 12.sp)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TituloSecao(if (progresso.conquistas.isEmpty()) "Conquistas" else "Conquistas · ${progresso.conquistas.size}")
        if (progresso.conquistas.isEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).border(1.dp, OrbitTokens.textLowN, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = OrbitTokens.textLowN, modifier = Modifier.size(20.dp)) }
                Spacer(Modifier.width(14.dp))
                Text("Nenhuma ainda. Elas chegam quando algo marcante acontece.", color = OrbitTokens.textMidN, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        progresso.conquistas.asReversed().chunked(2).forEach { par ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                par.forEach { c -> Box(Modifier.weight(1f)) { Medalha(c) } }
                if (par.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Contas como cartões empilhados: toque num de trás pra trazer pra frente. */
@Composable
private fun PilhaDeCartoes(contas: List<Pair<String, String>>) {
    var frente by remember(contas) { mutableIntStateOf(0) }
    val ordem = contas.indices.filter { it != frente } + frente
    val passo = 58.dp
    Box(Modifier.fillMaxWidth()) {
        ordem.forEachIndexed { pos, i ->
            val (nome, valor) = contas[i]
            val forma = RoundedCornerShape(20.dp)
            Column(
                Modifier
                    .padding(top = passo * pos)
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(forma)
                    .background(Brush.linearGradient(CORES_CARTAO[i % CORES_CARTAO.size]))
                    .border(1.dp, Color(0x1FFFFFFF), forma)
                    .orbitPressable(onClick = { frente = i })
                    .padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(nome, color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(Modifier.size(width = 28.dp, height = 20.dp).clip(RoundedCornerShape(4.dp)).background(Perola.copy(alpha = 0.55f)))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    valor.ifBlank { nome },
                    color = OrbitTokens.textHiN,
                    fontSize = if (valor.isNotBlank()) 28.sp else 16.sp,
                    fontFamily = FontFamily.Serif,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("•••• ${(abs(nome.hashCode()) % 9000 + 1000)}", color = OrbitTokens.textLowN, fontSize = 11.sp, letterSpacing = 1.5.sp)
            }
        }
    }
}

@Composable
private fun CartaoTrabalho(trabalho: String, vida: Vida.EstadoVida, moeda: String, onAcao: ((String) -> Unit)?) {
    val forma = RoundedCornerShape(18.dp)
    val emp = vida.emprego
    val partes = if (emp != null) {
        listOfNotNull(
            emp.cargo,
            emp.empresa.ifBlank { null },
            emp.centavos.takeIf { it > 0 }?.let { MundoRepository.emReais(it, moeda) + " por " + if (emp.periodo == "mes") "mês" else emp.periodo },
            horarioDoEmprego(emp),
        )
    } else trabalho.split(" — ").map { it.trim() }.filter { it.isNotBlank() }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(OrbitTokens.graphiteRaised), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Work, contentDescription = null, tint = Perola, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(partes.firstOrNull() ?: "Sem trabalho por enquanto", color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                partes.drop(1).forEach { Text(it, color = OrbitTokens.textMidN, fontSize = 12.sp, lineHeight = 17.sp) }
            }
        }
        if (emp != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Desempenho", color = OrbitTokens.textLowN, fontSize = 12.sp, modifier = Modifier.width(92.dp))
                BarrinhaEnergia(emp.desempenho, Modifier.weight(1f), cor = if (emp.desempenho < 30) VermelhoSuave else Perola)
                Spacer(Modifier.width(8.dp))
                Text("${emp.desempenho}", color = OrbitTokens.textMidN, fontSize = 12.sp)
            }
            val linhas = buildList {
                vida.diasAtePagamento()?.let { add(if (emp.centavos > 0) "Próximo pagamento em $it dia${if (it == 1) "" else "s"}" else "Salário ainda não combinado") }
                if (vida.faltasNoPeriodo > 0) add("${vida.faltasNoPeriodo} falta${if (vida.faltasNoPeriodo == 1) "" else "s"} neste período (desconta)")
                if (emp.faltasSeguidas >= 3) add("Risco de demissão")
            }
            linhas.forEach { Text(it, color = if (it.startsWith("Risco")) VermelhoSuave else OrbitTokens.textMidN, fontSize = 12.sp) }
        }
        if (onAcao != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (emp != null || trabalho.isNotBlank()) {
                    Chip("Ir trabalhar") { onAcao("*Vou trabalhar no meu turno (${emp?.cargo ?: trabalho.substringBefore(" — ")}).*") }
                    Chip("Pedir mais horas") { onAcao("*Peço pra pegar mais horas no trabalho.*") }
                } else {
                    Chip("Procurar trabalho") { onAcao("*Procuro um trabalho de meio período: olho anúncios, pergunto por aí e mando currículo.*") }
                }
            }
        }
    }
}

private fun horarioDoEmprego(e: Vida.Emprego): String? {
    val nomes = listOf("dom", "seg", "ter", "qua", "qui", "sex", "sáb")
    val dias = e.dias.sorted()
    val textoDias = when {
        dias.size == 7 -> "todo dia"
        dias.size > 2 && dias.zipWithNext().all { (a, b) -> b == a + 1 } -> nomes[dias.first()] + " a " + nomes[dias.last()]
        else -> dias.joinToString(", ") { nomes[it] }
    }
    fun h(m: Int) = "%02d:%02d".format(m / 60, m % 60)
    val horas = if (e.inicio != null && e.fim != null) " · ${h(e.inicio)}–${h(e.fim)}" else ""
    return (textoDias + horas).ifBlank { null }
}

/** Experiência por área e as vagas da semana, com a chance que o app calcula. */
@Composable
private fun CarreiraEVagas(mundoId: String, vida: Vida.EstadoVida) {
    val moeda = MundoRepository.moeda(mundoId)
    val vagas = remember(vida.dia / 7, vida.habilidades, mundoId) { MundoRepository.vagas(mundoId) }
    val indicacao = remember(vida.dia) { MundoRepository.indicacao(mundoId) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val exp = vida.habilidades.entries.sortedByDescending { it.value }.take(4)
        if (exp.isNotEmpty()) {
            TituloSecao("Experiência")
            exp.forEach { (area, horas) ->
                val nivel = (horas / Carreira.HORAS_POR_NIVEL).toInt()
                val resto = ((horas % Carreira.HORAS_POR_NIVEL) / Carreira.HORAS_POR_NIVEL * 100).toInt()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(area, color = OrbitTokens.textMidN, fontSize = 13.sp, modifier = Modifier.width(110.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BarrinhaEnergia(resto, Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    Text("nível $nivel", color = OrbitTokens.textHiN, fontSize = 12.sp)
                }
            }
        }
        TituloSecao("Vagas da semana")
        if (indicacao != null) Text("$indicacao pode te indicar (+20% de chance).", color = OrbitTokens.textLowN, fontSize = 12.sp)
        CartaoGrupo {
            vagas.forEachIndexed { i, v ->
                if (i > 0) FioGrupo()
                val ja = v.id in vida.candidaturas
                val chance = Carreira.chance(vida, v, indicacao != null)
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(v.cargo, color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("${v.empresa} · ${MundoRepository.emReais(v.centavos, moeda)}/mês", color = OrbitTokens.textMidN, fontSize = 12.sp)
                        Text("${v.area}${if (v.requisito > 0) " nível ${v.requisito}" else ", sem experiência"} · $chance% de chance", color = OrbitTokens.textLowN, fontSize = 11.5.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    if (ja) {
                        Text("Já tentou", color = OrbitTokens.textLowN, fontSize = 12.sp)
                    } else {
                        Chip("Candidatar") { MundoRepository.candidatar(mundoId, v) }
                    }
                }
            }
        }
        Text("Novas vagas toda semana da história. O resultado sai na hora e o narrador conta na próxima cena.", color = OrbitTokens.textLowN, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

/** Contas fixas: o app cobra no dia certo. */
@Composable
private fun CartaoCustos(custos: List<Vida.Custo>, moeda: String, vida: Vida.EstadoVida) {
    val forma = RoundedCornerShape(18.dp)
    val faltam = ((Vida.DIA_CONTAS - vida.diaDoMes + 30) % 30).let { if (it == 0) 30 else it }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Contas fixas", color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text("vencem em $faltam dia${if (faltam == 1) "" else "s"}", color = OrbitTokens.textLowN, fontSize = 12.sp)
        }
        custos.forEach { c ->
            Row {
                Text(c.nome, color = OrbitTokens.textMidN, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(MundoRepository.emReais(c.centavos, moeda) + if (c.periodo == "mes") "/mês" else "/sem", color = OrbitTokens.textMidN, fontSize = 13.sp)
            }
        }
        val total = custos.sumOf { if (it.periodo == "mes") it.centavos else it.centavos * 4 }
        Row {
            Text("Por mês", color = OrbitTokens.textLowN, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(MundoRepository.emReais(total, moeda), color = OrbitTokens.textHiN, fontSize = 13.sp)
        }
    }
}

@Composable
private fun Medalha(c: MundoRepository.Conquista) {
    val forma = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, Perola.copy(alpha = 0.2f), forma)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Perola.copy(alpha = 0.35f), Color(0xFF2A2925)))),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Perola, modifier = Modifier.size(20.dp)) }
        Text(c.titulo, color = OrbitTokens.textHiN, fontSize = 13.sp, lineHeight = 17.sp, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (c.quando.isNotBlank()) Text(c.quando, color = OrbitTokens.textLowN, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

// ───────────── Mapa ─────────────

/** Posição estável de um lugar no mapa (0..1), espalhada ao redor de você. */
private fun posicaoNoMapa(i: Int, nome: String): Offset {
    val angulo = i * 2.39996f + (abs(nome.hashCode()) % 100) / 100f * 0.6f
    val raio = 0.24f + ((abs(nome.hashCode()) / 7) % 100) / 100f * 0.16f
    val x = (0.5f + cos(angulo) * raio * 1.15f).coerceIn(0.2f, 0.8f)
    val y = (0.5f + sin(angulo) * raio).coerceIn(0.12f, 0.88f)
    return Offset(x, y)
}

@Composable
private fun AbaMapa(e: MundoRepository.Estado, progresso: MundoRepository.Progresso, onAcao: ((String) -> Unit)?) {
    val aqui = MundoRepository.lugarCurto(e.local)
    val lugares = progresso.lugares.filterNot { it.equals(aqui, ignoreCase = true) }.asReversed()
    val noMapa = lugares.take(7)
    val pulso = rememberInfiniteTransition(label = "voce")
    val onda by pulso.animateFloat(0f, 1f, infiniteRepeatable(tween<Float>(2200), RepeatMode.Restart), label = "onda")
    val forma = RoundedCornerShape(24.dp)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(320.dp)
            .clip(forma)
            .background(Color(0xFF191B1E))
            .border(1.dp, OrbitTokens.graphiteHair, forma),
    ) {
        val w = maxWidth
        val h = maxHeight
        Canvas(Modifier.fillMaxSize()) {
            // Ruas de fundo: uma grade torta, só pra dar chão.
            val rua = Color(0x0DFFFFFF)
            for (k in 1..5) {
                val y = size.height * k / 6f
                drawLine(rua, Offset(0f, y + 12f * sin(k.toFloat())), Offset(size.width, y - 10f * cos(k.toFloat())), strokeWidth = 7f)
            }
            for (k in 1..3) {
                val x = size.width * k / 4f
                drawLine(rua, Offset(x - 18f, 0f), Offset(x + 14f, size.height), strokeWidth = 7f)
            }
            val centro = Offset(size.width / 2, size.height / 2)
            noMapa.forEachIndexed { i, nome ->
                val p = posicaoNoMapa(i, nome)
                drawLine(
                    Perola.copy(alpha = 0.35f), centro, Offset(p.x * size.width, p.y * size.height),
                    strokeWidth = 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
                )
            }
            drawCircle(Perola.copy(alpha = 0.35f * (1f - onda)), radius = 10.dp.toPx() + 26.dp.toPx() * onda, center = centro)
            drawCircle(Perola, radius = 7.dp.toPx(), center = centro)
            drawCircle(FundoPainel, radius = 3.dp.toPx(), center = centro)
        }
        noMapa.forEachIndexed { i, nome ->
            val p = posicaoNoMapa(i, nome)
            Column(
                Modifier
                    .offset(x = w * p.x - 55.dp, y = h * p.y - 6.dp)
                    .width(110.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .orbitPressable(onClick = { onAcao?.invoke("*Vou até $nome.*") }),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(OrbitTokens.graphiteRaised).border(2.dp, Perola.copy(alpha = 0.7f), CircleShape))
                Text(nome, color = OrbitTokens.textHiN, fontSize = 11.sp, lineHeight = 13.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(
            Modifier.offset(x = w / 2 - 60.dp, y = h / 2 + 14.dp).width(120.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("você", color = Perola, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            if (aqui.isNotBlank()) Text(aqui, color = OrbitTokens.textMidN, fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TituloSecao("Pra onde ir")
        if (lugares.isEmpty()) {
            Text("Conforme você anda pelo mundo, os lugares aparecem no mapa.", color = OrbitTokens.textMidN, fontSize = 13.sp)
        }
        lugares.forEach { l ->
            val compromisso = e.compromissos.firstOrNull { it.contains(l, ignoreCase = true) }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(OrbitTokens.graphiteSurf)
                    .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(16.dp))
                    .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Place, contentDescription = null, tint = OrbitTokens.textMidN, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(l, color = OrbitTokens.textHiN, fontSize = 14.sp)
                    if (compromisso != null) Text(compromisso, color = Perola, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (onAcao != null) {
                    Text(
                        "Ir",
                        color = Color(0xFF111112),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(Perola)
                            .orbitPressable(onClick = { onAcao("*Vou até $l.*") })
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

// ───────────── Pessoas ─────────────

private data class Relacao(val nome: String, val valor: Int?, val nota: String)

/** «Derek 70 amigo de sempre» → Relacao(Derek, 70, amigo de sempre). */
private fun lerRelacao(r: String): Relacao {
    val m = Regex("^(.+?)\\s*[:—–-]?\\s*(\\d{1,3})\\b\\s*[:—–-]?\\s*(.*)$").find(r.trim())
    val nome = m?.groupValues?.get(1)?.trim()?.trimEnd(':', '-', '—') ?: r.trim()
    // Acima de 100 vale: é o vínculo que foi além do máximo.
    val valor = m?.groupValues?.get(2)?.toIntOrNull()?.coerceAtLeast(0)
    val nota = m?.groupValues?.get(3).orEmpty().trim().trimStart('(', '—', '-', ' ').trimEnd(')')
    return Relacao(nome, valor, nota)
}

@Composable
private fun AbaPessoas(mundoId: String, e: MundoRepository.Estado, onMensagem: ((String) -> Unit)?) {
    val todas by MundoRepository.pessoas.collectAsState()
    val celulares by MundoRepository.celulares.collectAsState()
    val sessoes by MundoRepository.sessoes.collectAsState()
    val noticias by MundoRepository.noticias.collectAsState()
    val relacoes = e.relacoes.map(::lerRelacao)
    val fichas = todas[mundoId].orEmpty()
    fun relacaoDe(nome: String) = relacoes.firstOrNull { it.nome.substringBefore(' ').equals(nome.substringBefore(' '), ignoreCase = true) }
    // Quem tem ficha, mais quem só aparece nas relações.
    val nomes = (fichas.sortedByDescending { (relacaoDe(it.nome)?.valor ?: -1) * 1000 + it.momentos.size + it.fatos.size }.map { it.nome } +
        relacoes.map { it.nome }.filter { n -> fichas.none { it.primeiro.equals(n.substringBefore(' '), ignoreCase = true) } })
    val falas = sessoes[mundoId].orEmpty()
    val perto = remember(falas.size, nomes) { nomes.filter { MundoRepository.pertoDeVoce(mundoId, it) }.toSet() }
    if (nomes.isEmpty()) {
        Text(
            "Cada pessoa que aparece na história ganha uma ficha aqui, sozinha: quem é, jeito, relação com você, fatos e momentos.",
            color = OrbitTokens.textMidN, fontSize = 13.sp, lineHeight = 18.sp,
        )
        return
    }
    MapaDeGente(nomes.take(8), ::relacaoDe, perto)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TituloSecao("Quem você conhece · ${nomes.size}")
        nomes.forEach { nome ->
            val ficha = fichas.firstOrNull { it.nome == nome }
            val msgs = celulares[mundoId]?.conversas?.entries
                ?.firstOrNull { it.key.substringBefore(' ').equals(nome.substringBefore(' '), ignoreCase = true) }
            val sabe = remember(noticias, nome) { MundoRepository.noticiasDe(mundoId, nome).map { (n, como) -> n.fato to como } }
            CartaoGente(
                nome, ficha, relacaoDe(nome), nome in perto, msgs?.value.orEmpty(), sabe, onMensagem?.let { f -> { f(msgs?.key ?: nome) } },
                onLaco = { MundoRepository.definirVinculo(mundoId, nome, it) },
            )
        }
    }
}

/** Você no centro; quanto mais perto do centro, mais forte a relação. Quem está na cena brilha. */
@Composable
private fun MapaDeGente(nomes: List<String>, relacaoDe: (String) -> Relacao?, perto: Set<String>) {
    val forma = RoundedCornerShape(24.dp)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(260.dp)
            .clip(forma)
            .background(Color(0xFF191B1E))
            .border(1.dp, OrbitTokens.graphiteHair, forma),
    ) {
        val w = maxWidth
        val h = maxHeight
        val raioMax = minOf(w, h) / 2 - 28.dp
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height / 2)
            listOf(0.38f, 0.7f, 1f).forEach { f ->
                drawCircle(Color(0x12FFFFFF), radius = raioMax.toPx() * f, center = c, style = Stroke(1.dp.toPx()))
            }
            drawCircle(Perola, radius = 6.dp.toPx(), center = c)
        }
        nomes.forEachIndexed { i, nome ->
            val v = relacaoDe(nome)?.valor
            val f = if (v == null) 0.95f else (0.3f + (100 - v.coerceAtMost(100)) / 100f * 0.7f)
            val ang = (i * 2 * PI / nomes.size - PI / 2).toFloat()
            val x = w / 2 + raioMax * f * cos(ang)
            val y = h / 2 + raioMax * f * sin(ang)
            val aqui = nome in perto
            Column(
                Modifier.offset(x = x - 36.dp, y = y - 17.dp).width(72.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .then(if (aqui) Modifier.border(2.dp, Perola, CircleShape) else Modifier),
                ) { MonogramaPersonagem(nome, tamanho = 34) }
                Text(
                    nome.substringBefore(' '),
                    color = if (aqui) Perola else OrbitTokens.textMidN,
                    fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text("você", color = Perola, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.offset(x = w / 2 - 11.dp, y = h / 2 + 8.dp))
        Text(
            "mais perto = relação mais forte",
            color = OrbitTokens.textLowN, fontSize = 10.sp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
        )
    }
}

@Composable
private fun CartaoGente(
    nome: String,
    p: MundoRepository.Pessoa?,
    r: Relacao?,
    aqui: Boolean,
    msgs: List<MundoRepository.MsgCel>,
    sabe: List<Pair<String, String>>,
    onMensagem: (() -> Unit)?,
    onLaco: (String) -> Unit = {},
) {
    var aberto by remember { mutableStateOf(false) }
    var editandoLaco by remember { mutableStateOf(false) }
    if (editandoLaco) {
        DialogoEditarTexto(
            titulo = "Laço com você",
            inicial = p?.vinculo.orEmpty(),
            dica = "Ex.: mãe da Isabella; sua sogra (você é o genro dela)",
            linhas = 2,
            onSalvar = { onLaco(it); editandoLaco = false },
            onFechar = { editandoLaco = false },
        )
    }
    val forma = RoundedCornerShape(20.dp)
    val primeiro = nome.substringBefore(' ')
    Column(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, if (aqui) Perola.copy(alpha = 0.35f) else OrbitTokens.graphiteHair, forma)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MonogramaPersonagem(nome, tamanho = 42)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(nome, color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f, fill = false))
                    if (aqui) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "aqui com você",
                            color = Color(0xFF111112), fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(Perola).padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                val sub = p?.quem?.ifBlank { null } ?: r?.nota.orEmpty()
                if (sub.isNotBlank()) Text(sub, color = OrbitTokens.textMidN, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (r?.valor != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Relação", color = OrbitTokens.textLowN, fontSize = 11.sp)
                Spacer(Modifier.width(10.dp))
                BarrinhaEnergia(r.valor, Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                if (r.valor > 100) {
                    // Passou do máximo: selo em vez de número quebrado.
                    Text(
                        "Além do máximo · ${r.valor}",
                        color = Color(0xFF17181B),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFF3E7C4), Perola)))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                } else {
                    Text("${r.valor}", color = OrbitTokens.textHiN, fontSize = 13.sp, fontFamily = FontFamily.Serif)
                }
            }
        }
        msgs.lastOrNull()?.let { m ->
            Text(
                (if (m.deMim) "Você: " else "$primeiro: ") + m.texto,
                color = OrbitTokens.textMidN, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(OrbitTokens.graphiteRaised)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onMensagem != null) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(Perola)
                        .orbitPressable(onClick = onMensagem)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = Color(0xFF111112), modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mensagem", color = Color(0xFF111112), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
            if (p != null || sabe.isNotEmpty()) Chip(if (aberto) "Fechar ficha" else "Ficha completa") { aberto = !aberto }
        }
        if (aberto && sabe.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("SABE QUE", color = OrbitTokens.textLowN, fontSize = 10.sp, letterSpacing = 0.8.sp)
                sabe.takeLast(6).asReversed().forEach { (fato, como) ->
                    Text("• $fato", color = OrbitTokens.textHiN, fontSize = 13.sp, lineHeight = 18.sp)
                    Text(como, color = OrbitTokens.textLowN, fontSize = 11.sp, modifier = Modifier.padding(start = 10.dp))
                }
            }
        }
        if (aberto && p != null) {
            @Composable
            fun bloco(titulo: String, texto: String) {
                if (texto.isBlank()) return
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(titulo.uppercase(), color = OrbitTokens.textLowN, fontSize = 10.sp, letterSpacing = 0.8.sp)
                    Text(texto, color = OrbitTokens.textHiN, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
            // O narrador usa isso pra não inverter quem é quem (sogra, namorada, chefe…). Dá pra corrigir.
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .orbitPressable(onClick = { editandoLaco = true })
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text("LAÇO COM VOCÊ", color = OrbitTokens.textLowN, fontSize = 10.sp, letterSpacing = 0.8.sp)
                Text(
                    p.vinculo.ifBlank { "Ainda não definido. Toque pra escrever." },
                    color = if (p.vinculo.isBlank()) OrbitTokens.textLowN else OrbitTokens.textHiN,
                    fontSize = 13.sp, lineHeight = 18.sp,
                )
            }
            bloco("Aparência", p.aparencia)
            bloco("Jeito", p.jeito)
            bloco("Com você", p.relacao)
            bloco("Fatos", p.fatos.takeLast(12).asReversed().joinToString("\n") { "• $it" })
            bloco("Momentos", p.momentos.takeLast(10).asReversed().joinToString("\n") { "• $it" })
            if (p.primeiraVez.isNotBlank()) Text("Conheceu: ${p.primeiraVez}", color = OrbitTokens.textLowN, fontSize = 11.sp)
        }
    }
}

/** Mana e poderes (só em mundo com poderes/magia). */
/** Fome, sono e ferimentos: o app conta com o relógio da história. */
@Composable
private fun CorpoDoUsuario(mundoId: String) {
    val todos by Corpo.dados.collectAsState()
    val c = todos[mundoId] ?: Corpo.Dados()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TituloSecao("Corpo")
        @Composable
        fun linha(rotulo: String, valor: Int, legenda: String, alerta: Boolean) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(rotulo, color = OrbitTokens.textMidN, fontSize = 13.sp, modifier = Modifier.width(64.dp))
                BarrinhaEnergia(valor, Modifier.weight(1f), cor = if (alerta) VermelhoSuave else Perola)
                Spacer(Modifier.width(10.dp))
                Text(legenda, color = if (alerta) VermelhoSuave else OrbitTokens.textMidN, fontSize = 12.sp, modifier = Modifier.width(104.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        linha("Barriga", 100 - c.fome, c.rotuloFome, c.fome >= 60)
        linha("Sono", (100 - c.acordado * 100 / (24 * 60)).coerceIn(0, 100), "acordado há ${c.horasAcordado}h", c.acordado >= 17 * 60)
        c.ferimentos.forEach { f ->
            Text("✚ ${f.nome} · ${f.gravidade}", color = if (f.gravidade == "leve") OrbitTokens.textMidN else VermelhoSuave, fontSize = 12.5.sp)
        }
    }
}

@Composable
private fun PoderesDoUsuario(e: MundoRepository.Estado) {
    val violeta = Color(0xFFA996DA)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TituloSecao("Poderes")
        e.mana?.let { m ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Mana", color = OrbitTokens.textMidN, fontSize = 13.sp, modifier = Modifier.width(52.dp))
                BarrinhaEnergia(m, Modifier.weight(1f), cor = violeta)
                Spacer(Modifier.width(10.dp))
                Text("$m", color = OrbitTokens.textHiN, fontSize = 13.sp)
            }
        }
        val hab = e.habilidades.orEmpty()
        if (hab.isEmpty()) {
            Text("Nenhum poder ainda. Treino, estudo ou um momento marcante podem despertar um.", color = OrbitTokens.textLowN, fontSize = 12.sp)
        } else {
            CartaoGrupo {
                hab.forEachIndexed { i, h ->
                    if (i > 0) FioGrupo()
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.Top) {
                        Text("✦", color = violeta, fontSize = 14.sp, modifier = Modifier.width(22.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(h.substringBefore(" — "), color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            h.substringAfter(" — ", "").takeIf { it.isNotBlank() }?.let {
                                Text(it, color = OrbitTokens.textMidN, fontSize = 12.5.sp, lineHeight = 17.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
