package com.ethan.orbitlab.ui.roleplay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.PowerOff
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.SmokingRooms
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material.icons.rounded.Close
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ethan.orbitlab.data.roleplay.MundoRepository
import com.ethan.orbitlab.data.roleplay.Sistema
import com.ethan.orbitlab.data.roleplay.RoleplayRepository
import com.ethan.orbitlab.ui.theme.OrbitMetrics
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.ui.theme.orbitPressable
import kotlinx.coroutines.launch
import com.ethan.orbitlab.data.roleplay.contatoPorNome
import com.ethan.orbitlab.data.roleplay.esperarAte
import com.ethan.orbitlab.data.roleplay.lerLinhaCelular
import com.ethan.orbitlab.data.roleplay.lerMensagem
import com.ethan.orbitlab.data.roleplay.bateriaDoCelular
import com.ethan.orbitlab.data.roleplay.definirCarregando
import com.ethan.orbitlab.data.roleplay.minutosEntre
import com.ethan.orbitlab.data.roleplay.minutosParaEncher
import com.ethan.orbitlab.data.roleplay.textoMinutos
import com.ethan.orbitlab.data.roleplay.atualizarMemoria
import com.ethan.orbitlab.data.roleplay.reconstruirMemoria
import com.ethan.orbitlab.data.roleplay.ehNarracao

// ───────────── Lista (seção «Mundos») ─────────────

