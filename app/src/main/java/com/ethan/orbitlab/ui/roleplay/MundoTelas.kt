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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ethan.orbitlab.data.roleplay.MundoRepository
import com.ethan.orbitlab.data.roleplay.RoleplayRepository
import com.ethan.orbitlab.ui.theme.OrbitMetrics
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.ui.theme.orbitPressable
import kotlinx.coroutines.launch

// ───────────── Lista (seção «Mundos») ─────────────

/** Cartões dos mundos no topo da lista do Roleplay. */
internal fun LazyListScope.secaoMundos(
    mundos: List<MundoRepository.Mundo>,
    memorias: Map<String, MundoRepository.Memoria>,
    onAbrir: (String) -> Unit,
    onEditar: (String) -> Unit,
    onNovo: () -> Unit,
) {
    item(key = "titulo-mundos") {
        Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            TituloSecao("Mundos")
            Text(
                "Uma sessão com narrador: vários personagens, lugares e o mundo reagindo a você.",
                color = OrbitTokens.textLowN,
                fontSize = 12.sp,
            )
        }
    }
    items(mundos, key = { "mundo-" + it.id }) { m ->
        val mem = memorias[m.id]
        Cartao(onClick = { onAbrir(m.id) }, onLongClick = { onEditar(m.id) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Public, contentDescription = null, tint = Perola, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    m.titulo.ifBlank { "Mundo sem nome" },
                    color = OrbitTokens.textHiN,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val linha = mem?.local?.takeIf { it.isNotBlank() } ?: m.premissa
            if (linha.isNotBlank()) {
                Text(linha, color = OrbitTokens.textMidN, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    item(key = "novo-mundo") {
        Cartao(onClick = onNovo) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = Perola, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Novo mundo", color = OrbitTokens.textHiN, fontSize = 15.sp)
            }
        }
    }
    item(key = "titulo-personagens") {
        Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            TituloSecao("Personagens")
            Text("Conversa direta com um personagem (ou alguns).", color = OrbitTokens.textLowN, fontSize = 12.sp)
        }
    }
}

// ───────────── Editor ─────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditorMundo(id: String?, onBack: () -> Unit, onSalvo: (String) -> Unit, onCriarPersonagem: (String) -> Unit) {
    val existente = remember(id) { MundoRepository.mundos.value.firstOrNull { it.id == id } }
    val biblioteca by RoleplayRepository.personagens.collectAsState()
    var ideia by remember { mutableStateOf("") }
    var titulo by remember { mutableStateOf(existente?.titulo.orEmpty()) }
    var premissa by remember { mutableStateOf(existente?.premissa.orEmpty()) }
    var voce by remember { mutableStateOf(existente?.voce.orEmpty()) }
    var abertura by remember { mutableStateOf(existente?.abertura.orEmpty()) }
    var elenco by remember { mutableStateOf(existente?.elenco.orEmpty().toSet()) }
    var jogo by remember { mutableStateOf(existente?.jogo ?: true) }
    var justo by remember { mutableStateOf(existente?.justo ?: false) }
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
        Cabecalho(if (existente == null) "Novo mundo" else "Editar mundo", null, onBack)
        Column(
            Modifier.padding(horizontal = OrbitMetrics.pagePadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Atalho: escreve a ideia solta e a IA monta o resto.
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(OrbitTokens.graphiteSurf)
                    .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Desenvolver com a IA", color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(
                    "Escreve a ideia do jeito que vier (lugar, época, clima, quem você é) e a IA preenche os campos abaixo.",
                    color = OrbitTokens.textMidN,
                    fontSize = 13.sp,
                )
                Campo("Ideia", ideia, { ideia = it }, "Ex.: república de estudantes em Curitiba, primeiro semestre", linhas = 3)
                BotaoPilula(if (desenvolvendo) "Desenvolvendo…" else "Desenvolver", cheio = false) {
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
            if (premissa.isNotBlank()) {
                CartaoAjuste(
                    titulo = "Ajustar com a IA",
                    dica = "Diz só o que mudar — o resto do mundo fica como está.",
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
            Campo("Nome do mundo", titulo, { titulo = it }, "Ex.: Rua Augusta, 2026")
            Campo(
                "Premissa",
                premissa,
                { premissa = it },
                "Cenário, época, tom, regras, lugares, quem vive ali, o que está acontecendo",
                linhas = 7,
            )
            Campo("Quem é você aqui", voce, { voce = it }, "Seu personagem: nome, idade, o que faz, situação", linhas = 3)
            Campo("Abertura (opcional)", abertura, { abertura = it }, "A primeira cena. Vazio = o narrador cria", linhas = 4)
            if (existente != null) {
                Cartao(onClick = { onCriarPersonagem(existente.id) }) {
                    Text("Criar personagem para este mundo", color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "Conversa com a IA já sabendo do mundo e da história; ele entra aqui ao salvar.",
                        color = OrbitTokens.textMidN,
                        fontSize = 13.sp,
                    )
                }
            }
            if (biblioteca.isNotEmpty()) {
                TituloSecao("Personagens seus que vivem aqui")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    biblioteca.forEach { p ->
                        val marcado = p.id in elenco
                        val forma = RoundedCornerShape(99.dp)
                        Text(
                            p.nome.ifBlank { "Personagem" },
                            color = if (marcado) Color(0xFF111112) else OrbitTokens.textHiN,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clip(forma)
                                .then(if (marcado) Modifier.background(Perola) else Modifier.border(1.dp, OrbitTokens.graphiteHair, forma))
                                .orbitPressable(onClick = { elenco = if (marcado) elenco - p.id else elenco + p.id })
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
                Text(
                    "O narrador traz eles pra história quando fizer sentido. O resto do povo ele inventa.",
                    color = OrbitTokens.textLowN,
                    fontSize = 12.sp,
                )
            }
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
                    Text("Modo jogo", color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "Lugar, hora, dinheiro, energia, inventário, relações, objetivos, dado nas ações arriscadas e sugestões de jogada.",
                        color = OrbitTokens.textMidN,
                        fontSize = 13.sp,
                    )
                }
                Spacer(Modifier.width(12.dp))
                androidx.compose.material3.Switch(
                    checked = jogo,
                    onCheckedChange = { jogo = it },
                    colors = androidx.compose.material3.SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF111112),
                        checkedTrackColor = Perola,
                        uncheckedThumbColor = OrbitTokens.textMidN,
                        uncheckedTrackColor = OrbitTokens.graphiteRaised,
                        uncheckedBorderColor = OrbitTokens.graphiteHair,
                    ),
                )
            }
            if (jogo) {
                LinhaSwitch(
                    titulo = "Modo justo",
                    dica = if (justo) {
                        "Você só tem o que está no jogo. Dinheiro, casa e coisas se conquistam jogando: trabalhando, comprando, convencendo."
                    } else {
                        "Desligado: o que você declarar sobre seu personagem (dinheiro, posses, habilidades) vale na hora."
                    },
                    marcado = justo,
                    onMudar = { justo = it },
                )
            }
            BotaoPilula("Salvar", cheio = true) {
                if (titulo.isBlank() && premissa.isBlank()) return@BotaoPilula
                onSalvo(MundoRepository.salvarMundo(id, titulo, premissa, voce, abertura, elenco.toList(), jogo, justo))
            }
            if (existente != null) {
                BotaoPilula("Apagar mundo", cheio = false) { confirmarApagar = true }
            }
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
    val progressos by MundoRepository.progressos.collectAsState()
    val bateriasTodas by MundoRepository.baterias.collectAsState()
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
    var painelAberto by remember { mutableStateOf(false) }
    // Celular do jogo: null = fechado, "" = lista de conversas, nome = conversa aberta.
    var celularAberto by remember { mutableStateOf<String?>(null) }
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
    var texto by remember { mutableStateOf("") }
    var falaApagar by remember { mutableStateOf<RoleplayRepository.Fala?>(null) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var confirmarRecomecar by remember { mutableStateOf(false) }
    val lista = rememberLazyListState()

    LaunchedEffect(falas.size, aqui) {
        val total = lista.layoutInfo.totalItemsCount
        if (total > 0) lista.animateScrollToItem(total - 1)
    }
    LaunchedEffect(gerando?.texto?.length) {
        val total = lista.layoutInfo.totalItemsCount
        if (aqui && total > 0) lista.scrollToItem(total - 1, Int.MAX_VALUE / 2)
    }
    LaunchedEffect(id) { MundoRepository.limparErro() }

    // Notificação de mensagem/e-mail novo com o celular fechado.
    var notificacao by remember { mutableStateOf<Pair<String, String>?>(null) }
    var naoLidasAntes by remember { mutableStateOf(celular.totalNaoLidas) }
    LaunchedEffect(celular.totalNaoLidas) {
        val agora = celular.totalNaoLidas
        if (agora > naoLidasAntes && celularAberto == null) {
            val email = celular.emails.lastOrNull { !it.lido }
            val ultimaMsg = celular.conversas.entries
                .filter { (k, _) -> (celular.naoLidas[k] ?: 0) > 0 }
                .maxByOrNull { (_, v) -> v.size }
            notificacao = when {
                ultimaMsg != null -> ultimaMsg.key to (ultimaMsg.value.lastOrNull()?.texto.orEmpty())
                email != null -> ("E-mail · " + email.contato) to email.assunto
                else -> null
            }
        }
        naoLidasAntes = agora
    }
    LaunchedEffect(notificacao) {
        if (notificacao != null) {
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
                local.isNotBlank() -> local
                else -> "com narrador"
            },
            ativo = aqui,
            naoLidas = if (jogo) celular.totalNaoLidas else null,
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
                            Narracao(MundoRepository.semEstado(f.texto), onLongClick = { if (!ocupado) falaApagar = f })
                            if (jogo && est != null && est.mensagens.isNotEmpty()) {
                                est.mensagens.mapNotNull { MundoRepository.lerMensagem(it) }.forEach { (nome, msg) ->
                                    MensagemChegou(nome, msg) { celularAberto = nome }
                                }
                            }
                            if (jogo && est != null) {
                                val antes = locais.take(i).lastOrNull { it != null }
                                val mud = remember(antes, est) { MundoRepository.mudancas(antes, est) }
                                val tudo = mud + est.conquistas.map { "🏆 $it" }
                                if (tudo.isNotEmpty()) LinhaMudancas(tudo)
                            }
                        }
                    }
                }
                if (aqui) {
                    item(key = "gerando") {
                        val parcial = MundoRepository.semEstado(gerando?.texto.orEmpty())
                        if (parcial.isBlank()) PontosEscrevendo() else Narracao(parcial, onLongClick = {})
                    }
                }
                // Ações sugeridas pelo narrador: um toque e vira sua jogada.
                if (jogo && !ocupado && falas.lastOrNull()?.doUsuario == false && estado.acoes.isNotEmpty()) {
                    item(key = "sugestoes") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            estado.acoes.forEach { a ->
                                AcaoSugerida(a) { MundoRepository.enviar(id, a) }
                            }
                        }
                    }
                }
                if (!ocupado && falas.isNotEmpty()) {
                    item(key = "acoes") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (falas.last().doUsuario) {
                                Chip("Narrar") { MundoRepository.refazer(id) }
                            } else {
                                Chip("Refazer") { MundoRepository.refazer(id) }
                                Chip("Esperar e observar") { MundoRepository.continuar(id) }
                                if (jogo) BotaoPassarTempo { q -> MundoRepository.passarTempo(id, q) }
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
        }
        ComposerRp(
            texto = texto,
            onTexto = { texto = it },
            dica = "O que você faz ou diz…",
            gerando = aqui,
            habilitado = !ocupado || aqui,
            onEnviar = {
                MundoRepository.enviar(id, texto)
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
                BannerJogo(Icons.Rounded.PhoneAndroid, n?.second.orEmpty(), n?.first) {
                    val quem = n?.first.orEmpty()
                    celularAberto = if (quem.startsWith("E-mail")) "" else quem
                    notificacao = null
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
                bateria = MundoRepository.bateriaDoCelular(id),
                justo = mundo?.justo == true,
                inicial = celularAberto,
                podeJogar = !ocupado,
                onIr = { l -> MundoRepository.enviar(id, "*Vou até $l.*") },
                onFechar = { celularAberto = null },
            )
        }
    }

    falaApagar?.let { f ->
        DialogoFala(
            texto = MundoRepository.semEstado(f.texto),
            rotuloApagar = "Apagar este trecho",
            onEditar = { novo -> MundoRepository.editarFala(id, f.id, novo) },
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
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(OrbitTokens.graphiteRaised)
                .border(1.dp, OrbitTokens.graphiteHair, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Public, contentDescription = null, tint = Perola, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                titulo,
                color = OrbitTokens.textHiN,
                fontSize = 17.sp,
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
                    Icon(Icons.Rounded.PhoneAndroid, contentDescription = "Celular", tint = OrbitTokens.textHiN)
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
    texto.replace("\r", "").lines().forEach { linha ->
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
    return saida
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Narracao(texto: String, onLongClick: () -> Unit) {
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
                is Trecho.Dito -> Row {
                    MonogramaPersonagem(t.nome, tamanho = 30)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        RotuloPersonagem(t.nome)
                        TextoCena(t.texto, cor = CoresCena.Fala)
                    }
                }
            }
        }
    }
}

// ───────────── Memória do mundo ─────────────

@Composable
internal fun MemoriaMundoTela(id: String, onBack: () -> Unit) {
    val memorias by MundoRepository.memorias.collectAsState()
    val lembrando by MundoRepository.lembrando.collectAsState()
    val erro by MundoRepository.erro.collectAsState()
    val mem = memorias[id] ?: MundoRepository.Memoria()
    val ocupado = id in lembrando
    var resumo by remember(mem) { mutableStateOf(mem.resumo) }
    var local by remember(mem) { mutableStateOf(mem.local) }
    var fatos by remember(mem) { mutableStateOf(mem.fatos.joinToString("\n")) }
    var gente by remember(mem) { mutableStateOf(mem.personagens.joinToString("\n")) }
    var ganchos by remember(mem) { mutableStateOf(mem.ganchos.joinToString("\n")) }
    var aviso by remember { mutableStateOf("") }
    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Cabecalho("Memória do mundo", if (ocupado) "Atualizando…" else null, onBack)
        Column(
            Modifier.padding(horizontal = OrbitMetrics.pagePadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "Atualiza sozinha a cada 8 trechos e vai em toda narração. Corrija o que estiver errado. Uma linha por item.",
                color = OrbitTokens.textLowN,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            Campo("Onde você está agora", local, { local = it }, "Lugar, hora, com quem", linhas = 2)
            Campo("O que aconteceu até aqui", resumo, { resumo = it }, "Ainda vazio", linhas = 5)
            Campo("Fatos que não podem se perder", fatos, { fatos = it }, "Um por linha", linhas = 5)
            Campo("Gente que você conhece", gente, { gente = it }, "Nome — quem é e como está com você", linhas = 5)
            Campo("Fios soltos do narrador", ganchos, { ganchos = it }, "Planos, mistérios, coisas pendentes", linhas = 3)
            BotaoPilula("Salvar", cheio = true) {
                MundoRepository.salvarMemoria(
                    id,
                    MundoRepository.Memoria(resumo, local, fatos.lines(), gente.lines(), ganchos.lines()),
                )
                aviso = "Salvo."
            }
            BotaoPilula(if (ocupado) "Atualizando…" else "Atualizar com a sessão agora", cheio = false) {
                if (!ocupado) {
                    MundoRepository.atualizarMemoria(id)
                    aviso = "Lendo a sessão…"
                }
            }
            // Memória de longo prazo (busca): o que o mundo guarda e o botão de reorganizar.
            val versao by com.ethan.orbitlab.data.roleplay.Lembrancas.versao.collectAsState()
            val reconstruindo by MundoRepository.reconstruindoMemoria.collectAsState()
            val pessoas by MundoRepository.pessoas.collectAsState()
            val guardadas = remember(versao, id) { com.ethan.orbitlab.data.roleplay.Lembrancas.de(id) }
            val reorganizando = id in reconstruindo
            var confirmar by remember { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TituloSecao("Memória de longo prazo")
                Text(
                    "${guardadas.count { it.tipo == "cena" }} lembranças de cenas · ${guardadas.count { it.tipo == "celular" }} do celular · " +
                        "${mem.capitulos.size} capítulos · ${pessoas[id].orEmpty().size} pessoas com ficha",
                    color = OrbitTokens.textMidN, fontSize = 13.sp,
                )
                Text(
                    "A cada turno, o narrador e os personagens buscam aqui só o que tem a ver com o momento. Se começarem a " +
                        "esquecer coisas, reorganize: a história é relida do começo, sem perder nada do mundo.",
                    color = OrbitTokens.textLowN, fontSize = 12.sp, lineHeight = 17.sp,
                )
            }
            BotaoPilula(
                when {
                    reorganizando -> "Relendo a história…"
                    confirmar -> "Toque de novo pra confirmar"
                    else -> "Reorganizar memória da história"
                },
                cheio = false,
            ) {
                if (reorganizando) return@BotaoPilula
                if (!confirmar) {
                    confirmar = true
                } else {
                    confirmar = false
                    MundoRepository.reconstruirMemoria(id)
                    aviso = "Relendo a história do começo. Pode continuar jogando; leva uns minutos."
                }
            }
            if (erro != null) Text(erro.orEmpty(), color = Color(0xFFE8968A), fontSize = 13.sp)
            if (aviso.isNotBlank() && erro == null) Text(aviso, color = OrbitTokens.textMidN, fontSize = 13.sp)
        }
    }
}

// ───────────── Jogo: barra, painel, cena ─────────────

/** Cor de ambiente pela hora da história (madrugada azulada, manhã dourada, fim de tarde âmbar). */
private fun corDaHora(hora: String): Color {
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

/** Faixa logo abaixo do topo: onde, quando e como está o tempo. Toque abre o painel. */
@Composable
private fun BarraEstado(e: MundoRepository.Estado, onClick: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .padding(horizontal = OrbitMetrics.pagePadding)
            .padding(bottom = 4.dp)
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.Place, contentDescription = null, tint = Perola, modifier = Modifier.size(15.dp))
        androidx.compose.animation.AnimatedContent(
            targetState = listOf(e.local, e.hora).filter { it.isNotBlank() }.joinToString(" · "),
            transitionSpec = {
                (androidx.compose.animation.slideInVertically { it / 2 } + androidx.compose.animation.fadeIn()) togetherWith
                    (androidx.compose.animation.slideOutVertically { -it / 2 } + androidx.compose.animation.fadeOut())
            },
            modifier = Modifier.weight(1f),
            label = "lugarHora",
        ) { t ->
            Text(t, color = OrbitTokens.textHiN, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        e.energia?.let { BarrinhaEnergia(it, Modifier.width(36.dp)) }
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
            Text(
                dinheiro,
                color = androidx.compose.ui.graphics.lerp(OrbitTokens.textMidN, Perola, brilho.value),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 110.dp),
            )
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
private fun BarrinhaEnergia(valor: Int, modifier: Modifier = Modifier) {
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
                .background(if (valor < 25) Color(0xFFE8968A) else Perola),
        )
    }
}

/** Painel com tudo do jogo: status, inventário, relações e objetivos. */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PainelEstado(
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
) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onFechar,
        containerColor = OrbitTokens.graphiteRaised,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = OrbitMetrics.pagePadding)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            var aba by remember { mutableStateOf(0) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Você agora", color = OrbitTokens.textHiN, fontSize = 20.sp, fontFamily = FontFamily.Serif, modifier = Modifier.weight(1f))
                if (justo) Text("modo justo", color = OrbitTokens.textLowN, fontSize = 11.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Você", "Vida", "Mapa", "Pessoas").forEachIndexed { i, nome ->
                    ChipEscolha(nome, marcado = aba == i) { aba = i }
                }
            }
            if (aba == 0) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinhaEstado(Icons.Rounded.Place, e.local)
                LinhaEstado(Icons.Rounded.Schedule, e.hora)
                LinhaEstado(Icons.Rounded.Cloud, e.clima)
                LinhaEstado(Icons.Rounded.Mood, e.humor)
            }
            e.energia?.let { v ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TituloSecao("Energia · $v/100")
                    BarrinhaEnergia(v, Modifier.fillMaxWidth())
                }
            }
            if (e.compromissos.isNotEmpty()) {
                val atrasados = MundoRepository.situacaoAgenda(e).first
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TituloSecao("Agenda")
                    e.compromissos.forEach { c ->
                        val atrasado = c in atrasados
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = if (atrasado) Color(0xFFE8968A) else OrbitTokens.textMidN,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c, color = OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 19.sp)
                                if (atrasado) Text("já passou da hora", color = Color(0xFFE8968A), fontSize = 11.sp)
                            }
                            if (onEsperar != null && !atrasado) {
                                TextButton(onClick = { onEsperar(c) }) { Text("Esperar até", color = Perola, fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloSecao(if (jogador.pontos > 0) "Atributos · ${jogador.pontos} pontos pra distribuir" else "Atributos")
                MundoRepository.ATRIBUTOS.forEach { (nome, dica) ->
                    LinhaAtributo(
                        nome = nome,
                        dica = dica,
                        valor = jogador.valor(nome),
                        xp = jogador.xp[nome] ?: 0,
                        podeSubir = jogador.pontos > 0 && jogador.valor(nome) < MundoRepository.ATRIBUTO_MAX,
                        podeDescer = jogador.pontos > 0 || jogador.valor(nome) > 0,
                        mostrarBotoes = jogador.pontos > 0,
                        onMudar = { onAtributo(nome, it) },
                    )
                }
                Text(
                    "Somam no dado quando a ação usa aquele atributo. Acertos dão experiência: a cada " +
                        "${MundoRepository.XP_POR_NIVEL}, o atributo sobe.",
                    color = OrbitTokens.textLowN,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            if (e.relacoes.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TituloSecao("Relações")
                    e.relacoes.forEach { r -> LinhaRelacao(r) }
                }
            }
            if (e.objetivos.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TituloSecao("Objetivos")
                    e.objetivos.forEach { o ->
                        Row {
                            Text("○", color = Perola, fontSize = 14.sp)
                            Spacer(Modifier.width(10.dp))
                            Text(o, color = OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 20.sp)
                        }
                    }
                }
            }
            }
            if (aba == 1) {
            if (e.dinheiro.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TituloSecao("Dinheiro")
                    e.dinheiro.split(';').forEach { LinhaEstado(Icons.Rounded.Payments, it.trim()) }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TituloSecao("Trabalho")
                if (e.trabalho.isNotBlank()) {
                    LinhaEstado(Icons.Rounded.Work, e.trabalho)
                    if (onAcao != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip("Ir trabalhar") { onAcao("*Vou trabalhar no meu turno (${e.trabalho.substringBefore(" — ")}).*") }
                            Chip("Pedir mais horas") { onAcao("*Peço pra pegar mais horas no trabalho.*") }
                        }
                    }
                } else {
                    Text("Sem trabalho por enquanto.", color = OrbitTokens.textMidN, fontSize = 13.sp)
                    if (onAcao != null) {
                        Chip("Procurar trabalho") { onAcao("*Procuro um trabalho de meio período: olho anúncios, pergunto por aí e mando currículo.*") }
                    }
                }
            }
            if (e.bens.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TituloSecao("Seus lugares e coisas")
                    e.bens.forEach { b -> CartaoPosse(b, onAcao) }
                }
            }
            if (e.inventario.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TituloSecao("Com você · ${e.inventario.size}")
                    // Grade de itens: toque num item pra examinar, usar, mostrar ou deixar de lado.
                    e.inventario.chunked(3).forEach { linha ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            linha.forEach { item ->
                                Box(Modifier.weight(1f)) {
                                    CartaoItem(item, baterias[MundoRepository.nomeDoItem(item).lowercase()], onAcao)
                                }
                            }
                            repeat(3 - linha.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    if (onAcao != null) {
                        Text("Toque num item para usar.", color = OrbitTokens.textLowN, fontSize = 12.sp)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TituloSecao(if (progresso.conquistas.isEmpty()) "Conquistas" else "Conquistas · ${progresso.conquistas.size}")
                if (progresso.conquistas.isEmpty()) {
                    Text("Nenhuma ainda. Elas chegam quando algo marcante acontece.", color = OrbitTokens.textMidN, fontSize = 13.sp)
                }
                progresso.conquistas.asReversed().forEach { c ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Perola, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.titulo, color = OrbitTokens.textHiN, fontSize = 14.sp)
                            if (c.quando.isNotBlank()) Text(c.quando, color = OrbitTokens.textLowN, fontSize = 11.sp)
                        }
                    }
                }
            }
            }
            if (aba == 2) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TituloSecao("Você está em")
                    LinhaEstado(Icons.Rounded.Place, e.local.ifBlank { "—" })
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TituloSecao("Lugares que você conhece")
                    val aqui = MundoRepository.lugarCurto(e.local)
                    val lugares = progresso.lugares.filterNot { it.equals(aqui, ignoreCase = true) }.asReversed()
                    if (lugares.isEmpty()) {
                        Text("Conforme você anda pelo mundo, os lugares ficam aqui.", color = OrbitTokens.textMidN, fontSize = 13.sp)
                    }
                    lugares.forEach { l ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .orbitPressable(onClick = { onAcao?.invoke("*Vou até $l.*") })
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Place, contentDescription = null, tint = OrbitTokens.textMidN, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(l, color = OrbitTokens.textHiN, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            if (onAcao != null) Text("Ir", color = Perola, fontSize = 13.sp)
                        }
                    }
                }
            }
            if (aba == 3) {
                val todas by MundoRepository.pessoas.collectAsState()
                val celulares by MundoRepository.celulares.collectAsState()
                val gente = todas[mundoId].orEmpty().sortedByDescending { it.momentos.size + it.fatos.size }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TituloSecao("Quem você conhece · ${gente.size}")
                    if (gente.isEmpty()) {
                        Text(
                            "Cada pessoa que aparece na história ganha uma ficha aqui, sozinha: quem é, jeito, relação com você, fatos e momentos.",
                            color = OrbitTokens.textMidN, fontSize = 13.sp,
                        )
                    }
                    gente.forEach { p ->
                        val msgs = celulares[mundoId]?.conversas?.entries
                            ?.firstOrNull { it.key.substringBefore(' ').equals(p.primeiro, ignoreCase = true) }?.value.orEmpty()
                        CartaoPessoa(p, msgs)
                    }
                }
            }
        }
    }
}

