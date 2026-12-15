package com.ethan.orbitlab.ui.roleplay

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ethan.orbitlab.data.PrefsRepository
import com.ethan.orbitlab.data.roleplay.RoleplayRepository
import com.ethan.orbitlab.ui.theme.OrbitMetrics
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.ui.theme.orbitPressable

private val Perola = Color(0xFFE8E4DA)

private sealed interface TelaRp {
    data object Lista : TelaRp
    data object Config : TelaRp
    data class Editor(val id: String?, val rascunho: RoleplayRepository.Rascunho? = null) : TelaRp
    data class Criador(val idEditando: String?) : TelaRp
    data class Conversa(val id: String) : TelaRp
}

/**
 * Roleplay privado (só para o dono do aparelho): personagens, conversa e configuração da
 * chave/modelo do OpenRouter. Tudo fica local.
 */
@Composable
fun RoleplayScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { RoleplayRepository.carregar(context) }
    var tela by remember { mutableStateOf<TelaRp>(TelaRp.Lista) }
    val voltar: () -> Unit = {
        if (tela == TelaRp.Lista) {
            onBack()
        } else {
            tela = TelaRp.Lista
        }
    }
    BackHandler(onBack = voltar)

    when (val t = tela) {
        TelaRp.Lista -> ListaPersonagens(
            onBack = onBack,
            onConfig = { tela = TelaRp.Config },
            onNovo = { tela = TelaRp.Editor(null) },
            onAbrir = { tela = TelaRp.Conversa(it) },
            onEditar = { tela = TelaRp.Editor(it) },
        )
        TelaRp.Config -> ConfigRoleplay(onBack = voltar)
        is TelaRp.Editor -> EditorPersonagem(
            id = t.id,
            rascunho = t.rascunho,
            onBack = voltar,
            onSalvo = { tela = TelaRp.Conversa(it) },
            onCriarConversando = { tela = TelaRp.Criador(t.id) },
        )
        is TelaRp.Criador -> CriadorConversando(
            onBack = { tela = TelaRp.Editor(t.idEditando) },
            onUsar = { r -> tela = TelaRp.Editor(t.idEditando, r) },
        )
        is TelaRp.Conversa -> ConversaRoleplay(
            id = t.id,
            onBack = voltar,
            onEditar = { tela = TelaRp.Editor(t.id) },
        )
    }
}