/** Cartões dos mundos no topo da lista: o último aberto em destaque, os outros em grade. */
internal fun LazyListScope.secaoMundos(
    mundos: List<MundoRepository.Mundo>,
    memorias: Map<String, MundoRepository.Memoria>,
    onAbrir: (String) -> Unit,
    onEditar: (String) -> Unit,
    onNovo: () -> Unit,
) {
    val recentes = MundoRepository.recentes.value
    val ordem = mundos.sortedBy { m -> recentes.indexOf(m.id).let { if (it < 0) Int.MAX_VALUE else it } }
    val destaque = ordem.firstOrNull()
    if (destaque != null) {
        item(key = "mundo-destaque-" + destaque.id) {
            CartaoContinuar(destaque, memorias[destaque.id], onClick = { onAbrir(destaque.id) }, onLongClick = { onEditar(destaque.id) })
        }
    }
    val resto: List<MundoRepository.Mundo?> = ordem.drop(1) + listOf(null)
    resto.chunked(2).forEachIndexed { n, par ->
        item(key = "mundos-linha-$n") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                par.forEach { m ->
                    Box(Modifier.weight(1f)) {
                        if (m == null) {
                            CartaoNovoMundo(onNovo)
                        } else {
                            CartaoMundoPequeno(m, memorias[m.id], onClick = { onAbrir(m.id) }, onLongClick = { onEditar(m.id) })
                        }
                    }
                }
                if (par.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** «12:26 · garoa» a partir do estado (ou da memória, se o jogo não tem estado ainda). */
private fun ondeQuando(e: MundoRepository.Estado?, mem: MundoRepository.Memoria?): String {
    val partes = listOfNotNull(
        e?.local?.takeIf { it.isNotBlank() }?.let { MundoRepository.lugarCurto(it) },
        e?.hora?.takeIf { it.isNotBlank() },
        e?.clima?.takeIf { it.isNotBlank() },
    )
    return partes.joinToString(" · ").ifBlank { mem?.local.orEmpty() }
}

/** Primeira frase boa da última narração, sem marcação. */
private fun ultimaLinha(falas: List<RoleplayRepository.Fala>): String {
    val f = falas.lastOrNull { !it.doUsuario && it.falanteId != MundoRepository.CELULAR && it.falanteId != MundoRepository.GESTO }
        ?: return ""
    val limpo = MundoRepository.semEstado(f.texto)
        .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
        .replace("*", "")
        .replace(Regex("\\s+"), " ")
        .trim()
    val corte = limpo.takeLast(260)
    val inicio = corte.indexOfFirst { it.isUpperCase() || it == '“' || it == '"' }.coerceAtLeast(0)
    return corte.substring(inicio).trim()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CartaoContinuar(m: MundoRepository.Mundo, mem: MundoRepository.Memoria?, onClick: () -> Unit, onLongClick: () -> Unit) {
    val estados by MundoRepository.estados.collectAsState()
    val sessoes by MundoRepository.sessoes.collectAsState()
    val pessoas by MundoRepository.pessoas.collectAsState()
    val e = estados[m.id]
    val falas = sessoes[m.id].orEmpty()
    val naCena = remember(falas) { quemNaCena(falas, 4) }
    val linha = remember(falas) { ultimaLinha(falas) }
    val outros = (pessoas[m.id].orEmpty().size - naCena.size).coerceAtLeast(0)
    val forma = RoundedCornerShape(24.dp)
    val cor = corDaHora(e?.hora.orEmpty())
    Column(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .background(Brush.verticalGradient(0f to cor.copy(alpha = 0.28f), 0.6f to Color.Transparent))
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (falas.isNotEmpty()) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color(0x66000000))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF6FCF97)))
                Spacer(Modifier.width(7.dp))
                Text("Continuar de onde parou", color = OrbitTokens.textHiN, fontSize = 12.sp)
            }
            Spacer(Modifier.height(10.dp))
        }
        Text(
            m.titulo.ifBlank { "Mundo sem nome" },
            color = OrbitTokens.textHiN,
            fontSize = 24.sp,
            fontFamily = FontFamily.Serif,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val onde = ondeQuando(e, mem)
        if (onde.isNotBlank()) Text(onde, color = OrbitTokens.textMidN, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val corpo = linha.ifBlank { m.premissa }
        if (corpo.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                corpo,
                color = CoresCena.Narracao,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                fontFamily = FontFamily.Serif,
                fontStyle = if (linha.isNotBlank()) androidx.compose.ui.text.font.FontStyle.Italic else null,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (naCena.isNotEmpty() || falas.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                naCena.forEachIndexed { i, nome ->
                    Box(
                        Modifier
                            .padding(start = if (i == 0) 0.dp else 0.dp)
                            .offset(x = (-8 * i).dp)
                            .border(2.dp, OrbitTokens.graphiteSurf, CircleShape),
                    ) { RostoPessoa(m.id, nome, tamanho = 28) }
                }
                if (outros > 0) {
                    Text("+$outros pessoas", color = OrbitTokens.textLowN, fontSize = 12.sp, modifier = Modifier.offset(x = (-8 * naCena.size + 6).dp))
                }
                Spacer(Modifier.weight(1f))
                if (falas.isNotEmpty()) Text("${falas.size} trechos", color = OrbitTokens.textLowN, fontSize = 12.sp)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CartaoMundoPequeno(m: MundoRepository.Mundo, mem: MundoRepository.Memoria?, onClick: () -> Unit, onLongClick: () -> Unit) {
    val estados by MundoRepository.estados.collectAsState()
    val e = estados[m.id]
    val forma = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .height(136.dp)
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.verticalGradient(listOf(corDaHora(e?.hora.orEmpty()).copy(alpha = 0.45f), OrbitTokens.graphiteRaised))),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            m.titulo.ifBlank { "Mundo sem nome" },
            color = OrbitTokens.textHiN,
            fontSize = 16.sp,
            fontFamily = FontFamily.Serif,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val onde = ondeQuando(e, mem).ifBlank { "Ainda não começou" }
        Text(onde, color = OrbitTokens.textLowN, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CartaoNovoMundo(onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .height(136.dp)
            .bordaTracejada(20.dp)
            .clip(RoundedCornerShape(20.dp))
            .orbitPressable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(OrbitTokens.graphiteRaised),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Add, contentDescription = null, tint = OrbitTokens.textHiN, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.height(10.dp))
        Text("Novo mundo", color = OrbitTokens.textHiN, fontSize = 14.sp)
        Text("Conte a ideia, a IA monta", color = OrbitTokens.textLowN, fontSize = 11.5.sp)
    }
}

/** Borda tracejada fina (pro «novo»). */
internal fun Modifier.bordaTracejada(raio: androidx.compose.ui.unit.Dp): Modifier = this.drawBehind {
    val r = raio.toPx()
    drawRoundRect(
        color = Color(0xFF34363C),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
        style = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.dp.toPx(),
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
        ),
    )
}

// ───────────── Editor ─────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditorMundo(
    id: String?,
    onBack: () -> Unit,
    onSalvo: (String) -> Unit,
    onCriarPersonagem: (String) -> Unit,
    rascunho: RoleplayRepository.RascunhoMundo? = null,
    onConversar: (RoleplayRepository.RascunhoMundo) -> Unit = {},
) {
    val existente = remember(id) { MundoRepository.mundos.value.firstOrNull { it.id == id } }
    val biblioteca by RoleplayRepository.personagens.collectAsState()
    var ideia by remember { mutableStateOf("") }
    var titulo by remember { mutableStateOf(rascunho?.titulo ?: existente?.titulo.orEmpty()) }
    var premissa by remember { mutableStateOf(rascunho?.premissa ?: existente?.premissa.orEmpty()) }
    var voce by remember { mutableStateOf(rascunho?.voce ?: existente?.voce.orEmpty()) }
    var abertura by remember { mutableStateOf(rascunho?.abertura ?: existente?.abertura.orEmpty()) }
    var elenco by remember { mutableStateOf(existente?.elenco.orEmpty().toSet()) }
    var jogo by remember { mutableStateOf(existente?.jogo ?: true) }
    var justo by remember { mutableStateOf(existente?.justo ?: false) }
    var adulto by remember { mutableStateOf(existente?.adulto ?: false) }
    var epoca by remember { mutableStateOf(rascunho?.epoca?.ifBlank { null } ?: existente?.epoca.orEmpty()) }
    var poderes by remember { mutableStateOf(rascunho?.poderes ?: existente?.poderes ?: false) }
    var tamanho by remember { mutableStateOf(existente?.tamanho.orEmpty()) }
    // null = o app decide pela premissa; mexer no interruptor fixa a escolha.
    var sistema by remember { mutableStateOf(existente?.sistema) }
    var desenvolvendo by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var confirmarApagar by remember { mutableStateOf(false) }
    var antesDoAjuste by remember { mutableStateOf<MundoRepository.Rascunho?>(null) }
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        val salvar = {
            if (titulo.isNotBlank() || premissa.isNotBlank()) {
                onSalvo(MundoRepository.salvarMundo(id, titulo, premissa, voce, abertura, elenco.toList(), jogo, justo, adulto, epoca, poderes, tamanho, sistema))
            }
        }
        Cabecalho(
            if (existente == null) "Novo mundo" else "Editar mundo",
            existente?.titulo?.ifBlank { null },
            onBack,
        ) { BotaoTopo("Salvar") { salvar() } }
        Column(
            Modifier.padding(start = OrbitMetrics.pagePadding, end = OrbitMetrics.pagePadding, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Conversar com a IA: perguntas, ideias e, no fim, a ficha do mundo (como no criador de personagem).
            val novo = premissa.isBlank()
            Column(
                Modifier
                    .fillMaxWidth()
                    .fundoIA()
                    .orbitPressable(onClick = { onConversar(RoleplayRepository.RascunhoMundo(titulo, premissa, voce, abertura, epoca, poderes)) })
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TituloIA(if (novo) "Criar conversando com a IA" else "Desenvolver conversando com a IA")
                Text(
                    if (novo) "Conta a ideia e a IA pergunta o resto: lugares, gente, regras, poderes. No fim, escreve o mundo pra você."
                    else "A IA já conhece este mundo. Aprofunde lugares, gente, regras ou conflitos conversando.",
                    color = OrbitTokens.textMidN,
                    fontSize = 13.sp,
                )
            }
            if (rascunho != null && rascunho.premissa.isNotBlank() && rascunho.premissa != existente?.premissa) {
                Text("Mundo preenchido pela conversa. Confira e salve.", color = OrbitTokens.textLowN, fontSize = 12.sp)
            }
            // Atalho: escreve a ideia solta e a IA monta o resto de uma vez (só enquanto o mundo está vazio).
            if (novo) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(OrbitTokens.graphiteSurf)
                        .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Ou de uma vez", color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "Escreve a ideia do jeito que vier e a IA preenche tudo direto, sem perguntas.",
                        color = OrbitTokens.textMidN,
                        fontSize = 13.sp,
                    )
                    Campo("Ideia", ideia, { ideia = it }, "Ex.: república de estudantes em Curitiba, primeiro semestre", linhas = 3)
                    BotaoPilula(if (desenvolvendo) "Desenvolvendo…" else "Desenvolver", cheio = ideia.isNotBlank() && !desenvolvendo) {
                        if (desenvolvendo || ideia.isBlank()) return@BotaoPilula
                        desenvolvendo = true
                        aviso = null
                        scope.launch {
                            MundoRepository.desenvolver(ideia, voce)
                                .onSuccess { r ->
                                    if (r.titulo.isNotBlank()) titulo = r.titulo
                                    premissa = r.premissa
                                    if (r.voce.isNotBlank()) voce = r.voce
                                    if (r.abertura.isNotBlank()) abertura = r.abertura
                                    aviso = "Pronto. Ajuste o que quiser e salve."
                                }
                                .onFailure { aviso = it.message ?: "Não deu certo. Tenta de novo." }
                            desenvolvendo = false
                        }
                    }
                    aviso?.let { Text(it, color = OrbitTokens.textMidN, fontSize = 13.sp) }
                }
            } else {
                CartaoAjuste(
                    titulo = "Ajustar com a IA",
                    dica = "Diz só o que mudar. O resto do mundo fica como está.",
                    exemplo = "Ex.: muda a cidade pra Curitiba e adiciona uma colega de quarto",
                    podeDesfazer = antesDoAjuste != null,
                    onDesfazer = {
                        antesDoAjuste?.let { titulo = it.titulo; premissa = it.premissa; voce = it.voce; abertura = it.abertura }
                        antesDoAjuste = null
                    },
                ) { pedido ->
                    val antes = MundoRepository.Rascunho(titulo, premissa, voce, abertura)
                    MundoRepository.ajustar(antes, pedido).fold(
                        onSuccess = { r ->
                            antesDoAjuste = antes
                            titulo = r.titulo
                            premissa = r.premissa
                            voce = r.voce
                            abertura = r.abertura
                            null
                        },
                        onFailure = { it.message ?: "Não deu certo. Tenta de novo." },
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloSecao("O mundo")
                Campo("Nome", titulo, { titulo = it }, "Ex.: Rua Augusta, 2026")
                Campo(
                    "Premissa",
                    premissa,
                    { premissa = it },
                    "Cenário, época, tom, regras, lugares, quem vive ali, o que está acontecendo",
                    linhas = 6,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloSecao("Você")
                Campo("Quem é você aqui", voce, { voce = it }, "Seu personagem: nome, idade, o que faz, situação", linhas = 3)
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloSecao("Começo")
                Campo("Abertura (opcional)", abertura, { abertura = it }, "A primeira cena. Vazio = o narrador cria", linhas = 3)
            }
            if (biblioteca.isNotEmpty() || existente != null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TituloSecao("Quem vive aqui")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        biblioteca.forEach { p ->
                            val marcado = p.id in elenco
                            val forma = RoundedCornerShape(99.dp)
                            Row(
                                Modifier
                                    .clip(forma)
                                    .then(if (marcado) Modifier.background(Perola) else Modifier.border(1.dp, OrbitTokens.graphiteHair, forma))
                                    .orbitPressable(onClick = { elenco = if (marcado) elenco - p.id else elenco + p.id })
                                    .padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MonogramaPersonagem(p.nome, tamanho = 26, cor = corDoNome(p.nome))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    p.nome.ifBlank { "Personagem" },
                                    color = if (marcado) Color(0xFF111112) else OrbitTokens.textHiN,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                        if (existente != null) {
                            Row(
                                Modifier
                                    .bordaTracejada(99.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .orbitPressable(onClick = { onCriarPersonagem(existente.id) })
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = Perola, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Criar personagem", color = Perola, fontSize = 13.sp)
                            }
                        }
                    }
                    Text(
                        "Marcados entram na história quando fizer sentido. O resto do povo o narrador inventa.",
                        color = OrbitTokens.textLowN,
                        fontSize = 12.sp,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloSecao("Época")
                val deduzida = MundoRepository.Epoca.deduzir("$premissa $titulo")
                val atual = MundoRepository.Epoca.de(epoca) ?: deduzida
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MundoRepository.Epoca.entries.forEach { ep ->
                        ChipEscolha(ep.rotulo, ep == atual) { epoca = ep.chave }
                    }
                }
                Text(
                    when (atual) {
                        MundoRepository.Epoca.ATUAL -> "Celular, banco, e-mail, fotos e Mural."
                        MundoRepository.Epoca.FUTURO -> "O celular vira o comunicador da época; moeda em créditos (ou a da premissa)."
                        else -> "Sem celular: recados por carta e mensageiro, moedas na bolsa, hora do jeito da época."
                    } + if (epoca.isBlank()) " Detectada pela premissa." else "",
                    color = OrbitTokens.textLowN,
                    fontSize = 12.sp,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloSecao("Tamanho da narração")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipEscolha("Curta", tamanho == "curto") { tamanho = "curto" }
                    ChipEscolha("Média", tamanho.isBlank()) { tamanho = "" }
                    ChipEscolha("Longa", tamanho == "longo") { tamanho = "longo" }
                }
                Text(
                    when (tamanho) {
                        "curto" -> "Um ou dois parágrafos por vez: mais rápido e mais barato, bom pra conversa."
                        "longo" -> "Até seis parágrafos, com mais ambiente e diálogo. Custa mais por narração."
                        else -> "De um a quatro parágrafos curtos."
                    },
                    color = OrbitTokens.textLowN,
                    fontSize = 12.sp,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloSecao("Regras")
                CartaoGrupo {
                    LinhaRegra(
                        "Modo jogo",
                        "Hora, dinheiro, energia, inventário, relações, objetivos, dado e sugestões de jogada.",
                        jogo,
                    ) { jogo = it }
                    if (jogo) {
                        FioGrupo()
                        LinhaRegra(
                            "Modo justo",
                            if (justo) "Dinheiro, casa e coisas só se conquistam jogando." else "O que você declarar sobre seu personagem vale na hora.",
                            justo,
                            recuo = true,
                        ) { justo = it }
                        FioGrupo()
                        val temSistema = sistema ?: (Sistema.noMundo(titulo, premissa) || (existente != null && Sistema.tem(existente.id)))
                        LinhaRegra(
                            "Sistema de missões e pontos",
                            if (temSistema) "O app guarda missões, pontos e recompensas; cada missão paga uma vez." else "Pra histórias em que um Sistema dá missões e recompensas.",
                            temSistema,
                            recuo = true,
                        ) { sistema = it }
                    }
                    FioGrupo()
                    LinhaRegra(
                        "Poderes ou magia",
                        if (poderes) "Mana e habilidades no painel; usar poder cansa e tem risco." else "Ninguém tem poderes, a não ser que a premissa diga.",
                        poderes,
                    ) { poderes = it }
                    FioGrupo()
                    LinhaRegra(
                        "Conteúdo adulto (+18)",
                        if (adulto) "Cenas íntimas entre adultos narradas por completo. Todos maiores de idade." else "Cenas íntimas ficam a critério do modelo (costumam cortar).",
                        adulto,
                    ) { adulto = it }
                }
            }
            if (existente != null) TextoApagar("Apagar mundo") { confirmarApagar = true }
        }
    }
    if (confirmarApagar && existente != null) {
        AlertDialog(
            onDismissRequest = { confirmarApagar = false },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Apagar ${existente.titulo.ifBlank { "este mundo" }}?", color = OrbitTokens.textHiN) },
            text = { Text("O mundo, a história e a memória somem deste celular.", color = OrbitTokens.textMidN) },
            confirmButton = {
                TextButton(onClick = {
                    confirmarApagar = false
                    MundoRepository.apagarMundo(existente.id)
                    onBack()
                }) { Text("Apagar", color = Color(0xFFE8968A)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarApagar = false }) { Text("Cancelar", color = OrbitTokens.textHiN) }
            },
        )
    }
}

// ───────────── Sessão ─────────────

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun SessaoMundo(
    id: String,
    onBack: () -> Unit,
    onEditar: () -> Unit,
    onMemoria: () -> Unit,
    onCriarPersonagem: () -> Unit,
) {
    val mundos by MundoRepository.mundos.collectAsState()
    val sessoes by MundoRepository.sessoes.collectAsState()
    val memorias by MundoRepository.memorias.collectAsState()
    val gerando by MundoRepository.gerando.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val lembrando by MundoRepository.lembrando.collectAsState()
    val erro by MundoRepository.erro.collectAsState()
    val estados by MundoRepository.estados.collectAsState()
    val jogadores by MundoRepository.jogadores.collectAsState()
    val celulares by MundoRepository.celulares.collectAsState()
    val aviso by MundoRepository.aviso.collectAsState()
    val custos by MundoRepository.custos.collectAsState()
    val progressos by MundoRepository.progressos.collectAsState()
    val bateriasTodas by MundoRepository.baterias.collectAsState()
    val versoesTodas by MundoRepository.versoes.collectAsState()
    val versoes = versoesTodas[id]
    var direcaoAberta by remember { mutableStateOf(false) }
    val baterias = bateriasTodas[id]?.itens.orEmpty()
    val mundo = mundos.firstOrNull { it.id == id }
    // Relógio do mundo: anda só com a tela aberta e o app na frente.
    val ciclo = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(id, ciclo) {
        ciclo.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) { MundoRepository.rodarRelogio(id) }
    }
    val falas = sessoes[id].orEmpty()
    val estado = estados[id] ?: MundoRepository.Estado()
    val jogo = mundo?.jogo == true
    val local = estado.local.ifBlank { memorias[id]?.local.orEmpty() }
    var painelAberto by rememberSaveable(id) { mutableStateOf(false) }
    // Celular do jogo: null = fechado, "" = lista de conversas, nome = conversa aberta.
    var celularAberto by rememberSaveable(id) { mutableStateOf<String?>(null) }
    val celular = celulares[id] ?: MundoRepository.Celular()
    val jogador = jogadores[id] ?: MundoRepository.Jogador()
    var avisoNaTela by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(aviso) {
        aviso?.let {
            avisoNaTela = it
            MundoRepository.limparAviso()
        }
    }
    LaunchedEffect(avisoNaTela) {
        if (avisoNaTela != null) {
            kotlinx.coroutines.delay(3800)
            avisoNaTela = null
        }
    }
    val salvarArquivo = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/markdown"),
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(MundoRepository.exportarMarkdown(id).toByteArray()) }
            }.isSuccess
            android.widget.Toast.makeText(context, if (ok) "Sessão salva" else "Não deu pra salvar", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    // Onde cada narração aconteceu, pra marcar a troca de cena.
    val locais = remember(falas) { falas.map { if (it.doUsuario) null else MundoRepository.lerEstado(it.texto) } }
    val aqui = gerando?.mundoId == id
    val ocupado = gerando != null
    var texto by rememberSaveable(id) { mutableStateOf("") }
    var falaApagar by remember { mutableStateOf<RoleplayRepository.Fala?>(null) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var confirmarRecomecar by remember { mutableStateOf(false) }
    val lista = rememberLazyListState()

    // Acompanha o fim só enquanto você está lá embaixo. Subiu pra reler? A lista fica parada e aparece «continuar lendo».
    var seguirFim by remember(id) { mutableStateOf(true) }
    LaunchedEffect(lista) {
        androidx.compose.runtime.snapshotFlow { lista.isScrollInProgress }.collect { rolando ->
            if (!rolando) seguirFim = !lista.canScrollForward
        }
    }
    LaunchedEffect(falas.size, aqui) {
        // Sua própria jogada sempre leva pro fim.
        if (falas.lastOrNull()?.doUsuario == true) seguirFim = true
        val total = lista.layoutInfo.totalItemsCount
        if (seguirFim && total > 0) lista.animateScrollToItem(total - 1)
    }
    LaunchedEffect(gerando?.texto?.length) {
        val total = lista.layoutInfo.totalItemsCount
        if (aqui && seguirFim && total > 0) lista.scrollToItem(total - 1, Int.MAX_VALUE / 2)
    }
    val escopoLista = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(id) {
        MundoRepository.limparErro()
        MundoRepository.marcarAberto(id)
    }
    // Quem aparece falando nas últimas narrações: vai no topo («Helena e Derek na cena»).
    val naCena = remember(falas) { quemNaCena(falas) }
    var modoAcao by rememberSaveable(id) { mutableStateOf(false) }

    // Notificação de mensagem/e-mail novo com o celular fechado.
    var notificacao by remember { mutableStateOf<Pair<String, String>?>(null) }
    var naoLidasAntes by remember { mutableStateOf(celular.totalNaoLidas) }
    var porContatoAntes by remember { mutableStateOf(celular.naoLidas) }
    LaunchedEffect(celular.totalNaoLidas) {
        val agora = celular.totalNaoLidas
        if (agora > naoLidasAntes && celularAberto == null) {
            val email = celular.emails.lastOrNull { !it.lido }
            // Quem acabou de mandar: a conversa cujo número de não lidas subiu agora.
            val quem = celular.naoLidas.entries.firstOrNull { (k, v) -> v > (porContatoAntes[k] ?: 0) }?.key
            val msg = quem?.let { celular.conversas[it]?.lastOrNull() }
            val silenciada = quem != null && celular.silenciadas.any { it.equals(quem, ignoreCase = true) }
            notificacao = when {
                silenciada -> null
                quem != null && msg != null -> quem to (if (msg.texto.startsWith("📷")) "📷 Mandou uma foto" else msg.texto)
                email != null -> ("E-mail · " + email.contato) to email.assunto
                else -> null
            }
        }
        naoLidasAntes = agora
        porContatoAntes = celular.naoLidas
    }
    // Responder pelo aviso: enquanto você escreve, o aviso não some.
    var respostaRapida by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(notificacao, respostaRapida) {
        if (notificacao != null && respostaRapida == null) {
            kotlinx.coroutines.delay(4200)
            notificacao = null
        }
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        CabecalhoMundo(
            titulo = mundo?.titulo?.ifBlank { "Mundo" } ?: "Mundo",
            status = when {
                aqui -> "narrando…"
                id in lembrando -> "guardando na memória…"
                naCena.isNotEmpty() -> juntarNomes(naCena) + " na cena"
                local.isNotBlank() -> local
                else -> "com narrador"
            },
            ativo = aqui,
            naoLidas = if (jogo) celular.totalNaoLidas else null,
            antigo = mundo?.temCelular == false,
            onCelular = { celularAberto = "" },
            onBack = onBack,
            onMemoria = onMemoria,
            onEditar = onEditar,
            onRecomecar = { confirmarRecomecar = true },
            onCriarPersonagem = onCriarPersonagem,
            onCopiarTudo = {
                val texto = falas.joinToString("\n\n") { f ->
                    if (f.doUsuario) "Você: " + textoParaOuvir(f.texto) else textoParaOuvir(MundoRepository.semEstado(f.texto))
                }
                clipboard.setText(androidx.compose.ui.text.AnnotatedString(texto))
                com.ethan.orbitlab.ui.chat.avisarCopiado(context)
            },
            onSalvarMarkdown = {
                salvarArquivo.launch((mundo?.titulo?.ifBlank { null } ?: "sessao").replace(Regex("[\\\\/:*?\"<>|]"), "") + ".md")
            },
        )
        if (jogo && !estado.vazio) BarraEstado(estado) { painelAberto = true }
        // Ambiente: um véu de cor bem leve no alto, conforme a hora do dia na história.
        val corHora by androidx.compose.animation.animateColorAsState(corDaHora(estado.hora), label = "hora")
        Box(
            Modifier
                .weight(1f)
                .background(Brush.verticalGradient(0f to corHora.copy(alpha = 0.10f), 0.45f to Color.Transparent)),
        ) {
            LazyColumn(
                state = lista,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = OrbitMetrics.pagePadding, end = OrbitMetrics.pagePadding, top = 20.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                if (mundo != null && falas.isEmpty() && !aqui) {
                    item(key = "inicio") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                mundo.titulo.ifBlank { "Mundo" },
                                color = OrbitTokens.textHiN,
                                fontSize = 24.sp,
                                fontFamily = FontFamily.Serif,
                            )
                            if (mundo.premissa.isNotBlank()) {
                                Text(mundo.premissa, color = OrbitTokens.textMidN, fontSize = 14.sp, lineHeight = 21.sp, maxLines = 8, overflow = TextOverflow.Ellipsis)
                            }
                            Chip("Começar") { MundoRepository.comecar(id) }
                        }
                    }
                }
                itemsIndexed(falas, key = { _, f -> f.id }) { i, f ->
                    if (f.doUsuario) {
                        FalaRp(texto = f.texto, doUsuario = true, onLongClick = { if (!ocupado) falaApagar = f })
                    } else if (f.falanteId == MundoRepository.CELULAR) {
                        // Mensagens de celular na linha do tempo: um registro discreto, toque abre a conversa.
                        RegistroCelular(
                            f.texto,
                            onAbrir = { nome -> celularAberto = MundoRepository.contatoPorNome(id, nome) },
                            onLongClick = { if (!ocupado) falaApagar = f },
                        )
                    } else if (f.falanteId == MundoRepository.GESTO) {
                        // Reação de quem está na cena a uma mensagem discreta.
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 8.dp).combinedClickable(onClick = { celularAberto = MundoRepository.contatoPorNome(id, f.texto.trim('*', ' ').substringBefore(' ')) }, onLongClick = { if (!ocupado) falaApagar = f }),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = OrbitTokens.textLowN, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                f.texto.trim('*', ' '),
                                color = OrbitTokens.textMidN,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            )
                        }
                    } else {
                        val est = locais.getOrNull(i)
                        val anterior = locais.take(i).lastOrNull { !it?.local.isNullOrBlank() }?.local
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            if (jogo && est != null && est.hora.isNotBlank()) {
                                val horaAntes = locais.take(i).lastOrNull { !it?.hora.isNullOrBlank() }?.hora
                                val salto = horaAntes?.let { MundoRepository.minutosEntre(it, est.hora) } ?: 0
                                if (salto >= 30) SaltoDeTempo(salto)
                            }
                            if (jogo && est != null && est.local.isNotBlank() && !est.local.equals(anterior, ignoreCase = true)) {
                                TrocaDeCena(est.local, est.hora)
                            }
                            if (jogo && est != null && est.teste.isNotBlank()) SeloTeste(est.teste)
                            Narracao(id, MundoRepository.semEstado(f.texto), onLongClick = { if (!ocupado) falaApagar = f })
                            if (jogo && est != null && est.mensagens.isNotEmpty()) {
                                est.mensagens.mapNotNull { MundoRepository.lerMensagem(it) }.forEach { (nome, msg) ->
                                    MensagemChegou(nome, msg) { celularAberto = nome }
                                }
                            }
                            val tudo = if (jogo && est != null) {
                                val antes = locais.take(i).lastOrNull { it != null }
                                val mud = remember(antes, est) { MundoRepository.mudancas(antes, est) }
                                val pontos = if (Sistema.avisos(MundoRepository.semEstado(f.texto)).isEmpty()) {
                                    est.pontos.mapNotNull { Sistema.lerPonto(it) }.map { (if (it.quanto > 0) "+ " else "− ") + "${kotlin.math.abs(it.quanto)} ${it.nome}" }
                                } else emptyList()
                                mud + pontos + est.conquistas.map { "🏆 $it" }
                            } else {
                                emptyList()
                            }
                            val custo = custos[f.id]
                            if (tudo.isNotEmpty() || custo != null) LinhaMudancas(tudo, custo)
                            if (versoes != null && versoes.falaId == f.id && versoes.textos.size > 1 &&
                                falas.lastOrNull { it.doUsuario || MundoRepository.ehNarracao(it) }?.id == f.id
                            ) {
                                SeletorVersoes(versoes.atual, versoes.textos.size, habilitado = !ocupado) { n ->
                                    MundoRepository.trocarVersao(id, n)
                                }
                            }
                        }
                    }
                }
                if (aqui) {
                    item(key = "gerando") {
                        val parcial = MundoRepository.semEstado(gerando?.texto.orEmpty())
                        if (parcial.isBlank()) PontosEscrevendo() else Narracao(id, parcial, onLongClick = {})
                    }
                }
                // Ações sugeridas pelo narrador: um toque e vira sua jogada.
                if (jogo && !ocupado && falas.lastOrNull()?.doUsuario == false && estado.acoes.isNotEmpty()) {
                    item(key = "sugestoes") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TituloSecao("O que você faz?")
                            estado.acoes.forEachIndexed { n, a ->
                                AcaoSugerida(n + 1, a) { MundoRepository.enviar(id, a) }
                            }
                        }
                    }
                }
                if (erro != null) {
                    item(key = "erro") { Text(erro.orEmpty(), color = Color(0xFFE8968A), fontSize = 13.sp) }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(Brush.verticalGradient(listOf(OrbitTokens.graphiteBg, Color.Transparent))),
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = !seguirFim && lista.canScrollForward,
                enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { it / 2 },
                exit = androidx.compose.animation.fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
            ) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(OrbitTokens.graphiteRaised)
                        .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(99.dp))
                        .orbitPressable(onClick = {
                            seguirFim = true
                            escopoLista.launch {
                                val total = lista.layoutInfo.totalItemsCount
                                if (total > 0) lista.scrollToItem(total - 1, Int.MAX_VALUE / 2)
                            }
                        })
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = OrbitTokens.textHiN, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (aqui) "Acompanhar a narração" else "Continuar lendo", color = OrbitTokens.textHiN, fontSize = 13.sp)
                }
            }
        }
        // Atalhos fixos acima do campo: refazer, esperar, passar o tempo.
        if (!ocupado && falas.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = OrbitMetrics.pagePadding)
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (falas.last().doUsuario) {
                    ChipIcone(Icons.Rounded.AutoStories, "Narrar") { MundoRepository.refazer(id) }
                } else {
                    ChipIcone(Icons.Rounded.Refresh, "Refazer") { MundoRepository.refazer(id) }
                    ChipIcone(Icons.Rounded.Tune, "Refazer com nota") { direcaoAberta = true }
                    ChipIcone(Icons.Rounded.Visibility, "Esperar e observar") { MundoRepository.continuar(id) }
                    if (jogo) BotaoPassarTempo { q -> MundoRepository.passarTempo(id, q) }
                }
            }
        }
        ComposerRp(
            texto = texto,
            onTexto = { texto = it },
            dica = if (modoAcao) "O que você faz…" else "O que você diz ou faz…",
            gerando = aqui,
            habilitado = !ocupado || aqui,
            acao = modoAcao,
            onAcao = { modoAcao = it },
            onEnviar = {
                val t = texto.trim()
                MundoRepository.enviar(id, if (modoAcao && !t.startsWith("*")) "*$t*" else t)
                texto = ""
            },
            onParar = { MundoRepository.parar() },
        )
    }
        // Banners: aviso do jogo (conquista, atributo, e-mail) e notificação do celular.
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = avisoNaTela != null,
                enter = androidx.compose.animation.slideInVertically { -it } + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.slideOutVertically { -it } + androidx.compose.animation.fadeOut(),
            ) {
                BannerJogo(Icons.Rounded.EmojiEvents, avisoNaTela.orEmpty(), null) { avisoNaTela = null }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = notificacao != null && celularAberto == null,
                enter = androidx.compose.animation.slideInVertically { -it } + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.slideOutVertically { -it } + androidx.compose.animation.fadeOut(),
            ) {
                val n = notificacao
                val quem = n?.first.orEmpty()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BannerJogo(
                        Icons.Rounded.PhoneAndroid, n?.second.orEmpty(), n?.first,
                        acao = if (quem.isNotBlank() && !quem.startsWith("E-mail") && respostaRapida == null && mundo?.temCelular != false) {
                            { respostaRapida = "" }
                        } else null,
                    ) {
                        celularAberto = if (quem.startsWith("E-mail")) "" else quem
                        notificacao = null
                        respostaRapida = null
                    }
                    val rr = respostaRapida
                    if (rr != null) {
                        RespostaRapida(
                            texto = rr,
                            para = quem.substringBefore(' '),
                            onTexto = { respostaRapida = it; MundoRepository.usuarioMexeu(id, quem) },
                            onEnviar = {
                                MundoRepository.conversarPeloCelular(id, quem, rr)
                                respostaRapida = null
                                notificacao = null
                            },
                            onFechar = { respostaRapida = null; notificacao = null },
                        )
                    }
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = celularAberto != null,
            enter = androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(280)) { it / 3 } +
                androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)),
            exit = androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(240)) { it / 3 } +
                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(200)),
        ) {
            CelularJogo(
                mundoId = id,
                estado = estado,
                celular = celular,
                contatos = celular.contatos,
                lugares = progressos[id]?.lugares.orEmpty(),
                bateria = if (mundo?.temCelular == false) null else MundoRepository.bateriaDoCelular(id),
                justo = mundo?.justo == true,
                inicial = celularAberto,
                podeJogar = !ocupado,
                onIr = { l -> MundoRepository.enviar(id, "*Vou até $l.*") },
                onFechar = { celularAberto = null },
                antigo = mundo?.temCelular == false,
            )
        }
    }

    if (direcaoAberta) {
        DialogoDirecao(
            onFechar = { direcaoAberta = false },
            onRefazer = { nota -> direcaoAberta = false; MundoRepository.refazer(id, nota) },
        )
    }
    falaApagar?.let { f ->
        DialogoFala(
            texto = MundoRepository.semEstado(f.texto),
            rotuloApagar = "Apagar este trecho",
            onEditar = { novo -> MundoRepository.editarFala(id, f.id, novo) },
            onEditarERenarrar = if (MundoRepository.podeRenarrar(id, f.id)) {
                { novo -> MundoRepository.editarERenarrar(id, f.id, novo) }
            } else null,
            onApagar = { MundoRepository.apagarFala(id, f.id) },
            onFechar = { falaApagar = null },
        )
    }
    if (painelAberto) {
        PainelEstado(
            mundoId = id,
            e = estado,
            jogador = jogador,
            progresso = progressos[id] ?: MundoRepository.Progresso(),
            baterias = baterias,
            justo = mundo?.justo == true,
            onFechar = { painelAberto = false },
            onAcao = if (ocupado) null else { acao -> painelAberto = false; MundoRepository.enviar(id, acao) },
            onAtributo = { nome, delta -> MundoRepository.ajustarAtributo(id, nome, delta) },
            onEsperar = if (ocupado) null else { c -> painelAberto = false; MundoRepository.esperarAte(id, c) },
            onMensagem = { nome -> painelAberto = false; celularAberto = nome },
        )
    }
    if (confirmarRecomecar) {
        AlertDialog(
            onDismissRequest = { confirmarRecomecar = false },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Recomeçar a sessão?", color = OrbitTokens.textHiN) },
            text = {
                Text(
                    "Apaga a história e a memória deste mundo e volta pra abertura. O mundo em si continua.",
                    color = OrbitTokens.textMidN,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmarRecomecar = false
                    MundoRepository.recomecar(id)
                }) { Text("Recomeçar", color = Color(0xFFE8968A)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarRecomecar = false }) { Text("Cancelar", color = OrbitTokens.textHiN) }
            },
        )
    }
}