/** Ficha viva de um personagem: abre pra ver tudo que a história sabe dele. */
@Composable
private fun CartaoPessoa(p: MundoRepository.Pessoa, msgs: List<MundoRepository.MsgCel>) {
    var aberto by remember { mutableStateOf(false) }
    val forma = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .orbitPressable(onClick = { aberto = !aberto })
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(OrbitTokens.graphiteRaised),
                contentAlignment = Alignment.Center,
            ) {
                Text(p.nome.take(1).uppercase(), color = Perola, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.nome, color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                val sub = p.quem.ifBlank { p.relacao }
                if (sub.isNotBlank()) Text(sub, color = OrbitTokens.textMidN, fontSize = 12.sp, lineHeight = 17.sp, maxLines = if (aberto) 4 else 1)
            }
            if (msgs.isNotEmpty()) Text("${msgs.size} msg", color = OrbitTokens.textLowN, fontSize = 11.sp)
        }
        if (aberto) {
            @Composable
            fun bloco(titulo: String, texto: String) {
                if (texto.isBlank()) return
                Text(titulo, color = OrbitTokens.textLowN, fontSize = 11.sp)
                Text(texto, color = OrbitTokens.textHiN, fontSize = 13.sp, lineHeight = 18.sp)
            }
            bloco("Aparência", p.aparencia)
            bloco("Jeito", p.jeito)
            bloco("Com você", p.relacao)
            bloco("Fatos", p.fatos.takeLast(12).asReversed().joinToString("\n") { "• $it" })
            bloco("Momentos", p.momentos.takeLast(10).asReversed().joinToString("\n") { "• $it" })
            bloco(
                "Últimas mensagens",
                msgs.takeLast(4).joinToString("\n") { (if (it.deMim) "Você: " else p.primeiro + ": ") + it.texto.take(120) },
            )
            if (p.primeiraVez.isNotBlank()) Text("Conheceu: ${p.primeiraVez}", color = OrbitTokens.textLowN, fontSize = 11.sp)
        }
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
private fun CartaoPosse(posse: String, onAcao: ((String) -> Unit)?) {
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

@Composable
private fun LinhaEstado(icone: androidx.compose.ui.graphics.vector.ImageVector, texto: String) {
    if (texto.isBlank()) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icone, contentDescription = null, tint = OrbitTokens.textMidN, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(texto, color = OrbitTokens.textHiN, fontSize = 15.sp)
    }
}

