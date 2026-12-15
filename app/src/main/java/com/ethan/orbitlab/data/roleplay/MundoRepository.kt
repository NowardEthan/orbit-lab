package com.ethan.orbitlab.data.roleplay

import android.content.Context
import com.ethan.orbitlab.data.PrefsRepository
import com.ethan.orbitlab.data.openrouter.ChatMessage
import com.ethan.orbitlab.data.openrouter.OpenRouterClient
import com.ethan.orbitlab.data.roleplay.RoleplayRepository.Fala
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Mundos (sessões / campanhas): em vez de conversar com UM personagem, você entra num mundo
 * com um **narrador** (o mestre) que descreve os lugares, dá voz a todo mundo que aparece e
 * faz o mundo reagir ao que você faz. Dá pra ir a qualquer lugar e falar com qualquer um.
 *
 * Tudo local (`roleplay_mundos.json`), com a mesma chave/modelo do roleplay. A memória do
 * mundo (resumo, onde você está, fatos, quem é quem, fios soltos) se atualiza sozinha.
 */
object MundoRepository {

    data class Mundo(
        val id: String,
        val titulo: String,
        /** Cenário, época, gênero, regras e tom. */
        val premissa: String,
        /** Quem é o usuário neste mundo. */
        val voce: String,
        /** Cena de abertura, narrada (opcional). */
        val abertura: String,
        /** Personagens da biblioteca que vivem neste mundo. */
        val elenco: List<String> = emptyList(),
    )

    data class Memoria(
        val resumo: String = "",
        val local: String = "",
        val fatos: List<String> = emptyList(),
        /** «Nome — quem é e como está com você». */
        val personagens: List<String> = emptyList(),
        /** Fios soltos, planos e ganchos que o mestre quer puxar. */
        val ganchos: List<String> = emptyList(),
        val lembradas: Int = 0,
    )

    data class Gerando(val mundoId: String, val texto: String)

    /** Rascunho de mundo desenvolvido pela IA a partir de uma ideia. */
    data class Rascunho(val titulo: String, val premissa: String, val voce: String, val abertura: String)

    private const val ARQUIVO = "roleplay_mundos.json"
    private const val ORCAMENTO_HISTORICO = 26_000
    private const val INTERVALO_MEMORIA = 8
    private const val SOBREPOSICAO = 3

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var arquivo: File? = null
    private var job: Job? = null

    private val _mundos = MutableStateFlow<List<Mundo>>(emptyList())
    val mundos: StateFlow<List<Mundo>> = _mundos.asStateFlow()

    private val _sessoes = MutableStateFlow<Map<String, List<Fala>>>(emptyMap())
    val sessoes: StateFlow<Map<String, List<Fala>>> = _sessoes.asStateFlow()

    private val _memorias = MutableStateFlow<Map<String, Memoria>>(emptyMap())
    val memorias: StateFlow<Map<String, Memoria>> = _memorias.asStateFlow()

    private val _gerando = MutableStateFlow<Gerando?>(null)
    val gerando: StateFlow<Gerando?> = _gerando.asStateFlow()

    private val _lembrando = MutableStateFlow<Set<String>>(emptySet())
    val lembrando: StateFlow<Set<String>> = _lembrando.asStateFlow()

    private val _erro = MutableStateFlow<String?>(null)
    val erro: StateFlow<String?> = _erro.asStateFlow()

    // ───────────── Arquivo ─────────────