@Composable
private fun CabecalhoMundo(
    titulo: String,
    status: String,
    ativo: Boolean,
    naoLidas: Int?,
    antigo: Boolean = false,
    onCelular: () -> Unit,
    onBack: () -> Unit,
    onMemoria: () -> Unit,
    onEditar: () -> Unit,
    onRecomecar: () -> Unit,
    onCriarPersonagem: () -> Unit,
    onCopiarTudo: () -> Unit,
    onSalvarMarkdown: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = OrbitTokens.textHiN)
        }
        Spacer(Modifier.width(2.dp))
        Column(Modifier.weight(1f)) {
            Text(
                titulo,
                color = OrbitTokens.textHiN,
                fontSize = 18.sp,
                fontFamily = FontFamily.Serif,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                status,
                color = if (ativo) CoresCena.Perola else OrbitTokens.textLowN,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (naoLidas != null) {
            Box {
                IconButton(onClick = onCelular) {
                    Icon(
                        if (antigo) Icons.Rounded.Backpack else Icons.Rounded.PhoneAndroid,
                        contentDescription = if (antigo) "Bolsa" else "Celular",
                        tint = OrbitTokens.textHiN,
                    )
                }
                if (naoLidas > 0) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 8.dp, end = 8.dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Perola),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (naoLidas > 9) "9+" else "$naoLidas", color = OrbitTokens.graphiteBg, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        BotaoTrocarModelo()
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Opções do mundo", tint = OrbitTokens.textHiN)
            }
            androidx.compose.material3.DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
                containerColor = OrbitTokens.graphiteRaised,
                shape = RoundedCornerShape(18.dp),
            ) {
                ItemMenuCena(Icons.Rounded.Psychology, "Memória do mundo") { menu = false; onMemoria() }
                ItemMenuCena(Icons.Rounded.Add, "Criar personagem aqui") { menu = false; onCriarPersonagem() }
                ItemMenuCena(Icons.Rounded.Settings, "Editar mundo") { menu = false; onEditar() }
                ItemMenuCena(Icons.Rounded.ContentCopy, "Copiar a sessão toda") { menu = false; onCopiarTudo() }
                ItemMenuCena(Icons.Rounded.Save, "Salvar em Markdown") { menu = false; onSalvarMarkdown() }
                ItemMenuCena(Icons.Rounded.Refresh, "Recomeçar a sessão") { menu = false; onRecomecar() }
            }
        }
    }
}

