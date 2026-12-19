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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ChatBubbleOutline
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.height
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.Brush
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
import com.ethan.orbitlab.data.roleplay.MemoriaRoleplay
import com.ethan.orbitlab.ui.theme.OrbitMetrics
import com.ethan.orbitlab.ui.theme.OrbitTokens
import com.ethan.orbitlab.ui.theme.orbitPressable

internal val Perola = Color(0xFFE8E4DA)

private sealed interface TelaRp {
    data object Lista : TelaRp
    data object Config : TelaRp
    /** [mundoId]: o personagem entra nesse mundo ao salvar; [depois]: pra onde ir depois de salvar. */
    data class Editor(
        val id: String?,
        val rascunho: RoleplayRepository.Rascunho? = null,
        val mundoId: String? = null,
        val depois: TelaRp? = null,
    ) : TelaRp
    data class Criador(val idEditando: String?, val mundoId: String? = null, val depois: TelaRp? = null) : TelaRp
    data class Memoria(val cenaId: String) : TelaRp
    data class Conversa(val id: String) : TelaRp
    /** [rascunho]: campos vindos da conversa com a IA (ou o que estava na tela antes de abrir a conversa). */
    data class EditorMundo(val id: String?, val rascunho: RoleplayRepository.RascunhoMundo? = null) : TelaRp
    /** Conversa pra criar/desenvolver um mundo; [base] é o que já estava escrito. */
    data class CriadorMundo(val id: String?, val base: RoleplayRepository.RascunhoMundo?) : TelaRp
    data class Sessao(val id: String) : TelaRp
    data class MemoriaMundo(val id: String) : TelaRp
}

/** Pra onde o voltar do sistema leva: o mesmo lugar que a seta de voltar de cada tela. */
private fun telaAnterior(t: TelaRp): TelaRp = when (t) {
    TelaRp.Lista, TelaRp.Config -> TelaRp.Lista
    is TelaRp.Editor -> t.depois ?: TelaRp.Lista
    is TelaRp.Criador -> if (t.idEditando == null && t.depois != null) t.depois else TelaRp.Editor(t.idEditando, null, t.mundoId, t.depois)
    is TelaRp.Memoria -> TelaRp.Conversa(t.cenaId)
    is TelaRp.Conversa -> TelaRp.Lista
    is TelaRp.EditorMundo -> if (t.id != null) TelaRp.Sessao(t.id) else TelaRp.Lista
    is TelaRp.CriadorMundo -> TelaRp.EditorMundo(t.id, t.base)
    is TelaRp.Sessao -> TelaRp.Lista
    is TelaRp.MemoriaMundo -> TelaRp.Sessao(t.id)
}

/** Guarda só telas que dá pra reabrir pelo id; rascunho de criação não é salvo (volta pra lista). */
private val TelaRpSaver = androidx.compose.runtime.saveable.Saver<TelaRp, String>(
    save = { t ->
        when (t) {
            TelaRp.Config -> "config"
            is TelaRp.Conversa -> "conversa:" + t.id
            is TelaRp.Memoria -> "memoria:" + t.cenaId
            is TelaRp.Sessao -> "sessao:" + t.id
            is TelaRp.MemoriaMundo -> "memoriaMundo:" + t.id
            is TelaRp.EditorMundo -> if (t.id != null && t.rascunho == null) "editorMundo:" + t.id else "lista"
            is TelaRp.Editor -> if (t.id != null && t.rascunho == null && t.depois == null && t.mundoId == null) "editor:" + t.id else "lista"
            else -> "lista"
        }
    },
    restore = { v ->
        val id = v.substringAfter(':', "")
        when (v.substringBefore(':')) {
            "config" -> TelaRp.Config
            "conversa" -> TelaRp.Conversa(id)
            "memoria" -> TelaRp.Memoria(id)
            "sessao" -> TelaRp.Sessao(id)
            "memoriaMundo" -> TelaRp.MemoriaMundo(id)
            "editorMundo" -> TelaRp.EditorMundo(id)
            "editor" -> TelaRp.Editor(id)
            else -> TelaRp.Lista
        }
    },
)

/**
 * Roleplay privado (só para o dono do aparelho): personagens, conversa e configuração da
 * chave/modelo do OpenRouter. Tudo fica local.
 */
@Composable
fun RoleplayScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        RoleplayRepository.carregar(context)
        com.ethan.orbitlab.data.roleplay.MundoRepository.carregar(context)
    }
    // Sobrevive a girar a tela e ao sistema fechar o app em segundo plano (rascunhos de criação voltam pra lista).
    var tela by rememberSaveable(stateSaver = TelaRpSaver) { mutableStateOf<TelaRp>(TelaRp.Lista) }
    val voltar: () -> Unit = {
        if (tela == TelaRp.Lista) {
            onBack()
        } else {
            tela = telaAnterior(tela)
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
            onAbrirMundo = { tela = TelaRp.Sessao(it) },
            onEditarMundo = { tela = TelaRp.EditorMundo(it) },
            onNovoMundo = { tela = TelaRp.EditorMundo(null) },
        )
        TelaRp.Config -> ConfigRoleplay(onBack = voltar)
        is TelaRp.Editor -> EditorPersonagem(
            id = t.id,
            rascunho = t.rascunho,
            onBack = { tela = t.depois ?: TelaRp.Lista },
            onSalvo = { novo ->
                t.mundoId?.let { com.ethan.orbitlab.data.roleplay.MundoRepository.adicionarAoElenco(it, novo) }
                tela = t.depois ?: TelaRp.Conversa(novo)
            },
            onCriarConversando = { tela = TelaRp.Criador(t.id, t.mundoId, t.depois) },
        )
        is TelaRp.Criador -> CriadorConversando(
            mundoInicial = t.mundoId,
            onBack = { tela = if (t.idEditando == null && t.depois != null) t.depois else TelaRp.Editor(t.idEditando, null, t.mundoId, t.depois) },
            onUsar = { r, mundo -> tela = TelaRp.Editor(t.idEditando, r, mundo, t.depois ?: mundo?.let { TelaRp.Sessao(it) }) },
        )
        is TelaRp.Conversa -> ConversaRoleplay(
            id = t.id,
            onBack = voltar,
            onEditar = { tela = TelaRp.Editor(t.id) },
            onMemoria = { tela = TelaRp.Memoria(t.id) },
        )
        is TelaRp.CriadorMundo -> CriadorConversando(
            mundoInicial = null,
            onBack = { tela = TelaRp.EditorMundo(t.id, t.base) },
            onUsar = { _, _ -> },
            baseMundo = t.base,
            onUsarMundo = { r -> tela = TelaRp.EditorMundo(t.id, r) },
        )
        is TelaRp.EditorMundo -> EditorMundo(
            id = t.id,
            rascunho = t.rascunho,
            onConversar = { base -> tela = TelaRp.CriadorMundo(t.id, base) },
            onBack = { tela = if (t.id != null) TelaRp.Sessao(t.id) else TelaRp.Lista },
            onSalvo = { tela = TelaRp.Sessao(it) },
            onCriarPersonagem = { mundo -> tela = TelaRp.Criador(null, mundo, TelaRp.EditorMundo(mundo)) },
        )
        is TelaRp.Sessao -> SessaoMundo(
            id = t.id,
            onBack = voltar,
            onEditar = { tela = TelaRp.EditorMundo(t.id) },
            onMemoria = { tela = TelaRp.MemoriaMundo(t.id) },
            onCriarPersonagem = { tela = TelaRp.Criador(null, t.id, TelaRp.Sessao(t.id)) },
        )
        is TelaRp.MemoriaMundo -> MemoriaMundoTela(
            id = t.id,
            onBack = { tela = TelaRp.Sessao(t.id) },
        )
        is TelaRp.Memoria -> MemoriaTela(
            cenaId = t.cenaId,
            onBack = { tela = TelaRp.Conversa(t.cenaId) },
        )
    }
}