/** «Derek 70 amigo de sempre» → monograma, nome, barra e o resto. */
@Composable
private fun LinhaRelacao(r: String) {
    val m = Regex("^(.+?)\\s*[:—–-]?\\s*(\\d{1,3})\\b\\s*[:—–-]?\\s*(.*)$").find(r.trim())
    val nome = m?.groupValues?.get(1)?.trim()?.trimEnd(':', '-', '—') ?: r
    val valor = m?.groupValues?.get(2)?.toIntOrNull()?.coerceIn(0, 100)
    val nota = m?.groupValues?.get(3).orEmpty().trim().trimStart('(', '—', '-', ' ').trimEnd(')')
    Row(verticalAlignment = Alignment.CenterVertically) {
        MonogramaPersonagem(nome, tamanho = 30)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(nome, color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                if (valor != null) Text("$valor", color = OrbitTokens.textMidN, fontSize = 12.sp)
            }
            if (valor != null) BarrinhaEnergia(valor, Modifier.fillMaxWidth())
            if (nota.isNotBlank()) Text(nota, color = OrbitTokens.textMidN, fontSize = 12.sp)
        }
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
private fun AcaoSugerida(texto: String, onClick: () -> Unit) {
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
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Perola, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(10.dp))
        Text(texto, color = OrbitTokens.textHiN, fontSize = 14.sp, lineHeight = 19.sp)
    }
}