// ───────────── Narração: texto do narrador + falas de cada personagem ─────────────

private sealed interface Trecho {
    data class Narrado(val texto: String) : Trecho
    data class Dito(val nome: String, val texto: String) : Trecho
    /** Mensagens de celular seguidas (nome, texto), mostradas como um mini chat. */
    data class Celular(val msgs: List<Pair<String, String>>) : Trecho
    /** Avisos do Sistema seguidos (missão, recompensa, rumor): um cartão, nunca um personagem. */
    data class Avisos(val avisos: List<Sistema.Aviso>) : Trecho
}

/** «📱 **Nome:** texto» ou «**Nome (mensagem):** texto» → mensagem de celular. */
private val msgCelular = Regex("^\\s*(?:📱|📲|💬)\\s*(?:\\*\\*)?([^*:\\n]{1,40}?)(?:\\*\\*)?\\s*:\\s*(?:\\*\\*)?\\s*(.+)$")
private val nomeDeMensagem = Regex("\\s*[(\\[](?:mensagem|msg|sms|texto|whats\\w*|no celular|pelo celular|por mensagem)[)\\]]\\s*$", RegexOption.IGNORE_CASE)

/** «**Nome:** fala» ou «**Nome**: fala». */
private val falaNegrito = Regex("^\\s*\\*\\*([^*\\n]{1,40}?):?\\*\\*:?\\s*(.*)$")