@Composable
private fun Cabecalho(titulo: String, subtitulo: String?, onBack: () -> Unit, acoes: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = OrbitTokens.textHiN)
        }
        Spacer(Modifier.width(4.dp))
        Column(Modifier.weight(1f)) {
            Text(
                titulo,
                color = OrbitTokens.textHiN,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitulo != null) {
                Text(subtitulo, color = OrbitTokens.textLowN, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        acoes()
    }
}

// ───────────── Lista ─────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListaPersonagens(
    onBack: () -> Unit,
    onConfig: () -> Unit,
    onNovo: () -> Unit,
    onAbrir: (String) -> Unit,
    onEditar: (String) -> Unit,
) {
    val personagens by RoleplayRepository.personagens.collectAsState()
    val temChave by PrefsRepository.roleplayTemChave.collectAsState()
    val modelo by PrefsRepository.roleplayModelo.collectAsState()
    Column(Modifier.fillMaxSize()) {
        Cabecalho(
            titulo = "Roleplay",
            subtitulo = if (temChave && modelo.isNotBlank()) modelo else "Configure a chave e o modelo",
            onBack = onBack,
        ) {
            IconButton(onClick = onConfig) {
                Icon(Icons.Rounded.Settings, contentDescription = "Configurar", tint = OrbitTokens.textHiN)
            }
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = OrbitMetrics.pagePadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!temChave || modelo.isBlank()) {
                item {
                    Cartao(onClick = onConfig) {
                        Text("Falta configurar", color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "Cole sua chave do OpenRouter e o modelo. Ficam só neste celular.",
                            color = OrbitTokens.textMidN,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
            items(personagens, key = { it.id }) { p ->
                Cartao(onClick = { onAbrir(p.id) }, onLongClick = { onEditar(p.id) }) {
                    Text(p.nome.ifBlank { "Sem nome" }, color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    if (p.persona.isNotBlank()) {
                        Text(p.persona, color = OrbitTokens.textMidN, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            item {
                Cartao(onClick = onNovo) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Perola, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Novo personagem", color = OrbitTokens.textHiN, fontSize = 15.sp)
                    }
                }
            }
            if (personagens.isNotEmpty()) {
                item {
                    Text(
                        "Segure um personagem para editar.",
                        color = OrbitTokens.textLowN,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Cartao(onClick: () -> Unit, onLongClick: (() -> Unit)? = null, conteudo: @Composable () -> Unit) {
    val forma = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { conteudo() }
}

// ───────────── Config ─────────────

@Composable
private fun ConfigRoleplay(onBack: () -> Unit) {
    val temChave by PrefsRepository.roleplayTemChave.collectAsState()
    val modeloSalvo by PrefsRepository.roleplayModelo.collectAsState()
    var chave by remember { mutableStateOf("") }
    var modelo by remember(modeloSalvo) { mutableStateOf(modeloSalvo) }
    var aviso by remember { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Cabecalho("Configurar roleplay", null, onBack)
        Column(
            Modifier.padding(horizontal = OrbitMetrics.pagePadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Campo(
                rotulo = if (temChave) "Chave do OpenRouter (salva · cole outra para trocar)" else "Chave do OpenRouter",
                valor = chave,
                onMudar = { chave = it },
                placeholder = "sk-or-…",
                senha = true,
            )
            Campo(
                rotulo = "Modelo",
                valor = modelo,
                onMudar = { modelo = it },
                placeholder = "fornecedor/modelo, como aparece no OpenRouter",
            )
            Text(
                "A chave fica cifrada só neste celular: não vai pro APK, pro Firebase nem pro luna-core. " +
                    "As conversas também ficam só aqui. O que o modelo aceita depende dele e do provedor no OpenRouter.",
                color = OrbitTokens.textLowN,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            BotaoPilula("Salvar", cheio = true) {
                if (chave.isNotBlank()) PrefsRepository.salvarRoleplayChave(chave)
                PrefsRepository.salvarRoleplayModelo(modelo)
                chave = ""
                aviso = "Salvo."
            }
            if (temChave) {
                BotaoPilula("Apagar chave", cheio = false) {
                    PrefsRepository.salvarRoleplayChave("")
                    aviso = "Chave apagada."
                }
            }
            if (aviso.isNotBlank()) Text(aviso, color = OrbitTokens.textMidN, fontSize = 13.sp)
        }
    }
}

@Composable
private fun Campo(
    rotulo: String,
    valor: String,
    onMudar: (String) -> Unit,
    placeholder: String,
    senha: Boolean = false,
    linhas: Int = 1,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onMudar,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(rotulo) },
        placeholder = { Text(placeholder) },
        singleLine = linhas == 1,
        minLines = linhas,
        visualTransformation = if (senha) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (senha) KeyboardType.Password else KeyboardType.Text,
            capitalization = if (senha || linhas == 1) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Perola,
            unfocusedBorderColor = OrbitTokens.graphiteHair,
            focusedTextColor = OrbitTokens.textHiN,
            unfocusedTextColor = OrbitTokens.textHiN,
            focusedLabelColor = Perola,
            unfocusedLabelColor = OrbitTokens.textLowN,
            cursorColor = Perola,
            focusedContainerColor = OrbitTokens.graphiteSurf,
            unfocusedContainerColor = OrbitTokens.graphiteSurf,
        ),
    )
}

@Composable
private fun BotaoPilula(texto: String, cheio: Boolean, onClick: () -> Unit) {
    val forma = RoundedCornerShape(99.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(forma)
            .then(if (cheio) Modifier.background(Perola) else Modifier.border(1.dp, OrbitTokens.graphiteHair, forma))
            .orbitPressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, color = if (cheio) Color(0xFF111112) else OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

// ───────────── Editor ─────────────

@Composable
private fun EditorPersonagem(
    id: String?,
    rascunho: RoleplayRepository.Rascunho?,
    onBack: () -> Unit,
    onSalvo: (String) -> Unit,
    onCriarConversando: () -> Unit,
) {
    val existente = remember(id) { RoleplayRepository.personagens.value.firstOrNull { it.id == id } }
    // Ficha vinda da conversa de criação preenche os campos (o que veio vazio mantém o atual).
    var nome by remember { mutableStateOf(rascunho?.nome?.ifBlank { null } ?: existente?.nome.orEmpty()) }
    var persona by remember { mutableStateOf(rascunho?.persona?.ifBlank { null } ?: existente?.persona.orEmpty()) }
    var saudacao by remember { mutableStateOf(rascunho?.saudacao?.ifBlank { null } ?: existente?.saudacao.orEmpty()) }
    var confirmarApagar by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Cabecalho(if (existente == null) "Novo personagem" else "Editar personagem", null, onBack)
        Column(
            Modifier.padding(horizontal = OrbitMetrics.pagePadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Cartao(onClick = onCriarConversando) {
                Text(
                    if (existente == null) "Criar conversando com a IA" else "Refazer conversando com a IA",
                    color = OrbitTokens.textHiN,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    "Conta a ideia e o modelo pergunta o resto e escreve a ficha pra você.",
                    color = OrbitTokens.textMidN,
                    fontSize = 13.sp,
                )
            }
            if (rascunho != null) {
                Text("Ficha preenchida pela conversa. Ajuste o que quiser e salve.", color = OrbitTokens.textLowN, fontSize = 12.sp)
            }
            Campo("Nome", nome, { nome = it }, "Como o personagem se chama")
            Campo(
                "Persona",
                persona,
                { persona = it },
                "Quem é, como fala, o cenário, o que você quiser que ele saiba",
                linhas = 6,
            )
            Campo("Primeira fala (opcional)", saudacao, { saudacao = it }, "Como ele abre a cena", linhas = 3)
            BotaoPilula("Salvar", cheio = true) {
                if (nome.isBlank()) return@BotaoPilula
                onSalvo(RoleplayRepository.salvarPersonagem(id, nome, persona, saudacao))
            }
            if (existente != null) {
                BotaoPilula("Apagar personagem", cheio = false) { confirmarApagar = true }
            }
        }
    }
    if (confirmarApagar && existente != null) {
        AlertDialog(
            onDismissRequest = { confirmarApagar = false },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Apagar ${existente.nome}?", color = OrbitTokens.textHiN) },
            text = { Text("O personagem e a conversa somem deste celular.", color = OrbitTokens.textMidN) },
            confirmButton = {
                TextButton(onClick = {
                    confirmarApagar = false
                    RoleplayRepository.apagarPersonagem(existente.id)
                    onBack()
                }) { Text("Apagar", color = Color(0xFFE8968A)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarApagar = false }) { Text("Cancelar", color = OrbitTokens.textHiN) }
            },
        )
    }
}

// ───────────── Conversa ─────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversaRoleplay(id: String, onBack: () -> Unit, onEditar: () -> Unit) {
    val personagens by RoleplayRepository.personagens.collectAsState()
    val conversas by RoleplayRepository.conversas.collectAsState()
    val gerando by RoleplayRepository.gerando.collectAsState()
    val erro by RoleplayRepository.erro.collectAsState()
    val p = personagens.firstOrNull { it.id == id }
    val falas = conversas[id].orEmpty()
    val gerandoAqui = gerando?.personagemId == id
    val ocupado = gerando != null
    var texto by remember { mutableStateOf("") }
    var falaApagar by remember { mutableStateOf<RoleplayRepository.Fala?>(null) }
    var confirmarRecomecar by remember { mutableStateOf(false) }
    val lista = rememberLazyListState()

    LaunchedEffect(falas.size, gerandoAqui) {
        val total = falas.size + if (gerandoAqui) 1 else 0
        if (total > 0) lista.animateScrollToItem(total - 1)
    }
    LaunchedEffect(gerando?.texto?.length) {
        if (gerandoAqui) lista.scrollToItem(falas.size, Int.MAX_VALUE / 2)
    }
    LaunchedEffect(id) { RoleplayRepository.limparErro() }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Cabecalho(titulo = p?.nome ?: "Personagem", subtitulo = "Roleplay privado", onBack = onBack) {
            IconButton(onClick = { confirmarRecomecar = true }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Recomeçar conversa", tint = OrbitTokens.textHiN)
            }
            IconButton(onClick = onEditar) {
                Icon(Icons.Rounded.Settings, contentDescription = "Editar personagem", tint = OrbitTokens.textHiN)
            }
        }
        LazyColumn(
            state = lista,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = OrbitMetrics.pagePadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(falas, key = { it.id }) { f ->
                FalaRp(
                    texto = f.texto,
                    doUsuario = f.doUsuario,
                    onLongClick = { if (!ocupado) falaApagar = f },
                )
            }
            if (gerandoAqui) {
                item(key = "gerando") {
                    FalaRp(texto = gerando?.texto.orEmpty().ifBlank { "…" }, doUsuario = false, onLongClick = {})
                }
            }
            if (!ocupado && falas.lastOrNull()?.doUsuario == false) {
                item(key = "acoes") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("Refazer") { RoleplayRepository.refazer(id) }
                        Chip("Continuar") { RoleplayRepository.continuar(id) }
                    }
                }
            }
            if (!ocupado && falas.lastOrNull()?.doUsuario == true) {
                item(key = "responder") {
                    Chip("Responder") { RoleplayRepository.refazer(id) }
                }
            }
            if (erro != null) {
                item(key = "erro") {
                    Text(erro.orEmpty(), color = Color(0xFFE8968A), fontSize = 13.sp)
                }
            }
        }
        ComposerRp(
            texto = texto,
            onTexto = { texto = it },
            gerando = gerandoAqui,
            habilitado = !ocupado || gerandoAqui,
            onEnviar = {
                RoleplayRepository.enviar(id, texto)
                texto = ""
            },
            onParar = { RoleplayRepository.parar() },
        )
    }

    falaApagar?.let { f ->
        AlertDialog(
            onDismissRequest = { falaApagar = null },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Apagar esta fala?", color = OrbitTokens.textHiN) },
            confirmButton = {
                TextButton(onClick = {
                    RoleplayRepository.apagarFala(id, f.id)
                    falaApagar = null
                }) { Text("Apagar", color = Color(0xFFE8968A)) }
            },
            dismissButton = {
                TextButton(onClick = { falaApagar = null }) { Text("Cancelar", color = OrbitTokens.textHiN) }
            },
        )
    }
    if (confirmarRecomecar) {
        AlertDialog(
            onDismissRequest = { confirmarRecomecar = false },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Recomeçar a conversa?", color = OrbitTokens.textHiN) },
            text = { Text("Apaga as falas e volta para a primeira fala do personagem.", color = OrbitTokens.textMidN) },
            confirmButton = {
                TextButton(onClick = {
                    confirmarRecomecar = false
                    RoleplayRepository.recomecar(id)
                }) { Text("Recomeçar", color = Color(0xFFE8968A)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarRecomecar = false }) { Text("Cancelar", color = OrbitTokens.textHiN) }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FalaRp(texto: String, doUsuario: Boolean, onLongClick: () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = if (doUsuario) Alignment.CenterEnd else Alignment.CenterStart) {
        val forma = RoundedCornerShape(20.dp)
        Text(
            texto,
            color = OrbitTokens.textHiN,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            modifier = Modifier
                .then(if (doUsuario) Modifier.widthIn(max = 320.dp) else Modifier.fillMaxWidth())
                .clip(forma)
                .then(if (doUsuario) Modifier.background(OrbitTokens.graphiteRaised) else Modifier)
                .combinedClickable(onClick = {}, onLongClick = onLongClick)
                .padding(horizontal = if (doUsuario) 14.dp else 2.dp, vertical = if (doUsuario) 10.dp else 2.dp),
        )
    }
}

@Composable
private fun Chip(texto: String, onClick: () -> Unit) {
    val forma = RoundedCornerShape(99.dp)
    Text(
        texto,
        color = OrbitTokens.textHiN,
        fontSize = 13.sp,
        modifier = Modifier
            .clip(forma)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun ComposerRp(
    texto: String,
    onTexto: (String) -> Unit,
    gerando: Boolean,
    habilitado: Boolean,
    onEnviar: () -> Unit,
    onParar: () -> Unit,
) {
    val forma = RoundedCornerShape(26.dp)
    Row(
        Modifier
            .padding(horizontal = OrbitMetrics.pagePadding)
            .padding(top = 6.dp, bottom = 12.dp)
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteRaised)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = texto,
            onValueChange = onTexto,
            modifier = Modifier.weight(1f),
            textStyle = TextStyle(color = OrbitTokens.textHiN, fontSize = 16.sp, lineHeight = 22.sp),
            cursorBrush = SolidColor(Perola),
            maxLines = 6,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            decorationBox = { campo ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (texto.isEmpty()) Text("Sua fala…", color = OrbitTokens.textMidN, fontSize = 16.sp)
                    campo()
                }
            },
        )
        Spacer(Modifier.width(8.dp))
        val podeEnviar = texto.isNotBlank() && habilitado && !gerando
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (gerando || podeEnviar) OrbitTokens.textHiN else OrbitTokens.graphiteHair)
                .orbitPressable(onClick = { if (gerando) onParar() else if (podeEnviar) onEnviar() }),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (gerando) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                contentDescription = if (gerando) "Parar" else "Enviar",
                tint = if (gerando || podeEnviar) OrbitTokens.graphiteBg else OrbitTokens.textHiN,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

// ───────────── Criar conversando ─────────────

@Composable
private fun CriadorConversando(
    onBack: () -> Unit,
    onUsar: (RoleplayRepository.Rascunho) -> Unit,
) {
    LaunchedEffect(Unit) { RoleplayRepository.limparCriacao() }
    val falas by RoleplayRepository.criacao.collectAsState()
    val gerando by RoleplayRepository.criacaoGerando.collectAsState()
    val erro by RoleplayRepository.erro.collectAsState()
    var texto by remember { mutableStateOf("") }
    val lista = rememberLazyListState()
    LaunchedEffect(falas.size, gerando != null, gerando?.length) {
        val total = falas.size + if (gerando != null) 1 else 0
        if (total > 0) lista.scrollToItem(total - 1, Int.MAX_VALUE / 2)
    }
    val sair = {
        RoleplayRepository.limparCriacao()
        onBack()
    }
    BackHandler(onBack = sair)

    Column(
        Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Cabecalho("Criar personagem", "Conversando com o modelo", sair)
        LazyColumn(
            state = lista,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = OrbitMetrics.pagePadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (falas.isEmpty() && gerando == null) {
                item(key = "dica") {
                    Text(
                        "Conta a ideia do personagem do jeito que vier: quem é, o cenário, o clima da história. " +
                            "O modelo pergunta o que faltar e, no fim, escreve a ficha. " +
                            "Se quiser fechar antes, é só dizer «pode finalizar».",
                        color = OrbitTokens.textMidN,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )
                }
            }
            items(falas, key = { it.id }) { f ->
                val ficha = if (f.doUsuario) null else RoleplayRepository.extrairRascunho(f.texto)
                val visivel = if (f.doUsuario) f.texto else RoleplayRepository.semFicha(f.texto)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (visivel.isNotBlank()) FalaRp(texto = visivel, doUsuario = f.doUsuario, onLongClick = {})
                    if (ficha != null) CartaoFicha(ficha) { RoleplayRepository.limparCriacao(); onUsar(ficha) }
                }
            }
            gerando?.let { g ->
                item(key = "gerando") {
                    val visivel = RoleplayRepository.semFicha(g)
                    val escrevendoFicha = g.contains("<personagem>")
                    FalaRp(
                        texto = when {
                            visivel.isNotBlank() -> visivel
                            escrevendoFicha -> "Escrevendo a ficha…"
                            else -> "…"
                        },
                        doUsuario = false,
                        onLongClick = {},
                    )
                }
            }
            if (gerando == null && falas.isNotEmpty() && RoleplayRepository.rascunhoDaCriacao() == null) {
                item(key = "finalizar") {
                    Chip("Pode finalizar") { RoleplayRepository.conversarCriacao("Pode finalizar e escrever a ficha.") }
                }
            }
            if (erro != null) {
                item(key = "erro") { Text(erro.orEmpty(), color = Color(0xFFE8968A), fontSize = 13.sp) }
            }
        }
        ComposerRp(
            texto = texto,
            onTexto = { texto = it },
            gerando = gerando != null,
            habilitado = true,
            onEnviar = {
                RoleplayRepository.conversarCriacao(texto)
                texto = ""
            },
            onParar = { RoleplayRepository.pararCriacao() },
        )
    }
}

@Composable
private fun CartaoFicha(r: RoleplayRepository.Rascunho, onUsar: () -> Unit) {
    val forma = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, OrbitTokens.graphiteHair, forma)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(r.nome.ifBlank { "Personagem" }, color = OrbitTokens.textHiN, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        if (r.persona.isNotBlank()) {
            Text(r.persona, color = OrbitTokens.textMidN, fontSize = 13.sp, lineHeight = 19.sp, maxLines = 8, overflow = TextOverflow.Ellipsis)
        }
        if (r.saudacao.isNotBlank()) {
            Text("Primeira fala: ${r.saudacao}", color = OrbitTokens.textLowN, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        BotaoPilula("Usar esta ficha", cheio = true, onClick = onUsar)
        Text("Ou peça mudanças aqui embaixo.", color = OrbitTokens.textLowN, fontSize = 12.sp)
    }
}