/** Um item do inventário: ícone pelo tipo, nome, e um menu de ações que viram sua jogada. */
@Composable
private fun CartaoItem(item: String, bateria: MundoRepository.Bateria?, onAcao: ((String) -> Unit)?) {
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
                    if (bateria.carregando) {
                        ItemMenuCena(Icons.Rounded.PowerOff, "Tirar do carregador") { menu = false; onAcao("*Tiro $coisa do carregador.*") }
                    } else {
                        ItemMenuCena(Icons.Rounded.Power, "Carregar na tomada") { menu = false; onAcao("*Coloco $coisa pra carregar na tomada.*") }
                        if (!Regex("power ?bank", RegexOption.IGNORE_CASE).containsMatchIn(coisa)) {
                            ItemMenuCena(Icons.Rounded.BatteryChargingFull, "Carregar no powerbank") { menu = false; onAcao("*Ligo $coisa no powerbank pra carregar.*") }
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
private fun LinhaMudancas(mudancas: List<String>) {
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
    }
    }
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
        Chip("Passar o tempo") { menu = true }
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
private fun BannerJogo(icone: androidx.compose.ui.graphics.vector.ImageVector, texto: String, titulo: String?, onClick: () -> Unit) {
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
    }
}

/** Um atributo: nome, pra que serve, valor e os pontinhos de experiência. */
@Composable
private fun LinhaAtributo(
    nome: String,
    dica: String,
    valor: Int,
    xp: Int,
    podeSubir: Boolean,
    podeDescer: Boolean,
    mostrarBotoes: Boolean,
    onMudar: (Int) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(nome, color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(8.dp))
                repeat(MundoRepository.XP_POR_NIVEL) { i ->
                    Box(
                        Modifier
                            .padding(end = 3.dp)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (i < xp) Perola else OrbitTokens.graphiteHair),
                    )
                }
            }
            Text(dica, color = OrbitTokens.textLowN, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (mostrarBotoes) {
            IconButton(onClick = { onMudar(-1) }, enabled = podeDescer && valor > 0) {
                Icon(Icons.Rounded.Remove, contentDescription = "Tirar ponto de $nome", tint = OrbitTokens.textMidN, modifier = Modifier.size(18.dp))
            }
        }
        Text(
            if (valor >= 0) "+$valor" else "$valor",
            color = if (valor > 0) Perola else OrbitTokens.textMidN,
            fontSize = 17.sp,
            fontFamily = FontFamily.Serif,
            modifier = Modifier.widthIn(min = 28.dp),
        )
        if (mostrarBotoes) {
            IconButton(onClick = { onMudar(1) }, enabled = podeSubir) {
                Icon(Icons.Rounded.Add, contentDescription = "Pôr ponto em $nome", tint = if (podeSubir) Perola else OrbitTokens.textLowN, modifier = Modifier.size(18.dp))
            }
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