/** «Nome: "fala"» sem negrito (só quando a fala começa com aspas ou ação). */
private val falaSimples = Regex("^\\s*([A-ZÀ-Ý][\\p{L}'.]*(?: [\\p{L}'.]+){0,3}):\\s*([\"“«*].*)$")

private fun trechos(texto: String): List<Trecho> {
    val saida = mutableListOf<Trecho>()
    val narrado = StringBuilder()
    var falaNome: String? = null
    val fala = StringBuilder()
    fun fecharFala() {
        val n = falaNome ?: return
        if (fala.isNotBlank()) saida += Trecho.Dito(n, fala.toString().trim())
        falaNome = null
        fala.clear()
    }
    fun fecharNarrado() {
        if (narrado.isNotBlank()) saida += Trecho.Narrado(narrado.toString().trim())
        narrado.clear()
    }
    val celular = mutableListOf<Pair<String, String>>()
    fun fecharCelular() {
        if (celular.isNotEmpty()) saida += Trecho.Celular(celular.toList())
        celular.clear()
    }
    val avisos = mutableListOf<Sistema.Aviso>()
    fun fecharAvisos() {
        if (avisos.isNotEmpty()) saida += Trecho.Avisos(avisos.toList())
        avisos.clear()
    }
    texto.replace("\r", "").lines().forEach { linha ->
        val doSistema = Sistema.avisosDaLinha(linha)
        if (doSistema.isNotEmpty()) {
            fecharFala()
            fecharNarrado()
            fecharCelular()
            avisos += doSistema
            return@forEach
        }
        if (linha.isNotBlank()) fecharAvisos()
        val m = falaNegrito.find(linha) ?: falaSimples.find(linha)
        val cel = msgCelular.find(linha)?.let { it.groupValues[1].trim() to it.groupValues[2].trim() }
            ?: m?.takeIf { nomeDeMensagem.containsMatchIn(it.groupValues[1]) }?.let {
                nomeDeMensagem.replace(it.groupValues[1], "").trim() to it.groupValues[2].trim()
            }
        if (cel != null && cel.second.isNotBlank()) {
            fecharFala()
            fecharNarrado()
            celular += cel.first to cel.second.trim('"', '“', '”', '«', '»').trim()
            return@forEach
        }
        if (linha.isNotBlank()) fecharCelular()
        when {
            m != null && m.groupValues[2].isNotBlank() -> {
                fecharFala()
                fecharNarrado()
                falaNome = m.groupValues[1].trim()
                fala.append(m.groupValues[2])
            }
            falaNome != null && linha.isNotBlank() -> fala.append('\n').append(linha)
            falaNome != null -> fecharFala()
            else -> narrado.append(linha).append('\n')
        }
    }
    fecharFala()
    fecharNarrado()
    fecharCelular()
    fecharAvisos()
    return saida
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Narracao(mundoId: String, texto: String, onLongClick: () -> Unit) {
    val partes = remember(texto) { trechos(texto) }
    Column(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = {}, onLongClick = onLongClick),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        partes.forEach { t ->
            when (t) {
                is Trecho.Narrado -> TextoCena(t.texto, cor = CoresCena.Narracao)
                is Trecho.Celular -> MiniChatCelular(t.msgs)
                is Trecho.Avisos -> CartaoAvisos(t.avisos)
                is Trecho.Dito -> Row {
                    RostoPessoa(mundoId, t.nome, tamanho = 30)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        RotuloPersonagem(t.nome, corDoNome(t.nome))
                        TextoCena(t.texto, cor = CoresCena.Fala)
                    }
                }
            }
        }
    }
}

// ───────────── Memória do mundo ─────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoriaMundoTela(id: String, onBack: () -> Unit) {
    val memorias by MundoRepository.memorias.collectAsState()
    val lembrando by MundoRepository.lembrando.collectAsState()
    val erro by MundoRepository.erro.collectAsState()
    val sessoes by MundoRepository.sessoes.collectAsState()
    val mem = memorias[id] ?: MundoRepository.Memoria()
    val ocupado = id in lembrando
    var aba by remember { mutableStateOf(0) }
    var aviso by remember { mutableStateOf("") }
    // Edição: (título, texto inicial, dica, linhas, salvar, apagar?)
    var editando by remember { mutableStateOf<EdicaoMemoria?>(null) }
    BackHandler(onBack = onBack)
    val salvar: (MundoRepository.Memoria) -> Unit = { MundoRepository.salvarMemoria(id, it) }
    fun editarItem(titulo: String, lista: List<String>, i: Int?, dica: String, mudar: (List<String>) -> MundoRepository.Memoria) {
        editando = EdicaoMemoria(
            titulo = titulo,
            inicial = i?.let { lista.getOrNull(it) }.orEmpty(),
            dica = dica,
            linhas = 3,
            onSalvar = { t ->
                val nova = if (i == null) lista + t else lista.mapIndexed { n, v -> if (n == i) t else v }
                salvar(mudar(nova))
            },
            onApagar = i?.let { { salvar(mudar(lista.filterIndexed { n, _ -> n != it })) } },
        )
    }
    val desde = (sessoes[id].orEmpty().size - mem.lembradas).coerceAtLeast(0)

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Cabecalho(
            "Memória",
            when {
                ocupado -> "Atualizando…"
                mem.lembradas == 0 -> "Ainda não atualizou"
                desde == 0 -> "Em dia com a história"
                else -> "Atualizada há $desde trecho" + if (desde > 1) "s" else ""
            },
            onBack,
        ) {
            ChipIcone(Icons.Rounded.Refresh, if (ocupado) "Lendo…" else "Atualizar") {
                if (!ocupado) {
                    MundoRepository.atualizarMemoria(id)
                    aviso = "Lendo a sessão…"
                }
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(
            Modifier.padding(start = OrbitMetrics.pagePadding, end = OrbitMetrics.pagePadding, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            AbasPilula(listOf("Agora", "História", "Gente", "Arquivo"), aba) { aba = it }
            when (aba) {
                0 -> {
                    CartaoMemoria("Onde você está", mem.local, "Ainda não se sabe", onEditar = {
                        editando = EdicaoMemoria("Onde você está", mem.local, "Lugar, hora, com quem", 2, { salvar(mem.copy(local = it)) }, null)
                    })
                    ListaMemoria(
                        titulo = "Fatos que não podem se perder",
                        itens = mem.fatos,
                        vazio = "Nenhum fato guardado ainda.",
                        onItem = { i -> editarItem("Fato", mem.fatos, i, "Um fato") { mem.copy(fatos = it) } },
                        onAdicionar = { editarItem("Novo fato", mem.fatos, null, "Ex.: Você deve 2.000 a Derek") { mem.copy(fatos = it) } },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { TituloSecao("Fios soltos do narrador") }
                            TextoAdicionar { editarItem("Novo fio solto", mem.ganchos, null, "Plano, mistério, coisa pendente") { mem.copy(ganchos = it) } }
                        }
                        if (mem.ganchos.isEmpty()) {
                            Text("Nada pendente por enquanto.", color = OrbitTokens.textLowN, fontSize = 13.sp)
                        } else {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                mem.ganchos.forEachIndexed { i, g ->
                                    val forma = RoundedCornerShape(99.dp)
                                    Text(
                                        g,
                                        color = OrbitTokens.textHiN,
                                        fontSize = 13.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .clip(forma)
                                            .border(1.dp, OrbitTokens.graphiteHair, forma)
                                            .orbitPressable(onClick = { editarItem("Fio solto", mem.ganchos, i, "Plano, mistério, coisa pendente") { mem.copy(ganchos = it) } })
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }
                    }
                    Text("Toque num item pra editar ou apagar. Isto vai em toda narração.", color = OrbitTokens.textLowN, fontSize = 12.sp)
                }
                1 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TituloSecao("O que aconteceu até aqui")
                        CampoLeitura("", mem.resumo, "Ainda vazio. Atualiza sozinho a cada 8 trechos.", linhasMax = 14) {
                            editando = EdicaoMemoria("O que aconteceu", mem.resumo, "Resumo da história", 8, { salvar(mem.copy(resumo = it)) }, null)
                        }
                    }
                    if (mem.capitulos.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            TituloSecao("Capítulos")
                            mem.capitulos.asReversed().forEachIndexed { n, c ->
                                CampoLeitura("Capítulo ${mem.capitulos.size - n}", c, "", linhasMax = 3) {}
                            }
                        }
                    }
                }
                2 -> {
                    ListaMemoria(
                        titulo = "Gente que você conhece",
                        itens = mem.personagens,
                        vazio = "Ninguém guardado ainda.",
                        comRosto = id,
                        onItem = { i -> editarItem("Pessoa", mem.personagens, i, "Nome — quem é e como está com você") { mem.copy(personagens = it) } },
                        onAdicionar = { editarItem("Nova pessoa", mem.personagens, null, "Nome — quem é e como está com você") { mem.copy(personagens = it) } },
                    )
                }
                else -> ArquivoMemoria(id, mem)
            }
            if (erro != null) Text(erro.orEmpty(), color = VermelhoSuave, fontSize = 13.sp)
            if (aviso.isNotBlank() && erro == null) Text(aviso, color = OrbitTokens.textMidN, fontSize = 13.sp)
        }
    }
    editando?.let { e ->
        DialogoEditarTexto(
            titulo = e.titulo,
            inicial = e.inicial,
            dica = e.dica,
            linhas = e.linhas,
            onSalvar = { t -> if (t.isNotBlank() || e.onApagar == null) e.onSalvar(t.trim()) else e.onApagar.invoke() },
            onApagar = e.onApagar,
            onFechar = { editando = null },
        )
    }
}

private class EdicaoMemoria(
    val titulo: String,
    val inicial: String,
    val dica: String,
    val linhas: Int,
    val onSalvar: (String) -> Unit,
    val onApagar: (() -> Unit)?,
)

@Composable
private fun TextoAdicionar(onClick: () -> Unit) {
    Text(
        "+ Adicionar",
        color = Perola,
        fontSize = 13.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
    )
}

@Composable
private fun CartaoMemoria(titulo: String, texto: String, vazio: String, onEditar: () -> Unit) {
    val forma = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .orbitPressable(onClick = onEditar)
            .padding(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TituloSecao(titulo)
            Text(
                texto.ifBlank { vazio },
                color = if (texto.isBlank()) OrbitTokens.textLowN else OrbitTokens.textHiN,
                fontSize = 15.sp,
                lineHeight = 22.sp,
            )
        }
        Spacer(Modifier.width(10.dp))
        BotaoLapis(onEditar)
    }
}