    fun carregar(context: Context) {
        if (arquivo != null) return
        val f = File(context.applicationContext.filesDir, ARQUIVO)
        arquivo = f
        if (!f.exists()) return
        runCatching {
            val raiz = JSONObject(f.readText())
            val ms = raiz.optJSONArray("mundos") ?: JSONArray()
            _mundos.value = (0 until ms.length()).map { i ->
                val o = ms.getJSONObject(i)
                Mundo(
                    id = o.getString("id"),
                    titulo = o.optString("titulo"),
                    premissa = o.optString("premissa"),
                    voce = o.optString("voce"),
                    abertura = o.optString("abertura"),
                    elenco = lista(o.optJSONArray("elenco")),
                )
            }
            val ss = raiz.optJSONObject("sessoes") ?: JSONObject()
            _sessoes.value = ss.keys().asSequence().associateWith { id ->
                val arr = ss.getJSONArray(id)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    Fala(o.getString("id"), o.optBoolean("usuario"), o.optString("texto"))
                }
            }
            val mem = raiz.optJSONObject("memorias") ?: JSONObject()
            _memorias.value = mem.keys().asSequence().associateWith { id ->
                val o = mem.getJSONObject(id)
                Memoria(
                    resumo = o.optString("resumo"),
                    local = o.optString("local"),
                    fatos = lista(o.optJSONArray("fatos")),
                    personagens = lista(o.optJSONArray("personagens")),
                    ganchos = lista(o.optJSONArray("ganchos")),
                    lembradas = o.optInt("lembradas"),
                )
            }
        }
    }

    private fun lista(arr: JSONArray?): List<String> =
        if (arr == null) emptyList() else (0 until arr.length()).map { arr.optString(it).trim() }.filter { it.isNotBlank() }

    private fun gravar() {
        val f = arquivo ?: return
        val ms = _mundos.value
        val ss = _sessoes.value
        val mem = _memorias.value
        scope.launch {
            val raiz = JSONObject()
            raiz.put(
                "mundos",
                JSONArray().apply {
                    ms.forEach {
                        put(
                            JSONObject()
                                .put("id", it.id)
                                .put("titulo", it.titulo)
                                .put("premissa", it.premissa)
                                .put("voce", it.voce)
                                .put("abertura", it.abertura)
                                .put("elenco", JSONArray(it.elenco)),
                        )
                    }
                },
            )
            raiz.put(
                "sessoes",
                JSONObject().apply {
                    ss.forEach { (id, falas) ->
                        put(
                            id,
                            JSONArray().apply {
                                falas.forEach {
                                    put(JSONObject().put("id", it.id).put("usuario", it.doUsuario).put("texto", it.texto))
                                }
                            },
                        )
                    }
                },
            )
            raiz.put(
                "memorias",
                JSONObject().apply {
                    mem.forEach { (id, m) ->
                        put(
                            id,
                            JSONObject()
                                .put("resumo", m.resumo)
                                .put("local", m.local)
                                .put("fatos", JSONArray(m.fatos))
                                .put("personagens", JSONArray(m.personagens))
                                .put("ganchos", JSONArray(m.ganchos))
                                .put("lembradas", m.lembradas),
                        )
                    }
                },
            )
            synchronized(this@MundoRepository) {
                val tmp = File(f.parentFile, "$ARQUIVO.tmp")
                tmp.writeText(raiz.toString())
                tmp.renameTo(f)
            }
        }
    }

    // ───────────── Mundos ─────────────

    fun salvarMundo(id: String?, titulo: String, premissa: String, voce: String, abertura: String, elenco: List<String>): String {
        val novoId = id ?: novaId()
        val m = Mundo(novoId, titulo.trim(), premissa.trim(), voce.trim(), abertura.trim(), elenco.distinct())
        _mundos.update { l -> if (l.any { it.id == novoId }) l.map { if (it.id == novoId) m else it } else l + m }
        if (id == null && m.abertura.isNotBlank()) {
            _sessoes.update { it + (novoId to listOf(Fala(novaId(), false, m.abertura))) }
        }
        gravar()
        return novoId
    }

    fun apagarMundo(id: String) {
        if (_gerando.value?.mundoId == id) parar()
        _mundos.update { l -> l.filterNot { it.id == id } }
        _sessoes.update { it - id }
        _memorias.update { it - id }
        gravar()
    }

    /** Some com a história e a memória e volta pra abertura. O mundo (premissa, elenco) fica. */
    fun recomecar(id: String) {
        if (_gerando.value?.mundoId == id) parar()
        val m = _mundos.value.firstOrNull { it.id == id } ?: return
        _sessoes.update { it + (id to if (m.abertura.isNotBlank()) listOf(Fala(novaId(), false, m.abertura)) else emptyList()) }
        _memorias.update { it - id }
        gravar()
    }

    fun apagarFala(mundoId: String, falaId: String) {
        _sessoes.update { s -> s + (mundoId to s[mundoId].orEmpty().filterNot { it.id == falaId }) }
        val total = _sessoes.value[mundoId].orEmpty().size
        _memorias.update { m -> m[mundoId]?.let { m + (mundoId to it.copy(lembradas = minOf(it.lembradas, total))) } ?: m }
        gravar()
    }

    fun salvarMemoria(mundoId: String, mem: Memoria) {
        fun limpa(l: List<String>) = l.map { it.trim() }.filter { it.isNotBlank() }
        val atual = _memorias.value[mundoId] ?: Memoria()
        _memorias.update {
            it + (
                mundoId to mem.copy(
                    resumo = mem.resumo.trim(),
                    local = mem.local.trim(),
                    fatos = limpa(mem.fatos),
                    personagens = limpa(mem.personagens),
                    ganchos = limpa(mem.ganchos),
                    lembradas = atual.lembradas,
                )
                )
        }
        gravar()
    }

    fun adicionarAoElenco(mundoId: String, personagemId: String) {
        _mundos.update { l -> l.map { if (it.id == mundoId) it.copy(elenco = (it.elenco + personagemId).distinct()) else it } }
        gravar()
    }

    /** Resumo do mundo pra conversa de criação de personagem encaixar o personagem nele. */
    fun contextoParaCriacao(mundoId: String): String? {
        val m = _mundos.value.firstOrNull { it.id == mundoId } ?: return null
        val mem = _memorias.value[mundoId]
        val biblioteca = RoleplayRepository.personagens.value.associateBy { it.id }
        return buildString {
            append("O personagem que você está ajudando a criar vai viver no mundo abaixo. Use isso: sugira ")
            append("alguém que combine com o lugar, a época e o tom, com rotina e motivos dentro desse mundo e uma ")
            append("relação possível com o usuário e com quem já está lá. Não repita quem já existe. Pergunte se o ")
            append("usuário quer encaixar o personagem em algo que está acontecendo.")
            append("\n\nMundo: ").append(m.titulo.ifBlank { "(sem nome)" })
            if (m.premissa.isNotBlank()) append("\n").append(m.premissa.take(2500))
            if (m.voce.isNotBlank()) append("\n\nQuem é o usuário lá: ").append(m.voce.take(600))
            val elenco = m.elenco.mapNotNull { biblioteca[it]?.nome }
            if (elenco.isNotEmpty()) append("\n\nPersonagens já criados nesse mundo: ").append(elenco.joinToString(", "))
            if (mem != null) {
                if (mem.local.isNotBlank()) append("\nOnde a história está agora: ").append(mem.local)
                if (mem.resumo.isNotBlank()) append("\nO que já aconteceu: ").append(mem.resumo.take(1500))
                if (mem.personagens.isNotEmpty()) {
                    append("\nGente que já apareceu na história:")
                    mem.personagens.take(15).forEach { append("\n- ").append(it) }
                }
            }
        }
    }

    fun limparErro() {
        _erro.value = null
    }

    // ───────────── Sessão ─────────────

    fun enviar(mundoId: String, texto: String) {
        val t = texto.trim()
        if (t.isEmpty() || _gerando.value != null) return
        _sessoes.update { s -> s + (mundoId to s[mundoId].orEmpty() + Fala(novaId(), true, t)) }
        gravar()
        narrar(mundoId)
    }

    /** Primeira cena quando o mundo não tem abertura escrita. */
    fun comecar(mundoId: String) {
        if (_gerando.value != null) return
        narrar(mundoId, pedido = "[Comece a sessão: situe o usuário — onde ele está, que horas são, o que está acontecendo ao redor e quem está por perto. Termine num ponto em que ele possa agir.]")
    }

    /** O mundo segue sem o usuário fazer nada. */
    fun continuar(mundoId: String) {
        if (_gerando.value != null) return
        narrar(mundoId, pedido = "[O usuário espera e observa. Continue: o tempo passa um pouco e o mundo segue — alguém age, algo acontece. Não repita o que já foi narrado.]")
    }

    fun refazer(mundoId: String) {
        if (_gerando.value != null) return
        val falas = _sessoes.value[mundoId].orEmpty()
        val ultima = falas.lastOrNull() ?: return comecar(mundoId)
        if (!ultima.doUsuario) _sessoes.update { it + (mundoId to falas.dropLast(1)) }
        if (_sessoes.value[mundoId].orEmpty().isEmpty()) comecar(mundoId) else narrar(mundoId)
    }

    fun parar() {
        job?.cancel()
        job = null
        val g = _gerando.value ?: return
        _gerando.value = null
        if (g.texto.isNotBlank()) anexar(g.mundoId, g.texto)
    }

    private fun narrar(mundoId: String, pedido: String? = null) {
        val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModelo.value
        if (chave.isBlank() || modelo.isBlank()) {
            _erro.value = "Cola a chave do OpenRouter e o modelo em Configurar."
            return
        }
        _erro.value = null
        val falas = _sessoes.value[mundoId].orEmpty()
        val mensagens = montarPrompt(mundo, falas, pedido)
        _gerando.value = Gerando(mundoId, "")
        job = scope.launch {
            val texto = StringBuilder()
            OpenRouterClient.streamComChave(
                chave,
                modelo,
                mensagens,
                temperatura = 0.8,
                extras = mapOf(
                    "repetition_penalty" to 1.02,
                    "frequency_penalty" to 0.05,
                    "presence_penalty" to 0.1,
                    "min_p" to 0.05,
                    "max_tokens" to 1100,
                    "reasoning" to RoleplayRepository.semRaciocinio(),
                ),
            ).collect { ev ->
                when (ev) {
                    is OpenRouterClient.StreamEvent.Delta -> {
                        texto.append(ev.text)
                        _gerando.value = Gerando(mundoId, texto.toString())
                    }
                    is OpenRouterClient.StreamEvent.Done -> {
                        if (_gerando.value != null) {
                            _gerando.value = null
                            val final = ev.fullText.ifBlank { texto.toString() }
                            if (final.isBlank()) {
                                _erro.value = "O modelo não devolveu texto. Toca em Refazer; se continuar, troca o modelo em Configurar."
                            }
                            anexar(mundoId, final)
                        }
                    }
                    is OpenRouterClient.StreamEvent.Error -> {
                        _gerando.value = null
                        if (texto.isNotBlank()) anexar(mundoId, texto.toString())
                        _erro.value = ev.message
                    }
                    is OpenRouterClient.StreamEvent.Reasoning -> Unit
                }
            }
            if (_gerando.value?.mundoId == mundoId) {
                _gerando.value = null
                if (texto.isNotBlank()) anexar(mundoId, texto.toString())
            }
        }
    }

    private fun anexar(mundoId: String, texto: String) {
        val t = texto.trim()
        if (t.isEmpty()) return
        _sessoes.update { s -> s + (mundoId to s[mundoId].orEmpty() + Fala(novaId(), false, t)) }
        gravar()
        val total = _sessoes.value[mundoId].orEmpty().size
        val lembradas = _memorias.value[mundoId]?.lembradas ?: 0
        if (total - lembradas >= INTERVALO_MEMORIA) atualizarMemoria(mundoId)
    }

    // ───────────── Prompt do narrador ─────────────

    private fun montarPrompt(mundo: Mundo, falas: List<Fala>, pedido: String?): List<ChatMessage> {
        val biblioteca = RoleplayRepository.personagens.value.associateBy { it.id }
        val elenco = mundo.elenco.mapNotNull { biblioteca[it] }
        val mem = _memorias.value[mundo.id] ?: Memoria()
        val sistema = buildString {
            append("Você é o NARRADOR (mestre) de um roleplay de mundo aberto com o usuário. ")
            append("O usuário é um personagem dentro deste mundo; você é todo o resto: os lugares, o clima, ")
            append("as pessoas, o que acontece. Escreva em português do Brasil correto e natural.")
            append("\n\nComo narrar:")
            append("\n- Narre no presente, falando com o usuário em segunda pessoa («você entra», «você percebe»).")
            append("\n- NUNCA decida o que o usuário faz, fala, pensa ou sente. Narre só o mundo e as reações a ele.")
            append("\n- O usuário pode ir a qualquer lugar, falar com qualquer um e tentar qualquer coisa. O mundo ")
            append("reage de forma coerente: há consequências, portas fechadas, gente que diz não, coisas que dão errado.")
            append("\n- O mundo é vivo: as pessoas têm vida, rotina, humor e vontades próprias, e coisas acontecem ")
            append("mesmo sem o usuário. Ninguém existe só para servir o usuário.")
            append("\n- Quando um personagem fala, ponha numa linha própria começando com o nome em negrito: ")
            append("**Nome:** \"fala\" *gesto curto*. Cada personagem com voz e jeito de falar próprios. ")
            append("Gente que o usuário ainda não conhece pode aparecer como «**Moça do caixa:**».")
            append("\n- Seja conciso: de um a quatro parágrafos curtos. Detalhes concretos e sensoriais, nada de ")
            append("enrolação. Termine num ponto em que o usuário possa agir — sem listar opções e sem perguntar ")
            append("«o que você faz?» toda vez.")
            append("\n- Mantenha a continuidade: lugares, horários, distâncias, objetos, quem sabe o quê.")
            append("\n- O usuário está exatamente onde a última cena deixou. Só mude de lugar quando ele for pra ")
            append("outro lugar; não pule o tempo nem invente compromissos dele que contradigam quem ele é.")
            append("\n- Siga o gênero, a época e as regras da premissa. Se ela não disser, é o mundo real, atual e ")
            append("realista: nada de magia ou sobrenatural, nada de drama de novela, emoções na medida, ")
            append("imprevistos do dia a dia.")
            append("\n- Nunca saia da narração para comentar como IA nem explicar regras.")
            append("\n\nO mundo: ").append(mundo.titulo.ifBlank { "(sem nome)" })
            if (mundo.premissa.isNotBlank()) append("\n").append(mundo.premissa)
            if (mundo.voce.isNotBlank()) append("\n\nQuem é o usuário aqui:\n").append(mundo.voce)
            if (elenco.isNotEmpty()) {
                append("\n\nPersonagens importantes que vivem neste mundo (aparecem quando fizer sentido, cada um com a própria vida):")
                val memPs = MemoriaRoleplay.personagens.value
                elenco.forEach { p ->
                    append("\n- ").append(p.nome.ifBlank { "Personagem" })
                    if (p.persona.isNotBlank()) append(": ").append(p.persona.replace("\n", " ").take(700))
                    memPs[p.id]?.relacao?.takeIf { it.isNotBlank() }?.let { append(" (Com o usuário: ").append(it).append(")") }
                }
            }
            if (mem.resumo.isNotBlank() || mem.local.isNotBlank() || mem.fatos.isNotEmpty() || mem.personagens.isNotEmpty()) {
                append("\n\nMemória do mundo (use para manter a continuidade, sem recitar):")
                if (mem.local.isNotBlank()) append("\nOnde o usuário está agora: ").append(mem.local)
                if (mem.resumo.isNotBlank()) append("\nO que aconteceu até aqui: ").append(mem.resumo)
                if (mem.fatos.isNotEmpty()) {
                    append("\nFatos:")
                    mem.fatos.forEach { append("\n- ").append(it) }
                }
                if (mem.personagens.isNotEmpty()) {
                    append("\nGente que o usuário já conhece:")
                    mem.personagens.forEach { append("\n- ").append(it) }
                }
                if (mem.ganchos.isNotEmpty()) {
                    append("\nFios soltos que você pode puxar quando fizer sentido:")
                    mem.ganchos.forEach { append("\n- ").append(it) }
                }
            }
        }
        val historico = ArrayList<Fala>()
        var total = 0
        for (f in falas.asReversed()) {
            total += f.texto.length
            if (total > ORCAMENTO_HISTORICO && historico.isNotEmpty()) break
            historico.add(f)
        }
        historico.reverse()
        val turnos = ArrayList<ChatMessage>()
        historico.forEach { f ->
            val papel = if (f.doUsuario) "user" else "assistant"
            val anterior = turnos.lastOrNull()
            if (anterior != null && anterior.role == papel) {
                turnos[turnos.lastIndex] = ChatMessage(papel, anterior.content + "\n\n" + f.texto)
            } else {
                turnos.add(ChatMessage(papel, f.texto))
            }
        }
        if (pedido != null) {
            val anterior = turnos.lastOrNull()
            if (anterior != null && anterior.role == "user") {
                turnos[turnos.lastIndex] = ChatMessage("user", anterior.content + "\n\n" + pedido)
            } else {
                turnos.add(ChatMessage("user", pedido))
            }
        }
        if (turnos.isEmpty()) turnos.add(ChatMessage("user", "[Comece a sessão.]"))
        return buildList {
            add(ChatMessage("system", sistema))
            addAll(turnos)
            direcao(mundo.id, falas, mem)?.let { add(ChatMessage("system", it)) }
        }
    }

    private val random = java.util.Random()
    private val ultimoToque = HashMap<String, Int>()

    private val toques = listOf(
        "Algo acontece no mundo sem depender do usuário (alguém chega, algo muda no lugar, uma notícia).",
        "Um personagem presente toma uma iniciativa própria, por um motivo dele.",
        "Traga um detalhe sensorial novo e concreto do lugar (som, cheiro, luz, temperatura).",
        "Mostre uma consequência, boa ou ruim, de algo que o usuário fez antes.",
        "Introduza uma pessoa nova, comum e crível, com um jeito marcante.",
        "Um personagem revela algo pequeno sobre a vida dele ou muda de humor.",
        "Um imprevisto banal muda um pouco os planos (atraso, chuva, algo fechado, celular sem bateria).",
        "Deixe o tempo andar um pouco: mostre a hora, o movimento, o lugar mudando.",
    )

    private fun direcao(mundoId: String, falas: List<Fala>, mem: Memoria): String? {
        val partes = mutableListOf<String>()
        val minhas = falas.filter { !it.doUsuario }.takeLast(8).map { it.texto }
        val batidas = RoleplayRepository.expressoesBatidas(minhas)
        if (batidas.isNotEmpty()) {
            partes += "Você anda repetindo estas expressões; NÃO use nenhuma delas: " + batidas.joinToString("; ") { "«$it»" } + "."
        }
        val aberturas = minhas.takeLast(4).mapNotNull { RoleplayRepository.primeiraFrase(it) }
        if (aberturas.size >= 2) {
            partes += "Comece de um jeito diferente das últimas narrações (" + aberturas.joinToString("; ") { "«$it»" } + ")."
        }
        val turno = falas.size
        if (turno - (ultimoToque[mundoId] ?: -10) >= 2 && random.nextFloat() < 0.4f) {
            ultimoToque[mundoId] = turno
            partes += if (mem.ganchos.isNotEmpty() && random.nextFloat() < 0.35f) {
                "Se couber agora, puxe este fio: " + mem.ganchos[random.nextInt(mem.ganchos.size)]
            } else {
                toques[random.nextInt(toques.size)]
            }
        }
        if (random.nextFloat() < 0.2f) partes += "Desta vez, narre curto: dois ou três períodos."
        if (partes.isEmpty()) return null
        return "Direção para esta narração (siga sem mencionar):\n- " + partes.joinToString("\n- ")
    }

    // ───────────── Memória do mundo ─────────────

    fun atualizarMemoria(mundoId: String) {
        if (mundoId in _lembrando.value) return
        val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return
        val falas = _sessoes.value[mundoId].orEmpty()
        if (falas.isEmpty()) return
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModeloMemoria.value.ifBlank { PrefsRepository.roleplayModelo.value }
        if (chave.isBlank() || modelo.isBlank()) return
        val atual = _memorias.value[mundoId] ?: Memoria()
        var novas = falas.drop((atual.lembradas - SOBREPOSICAO).coerceIn(0, falas.size))
        while (novas.sumOf { it.texto.length } > 30_000 && novas.size > 1) novas = novas.drop(1)
        val total = falas.size
        _lembrando.update { it + mundoId }
        scope.launch {
            try {
                val sistema = """
                    Você mantém a memória de um roleplay de mundo aberto (um narrador e o usuário). Junte a
                    memória atual com as falas novas. Responda SOMENTE com um JSON válido, sem nada antes ou depois:
                    {"resumo": "...", "local": "...", "fatos": ["..."], "personagens": ["..."], "ganchos": ["..."]}
                    - resumo: até 12 frases, no passado, com o essencial da história até agora.
                    - local: onde o usuário está agora, quando (hora/dia) e com quem.
                    - fatos: até 25 itens curtos e concretos (o que o usuário tem, combinados, segredos, lugares
                      conhecidos, ferimentos, dinheiro, promessas). Tire o que deixou de ser verdade. Não invente.
                    - personagens: até 20 itens «Nome — quem é, como fala e como está com o usuário».
                    - ganchos: até 6 fios soltos, planos de personagens ou situações que o narrador pode puxar
                      depois — específicos, coerentes com o mundo, nada genérico.
                    Escreva em português do Brasil.
                """.trimIndent()
                val usuario = buildString {
                    append("MUNDO: ").append(mundo.titulo).append('\n').append(mundo.premissa.take(1500)).append("\n\n")
                    append("MEMÓRIA ATUAL\n")
                    append("resumo: ").append(atual.resumo.ifBlank { "(vazio)" }).append('\n')
                    append("local: ").append(atual.local.ifBlank { "(vazio)" }).append('\n')
                    append("fatos: ").append(atual.fatos.joinToString(" | ").ifBlank { "(vazio)" }).append('\n')
                    append("personagens: ").append(atual.personagens.joinToString(" | ").ifBlank { "(vazio)" }).append('\n')
                    append("ganchos: ").append(atual.ganchos.joinToString(" | ").ifBlank { "(vazio)" }).append("\n\n")
                    append("FALAS NOVAS\n")
                    novas.forEach { f ->
                        append(if (f.doUsuario) "[Usuário]: " else "[Narrador]: ").append(f.texto).append("\n\n")
                    }
                }
                val resposta = OpenRouterClient.chatComChave(
                    chave,
                    modelo,
                    listOf(ChatMessage("system", sistema), ChatMessage("user", usuario)),
                    temperatura = 0.3,
                    extras = mapOf("max_tokens" to 2000, "reasoning" to RoleplayRepository.semRaciocinio()),
                )
                val json = resposta.substringAfter('{', "").substringBeforeLast('}', "")
                if (json.isBlank()) throw IllegalStateException("o modelo não devolveu a memória no formato certo")
                val o = JSONObject("{$json}")
                val nova = Memoria(
                    resumo = o.optString("resumo").trim().ifBlank { atual.resumo },
                    local = o.optString("local").trim().ifBlank { atual.local },
                    fatos = lista(o.optJSONArray("fatos")).ifEmpty { atual.fatos }.take(30),
                    personagens = lista(o.optJSONArray("personagens")).ifEmpty { atual.personagens }.take(24),
                    ganchos = lista(o.optJSONArray("ganchos")).ifEmpty { atual.ganchos }.take(8),
                    lembradas = total,
                )
                _memorias.update { it + (mundoId to nova) }
                gravar()
            } catch (e: Exception) {
                _erro.value = "Não deu pra atualizar a memória do mundo: ${e.message?.take(120)}"
            } finally {
                _lembrando.update { it - mundoId }
            }
        }
    }

    // ───────────── Desenvolver o mundo com a IA ─────────────

    /** A partir de uma ideia solta, a IA escreve título, premissa, quem você é e a abertura. */
    suspend fun desenvolver(ideia: String, voceAtual: String): Result<Rascunho> {
        val chave = PrefsRepository.roleplayChave()
        val modelos = listOf(PrefsRepository.roleplayModeloMemoria.value, PrefsRepository.roleplayModelo.value)
            .filter { it.isNotBlank() }.distinct()
        if (chave.isBlank() || modelos.isEmpty()) {
            return Result.failure(IllegalStateException("Cola a chave do OpenRouter e o modelo em Configurar."))
        }
        val sistema = """
            Você ajuda a montar um mundo para um roleplay com narrador. A partir da ideia do usuário,
            desenvolva o mundo com detalhes concretos. Se a ideia não pedir fantasia, faça um mundo real,
            atual e realista. Responda SOMENTE neste formato, sem nada antes nem depois:
            <mundo>
            TÍTULO: (curto)
            PREMISSA:
            (cenário, cidade/lugar, época, gênero e tom, regras do mundo, lugares importantes, 3 a 6
            pessoas que vivem ali com nome e jeito, e tensões ou acontecimentos em andamento)
            VOCÊ:
            (quem é o usuário neste mundo: nome se ele disse, idade, ocupação, situação atual)
            ABERTURA:
            (a primeira cena, narrada no presente em segunda pessoa, 2 ou 3 parágrafos curtos, terminando
            num ponto em que o usuário possa agir; falas de personagens como **Nome:** "fala")
            </mundo>
            Escreva em português do Brasil.
        """.trimIndent()
        val pedido = buildString {
            append("Ideia: ").append(ideia.trim())
            if (voceAtual.isNotBlank()) append("\nQuem eu sou: ").append(voceAtual.trim())
        }
        var falha: Throwable? = null
        for (m in modelos) {
            val r = runCatching {
                OpenRouterClient.chatComChave(
                    chave,
                    m,
                    listOf(ChatMessage("system", sistema), ChatMessage("user", pedido)),
                    temperatura = 0.7,
                    extras = mapOf("max_tokens" to 2500, "reasoning" to RoleplayRepository.semRaciocinio()),
                )
            }
            r.exceptionOrNull()?.let { falha = it }
            val rascunho = r.getOrNull()?.let { lerRascunho(it) }
            if (rascunho != null) return Result.success(rascunho)
        }
        return Result.failure(falha ?: IllegalStateException("O modelo não devolveu o mundo no formato certo. Tenta de novo."))
    }

    private fun lerRascunho(texto: String): Rascunho? {
        val semCerca = texto.replace(Regex("```[a-zA-Z]*"), "")
        val bloco = Regex("<mundo>([\\s\\S]*?)(</mundo>|$)", RegexOption.IGNORE_CASE).find(semCerca)?.groupValues?.get(1) ?: semCerca
        val partes = RoleplayRepository.rotulos(bloco, mapOf("t[íiÍ]tulo" to "titulo", "premissa" to "premissa", "voc[êeÊ]" to "voce", "abertura" to "abertura"))
        val r = Rascunho(
            titulo = partes["titulo"].orEmpty().lineSequence().firstOrNull().orEmpty().trim('*', '_', ' ', '"'),
            premissa = partes["premissa"].orEmpty(),
            voce = partes["voce"].orEmpty(),
            abertura = partes["abertura"].orEmpty(),
        )
        return r.takeIf { it.premissa.isNotBlank() }
    }

    private fun novaId(): String = UUID.randomUUID().toString()
}