@Composable
internal fun Cabecalho(titulo: String, subtitulo: String?, onBack: () -> Unit, acoes: @Composable () -> Unit = {}) {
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
    onAbrirMundo: (String) -> Unit,
    onEditarMundo: (String) -> Unit,
    onNovoMundo: () -> Unit,
) {
    val personagens by RoleplayRepository.personagens.collectAsState()
    val mundos by com.ethan.orbitlab.data.roleplay.MundoRepository.mundos.collectAsState()
    val memoriasMundo by com.ethan.orbitlab.data.roleplay.MundoRepository.memorias.collectAsState()
    @Suppress("UNUSED_VARIABLE")
    val recentes by com.ethan.orbitlab.data.roleplay.MundoRepository.recentes.collectAsState()
    val temChave by PrefsRepository.roleplayTemChave.collectAsState()
    val modelo by PrefsRepository.roleplayModelo.collectAsState()
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = OrbitTokens.textHiN)
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .padding(end = 8.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(OrbitTokens.graphiteSurf)
                    .orbitPressable(onClick = onConfig),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = "Ajustes do roleplay", tint = OrbitTokens.textHiN, modifier = Modifier.size(20.dp))
            }
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = OrbitMetrics.pagePadding, end = OrbitMetrics.pagePadding, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "titulo") {
                Column(Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Seus mundos", color = OrbitTokens.textHiN, fontSize = 30.sp, fontFamily = FontFamily.Serif)
                    Text(
                        if (temChave && modelo.isNotBlank()) modelo.substringAfter('/') + " · chave neste celular" else "Configure a chave e o modelo",
                        color = OrbitTokens.textLowN,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!temChave || modelo.isBlank()) {
                item(key = "configurar") {
                    Cartao(onClick = onConfig) {
                        Text("Falta configurar", color = OrbitTokens.textHiN, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "Cole sua chave do OpenRouter ou da Groq e escolha o modelo. Ficam só neste celular.",
                            color = OrbitTokens.textMidN,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
            secaoMundos(mundos, memoriasMundo, onAbrirMundo, onEditarMundo, onNovoMundo)
            item(key = "titulo-personagens") {
                Box(Modifier.padding(top = 14.dp)) { TituloSecao("Personagens · conversa direta") }
            }
            item(key = "personagens") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    personagens.forEach { p ->
                        RostoNaLista(
                            nome = p.nome.ifBlank { "Sem nome" },
                            onClick = { onAbrir(p.id) },
                            onLongClick = { onEditar(p.id) },
                        ) { MonogramaPersonagem(p.nome, tamanho = 58, cor = corDoNome(p.nome)) }
                    }
                    RostoNaLista(nome = "Novo", onClick = onNovo, onLongClick = null) {
                        Box(
                            Modifier.size(58.dp).bordaTracejada(29.dp),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Add, contentDescription = "Novo personagem", tint = OrbitTokens.textMidN, modifier = Modifier.size(22.dp)) }
                    }
                }
            }
            if (mundos.isNotEmpty() || personagens.isNotEmpty()) {
                item(key = "dica") {
                    Text(
                        "Segure um mundo ou personagem para editar.",
                        color = OrbitTokens.textLowN,
                        fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RostoNaLista(nome: String, onClick: () -> Unit, onLongClick: (() -> Unit)?, rosto: @Composable () -> Unit) {
    Column(
        Modifier
            .width(64.dp)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        rosto()
        Text(nome, color = OrbitTokens.textMidN, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Cartao(onClick: () -> Unit, onLongClick: (() -> Unit)? = null, conteudo: @Composable () -> Unit) {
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
    val temChaveOr by PrefsRepository.roleplayTemChaveOpenRouter.collectAsState()
    val temChaveGroq by PrefsRepository.roleplayTemChaveGroq.collectAsState()
    val modeloSalvo by PrefsRepository.roleplayModelo.collectAsState()
    var chave by remember { mutableStateOf("") }
    var chaveGroq by remember { mutableStateOf("") }
    val modeloMemSalvo by PrefsRepository.roleplayModeloMemoria.collectAsState()
    val catalogo by PrefsRepository.roleplayCatalogo.collectAsState()
    var aviso by remember { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Cabecalho("Ajustes do roleplay", null, onBack)
        var trocandoChave by remember { mutableStateOf(false) }
        var trocandoGroq by remember { mutableStateOf(false) }
        Column(
            Modifier.padding(start = OrbitMetrics.pagePadding, end = OrbitMetrics.pagePadding, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloSecao("Conexão")
                CartaoGrupo {
                    LinhaChave(
                        provedor = "OpenRouter",
                        conectado = temChaveOr,
                        trocando = trocandoChave,
                        onTrocar = { trocandoChave = !trocandoChave; chave = "" },
                        valor = chave,
                        onMudar = { chave = it },
                        placeholder = "sk-or-…",
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(1.dp)
                            .background(OrbitTokens.graphiteHair),
                    )
                    LinhaChave(
                        provedor = "Groq",
                        conectado = temChaveGroq,
                        trocando = trocandoGroq,
                        onTrocar = { trocandoGroq = !trocandoGroq; chaveGroq = "" },
                        valor = chaveGroq,
                        onMudar = { chaveGroq = it },
                        placeholder = "gsk_…",
                        opcional = true,
                    )
                }
                Text(
                    "Basta uma das duas. Modelo escrito como «groq:nome» usa a Groq (tem plano grátis, com limite " +
                        "por minuto e por dia); o resto vai pelo OpenRouter. Lembranças e fotos só funcionam com o OpenRouter.",
                    color = OrbitTokens.textLowN,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloSecao("Meus modelos")
                if (catalogo.isEmpty()) {
                    Text(
                        "Guarde aqui os modelos que você usa. Depois é só tocar pra trocar, aqui ou no ✦ do topo da cena.",
                        color = OrbitTokens.textMidN,
                        fontSize = 13.sp,
                    )
                } else {
                    CartaoGrupo {
                        catalogo.forEach { m ->
                            LinhaModelo(
                                m,
                                escolhido = m.id == modeloSalvo,
                                semChave = if (m.groq) !temChaveGroq else !temChaveOr,
                                acao = {
                                    IconButton(onClick = { PrefsRepository.removerDoCatalogo(m.id) }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Tirar ${m.nome} do catálogo", tint = OrbitTokens.textLowN, modifier = Modifier.size(18.dp))
                                    }
                                },
                            ) {
                                PrefsRepository.salvarRoleplayModelo(m.id)
                                aviso = "Narração agora com ${m.nome}."
                            }
                        }
                    }
                    Text(
                        "Toque num modelo pra usar na narração e nos personagens.",
                        color = OrbitTokens.textLowN,
                        fontSize = 12.sp,
                    )
                }
                var novoApelido by remember { mutableStateOf("") }
                var novoId by remember { mutableStateOf("") }
                Campo(
                    rotulo = "Modelo",
                    valor = novoId,
                    onMudar = { novoId = it },
                    placeholder = "fornecedor/modelo do OpenRouter, ou groq:modelo",
                )
                Campo(
                    rotulo = "Apelido (opcional)",
                    valor = novoApelido,
                    onMudar = { novoApelido = it },
                    placeholder = "ex.: Narrador bom, Rápido pra memória",
                )
                BotaoPilula("Adicionar ao catálogo", cheio = false) {
                    if (novoId.isNotBlank()) {
                        PrefsRepository.salvarNoCatalogo(novoId, novoApelido)
                        if (modeloSalvo.isBlank()) PrefsRepository.salvarRoleplayModelo(novoId)
                        aviso = "Adicionado."
                        novoId = ""
                        novoApelido = ""
                    }
                }
                if (temChaveGroq || chaveGroq.isNotBlank()) {
                    Text("Da Groq, com um toque:", color = OrbitTokens.textLowN, fontSize = 12.sp)
                    SugestoesGroq { id ->
                        val nome = com.ethan.orbitlab.data.openrouter.Groq.sugestoes.firstOrNull { it.first == id }?.second.orEmpty()
                        PrefsRepository.salvarNoCatalogo(id, nome)
                        aviso = "$nome no catálogo."
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloSecao("Regras do narrador")
                val regrasNovas by PrefsRepository.roleplayRegrasNovas.collectAsState()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PilulaEscolha("Enxutas (novas)", regrasNovas) { PrefsRepository.setRoleplayRegrasNovas(true) }
                    PilulaEscolha("Antigas", !regrasNovas) { PrefsRepository.setRoleplayRegrasNovas(false) }
                }
                Text(
                    "As enxutas dizem o mesmo em 12 regras, sem repetição, e gastam menos por narração. " +
                        "Se a narração piorar, volte pras antigas e me conte o que mudou.",
                    color = OrbitTokens.textLowN,
                    fontSize = 12.sp,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloSecao("Memória")
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PilulaEscolha("Igual à narração", modeloMemSalvo.isBlank()) { PrefsRepository.salvarRoleplayModeloMemoria("") }
                    catalogo.forEach { m ->
                        PilulaEscolha(m.nome, modeloMemSalvo == m.id) { PrefsRepository.salvarRoleplayModeloMemoria(m.id) }
                    }
                }
                Text(
                    "A memória é um resumo que o app pede de tempos em tempos. Um modelo bom em seguir " +
                        "formato (ex.: deepseek/deepseek-v4.1-flash-1017) erra menos aqui que um de roleplay.",
                    color = OrbitTokens.textLowN,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            SecaoSyncDiagnostico()
            BotaoPilula("Salvar chaves", cheio = true) {
                if (chave.isNotBlank()) PrefsRepository.salvarRoleplayChave(chave)
                if (chaveGroq.isNotBlank()) PrefsRepository.salvarRoleplayChaveGroq(chaveGroq)
                chave = ""
                chaveGroq = ""
                trocandoChave = false
                trocandoGroq = false
                aviso = "Salvo."
            }
            if (aviso.isNotBlank()) Text(aviso, color = OrbitTokens.textMidN, fontSize = 13.sp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(OrbitTokens.graphiteSurf)
                    .padding(16.dp),
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = OrbitTokens.textMidN, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    "As chaves ficam só neste celular: não vão pro APK, pro Firebase nem pro luna-core. As conversas também, " +
                        "a não ser com a cópia pra diagnóstico ligada (aí vão pro seu espaço no Firebase). " +
                        "O que o modelo aceita depende dele e do provedor.",
                    color = OrbitTokens.textMidN,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                )
            }
            if (temChaveOr) {
                TextoApagar("Apagar chave do OpenRouter") {
                    PrefsRepository.salvarRoleplayChave("")
                    aviso = "Chave do OpenRouter apagada."
                }
            }
            if (temChaveGroq) {
                TextoApagar("Apagar chave da Groq") {
                    PrefsRepository.salvarRoleplayChaveGroq("")
                    aviso = "Chave da Groq apagada."
                }
            }
        }
    }
}

/** Uma linha de provedor no cartão «Conexão»: status, «Trocar» e o campo da chave. */
@Composable
private fun LinhaChave(
    provedor: String,
    conectado: Boolean,
    trocando: Boolean,
    onTrocar: () -> Unit,
    valor: String,
    onMudar: (String) -> Unit,
    placeholder: String,
    opcional: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(if (conectado) Color(0xFF6FCF97) else OrbitTokens.textLowN),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (conectado) "$provedor conectado" else "Sem chave do $provedor",
                color = OrbitTokens.textHiN,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                when {
                    conectado -> "Chave cifrada neste celular"
                    opcional -> "Opcional: modelos grátis com limite"
                    else -> "Cole a sua pra começar"
                },
                color = OrbitTokens.textMidN,
                fontSize = 12.5.sp,
            )
        }
        if (conectado) {
            Text(
                if (trocando) "Cancelar" else "Trocar",
                color = Perola,
                fontSize = 14.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .orbitPressable(onClick = onTrocar)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
    if (!conectado || trocando) {
        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
            Campo(
                rotulo = "Chave do $provedor",
                valor = valor,
                onMudar = onMudar,
                placeholder = placeholder,
                senha = true,
            )
        }
    }
}

/** Atalhos pros modelos da Groq: tocar preenche o campo com «groq:…». */
@Composable
private fun SugestoesGroq(onEscolher: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        com.ethan.orbitlab.data.openrouter.Groq.sugestoes.forEach { (id, nome) ->
            Text(
                nome,
                color = OrbitTokens.textHiN,
                fontSize = 12.5.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(99.dp))
                    .orbitPressable(onClick = { onEscolher(id) })
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
internal fun Campo(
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
internal fun BotaoPilula(texto: String, cheio: Boolean, onClick: () -> Unit) {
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
    var antesDoAjuste by remember { mutableStateOf<RoleplayRepository.Rascunho?>(null) }
    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        val salvar = {
            if (nome.isNotBlank()) onSalvo(RoleplayRepository.salvarPersonagem(id, nome, persona, saudacao))
        }
        Cabecalho(if (existente == null) "Novo personagem" else "Personagem", null, onBack) {
            BotaoTopo("Salvar") { salvar() }
        }
        Column(
            Modifier.padding(start = OrbitMetrics.pagePadding, end = OrbitMetrics.pagePadding, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (nome.isNotBlank()) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MonogramaPersonagem(nome, tamanho = 84, cor = corDoNome(nome))
                    Text(nome, color = OrbitTokens.textHiN, fontSize = 24.sp, fontFamily = FontFamily.Serif, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (rascunho != null) {
                        Text("Ficha preenchida pela conversa. Ajuste o que quiser e salve.", color = OrbitTokens.textLowN, fontSize = 12.sp)
                    }
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .fundoIA()
                    .orbitPressable(onClick = onCriarConversando)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TituloIA(if (existente == null) "Criar conversando com a IA" else "Refazer do zero conversando")
                Text(
                    "Conta a ideia e o modelo pergunta o resto e escreve a ficha pra você.",
                    color = OrbitTokens.textMidN,
                    fontSize = 13.sp,
                )
            }
            if (nome.isNotBlank() || persona.isNotBlank()) {
                CartaoAjuste(
                    titulo = "Ajustar com a IA",
                    dica = "Diz só o que mudar. O resto da ficha fica como está.",
                    exemplo = "Ex.: deixa ela mais tímida e tira a parte da irmã",
                    podeDesfazer = antesDoAjuste != null,
                    onDesfazer = {
                        antesDoAjuste?.let { nome = it.nome; persona = it.persona; saudacao = it.saudacao }
                        antesDoAjuste = null
                    },
                ) { pedido ->
                    val antes = RoleplayRepository.Rascunho(nome, persona, saudacao)
                    RoleplayRepository.ajustarFicha(antes, pedido).fold(
                        onSuccess = { r ->
                            antesDoAjuste = antes
                            nome = r.nome
                            persona = r.persona
                            saudacao = r.saudacao
                            null
                        },
                        onFailure = { it.message ?: "Não deu certo. Tenta de novo." },
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloSecao("Quem é")
                Campo("Nome", nome, { nome = it }, "Como o personagem se chama")
                Campo(
                    "Persona",
                    persona,
                    { persona = it },
                    "Quem é, como fala, o cenário, o que você quiser que ele saiba",
                    linhas = 6,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloSecao("Como abre a cena")
                Campo("Primeira fala (opcional)", saudacao, { saudacao = it }, "Como ele abre a cena", linhas = 3)
                if (saudacao.isNotBlank() && nome.isNotBlank()) {
                    Row(Modifier.padding(top = 4.dp)) {
                        MonogramaPersonagem(nome, tamanho = 28, cor = corDoNome(nome))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            RotuloPersonagem(nome, corDoNome(nome))
                            TextoCena(saudacao.take(400), cor = CoresCena.Fala)
                        }
                    }
                }
            }
            if (existente != null) TextoApagar("Apagar personagem") { confirmarApagar = true }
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
private fun ConversaRoleplay(id: String, onBack: () -> Unit, onEditar: () -> Unit, onMemoria: () -> Unit) {
    val personagens by RoleplayRepository.personagens.collectAsState()
    val conversas by RoleplayRepository.conversas.collectAsState()
    val gerando by RoleplayRepository.gerando.collectAsState()
    val erro by RoleplayRepository.erro.collectAsState()
    val elencoIds by RoleplayRepository.elenco.collectAsState()
    val p = personagens.firstOrNull { it.id == id }
    val falas = conversas[id].orEmpty()
    // Elenco da cena (principal + convidados) — recalcula quando muda o elenco ou um personagem.
    val elenco = remember(personagens, elencoIds, id) { RoleplayRepository.elencoDe(id) }
    val nomePorId = remember(personagens) { personagens.associate { it.id to it.nome } }
    val gerandoAqui = gerando?.personagemId == id
    val falanteAgora = gerando?.falanteId?.let { nomePorId[it] }
    val ocupado = gerando != null
    val lembrando by MemoriaRoleplay.atualizando.collectAsState()
    var texto by remember { mutableStateOf("") }
    var elencoAberto by remember { mutableStateOf(false) }
    var falaApagar by remember { mutableStateOf<RoleplayRepository.Fala?>(null) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val context = LocalContext.current
    var confirmarRecomecar by remember { mutableStateOf(false) }
    val lista = rememberLazyListState()

    // Sempre no fim da cena: ao chegar fala nova e enquanto o personagem escreve.
    LaunchedEffect(falas.size, gerandoAqui) {
        val total = lista.layoutInfo.totalItemsCount
        if (total > 0) lista.animateScrollToItem(total - 1)
    }
    LaunchedEffect(gerando?.texto?.length) {
        val total = lista.layoutInfo.totalItemsCount
        if (gerandoAqui && total > 0) lista.scrollToItem(total - 1, Int.MAX_VALUE / 2)
    }
    LaunchedEffect(id) { RoleplayRepository.limparErro() }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        CabecalhoCena(
            elenco = elenco.map { it.nome }.ifEmpty { listOf(p?.nome ?: "Personagem") },
            escrevendo = if (gerandoAqui) falanteAgora.orEmpty() else null,
            lembrando = id in lembrando,
            onBack = onBack,
            onElenco = { elencoAberto = true },
            onMemoria = onMemoria,
            onRecomecar = { confirmarRecomecar = true },
            onCopiarTudo = {
                val multi = elenco.size > 1
                val texto = falas.joinToString("\n\n") { f ->
                    val limpo = textoParaOuvir(f.texto)
                    when {
                        f.doUsuario -> "Você: $limpo"
                        multi -> "${nomePorId[f.falanteId ?: id] ?: p?.nome.orEmpty()}: $limpo"
                        else -> limpo
                    }
                }
                clipboard.setText(androidx.compose.ui.text.AnnotatedString(texto))
                com.ethan.orbitlab.ui.chat.avisarCopiado(context)
            },
            onEditar = onEditar,
        )
        Box(Modifier.weight(1f)) {
        LazyColumn(
            state = lista,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = OrbitMetrics.pagePadding, end = OrbitMetrics.pagePadding, top = 20.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (p != null) {
                item(key = "abertura") { AberturaCena(p.nome, p.persona, elenco.drop(1).map { it.nome }) }
            }
            items(falas, key = { it.id }) { f ->
                FalaRp(
                    texto = f.texto,
                    doUsuario = f.doUsuario,
                    nome = if (f.doUsuario) null else nomePorId[f.falanteId ?: id] ?: p?.nome,
                    onLongClick = { if (!ocupado) falaApagar = f },
                )
            }
            if (gerandoAqui) {
                item(key = "gerando") {
                    val parcial = gerando?.texto.orEmpty()
                    if (parcial.isBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            falanteAgora?.let { RotuloPersonagem(it) }
                            PontosEscrevendo()
                        }
                    } else {
                        FalaRp(texto = parcial, doUsuario = false, nome = falanteAgora ?: p?.nome, onLongClick = {})
                    }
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
            // Com mais gente na cena: escolha quem fala agora, sem precisar escrever nada.
            if (!ocupado && elenco.size > 1) {
                item(key = "vez") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Quem fala é escolhido pela cena. Para chamar alguém agora:", color = OrbitTokens.textLowN, fontSize = 12.sp)
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            elenco.forEach { m ->
                                Chip(m.nome.ifBlank { "Personagem" }) { RoleplayRepository.falar(id, m.id) }
                            }
                        }
                    }
                }
            }
            if (erro != null) {
                item(key = "erro") {
                    Text(erro.orEmpty(), color = Color(0xFFE8968A), fontSize = 13.sp)
                }
            }
        }
        // Véu no alto: as falas somem suavemente sob o cabeçalho, como cena e não como lista.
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
            dica = "Sua fala, ou *uma ação*…",
            gerando = gerandoAqui,
            habilitado = !ocupado || gerandoAqui,
            onEnviar = {
                RoleplayRepository.enviar(id, texto)
                texto = ""
            },
            onParar = { RoleplayRepository.parar() },
        )
    }

    if (elencoAberto) {
        DialogoElenco(
            cenaId = id,
            todos = personagens,
            noElenco = elenco.map { it.id }.toSet(),
            onFechar = { elencoAberto = false },
        )
    }

    falaApagar?.let { f ->
        DialogoFala(
            texto = f.texto,
            rotuloApagar = "Apagar esta fala",
            onEditar = { novo -> RoleplayRepository.editarFala(id, f.id, novo) },
            onApagar = { RoleplayRepository.apagarFala(id, f.id) },
            onFechar = { falaApagar = null },
        )
    }
    if (confirmarRecomecar) {
        AlertDialog(
            onDismissRequest = { confirmarRecomecar = false },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text("Recomeçar a conversa?", color = OrbitTokens.textHiN) },
            text = {
                Text(
                    "Apaga as falas e a história desta cena e volta para a primeira fala. " +
                        "O que o personagem lembra de você continua.",
                    color = OrbitTokens.textMidN,
                )
            },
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
internal fun FalaRp(texto: String, doUsuario: Boolean, onLongClick: () -> Unit, nome: String? = null) {
    if (doUsuario) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            val forma = RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
            TextoCena(
                texto,
                cor = OrbitTokens.textHiN,
                tamanho = 15,
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .clip(forma)
                    .background(OrbitTokens.graphiteRaised)
                    .combinedClickable(onClick = {}, onLongClick = onLongClick)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    } else {
        Column(
            Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = {}, onLongClick = onLongClick),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!nome.isNullOrBlank()) RotuloPersonagem(nome)
            TextoCena(texto, modifier = Modifier.padding(end = 4.dp))
        }
    }
}

/** Nome do personagem em versalete, como numa peça. */
@Composable
internal fun RotuloPersonagem(nome: String, cor: Color? = null) {
    Text(
        nome.uppercase(),
        color = cor ?: CoresCena.Perola.copy(alpha = 0.7f),
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.4.sp,
    )
}

/** Topo imersivo: monogramas do elenco, nomes e quem está escrevendo. */
@Composable
private fun CabecalhoCena(
    elenco: List<String>,
    escrevendo: String?,
    lembrando: Boolean,
    onBack: () -> Unit,
    onElenco: () -> Unit,
    onMemoria: () -> Unit,
    onRecomecar: () -> Unit,
    onEditar: () -> Unit,
    onCopiarTudo: () -> Unit,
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
        // Monogramas sobrepostos (até três), como um elenco.
        Box {
            elenco.take(3).forEachIndexed { i, nome ->
                Box(Modifier.padding(start = (i * 22).dp)) { MonogramaPersonagem(nome, tamanho = 38) }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                juntarNomes(elenco),
                color = OrbitTokens.textHiN,
                fontSize = 17.sp,
                fontFamily = FontFamily.Serif,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                when {
                    escrevendo == null && lembrando -> "guardando na memória…"
                    escrevendo == null -> if (elenco.size > 1) "${elenco.size} em cena" else "em cena"
                    escrevendo.isBlank() && elenco.size > 1 -> "a cena reage…"
                    escrevendo.isBlank() || elenco.size == 1 -> "escrevendo…"
                    else -> "$escrevendo está escrevendo…"
                },
                color = if (escrevendo != null) CoresCena.Perola else OrbitTokens.textLowN,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BotaoTrocarModelo()
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Opções da cena", tint = OrbitTokens.textHiN)
            }
            androidx.compose.material3.DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
                containerColor = OrbitTokens.graphiteRaised,
                shape = RoundedCornerShape(18.dp),
            ) {
                ItemMenuCena(Icons.Rounded.GroupAdd, "Elenco da cena") { menu = false; onElenco() }
                ItemMenuCena(Icons.Rounded.Psychology, "Memória") { menu = false; onMemoria() }
                ItemMenuCena(Icons.Rounded.Settings, "Editar personagem") { menu = false; onEditar() }
                ItemMenuCena(Icons.Rounded.ContentCopy, "Copiar a conversa toda") { menu = false; onCopiarTudo() }
                ItemMenuCena(Icons.Rounded.Refresh, "Recomeçar a cena") { menu = false; onRecomecar() }
            }
        }
    }
}

@Composable
internal fun ItemMenuCena(icone: androidx.compose.ui.graphics.vector.ImageVector, rotulo: String, onClick: () -> Unit) {
    androidx.compose.material3.DropdownMenuItem(
        text = { Text(rotulo, color = OrbitTokens.textHiN, fontSize = 15.sp) },
        leadingIcon = { Icon(icone, contentDescription = null, tint = OrbitTokens.textMidN) },
        onClick = onClick,
    )
}

internal fun juntarNomes(nomes: List<String>): String {
    val n = nomes.map { it.ifBlank { "Personagem" } }
    return when (n.size) {
        0 -> "Personagem"
        1 -> n[0]
        else -> n.dropLast(1).joinToString(", ") + " e " + n.last()
    }
}

/** Quem está na cena: marca e desmarca personagens (o principal fica sempre). */
@Composable
private fun DialogoElenco(
    cenaId: String,
    todos: List<RoleplayRepository.Personagem>,
    noElenco: Set<String>,
    onFechar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onFechar,
        containerColor = OrbitTokens.graphiteRaised,
        title = { Text("Elenco da cena", color = OrbitTokens.textHiN) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (todos.size <= 1) {
                    Text(
                        "Crie outros personagens na lista para trazê-los para esta cena.",
                        color = OrbitTokens.textMidN,
                        fontSize = 14.sp,
                    )
                }
                todos.forEach { m ->
                    val principal = m.id == cenaId
                    val marcado = principal || m.id in noElenco
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .orbitPressable(enabled = !principal) {
                                if (marcado) {
                                    RoleplayRepository.removerDoElenco(cenaId, m.id)
                                } else {
                                    RoleplayRepository.adicionarAoElenco(cenaId, m.id)
                                }
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MonogramaPersonagem(m.nome, tamanho = 32)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.nome.ifBlank { "Sem nome" }, color = OrbitTokens.textHiN, fontSize = 15.sp)
                            if (principal) Text("principal", color = OrbitTokens.textLowN, fontSize = 12.sp)
                        }
                        androidx.compose.material3.Checkbox(
                            checked = marcado,
                            enabled = !principal,
                            onCheckedChange = { liga ->
                                if (liga) {
                                    RoleplayRepository.adicionarAoElenco(cenaId, m.id)
                                } else {
                                    RoleplayRepository.removerDoElenco(cenaId, m.id)
                                }
                            },
                            colors = androidx.compose.material3.CheckboxDefaults.colors(
                                checkedColor = CoresCena.Perola,
                                checkmarkColor = OrbitTokens.graphiteBg,
                                uncheckedColor = OrbitTokens.textLowN,
                            ),
                        )
                    }
                }
                Text(
                    "Quem entra fala com a própria persona e vê a cena toda. Cite o nome na sua fala " +
                        "para escolher quem responde, ou passe a vez pelos botões embaixo da conversa.",
                    color = OrbitTokens.textLowN,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onFechar) { Text("Pronto", color = OrbitTokens.textHiN) }
        },
    )
}

/** Abertura da cena: monograma grande, nome em serifa e um trecho da persona. */
@Composable
private fun AberturaCena(nome: String, persona: String, convidados: List<String> = emptyList()) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MonogramaPersonagem(nome, tamanho = 64)
        Text(nome, color = OrbitTokens.textHiN, fontSize = 22.sp, fontFamily = FontFamily.Serif)
        if (convidados.isNotEmpty()) {
            Text("com " + juntarNomes(convidados), color = OrbitTokens.textMidN, fontSize = 13.sp)
        }
        if (persona.isNotBlank()) {
            Text(
                persona.lines().firstOrNull { it.isNotBlank() }.orEmpty().take(160),
                color = OrbitTokens.textLowN,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                fontStyle = FontStyle.Italic,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .padding(top = 6.dp)
                .width(120.dp)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, OrbitTokens.graphiteHair, Color.Transparent))),
        )
    }
}

@Composable
internal fun ChipEscolha(texto: String, marcado: Boolean, onClick: () -> Unit) {
    val forma = RoundedCornerShape(99.dp)
    Text(
        texto,
        color = if (marcado) Color(0xFF111112) else OrbitTokens.textHiN,
        fontSize = 13.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(forma)
            .then(if (marcado) Modifier.background(Perola) else Modifier.border(1.dp, OrbitTokens.graphiteHair, forma))
            .orbitPressable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
internal fun Chip(texto: String, onClick: () -> Unit) {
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
internal fun ComposerRp(
    texto: String,
    onTexto: (String) -> Unit,
    dica: String = "Sua fala…",
    gerando: Boolean,
    habilitado: Boolean,
    onEnviar: () -> Unit,
    onParar: () -> Unit,
    /** Fala ou ação (null = sem o seletor). Ação vai entre asteriscos. */
    acao: Boolean? = null,
    onAcao: (Boolean) -> Unit = {},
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
            .padding(start = if (acao != null) 8.dp else 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (acao != null) {
            val formaModo = RoundedCornerShape(99.dp)
            Row(
                Modifier
                    .clip(formaModo)
                    .background(if (acao) Perola else OrbitTokens.graphiteSurf)
                    .orbitPressable(onClick = { onAcao(!acao) })
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    if (acao) Icons.Rounded.PanTool else Icons.Rounded.ChatBubbleOutline,
                    contentDescription = null,
                    tint = if (acao) Color(0xFF111112) else OrbitTokens.textMidN,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    if (acao) "Ação" else "Fala",
                    color = if (acao) Color(0xFF111112) else OrbitTokens.textHiN,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(Modifier.width(10.dp))
        }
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
                    if (texto.isEmpty()) Text(dica, color = OrbitTokens.textMidN, fontSize = 16.sp)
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
    mundoInicial: String?,
    onBack: () -> Unit,
    onUsar: (RoleplayRepository.Rascunho, String?) -> Unit,
    /** Modo mundo: a conversa monta a ficha de um mundo (partindo de [baseMundo], se tiver). */
    baseMundo: RoleplayRepository.RascunhoMundo? = null,
    onUsarMundo: ((RoleplayRepository.RascunhoMundo) -> Unit)? = null,
) {
    val criarMundo = onUsarMundo != null
    LaunchedEffect(Unit) {
        RoleplayRepository.limparCriacao()
        RoleplayRepository.modoCriacaoMundo(
            criarMundo,
            baseMundo?.let { com.ethan.orbitlab.data.roleplay.MundoRepository.Rascunho(it.titulo, it.premissa, it.voce, it.abertura) },
        )
        RoleplayRepository.ligarCriacaoAoMundo(if (criarMundo) null else mundoInicial)
    }
    val mundos by com.ethan.orbitlab.data.roleplay.MundoRepository.mundos.collectAsState()
    val mundoSel by RoleplayRepository.mundoCriacao.collectAsState()
    val falas by RoleplayRepository.criacao.collectAsState()
    val gerando by RoleplayRepository.criacaoGerando.collectAsState()
    val erro by RoleplayRepository.erro.collectAsState()
    var texto by remember { mutableStateOf("") }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var menuDe by remember { mutableStateOf<RoleplayRepository.Fala?>(null) }
    // Conversa que ficou pela metade (rede caiu, app fechou): dá pra retomar.
    val salva = remember { if (baseMundo?.premissa?.isNotBlank() == true) null else RoleplayRepository.criacaoSalva(criarMundo) }
    val lista = rememberLazyListState()
    menuDe?.let { f ->
        AlertDialog(
            onDismissRequest = { menuDe = null },
            containerColor = OrbitTokens.graphiteRaised,
            title = { Text(if (f.doUsuario) "Sua fala" else "Resposta da IA", color = OrbitTokens.textHiN) },
            text = {
                Column {
                    @Composable
                    fun opcao(rotulo: String, perigo: Boolean = false, acao: () -> Unit) {
                        Text(
                            rotulo,
                            color = if (perigo) Color(0xFFE8968A) else OrbitTokens.textHiN,
                            fontSize = 15.sp,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .orbitPressable(onClick = { acao(); menuDe = null }).padding(vertical = 12.dp, horizontal = 4.dp),
                        )
                    }
                    opcao("Copiar") { clipboard.setText(androidx.compose.ui.text.AnnotatedString(RoleplayRepository.semFicha(f.texto).ifBlank { f.texto })) }
                    if (f.doUsuario) {
                        opcao("Editar e mandar de novo") { RoleplayRepository.editarFalaCriacao(f.id)?.let { texto = it } }
                    } else if (falas.lastOrNull()?.id == f.id) {
                        opcao("Gerar outra resposta") { RoleplayRepository.tentarDeNovoCriacao() }
                    }
                    opcao("Apagar daqui pra frente", perigo = true) { RoleplayRepository.apagarCriacaoDaqui(f.id) }
                }
            },
            confirmButton = { TextButton(onClick = { menuDe = null }) { Text("Fechar", color = OrbitTokens.textMidN) } },
        )
    }
    LaunchedEffect(falas.size, gerando != null, gerando?.length) {
        val total = falas.size + if (gerando != null) 1 else 0
        if (total > 0) lista.scrollToItem(total - 1, Int.MAX_VALUE / 2)
    }
    val sair = {
        RoleplayRepository.limparCriacao()
        RoleplayRepository.modoCriacaoMundo(false)
        onBack()
    }
    BackHandler(onBack = sair)

    Column(
        Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Cabecalho(
            when {
                !criarMundo -> "Criar personagem"
                baseMundo?.premissa?.isNotBlank() == true -> "Desenvolver o mundo"
                else -> "Criar mundo"
            },
            when {
                criarMundo -> baseMundo?.titulo?.ifBlank { null } ?: "Conversando com a IA"
                else -> mundos.firstOrNull { it.id == mundoSel }?.let { "Para o mundo ${it.titulo.ifBlank { "sem nome" }}" } ?: "Conversando com o modelo"
            },
            sair,
        )
        // Ligar a um mundo dá contexto à conversa e põe o personagem nele ao salvar.
        if (mundos.isNotEmpty() && !criarMundo) {
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = OrbitMetrics.pagePadding, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Mundo", color = OrbitTokens.textLowN, fontSize = 12.sp)
                ChipEscolha("Nenhum", mundoSel == null) { RoleplayRepository.ligarCriacaoAoMundo(null) }
                mundos.forEach { m ->
                    ChipEscolha(m.titulo.ifBlank { "Sem nome" }, mundoSel == m.id) { RoleplayRepository.ligarCriacaoAoMundo(m.id) }
                }
            }
        }
        LazyColumn(
            state = lista,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = OrbitMetrics.pagePadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (falas.isEmpty() && gerando == null) {
                item(key = "dica") {
                    Text(
                        when {
                            !criarMundo -> "Conta a ideia do personagem do jeito que vier: quem é, o cenário, o clima da história. " +
                                "O modelo pergunta o que faltar e, no fim, escreve a ficha. " +
                                "Se quiser fechar antes, é só dizer «pode finalizar»."
                            baseMundo?.premissa?.isNotBlank() == true -> "A IA já conhece este mundo. Diz o que quer aprofundar ou mudar " +
                                "(um lugar novo, mais gente, regras de magia, um conflito) e ela desenvolve junto com você. " +
                                "No fim, «pode finalizar» monta a ficha nova."
                            else -> "Conta a ideia do mundo do jeito que vier: lugar, época, clima, quem você é ali. " +
                                "A IA pergunta o resto (gente, regras, poderes, o que está acontecendo) e, no fim, escreve a ficha. " +
                                "Se quiser fechar antes, é só dizer «pode finalizar»."
                        },
                        color = OrbitTokens.textMidN,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )
                }
                if (salva != null) {
                    item(key = "retomar") {
                        Chip("Retomar a conversa anterior (${salva.size} falas)") { RoleplayRepository.retomarCriacao(salva) }
                    }
                }
            }
            items(falas, key = { it.id }) { f ->
                val ficha = if (f.doUsuario || criarMundo) null else RoleplayRepository.extrairRascunho(f.texto)
                val fichaMundo = if (f.doUsuario || !criarMundo) null else RoleplayRepository.extrairRascunhoMundo(f.texto)
                // Só esconde o bloco da ficha quando ela foi lida; senão mostra tudo (nada some).
                val visivel = if (f.doUsuario || (ficha == null && fichaMundo == null)) f.texto else RoleplayRepository.semFicha(f.texto)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (visivel.isNotBlank()) FalaRp(texto = visivel, doUsuario = f.doUsuario, onLongClick = { if (gerando == null) menuDe = f })
                    if (ficha != null) {
                        CartaoFicha(ficha) {
                            val mundo = RoleplayRepository.mundoCriacao.value
                            RoleplayRepository.esquecerCriacao()
                            RoleplayRepository.limparCriacao()
                            onUsar(ficha, mundo)
                        }
                    }
                    if (fichaMundo != null) {
                        CartaoFichaMundo(fichaMundo) {
                            RoleplayRepository.esquecerCriacao()
                            RoleplayRepository.limparCriacao()
                            RoleplayRepository.modoCriacaoMundo(false)
                            onUsarMundo?.invoke(fichaMundo)
                        }
                    }
                }
            }
            gerando?.let { g ->
                item(key = "gerando") {
                    val visivel = RoleplayRepository.semFicha(g)
                    val escrevendoFicha = g.contains("<personagem", ignoreCase = true) || g.contains("<mundo", ignoreCase = true)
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
            val temFicha = if (criarMundo) RoleplayRepository.rascunhoMundoDaCriacao() != null else RoleplayRepository.rascunhoDaCriacao() != null
            if (erro != null) {
                item(key = "erro") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(erro.orEmpty(), color = Color(0xFFE8968A), fontSize = 13.sp, lineHeight = 18.sp)
                        val tentando = erro.orEmpty().contains("Tentando de novo")
                        if (gerando == null && falas.isNotEmpty() && !tentando) {
                            Chip("Tentar de novo") { RoleplayRepository.tentarDeNovoCriacao() }
                        }
                    }
                }
            }
            if (gerando == null && falas.isNotEmpty() && erro == null) {
                item(key = "atalhos") {
                    // Atalhos: respostas rápidas pra destravar a conversa.
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!temFicha) Chip("Pode finalizar") { RoleplayRepository.finalizarCriacao() }
                        if (!falas.last().doUsuario) Chip("Outra resposta") { RoleplayRepository.tentarDeNovoCriacao() }
                        Chip("Me dá 3 ideias") { RoleplayRepository.conversarCriacao("Me dá 3 ideias diferentes pro que falta, curtas, e eu escolho.") }
                        Chip("Surpreenda-me") { RoleplayRepository.conversarCriacao("Decide você o que faltar, do jeito que achar mais interessante, e me conta o que escolheu.") }
                        Chip("Resumo até aqui") { RoleplayRepository.conversarCriacao("Faz um resumo curto do que já combinamos e do que ainda falta.") }
                        if (temFicha) Chip("Mudar algo na ficha") { texto = "Muda na ficha: " }
                    }
                }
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

@Composable
private fun CartaoFichaMundo(r: RoleplayRepository.RascunhoMundo, onUsar: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .fundoIA()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(r.titulo.ifBlank { "Mundo" }, color = OrbitTokens.textHiN, fontSize = 20.sp, fontFamily = FontFamily.Serif)
        val epoca = com.ethan.orbitlab.data.roleplay.MundoRepository.Epoca.de(r.epoca)?.rotulo
        val marcas = listOfNotNull(epoca, if (r.poderes) "com poderes" else null).joinToString(" · ")
        if (marcas.isNotBlank()) Text(marcas, color = Perola, fontSize = 12.sp)
        Text(r.premissa, color = OrbitTokens.textMidN, fontSize = 13.sp, lineHeight = 19.sp, maxLines = 10, overflow = TextOverflow.Ellipsis)
        if (r.voce.isNotBlank()) {
            Text("Você: ${r.voce}", color = OrbitTokens.textLowN, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        BotaoPilula("Usar este mundo", cheio = true, onClick = onUsar)
        Text("Ou peça mudanças aqui embaixo.", color = OrbitTokens.textLowN, fontSize = 12.sp)
    }
}

// ───────────── Memória ─────────────

/**
 * O que a cena e cada personagem lembram. Tudo editável: se ele lembrar errado, você corrige.
 * Uma linha por item nas listas.
 */
@Composable
private fun MemoriaTela(cenaId: String, onBack: () -> Unit) {
    val cenas by MemoriaRoleplay.cenas.collectAsState()
    val memPersonagens by MemoriaRoleplay.personagens.collectAsState()
    val atualizando by MemoriaRoleplay.atualizando.collectAsState()
    val erro by MemoriaRoleplay.erro.collectAsState()
    val personagens by RoleplayRepository.personagens.collectAsState()
    val elencoIds by RoleplayRepository.elenco.collectAsState()
    val elenco = remember(personagens, elencoIds, cenaId) { RoleplayRepository.elencoDe(cenaId) }
    val cena = cenas[cenaId] ?: MemoriaRoleplay.Cena()
    val ocupado = cenaId in atualizando
    // Recarrega os campos quando a memória muda (ex.: terminou de atualizar).
    var resumo by remember(cena) { mutableStateOf(cena.resumo) }
    var fatos by remember(cena) { mutableStateOf(cena.fatos.joinToString("\n")) }
    var local by remember(cena) { mutableStateOf(cena.local) }
    var aviso by remember { mutableStateOf("") }
    val campos = remember(memPersonagens, elenco) {
        elenco.associate { p ->
            val m = memPersonagens[p.id] ?: MemoriaRoleplay.Personagem()
            p.id to Triple(
                mutableStateOf(m.relacao),
                mutableStateOf(m.sobreVoce.joinToString("\n")),
                mutableStateOf(m.ideias.joinToString("\n")),
            )
        }
    }
    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Cabecalho("Memória", if (ocupado) "Atualizando…" else juntarNomes(elenco.map { it.nome }), onBack)
        Column(
            Modifier.padding(horizontal = OrbitMetrics.pagePadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "A memória se atualiza sozinha a cada 6 falas. O que estiver aqui entra em toda resposta, " +
                    "então mesmo o começo da história não se perde. Uma linha por item.",
                color = OrbitTokens.textLowN,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            TituloSecao("Esta cena")
            Campo("Onde e quando a cena está agora", local, { local = it }, "Lugar, hora, quem está presente", linhas = 2)
            Campo("Resumo da história", resumo, { resumo = it }, "Ainda vazio", linhas = 5)
            Campo("Fatos que não podem se perder", fatos, { fatos = it }, "Um por linha", linhas = 5)
            elenco.forEach { p ->
                val (relacao, sobre, ideias) = campos[p.id] ?: return@forEach
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    MonogramaPersonagem(p.nome, tamanho = 30)
                    Spacer(Modifier.width(10.dp))
                    TituloSecao(p.nome.ifBlank { "Personagem" } + " (em todas as cenas)")
                }
                Campo("Como se sente sobre você", relacao.value, { relacao.value = it }, "Ainda vazio", linhas = 2)
                Campo("O que lembra de você", sobre.value, { sobre.value = it }, "Um por linha", linhas = 4)
                Campo("Ideias e vontades próprias", ideias.value, { ideias.value = it }, "Um por linha", linhas = 3)
            }
            BotaoPilula("Salvar", cheio = true) {
                MemoriaRoleplay.salvarCena(cenaId, resumo, fatos.lines(), local)
                elenco.forEach { p ->
                    val (relacao, sobre, ideias) = campos[p.id] ?: return@forEach
                    MemoriaRoleplay.salvarPersonagem(p.id, relacao.value, sobre.value.lines(), ideias.value.lines())
                }
                aviso = "Salvo."
            }
            BotaoPilula(if (ocupado) "Atualizando…" else "Atualizar com a conversa agora", cheio = false) {
                if (!ocupado) {
                    RoleplayRepository.atualizarMemoria(cenaId)
                    aviso = "Lendo a conversa…"
                }
            }
            if (erro != null) Text(erro.orEmpty(), color = Color(0xFFE8968A), fontSize = 13.sp)
            if (aviso.isNotBlank() && erro == null) Text(aviso, color = OrbitTokens.textMidN, fontSize = 13.sp)
        }
    }
}

@Composable
internal fun TituloSecao(texto: String) {
    Text(
        texto.uppercase(),
        color = OrbitTokens.textLowN,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
    )
}

/** Cópia na nuvem pra diagnóstico: ligar/desligar, quando subiu e o link pra mandar pro Claude. */
@Composable
private fun SecaoSyncDiagnostico() {
    val ligado by PrefsRepository.roleplaySync.collectAsState()
    val st by com.ethan.orbitlab.data.roleplay.RoleplaySync.status.collectAsState()
    val escopo = androidx.compose.runtime.rememberCoroutineScope()
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    var msg by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TituloSecao("Diagnóstico")
        CartaoGrupo {
            LinhaRegra(
                "Cópia na nuvem",
                "Depois de cada turno, a história, a memória, os dossiês e o celular vão pro seu espaço no Firebase " +
                    "(sem fotos e sem chaves). Serve pra investigar erro de narração.",
                ligado,
            ) {
                PrefsRepository.salvarRoleplaySync(it)
                if (it) com.ethan.orbitlab.data.roleplay.RoleplaySync.agendar(com.ethan.orbitlab.data.roleplay.MundoRepository.pasta())
            }
        }
        val estado = when {
            st.enviando -> "Enviando…"
            st.erro != null -> "Não deu pra enviar: ${st.erro}"
            st.quando > 0 -> "Última cópia: " + java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale("pt", "BR"))
                .format(java.util.Date(st.quando)) + " · ${(st.bytes / 1024).coerceAtLeast(1)} KB"
            else -> "Ainda não enviou nesta abertura do app."
        }
        Text(estado, color = OrbitTokens.textLowN, fontSize = 12.sp, lineHeight = 17.sp)
        if (ligado) {
            BotaoPilula("Enviar agora e copiar link", cheio = false) {
                msg = "Enviando…"
                escopo.launch {
                    val link = com.ethan.orbitlab.data.roleplay.RoleplaySync.link(com.ethan.orbitlab.data.roleplay.MundoRepository.pasta())
                    msg = if (link != null) {
                        clip.setText(androidx.compose.ui.text.AnnotatedString(link))
                        "Link copiado. Quem tiver o link consegue baixar a cópia: mande só pro Claude."
                    } else {
                        "Não deu pra gerar o link" + (st.erro?.let { ": $it" } ?: ".")
                    }
                }
            }
        }
        if (msg.isNotBlank()) Text(msg, color = OrbitTokens.textMidN, fontSize = 12.5.sp, lineHeight = 17.sp)
    }
}