/** Lista de itens da memória: um por linha, toque edita. [comRosto] = id do mundo pra mostrar o rosto da pessoa. */
@Composable
private fun ListaMemoria(
    titulo: String,
    itens: List<String>,
    vazio: String,
    comRosto: String? = null,
    onItem: (Int) -> Unit,
    onAdicionar: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { TituloSecao(titulo) }
            TextoAdicionar(onAdicionar)
        }
        if (itens.isEmpty()) {
            Text(vazio, color = OrbitTokens.textLowN, fontSize = 13.sp)
        } else {
            CartaoGrupo {
                itens.forEachIndexed { i, t ->
                    if (i > 0) FioGrupo()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .orbitPressable(onClick = { onItem(i) })
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = if (comRosto != null) Alignment.Top else Alignment.CenterVertically,
                    ) {
                        if (comRosto != null) {
                            val nome = t.substringBefore(" — ").substringBefore(" - ").substringBefore(":").trim()
                            RostoPessoa(comRosto, nome, tamanho = 32)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(nome, color = OrbitTokens.textHiN, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val resto = t.removePrefix(nome).trimStart(' ', '—', '-', ':').trim()
                                if (resto.isNotBlank()) Text(resto, color = OrbitTokens.textMidN, fontSize = 13.sp, lineHeight = 18.sp)
                            }
                        } else {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(Perola))
                            Spacer(Modifier.width(12.dp))
                            Text(t, color = OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** Aba «Arquivo»: memória de longo prazo (busca) e o botão de reorganizar. */
@Composable
private fun ArquivoMemoria(id: String, mem: MundoRepository.Memoria) {
    val versao by com.ethan.orbitlab.data.roleplay.Lembrancas.versao.collectAsState()
    val reconstruindo by MundoRepository.reconstruindoMemoria.collectAsState()
    val pessoas by MundoRepository.pessoas.collectAsState()
    val guardadas = remember(versao, id) { com.ethan.orbitlab.data.roleplay.Lembrancas.de(id) }
    val reorganizando = id in reconstruindo
    var confirmar by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf("") }
    val numeros = listOf(
        guardadas.count { it.tipo == "cena" } to "lembranças de cenas",
        guardadas.count { it.tipo == "celular" } to "do celular",
        mem.capitulos.size to "capítulos",
        pessoas[id].orEmpty().size to "pessoas com ficha",
    )
    numeros.chunked(2).forEach { par ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            par.forEach { (n, rotulo) ->
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(OrbitTokens.graphiteSurf)
                        .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                ) {
                    Text("$n", color = OrbitTokens.textHiN, fontSize = 26.sp, fontWeight = FontWeight.Light)
                    Text(rotulo, color = OrbitTokens.textMidN, fontSize = 12.5.sp)
                }
            }
        }
    }
    Cartao(onClick = {}) {
        Text("Como funciona", color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text(
            "A cada turno, o narrador e os personagens buscam aqui só o que tem a ver com o momento.",
            color = OrbitTokens.textMidN,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
    }
    Cartao(onClick = {}) {
        Text("Estão esquecendo coisas?", color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text(
            "Reorganizar relê a história do começo. Nada do mundo se perde e você pode continuar jogando.",
            color = OrbitTokens.textMidN,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(8.dp))
        BotaoPilula(
            when {
                reorganizando -> "Relendo a história…"
                confirmar -> "Toque de novo pra confirmar"
                else -> "Reorganizar memória"
            },
            cheio = confirmar,
        ) {
            if (reorganizando) return@BotaoPilula
            if (!confirmar) {
                confirmar = true
            } else {
                confirmar = false
                MundoRepository.reconstruirMemoria(id)
                aviso = "Relendo a história do começo. Leva uns minutos."
            }
        }
        if (aviso.isNotBlank()) Text(aviso, color = OrbitTokens.textMidN, fontSize = 13.sp)
    }
    ConferenciaNarrador(id)
}

/** O que o app anotou de deslize do narrador (gente fora da cena falando, hora voltando…). */
@Composable
private fun ConferenciaNarrador(id: String) {
    val dados by com.ethan.orbitlab.data.roleplay.FichaDoTurno.dados.collectAsState()
    val d = dados[id] ?: return
    Cartao(onClick = {}) {
        Text("Conferência do narrador", color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        val recentes = d.conferencia.filter { d.turno - it.turno < 30 }
        Text(
            if (recentes.isEmpty()) "Nos últimos 30 turnos o app não pegou nenhum deslize."
            else "${recentes.size} deslize${if (recentes.size == 1) "" else "s"} nos últimos 30 turnos. Quando alguém fala um valor que não tinha como saber, o app corrige a fala sozinho.",
            color = OrbitTokens.textMidN,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        recentes.takeLast(6).asReversed().forEach { r ->
            Text("Turno ${r.turno} · ${r.texto}", color = OrbitTokens.textLowN, fontSize = 12.sp, lineHeight = 16.sp)
        }
        if (d.perguntas.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text("Perguntas suas ainda sem resposta", color = OrbitTokens.textMidN, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            d.perguntas.forEach { p -> Text("«${p.texto}»" + if (p.para.isNotBlank()) " · ${p.para}" else "", color = OrbitTokens.textLowN, fontSize = 12.sp) }
        }
    }
}

// ───────────── Jogo: barra, painel, cena ─────────────

/** Cor de ambiente pela hora da história (madrugada azulada, manhã dourada, fim de tarde âmbar). */
internal fun corDaHora(hora: String): Color {
    val h = Regex("(\\d{1,2})\\s*(?:[:h]|horas?)").find(hora)?.groupValues?.get(1)?.toIntOrNull()
        ?: when {
            hora.contains("madrugada", true) -> 3
            hora.contains("noite", true) -> 21
            hora.contains("manhã", true) || hora.contains("manha", true) -> 9
            hora.contains("tarde", true) -> 15
            else -> return Color(0xFF8A8F99)
        }
    return when (h) {
        in 0..4 -> Color(0xFF3B4A78)
        in 5..7 -> Color(0xFFC89A6A)
        in 8..11 -> Color(0xFFB8A77A)
        in 12..16 -> Color(0xFF9AA0A8)
        in 17..19 -> Color(0xFFC07A50)
        else -> Color(0xFF4A4F86)
    }
}

/** Pílula do estado do jogo (lugar, hora, energia, saldo). Toque abre o painel. */
@Composable
private fun PilulaEstado(onClick: () -> Unit, conteudo: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val forma = RoundedCornerShape(99.dp)
    Row(
        Modifier
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        content = conteudo,
    )
}

@Composable
private fun TextoPilula(texto: String, modifier: Modifier = Modifier) {
    Text(texto, color = OrbitTokens.textHiN, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

/** Atalho com ícone, do tamanho de um chip. */
@Composable
internal fun ChipIcone(icone: androidx.compose.ui.graphics.vector.ImageVector, texto: String, onClick: () -> Unit) {
    val forma = RoundedCornerShape(99.dp)
    Row(
        Modifier
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icone, contentDescription = null, tint = OrbitTokens.textMidN, modifier = Modifier.size(14.dp))
        Text(texto, color = OrbitTokens.textHiN, fontSize = 13.sp, maxLines = 1)
    }
}

/** Quem falou nas últimas narrações (até [max] nomes, o mais recente primeiro). */
private fun quemNaCena(falas: List<RoleplayRepository.Fala>, max: Int = 3): List<String> =
    falas.asReversed()
        .filter { !it.doUsuario && it.falanteId != MundoRepository.CELULAR && it.falanteId != MundoRepository.GESTO }
        .take(2)
        .flatMap { f -> trechos(MundoRepository.semEstado(f.texto)).filterIsInstance<Trecho.Dito>().map { it.nome }.asReversed() }
        .map { it.substringBefore(' ').trim() }
        .filter { it.length in 2..20 }
        .distinctBy { it.lowercase() }
        .take(max)

/** Faixa logo abaixo do topo: onde, quando e como está o tempo. Toque abre o painel. */
@Composable
private fun BarraEstado(e: MundoRepository.Estado, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = OrbitMetrics.pagePadding)
            .padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (e.local.isNotBlank()) {
            PilulaEstado(onClick) {
                Icon(Icons.Rounded.Place, contentDescription = null, tint = OrbitTokens.textMidN, modifier = Modifier.size(13.dp))
                androidx.compose.animation.AnimatedContent(
                    targetState = MundoRepository.lugarCurto(e.local),
                    transitionSpec = {
                        androidx.compose.animation.fadeIn() togetherWith androidx.compose.animation.fadeOut()
                    },
                    label = "lugar",
                ) { t -> TextoPilula(t, Modifier.widthIn(max = 150.dp)) }
            }
        }
        val quando = listOf(e.hora, e.clima).filter { it.isNotBlank() }.joinToString(" · ")
        if (quando.isNotBlank()) {
            PilulaEstado(onClick) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = OrbitTokens.textMidN, modifier = Modifier.size(13.dp))
                TextoPilula(quando, Modifier.widthIn(max = 160.dp))
            }
        }
        e.energia?.let { v ->
            PilulaEstado(onClick) {
                BarrinhaEnergia(v, Modifier.width(26.dp))
                TextoPilula("$v")
            }
        }
        e.mana?.let { v ->
            PilulaEstado(onClick) {
                Text("✦", color = Color(0xFFA996DA), fontSize = 11.sp)
                BarrinhaEnergia(v, Modifier.width(26.dp), cor = Color(0xFFA996DA))
                TextoPilula("$v")
            }
        }
        if (e.dinheiro.isNotBlank()) {
            // O saldo «pisca» claro quando muda.
            val dinheiro = e.dinheiro.substringBefore(';')
            var antes by remember { mutableStateOf(dinheiro) }
            val brilho = remember { androidx.compose.animation.core.Animatable(0f) }
            LaunchedEffect(dinheiro) {
                if (dinheiro != antes) {
                    antes = dinheiro
                    brilho.snapTo(1f)
                    brilho.animateTo(0f, androidx.compose.animation.core.tween(1400))
                }
            }
            PilulaEstado(onClick) {
                Text(
                    dinheiro,
                    color = androidx.compose.ui.graphics.lerp(OrbitTokens.textHiN, Perola, brilho.value),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 130.dp),
                )
            }
        }
    }
    MundoRepository.proximoCompromisso(e)?.let { c ->
        val atrasado = c in MundoRepository.situacaoAgenda(e).first
        Row(
            Modifier
                .padding(horizontal = OrbitMetrics.pagePadding + 12.dp)
                .padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.Alarm,
                contentDescription = null,
                tint = if (atrasado) Color(0xFFE8968A) else OrbitTokens.textLowN,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                (if (atrasado) "Atrasado: " else "Próximo: ") + c,
                color = if (atrasado) Color(0xFFE8968A) else OrbitTokens.textLowN,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun BarrinhaEnergia(valor: Int, modifier: Modifier = Modifier, cor: Color = Perola) {
    val fracao by androidx.compose.animation.core.animateFloatAsState(
        valor.coerceIn(0, 100) / 100f,
        androidx.compose.animation.core.tween(700),
        label = "barra",
    )
    Box(
        modifier
            .height(5.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(OrbitTokens.graphiteHair),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fracao)
                .height(5.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(if (valor < 25 && cor == Perola) Color(0xFFE8968A) else cor),
        )
    }
}

/** Mensagens de celular dentro da narração: um mini chat, pra não confundir com fala em voz alta. */
@Composable
private fun MiniChatCelular(msgs: List<Pair<String, String>>, contatos: List<String>? = null) {
    val forma = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val outros = contatos ?: msgs.map { it.first }.filterNot { ehVoce(it) }.distinct()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = OrbitTokens.textLowN, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                if (outros.isEmpty()) "Mensagens" else "Mensagens · " + outros.joinToString(", "),
                color = OrbitTokens.textLowN, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        msgs.forEach { (nome, texto) ->
            val minha = ehVoce(nome)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (minha) Arrangement.End else Arrangement.Start) {
                val bolha = RoundedCornerShape(
                    topStart = 14.dp, topEnd = 14.dp,
                    bottomStart = if (minha) 14.dp else 4.dp, bottomEnd = if (minha) 4.dp else 14.dp,
                )
                Column(
                    Modifier
                        .widthIn(max = 260.dp)
                        .clip(bolha)
                        .background(if (minha) OrbitTokens.graphiteHair else OrbitTokens.graphiteRaised)
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                ) {
                    if (!minha && outros.size > 1) Text(nome, color = Perola, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Text(texto.replace("**", ""), color = OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 19.sp)
                }
            }
        }
    }
}

private fun ehVoce(nome: String) = nome.trim().lowercase() in setOf("você", "voce", "eu", "usuário", "usuario")

/**
 * Mensagens trocadas pelo celular, registradas na linha do tempo da sessão (fala CELULAR).
 * Mostra como o mini chat da narração; toque abre a conversa com a pessoa.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RegistroCelular(texto: String, onAbrir: (String) -> Unit, onLongClick: () -> Unit) {
    val linhas = remember(texto) { texto.lines().mapNotNull { MundoRepository.lerLinhaCelular(it) } }
    if (linhas.isEmpty()) return
    val contatos = linhas.map { it.first }.distinct()
    Box(Modifier.combinedClickable(onClick = { onAbrir(contatos.last()) }, onLongClick = onLongClick)) {
        MiniChatCelular(linhas.map { (contato, minha, t) -> (if (minha) "Você" else contato) to t }, contatos)
    }
}

/** Uma posse (apartamento, carro, bicicleta…) com ações que viram jogada. */
@Composable
internal fun CartaoPosse(posse: String, onAcao: ((String) -> Unit)?) {
    var menu by remember { mutableStateOf(false) }
    val forma = RoundedCornerShape(16.dp)
    val nome = posse.substringBefore(" — ").trim()
    val detalhe = posse.substringAfter(" — ", "").trim()
    val casa = MundoRepository.ehMoradia(nome)
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(forma)
                .background(OrbitTokens.graphiteSurf)
                .border(1.dp, OrbitTokens.graphiteHair, forma)
                .orbitPressable(onClick = { if (onAcao != null) menu = true })
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(OrbitTokens.graphiteRaised),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (casa) Icons.Rounded.Home else iconeDaPosse(nome), contentDescription = null, tint = Perola, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(nome, color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                if (detalhe.isNotBlank()) Text(detalhe, color = OrbitTokens.textMidN, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        if (onAcao != null) {
            androidx.compose.material3.DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
                containerColor = OrbitTokens.graphiteRaised,
                shape = RoundedCornerShape(18.dp),
            ) {
                val coisa = nome.replaceFirstChar { it.lowercase() }
                if (casa) {
                    ItemMenuCena(Icons.Rounded.Home, "Ir pra casa") { menu = false; onAcao("*Vou pra casa ($coisa).*") }
                    ItemMenuCena(Icons.Rounded.Bed, "Descansar") { menu = false; onAcao("*Vou pra casa e descanso um pouco.*") }
                    ItemMenuCena(Icons.Rounded.Search, "Olhar o que tem lá") { menu = false; onAcao("*Dou uma olhada em tudo que tenho no $coisa.*") }
                    ItemMenuCena(Icons.Rounded.Edit, "Arrumar / decorar") { menu = false; onAcao("*Arrumo e dou um jeito no $coisa.*") }
                    ItemMenuCena(Icons.Rounded.PersonAdd, "Chamar alguém pra lá") { menu = false; onAcao("*Penso em chamar alguém pra ir no $coisa.*") }
                } else {
                    ItemMenuCena(Icons.Rounded.TouchApp, "Usar") { menu = false; onAcao("*Uso $coisa.*") }
                    ItemMenuCena(Icons.Rounded.Search, "Dar uma olhada") { menu = false; onAcao("*Dou uma olhada em $coisa.*") }
                    ItemMenuCena(Icons.Rounded.Payments, "Tentar vender") { menu = false; onAcao("*Tento vender $coisa.*") }
                }
            }
        }
    }
}

private fun iconeDaPosse(nome: String): androidx.compose.ui.graphics.vector.ImageVector {
    val t = nome.lowercase()
    return when {
        Regex("carro|moto|bicicleta|bike|patinete|scooter|ve[ií]culo").containsMatchIn(t) -> Icons.Rounded.DirectionsCar
        else -> iconeDoItem(nome)
    }
}

/** Linha com título, explicação e um interruptor (Editor do mundo). */
@Composable
internal fun LinhaSwitch(titulo: String, dica: String, marcado: Boolean, onMudar: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(titulo, color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(dica, color = OrbitTokens.textMidN, fontSize = 13.sp)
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

/** Marca de troca de cena: o novo lugar e a hora, como um corte de filme. */
@Composable
private fun TrocaDeCena(local: String, hora: String) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, OrbitTokens.graphiteHair))),
        )
        Text(
            listOf(local, hora).filter { it.isNotBlank() }.joinToString(" · ").uppercase(),
            color = CoresCena.Perola.copy(alpha = 0.75f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.4.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp).widthIn(max = 260.dp),
        )
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(OrbitTokens.graphiteHair, Color.Transparent))),
        )
    }
}

/** Resultado do dado quando a ação tinha risco. */
@Composable
private fun SeloTeste(teste: String) {
    val forma = RoundedCornerShape(99.dp)
    val ruim = Regex("falh|errad|fracass", RegexOption.IGNORE_CASE).containsMatchIn(teste)
    Row(
        Modifier
            .clip(forma)
            .border(1.dp, if (ruim) Color(0xFF6B4A45) else OrbitTokens.graphiteHair, forma)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Casino, contentDescription = null, tint = if (ruim) Color(0xFFE8968A) else Perola, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(8.dp))
        Text(teste, color = OrbitTokens.textHiN, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Uma jogada sugerida: parece um botão de escolha de jogo, mas você pode sempre escrever a sua. */
@Composable
private fun AcaoSugerida(numero: Int, texto: String, onClick: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$numero",
            color = OrbitTokens.textLowN,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(22.dp),
        )
        Text(texto, color = OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
    }
}

/** Um item do inventário: ícone pelo tipo, nome, e um menu de ações que viram sua jogada. */
@Composable
internal fun CartaoItem(item: String, bateria: MundoRepository.Bateria?, onAcao: ((String) -> Unit)?, mundoId: String? = null) {
    var menu by remember { mutableStateOf(false) }
    val forma = RoundedCornerShape(16.dp)
    Box {
        Column(
            Modifier
                .fillMaxWidth()
                .height(100.dp)
                .clip(forma)
                .background(OrbitTokens.graphiteSurf)
                .border(1.dp, OrbitTokens.graphiteHair, forma)
                .orbitPressable(onClick = { if (onAcao != null) menu = true })
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        ) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(OrbitTokens.graphiteRaised),
                contentAlignment = Alignment.Center,
            ) {
                Icon(iconeDoItem(item), contentDescription = null, tint = Perola, modifier = Modifier.size(18.dp))
            }
            Text(
                MundoRepository.nomeDoItem(item).replaceFirstChar { it.uppercase() },
                color = OrbitTokens.textHiN,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (bateria != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (bateria.carregando) {
                        Icon(Icons.Rounded.Bolt, contentDescription = "Carregando", tint = Perola, modifier = Modifier.size(11.dp))
                    }
                    BarrinhaEnergia(bateria.inteiro, Modifier.width(30.dp))
                    Text(
                        "${bateria.inteiro}%",
                        color = if (bateria.inteiro <= 15 && !bateria.carregando) Color(0xFFE8968A) else OrbitTokens.textMidN,
                        fontSize = 10.sp,
                    )
                }
                val falta = mundoId?.let { MundoRepository.minutosParaEncher(it, item) }
                if (falta != null) {
                    Text(if (falta <= 0) "cheio" else "cheio em ~${MundoRepository.textoMinutos(falta)}", color = OrbitTokens.textLowN, fontSize = 9.sp)
                }
            } else MundoRepository.detalheDoItem(item).takeIf { it.isNotBlank() }?.let { d ->
                Text(
                    d,
                    color = OrbitTokens.textLowN,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        if (onAcao != null) {
            androidx.compose.material3.DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
                containerColor = OrbitTokens.graphiteRaised,
                shape = RoundedCornerShape(18.dp),
            ) {
                val coisa = MundoRepository.nomeDoItem(item).replaceFirstChar { it.lowercase() }
                if (bateria != null) {
                    // Ligar e tirar do carregador é direto no app (não gasta narração). Sem mundo, vira ação.
                    fun mudar(modo: String?, texto: String) {
                        menu = false
                        if (mundoId != null) MundoRepository.definirCarregando(mundoId, item, modo) else onAcao(texto)
                    }
                    if (bateria.carregando) {
                        val falta = mundoId?.let { MundoRepository.minutosParaEncher(it, item) }
                        if (falta != null && falta > 0) {
                            ItemMenuCena(Icons.Rounded.HourglassBottom, "Esperar encher (~${MundoRepository.textoMinutos(falta)})") {
                                menu = false
                                onAcao("*Fico esperando $coisa carregar, uns ${MundoRepository.textoMinutos(falta)}.*")
                            }
                        }
                        ItemMenuCena(Icons.Rounded.PowerOff, "Tirar do carregador") { mudar(null, "*Tiro $coisa do carregador.*") }
                    } else {
                        ItemMenuCena(Icons.Rounded.Power, "Carregar na tomada") { mudar("tomada", "*Coloco $coisa pra carregar na tomada.*") }
                        if (!Regex("power ?bank", RegexOption.IGNORE_CASE).containsMatchIn(coisa)) {
                            ItemMenuCena(Icons.Rounded.BatteryChargingFull, "Carregar no powerbank") { mudar("powerbank", "*Ligo $coisa no powerbank pra carregar.*") }
                        }
                    }
                }
                ItemMenuCena(Icons.Rounded.Search, "Examinar") { menu = false; onAcao("*Examino $coisa com calma.*") }
                ItemMenuCena(Icons.Rounded.TouchApp, "Usar") { menu = false; onAcao("*Uso $coisa.*") }
                ItemMenuCena(Icons.Rounded.PanTool, "Mostrar pra alguém") { menu = false; onAcao("*Mostro $coisa pra quem está comigo.*") }
                ItemMenuCena(Icons.Rounded.Delete, "Deixar de lado") { menu = false; onAcao("*Deixo $coisa de lado.*") }
            }
        }
    }
}

/** Ícone pelo tipo do item (palavras-chave em português; o resto vira uma caixinha). */
private fun iconeDoItem(item: String): androidx.compose.ui.graphics.vector.ImageVector {
    val t = item.lowercase()
    fun tem(vararg p: String) = p.any { t.contains(it) }
    return when {
        tem("celular", "telefone", "smartphone", "iphone") -> Icons.Rounded.PhoneAndroid
        tem("notebook", "laptop", "computador", "tablet") -> Icons.Rounded.Laptop
        tem("fone", "headphone", "airpod") -> Icons.Rounded.Headphones
        tem("caderno", "livro", "apostila", "bloco", "revista", "diário") -> Icons.AutoMirrored.Rounded.MenuBook
        tem("chave") -> Icons.Rounded.Key
        tem("cartão", "cartao") -> Icons.Rounded.CreditCard
        tem("carteira", "dinheiro", "nota", "moeda", "troco", "$") -> Icons.Rounded.AccountBalanceWallet
        tem("mochila", "bolsa", "sacola", "mala") -> Icons.Rounded.Backpack
        tem("café", "cafe", "copo", "garrafa", "água", "agua", "yakult", "refri", "suco", "cerveja", "lata", "chá", "bebida") -> Icons.Rounded.LocalCafe
        tem("sanduíche", "sanduiche", "lanche", "pizza", "chocolate", "comida", "bolacha", "biscoito", "fruta", "maçã", "barra") -> Icons.Rounded.Fastfood
        tem("caneta", "lápis", "lapis", "marcador") -> Icons.Rounded.Edit
        tem("remédio", "remedio", "comprimido", "curativo") -> Icons.Rounded.Medication
        tem("jaqueta", "moletom", "casaco", "camisa", "roupa", "blusa", "boné", "cachecol", "luva") -> Icons.Rounded.Checkroom
        tem("documento", "carteirinha", "crachá", "cracha", "identidade", "passaporte", "ingresso", "bilhete", "papel", "carta", "bilhetinho") -> Icons.Rounded.Badge
        tem("câmera", "camera") -> Icons.Rounded.PhotoCamera
        tem("relógio", "relogio") -> Icons.Rounded.Watch
        tem("cigarro", "isqueiro") -> Icons.Rounded.SmokingRooms
        tem("guarda-chuva", "sombrinha") -> Icons.Rounded.Umbrella
        else -> Icons.Rounded.Inventory2
    }
}

/** Depois da narração: o que mudou no jogo (itens, dinheiro, energia, relações). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinhaMudancas(mudancas: List<String>, custo: Pair<Double, Int>? = null) {
    val visivel = remember { androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true } }
    androidx.compose.animation.AnimatedVisibility(
        visibleState = visivel,
        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(350, delayMillis = 150)) +
            androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(350, delayMillis = 150)),
    ) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        mudancas.forEach { m ->
            val perda = m.startsWith("−") || m.contains("↓")
            val forma = RoundedCornerShape(99.dp)
            Text(
                m,
                color = if (perda) Color(0xFFE8968A) else CoresCena.Perola,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .clip(forma)
                    .background(OrbitTokens.graphiteSurf)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        custo?.let { (c, tokens) -> CustoDaNarracao(c, tokens) }
    }
    }
}

/** Quanto a narração custou na sua chave do OpenRouter. */
@Composable
private fun CustoDaNarracao(custo: Double, tokens: Int) {
    val valor = when {
        custo <= 0.0 -> "grátis"
        custo < 0.01 -> "US$ " + String.format(java.util.Locale("pt", "BR"), "%.4f", custo)
        else -> "US$ " + String.format(java.util.Locale("pt", "BR"), "%.3f", custo)
    }
    Text(
        valor + (if (tokens > 0) " · " + String.format(java.util.Locale("pt", "BR"), "%,d", tokens) + " tokens" else ""),
        color = OrbitTokens.textLowN,
        fontSize = 11.sp,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
    )
}

/** Corte de tempo na história: «+2h 10min». */
@Composable
private fun SaltoDeTempo(minutos: Int) {
    val texto = when {
        minutos >= 24 * 60 -> "+${minutos / (24 * 60)} dia" + (if (minutos >= 48 * 60) "s" else "")
        minutos >= 60 -> "+${minutos / 60}h" + (if (minutos % 60 >= 5) " ${minutos % 60}min" else "")
        else -> "+${minutos}min"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = OrbitTokens.textLowN, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(6.dp))
        Text("o tempo passa · $texto", color = OrbitTokens.textLowN, fontSize = 11.sp, letterSpacing = 0.6.sp)
    }
}

/** «Passar o tempo»: quanto deixar a história andar. */
@Composable
private fun BotaoPassarTempo(onEscolher: (String) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        ChipIcone(Icons.Rounded.FastForward, "Passar o tempo") { menu = true }
        androidx.compose.material3.DropdownMenu(
            expanded = menu,
            onDismissRequest = { menu = false },
            containerColor = OrbitTokens.graphiteRaised,
            shape = RoundedCornerShape(18.dp),
        ) {
            listOf(
                "15 minutos" to "15 minutos",
                "1 hora" to "1 hora",
                "3 horas" to "3 horas",
                "Até a noite" to "até a noite (umas 20h)",
                "Dormir até amanhã" to "ele vai dormir e acorda amanhã de manhã",
            ).forEach { (rotulo, pedido) ->
                ItemMenuCena(Icons.Rounded.Schedule, rotulo) { menu = false; onEscolher(pedido) }
            }
        }
    }
}

/** Faixa que desce do topo: conquista, aviso, notificação do celular. */
@Composable
private fun BannerJogo(
    icone: androidx.compose.ui.graphics.vector.ImageVector,
    texto: String,
    titulo: String?,
    acao: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val forma = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteRaised)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (titulo != null) MonogramaPersonagem(titulo.removePrefix("E-mail · "), tamanho = 34)
        else Icon(icone, contentDescription = null, tint = Perola, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (titulo != null) Text(titulo, color = OrbitTokens.textHiN, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(texto, color = if (titulo != null) OrbitTokens.textMidN else OrbitTokens.textHiN, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (acao != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                "Responder",
                color = OrbitTokens.textHiN,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(OrbitTokens.graphiteSurf)
                    .orbitPressable(onClick = acao)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
    }
}

/** Campo de resposta rápida debaixo do aviso de mensagem: responde sem abrir o celular. */
@Composable
private fun RespostaRapida(texto: String, para: String, onTexto: (String) -> Unit, onEnviar: () -> Unit, onFechar: () -> Unit) {
    val forma = RoundedCornerShape(18.dp)
    val foco = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteRaised)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (texto.isEmpty()) Text("Responder $para…", color = OrbitTokens.textLowN, fontSize = 14.sp)
            androidx.compose.foundation.text.BasicTextField(
                value = texto,
                onValueChange = onTexto,
                textStyle = androidx.compose.ui.text.TextStyle(color = OrbitTokens.textHiN, fontSize = 14.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Perola),
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().focusRequester(foco),
            )
        }
        IconButton(onClick = onFechar) {
            Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = OrbitTokens.textMidN, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = { if (texto.isNotBlank()) onEnviar() }, enabled = texto.isNotBlank()) {
            Icon(
                Icons.AutoMirrored.Rounded.Send,
                contentDescription = "Enviar",
                tint = if (texto.isNotBlank()) Perola else OrbitTokens.textLowN,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Debaixo da narração: a mensagem que chegou no celular. Toque abre a conversa. */
@Composable
private fun MensagemChegou(nome: String, texto: String, onClick: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = Perola, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(nome, color = OrbitTokens.textHiN, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(texto, color = OrbitTokens.textMidN, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}



/** ‹ 2/3 › embaixo da última narração: as versões que o Refazer guardou. */
@Composable
private fun SeletorVersoes(atual: Int, total: Int, habilitado: Boolean, onTrocar: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        val podeVoltar = habilitado && atual > 0
        val podeIr = habilitado && atual < total - 1
        Icon(
            Icons.Rounded.ChevronLeft,
            contentDescription = "Versão anterior",
            tint = if (podeVoltar) OrbitTokens.textHiN else OrbitTokens.textLowN.copy(alpha = 0.4f),
            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(99.dp))
                .orbitPressable(onClick = { if (podeVoltar) onTrocar(atual - 1) }).padding(6.dp),
        )
        Text("${atual + 1}/$total", color = OrbitTokens.textMidN, fontSize = 12.sp)
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = "Próxima versão",
            tint = if (podeIr) OrbitTokens.textHiN else OrbitTokens.textLowN.copy(alpha = 0.4f),
            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(99.dp))
                .orbitPressable(onClick = { if (podeIr) onTrocar(atual + 1) }).padding(6.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text("versões desta cena", color = OrbitTokens.textLowN, fontSize = 12.sp)
    }
}

/** Refazer com um toque de direção: um ou mais atalhos e/ou um texto livre. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogoDirecao(onFechar: () -> Unit, onRefazer: (String) -> Unit) {
    val atalhos = listOf(
        "Mais curto", "Mais longo", "Mais diálogo", "Menos drama", "Mais ação",
        "Mais calmo", "Mais engraçado", "Sem pular o tempo", "Outro rumo",
    )
    val escolhidos = remember { mutableStateListOf<String>() }
    var livre by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onFechar,
        containerColor = OrbitTokens.graphiteRaised,
        title = { Text("Refazer com uma nota", color = OrbitTokens.textHiN) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Diz como quer esta versão. A anterior fica guardada.", color = OrbitTokens.textMidN, fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    atalhos.forEach { a ->
                        ChipEscolha(a, a in escolhidos) { if (a in escolhidos) escolhidos.remove(a) else escolhidos.add(a) }
                    }
                }
                Campo("Ou escreva", livre, { livre = it }, "Ex.: foco na Helena; ela não aceita fácil", linhas = 2)
            }
        },
        confirmButton = {
            val nota = (escolhidos.map { it.lowercase() } + listOfNotNull(livre.trim().ifBlank { null })).joinToString("; ")
            TextButton(onClick = { if (nota.isNotBlank()) onRefazer(nota) }, enabled = nota.isNotBlank()) {
                Text("Refazer", color = if (nota.isNotBlank()) Perola else OrbitTokens.textLowN)
            }
        },
        dismissButton = { TextButton(onClick = onFechar) { Text("Cancelar", color = OrbitTokens.textHiN) } },
    )
}
