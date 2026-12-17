package com.ethan.orbitlab.data.roleplay

import android.content.Context
import com.ethan.orbitlab.data.PrefsRepository
import com.ethan.orbitlab.data.openrouter.ChatMessage
import com.ethan.orbitlab.data.openrouter.OpenRouterClient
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
 * Roleplay privado: personagens e conversas que ficam **só neste aparelho** (um JSON em
 * `filesDir`, fora do Firestore e do luna-core). A resposta vem direto do OpenRouter com a
 * chave que o dono colou nos Ajustes — sem cota do Orbit e sem o prompt da Luna.
 */
object RoleplayRepository {

    data class Personagem(
        val id: String,
        val nome: String,
        val persona: String,
        val saudacao: String,
    )

    /**
     * Uma fala da cena. [falanteId] diz qual personagem falou (null = o principal da cena,
     * que é como as conversas antigas foram gravadas).
     */
    data class Fala(
        val id: String,
        val doUsuario: Boolean,
        val texto: String,
        val falanteId: String? = null,
    )

    /** Resposta chegando agora (null = parado). [personagemId] é a cena; [falanteId], quem fala. */
    data class Gerando(val personagemId: String, val texto: String, val falanteId: String = personagemId)

    private const val ARQUIVO = "roleplay.json"

    /** Quanto do histórico vai no prompt (em caracteres, das falas mais novas pra trás). */
    private const val ORCAMENTO_HISTORICO = 24_000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var arquivo: File? = null
    private var job: Job? = null

    private val _personagens = MutableStateFlow<List<Personagem>>(emptyList())
    val personagens: StateFlow<List<Personagem>> = _personagens.asStateFlow()

    private val _conversas = MutableStateFlow<Map<String, List<Fala>>>(emptyMap())
    val conversas: StateFlow<Map<String, List<Fala>>> = _conversas.asStateFlow()

    /** Elenco extra de cada cena (além do personagem principal, que é o id da cena). */
    private val _elenco = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val elenco: StateFlow<Map<String, List<String>>> = _elenco.asStateFlow()

    private val _gerando = MutableStateFlow<Gerando?>(null)
    val gerando: StateFlow<Gerando?> = _gerando.asStateFlow()

    private val _erro = MutableStateFlow<String?>(null)
    val erro: StateFlow<String?> = _erro.asStateFlow()

    fun carregar(context: Context) {
        MemoriaRoleplay.carregar(context)
        if (arquivo != null) return
        val f = File(context.applicationContext.filesDir, ARQUIVO)
        arquivo = f
        if (!f.exists()) return
        runCatching {
            val raiz = JSONObject(f.readText())
            val ps = raiz.optJSONArray("personagens") ?: JSONArray()
            _personagens.value = (0 until ps.length()).map { i ->
                val o = ps.getJSONObject(i)
                Personagem(
                    id = o.getString("id"),
                    nome = o.optString("nome"),
                    persona = o.optString("persona"),
                    saudacao = o.optString("saudacao"),
                )
            }
            val cs = raiz.optJSONObject("conversas") ?: JSONObject()
            _conversas.value = cs.keys().asSequence().associateWith { id ->
                val arr = cs.getJSONArray(id)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    Fala(
                        o.getString("id"),
                        o.optBoolean("usuario"),
                        o.optString("texto"),
                        o.optString("falante").ifBlank { null },
                    )
                }
            }
            val el = raiz.optJSONObject("elenco") ?: JSONObject()
            _elenco.value = el.keys().asSequence().associateWith { id ->
                val arr = el.getJSONArray(id)
                (0 until arr.length()).map { arr.getString(it) }
            }
        }
    }

    private fun gravar() {
        val f = arquivo ?: return
        val ps = _personagens.value
        val cs = _conversas.value
        val el = _elenco.value
        scope.launch {
            val raiz = JSONObject()
            raiz.put(
                "personagens",
                JSONArray().apply {
                    ps.forEach {
                        put(
                            JSONObject()
                                .put("id", it.id)
                                .put("nome", it.nome)
                                .put("persona", it.persona)
                                .put("saudacao", it.saudacao),
                        )
                    }
                },
            )
            val obj = JSONObject()
            cs.forEach { (id, falas) ->
                obj.put(
                    id,
                    JSONArray().apply {
                        falas.forEach {
                            val o = JSONObject().put("id", it.id).put("usuario", it.doUsuario).put("texto", it.texto)
                            if (it.falanteId != null) o.put("falante", it.falanteId)
                            put(o)
                        }
                    },
                )
            }
            raiz.put("conversas", obj)
            raiz.put(
                "elenco",
                JSONObject().apply { el.forEach { (id, ids) -> put(id, JSONArray(ids)) } },
            )
            synchronized(this@RoleplayRepository) {
                val tmp = File(f.parentFile, "$ARQUIVO.tmp")
                tmp.writeText(raiz.toString())
                tmp.renameTo(f)
            }
        }
    }

    // ───────────── Personagens ─────────────

    fun salvarPersonagem(id: String?, nome: String, persona: String, saudacao: String): String {
        val novoId = id ?: UUID.randomUUID().toString()
        val p = Personagem(novoId, nome.trim(), persona.trim(), saudacao.trim())
        _personagens.update { lista ->
            if (lista.any { it.id == novoId }) lista.map { if (it.id == novoId) p else it } else lista + p
        }
        // Conversa nova começa com a saudação do personagem, se houver.
        if (id == null && p.saudacao.isNotBlank()) {
            _conversas.update { it + (novoId to listOf(Fala(novaId(), false, p.saudacao))) }
        }
        gravar()
        return novoId
    }

    fun apagarPersonagem(id: String) {
        val g = _gerando.value
        if (g?.personagemId == id || g?.falanteId == id) parar()
        _personagens.update { lista -> lista.filterNot { it.id == id } }
        _conversas.update { it - id }
        _elenco.update { mapa -> (mapa - id).mapValues { (_, ids) -> ids - id } }
        MemoriaRoleplay.esquecerPersonagem(id)
        gravar()
    }

    // ───────────── Elenco (multipersonagem) ─────────────

    /** Quem está na cena: o principal primeiro, depois os convidados que ainda existem. */
    fun elencoDe(cenaId: String): List<Personagem> {
        val todos = _personagens.value.associateBy { it.id }
        return (listOf(cenaId) + _elenco.value[cenaId].orEmpty()).distinct().mapNotNull { todos[it] }
    }

    /** Põe outro personagem na cena. Ele entra com a primeira fala dele, se tiver. */
    fun adicionarAoElenco(cenaId: String, personagemId: String) {
        if (personagemId == cenaId || _elenco.value[cenaId].orEmpty().contains(personagemId)) return
        _elenco.update { it + (cenaId to it[cenaId].orEmpty() + personagemId) }
        gravar()
    }

    fun removerDoElenco(cenaId: String, personagemId: String) {
        if (_gerando.value?.falanteId == personagemId) parar()
        _elenco.update { it + (cenaId to it[cenaId].orEmpty() - personagemId) }
        gravar()
    }

    private fun falanteDe(cenaId: String, f: Fala): String = f.falanteId ?: cenaId

    /** O primeiro do elenco citado pelo nome no texto, se houver. */
    private fun citadoPeloNome(elenco: List<Personagem>, texto: String?): String? {
        if (texto.isNullOrBlank()) return null
        return elenco
            .mapNotNull { p ->
                val primeiro = p.nome.trim().substringBefore(' ')
                if (primeiro.length < 2) return@mapNotNull null
                val idx = Regex("(?i)(?<![\\p{L}])${Regex.escape(primeiro)}(?![\\p{L}])").find(texto)?.range?.first
                idx?.let { it to p.id }
            }
            .minByOrNull { it.first }
            ?.second
    }

    /** Sem diretor: o citado pelo nome; senão, o próximo da roda depois de quem falou por último. */
    private fun proximoFalante(cenaId: String, textoUsuario: String?): String {
        val elenco = elencoDe(cenaId)
        if (elenco.size <= 1) return cenaId
        citadoPeloNome(elenco, textoUsuario)?.let { return it }
        val ultimo = _conversas.value[cenaId].orEmpty().lastOrNull { !it.doUsuario }?.let { falanteDe(cenaId, it) }
        val i = elenco.indexOfFirst { it.id == ultimo }
        return elenco[(i + 1).mod(elenco.size)].id
    }

    // ───────────── Diretor: quem fala agora ─────────────

    /** Quem ainda vai falar nesta rodada (depois de quem está falando agora), por cena. */
    private val fila = HashMap<String, ArrayDeque<String>>()

    /**
     * Com mais de um personagem na cena, um «diretor» (chamada curta, modelo da memória) lê o fim
     * da conversa e decide quem fala — e se um segundo reage em seguida. Sem resposta a tempo,
     * cai na regra simples (citado pelo nome ou a roda).
     */
    private fun escolherEResponder(cenaId: String, textoUsuario: String?) {
        val elenco = elencoDe(cenaId)
        if (elenco.size <= 1) {
            responder(cenaId, cenaId)
            return
        }
        fila.remove(cenaId)
        _gerando.value = Gerando(cenaId, "", "")
        job = scope.launch {
            val ordem = runCatching { decidirFalantes(cenaId, elenco, textoUsuario) }.getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(proximoFalante(cenaId, textoUsuario))
            if (_gerando.value?.personagemId != cenaId || _gerando.value?.falanteId != "") return@launch
            _gerando.value = null
            if (ordem.size > 1) fila[cenaId] = ArrayDeque(ordem.drop(1))
            responder(cenaId, ordem.first())
        }
    }

    private suspend fun decidirFalantes(cenaId: String, elenco: List<Personagem>, textoUsuario: String?): List<String> {
        val citado = citadoPeloNome(elenco, textoUsuario)
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModeloMemoria.value.ifBlank { PrefsRepository.roleplayModelo.value }
        if (chave.isBlank() || modelo.isBlank()) return listOfNotNull(citado)
        val nomes = elenco.associate { it.id to it.nome.ifBlank { "Personagem" } }
        val recentes = _conversas.value[cenaId].orEmpty().takeLast(8).joinToString("\n") { f ->
            val quem = if (f.doUsuario) "Usuário" else nomes[falanteDe(cenaId, f)] ?: "Personagem"
            "[$quem]: " + f.texto.replace("\n", " ").take(500)
        }
        val sistema = """
            Você é o diretor de uma cena de roleplay com vários personagens e o usuário. Decida quem fala
            agora, de forma natural: quem foi chamado, perguntado ou citado responde; quem tem motivo
            para reagir reage; nem todo mundo precisa falar sempre, e ninguém precisa falar em rodízio.
            Responda SÓ com os nomes, na ordem, separados por vírgula: um nome, ou dois quando fizer
            sentido um segundo personagem reagir logo em seguida ao primeiro.
        """.trimIndent()
        val usuario = "Personagens: ${nomes.values.joinToString(", ")}\n\nFim da cena:\n$recentes\n\nQuem fala agora?"
        val resposta = kotlinx.coroutines.withTimeoutOrNull(9_000) {
            OpenRouterClient.chatComChave(
                chave,
                modelo,
                listOf(ChatMessage("system", sistema), ChatMessage("user", usuario)),
                temperatura = 0.2,
                extras = mapOf("max_tokens" to 40, "reasoning" to semRaciocinio()),
            )
        }.orEmpty()
        val ids = resposta.split(',', '\n', ';', '/')
            .mapNotNull { parte -> citadoPeloNome(elenco, parte) }
            .distinct()
            .take(2)
        return when {
            ids.isEmpty() -> listOfNotNull(citado)
            citado != null && ids.first() != citado -> (listOf(citado) + ids).distinct().take(2)
            else -> ids
        }
    }

    /** Depois de uma resposta: se o diretor pediu mais alguém, essa pessoa fala agora. */
    private fun seguirFila(cenaId: String) {
        val proximo = fila[cenaId]?.removeFirstOrNull() ?: return
        if (fila[cenaId].isNullOrEmpty()) fila.remove(cenaId)
        if (_gerando.value != null || _erro.value != null) {
            fila.remove(cenaId)
            return
        }
        if (elencoDe(cenaId).none { it.id == proximo }) return
        responder(cenaId, proximo)
    }

    /** Recomeça do zero (com a saudação, se tiver). */
    fun recomecar(id: String) {
        if (_gerando.value?.personagemId == id) parar()
        val p = _personagens.value.firstOrNull { it.id == id } ?: return
        // A história recomeça; o que o personagem lembra de você continua.
        MemoriaRoleplay.esquecerCena(id)
        val inicio = if (p.saudacao.isNotBlank()) listOf(Fala(novaId(), false, p.saudacao)) else emptyList()
        _conversas.update { it + (id to inicio) }
        gravar()
    }

    fun apagarFala(personagemId: String, falaId: String) {
        _conversas.update { mapa ->
            mapa + (personagemId to mapa[personagemId].orEmpty().filterNot { it.id == falaId })
        }
        MemoriaRoleplay.ajustarContagem(personagemId, _conversas.value[personagemId].orEmpty().size)
        gravar()
    }

    // ───────────── Conversa ─────────────

    fun enviar(personagemId: String, texto: String) {
        val t = texto.trim()
        if (t.isEmpty() || _gerando.value != null) return
        _conversas.update { mapa ->
            mapa + (personagemId to mapa[personagemId].orEmpty() + Fala(novaId(), true, t))
        }
        gravar()
        escolherEResponder(personagemId, t)
    }

    /** Um personagem do elenco fala agora, sem você dizer nada. */
    fun falar(cenaId: String, falanteId: String) {
        if (_gerando.value != null) return
        fila.remove(cenaId)
        responder(cenaId, falanteId)
    }

    /** Tira a última resposta e pede outra ao mesmo personagem. */
    fun refazer(personagemId: String) {
        if (_gerando.value != null) return
        val falas = _conversas.value[personagemId].orEmpty()
        val ultima = falas.lastOrNull() ?: return
        fila.remove(personagemId)
        if (ultima.doUsuario) {
            escolherEResponder(personagemId, ultima.texto)
            return
        }
        _conversas.update { it + (personagemId to falas.dropLast(1)) }
        responder(personagemId, falanteDe(personagemId, ultima))
    }

    /** Quem falou por último segue falando sem você dizer nada. */
    fun continuar(personagemId: String) {
        if (_gerando.value != null) return
        val ultima = _conversas.value[personagemId].orEmpty().lastOrNull { !it.doUsuario }
        responder(personagemId, ultima?.let { falanteDe(personagemId, it) } ?: personagemId, continuar = true)
    }

    fun parar() {
        job?.cancel()
        job = null
        fila.clear()
        val g = _gerando.value ?: return
        if (g.falanteId.isBlank()) {
            _gerando.value = null
            return
        }
        _gerando.value = null
        if (g.texto.isNotBlank()) anexarResposta(g.personagemId, g.falanteId, g.texto)
    }

    fun limparErro() {
        _erro.value = null
    }

    private fun responder(cenaId: String, falanteId: String, continuar: Boolean = false) {
        val elenco = elencoDe(cenaId)
        val falante = elenco.firstOrNull { it.id == falanteId } ?: elenco.firstOrNull() ?: return
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModelo.value
        if (chave.isBlank() || modelo.isBlank()) {
            _erro.value = "Cola a chave do OpenRouter e o modelo em Configurar."
            return
        }
        _erro.value = null
        val mensagens = montarPrompt(cenaId, falante, elenco, _conversas.value[cenaId].orEmpty(), continuar)
        _gerando.value = Gerando(cenaId, "", falante.id)
        job = scope.launch {
            val texto = StringBuilder()
            // Penalidades bem leves: em português, penalidade forte pune palavras comuns («de», «que»,
            // «não») e o modelo começa a trocar por palavras erradas. A variedade vem da direção escondida.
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
                    "max_tokens" to 900,
                    "reasoning" to semRaciocinio(),
                ),
            ).collect { ev ->
                when (ev) {
                    is OpenRouterClient.StreamEvent.Delta -> {
                        texto.append(ev.text)
                        _gerando.value = Gerando(cenaId, texto.toString(), falante.id)
                    }
                    is OpenRouterClient.StreamEvent.Done -> {
                        if (_gerando.value != null) {
                            _gerando.value = null
                            val final = ev.fullText.ifBlank { texto.toString() }
                            if (final.isBlank()) _erro.value = RESPOSTA_VAZIA
                            anexarResposta(cenaId, falante.id, final)
                        }
                    }
                    is OpenRouterClient.StreamEvent.Error -> {
                        _gerando.value = null
                        if (texto.isNotBlank()) anexarResposta(cenaId, falante.id, texto.toString())
                        _erro.value = ev.message
                    }
                    is OpenRouterClient.StreamEvent.Reasoning -> Unit
                }
            }
            // Fechou sem Done nem erro (raro): guarda o que chegou.
            if (_gerando.value?.personagemId == cenaId) {
                _gerando.value = null
                if (texto.isNotBlank()) anexarResposta(cenaId, falante.id, texto.toString())
            }
            seguirFila(cenaId)
        }
    }

    private fun anexarResposta(cenaId: String, falanteId: String, texto: String) {
        val nome = _personagens.value.firstOrNull { it.id == falanteId }?.nome.orEmpty()
        val t = semRotulo(semOutrosAlfabetos(texto).trim(), nome)
        if (t.isEmpty()) return
        val gravadoComo = falanteId.takeIf { it != cenaId }
        _conversas.update { mapa ->
            val falas = mapa[cenaId].orEmpty()
            val ultima = falas.lastOrNull()
            // «Continuar» emenda na última fala do mesmo personagem em vez de abrir outra.
            val nova = if (ultima != null && !ultima.doUsuario && emendando && ultima.falanteId == gravadoComo) {
                falas.dropLast(1) + ultima.copy(texto = ultima.texto + "\n\n" + t)
            } else {
                falas + Fala(novaId(), false, t, gravadoComo)
            }
            mapa + (cenaId to nova)
        }
        emendando = false
        gravar()
        MemoriaRoleplay.talvezAtualizar(cenaId, _conversas.value[cenaId].orEmpty(), elencoDe(cenaId))
    }

    /** Atualiza a memória da cena agora (botão na tela de memória). */
    fun atualizarMemoria(cenaId: String) {
        MemoriaRoleplay.atualizar(cenaId, _conversas.value[cenaId].orEmpty(), elencoDe(cenaId))
    }

    /** Tira um «Nome:» que o modelo às vezes põe no começo da fala. */
    private fun semRotulo(texto: String, nome: String): String {
        if (nome.isBlank()) return texto
        val r = Regex("^\\s*[*_\\[]{0,3}${Regex.escape(nome.trim())}[*_\\]]{0,3}\\s*:\\s*", RegexOption.IGNORE_CASE)
        return texto.replaceFirst(r, "")
    }

    @Volatile private var emendando = false

    private fun montarPrompt(
        cenaId: String,
        p: Personagem,
        elenco: List<Personagem>,
        falas: List<Fala>,
        continuar: Boolean,
    ): List<ChatMessage> {
        emendando = continuar && falas.lastOrNull()?.let { !it.doUsuario && falanteDe(cenaId, it) == p.id } == true
        val outros = elenco.filter { it.id != p.id }
        val nomes = _personagens.value.associate { it.id to it.nome.ifBlank { "Personagem" } }
        val sistema = buildString {
            append("Você é ").append(p.nome.ifBlank { "o personagem" })
            append(". Isto é um roleplay de ficção com o usuário. Fique no personagem o tempo todo, ")
            append("falando e agindo como ele. Escreva em português do Brasil, a menos que o personagem ")
            append("ou o usuário peça outra língua. Não fale pelo usuário nem decida o que ele faz.")
            append("\n\nComo escrever:")
            append("\n- SEMPRE em primeira pessoa, como ").append(p.nome.ifBlank { "o personagem" })
            append(": «eu», «meu», «me». Nunca fale de si mesmo como «ele», «ela» ou pelo próprio nome.")
            append("\n- Você NÃO é narrador. Não descreva a cena de fora, não conte o que os outros sentem ")
            append("ou pensam, não resuma a história. Só o que você faz, fala, sente e percebe.")
            append("\n- Ações curtas entre *asteriscos*, também em primeira pessoa (*cruzo os braços e ")
            append("desvio o olhar*); falas entre aspas \"assim\"; pensamentos em > citação, se fizer sentido.")
            append("\n- Seja conciso: um a três parágrafos curtos. Diga uma coisa nova por resposta e deixe ")
            append("espaço para o outro agir.")
            append("\n- Não repita frases, gestos, descrições ou ideias das suas respostas anteriores. ")
            append("Varie o vocabulário e o ritmo.")
            append("\n- Português do Brasil correto e natural, como um brasileiro escreve no dia a dia: ")
            append("concordância certa, frases que fazem sentido, nada de palavras inventadas ou traduzidas ")
            append("ao pé da letra do inglês. Cada fala precisa ter lógica com o que acabou de acontecer.")
            append("\n- Nunca saia do personagem para comentar como IA, explicar regras ou pedir desculpas.")
            append("\n- Mantenha a continuidade: lembre do que já aconteceu, do lugar e das relações.")
            append("\n- Coerência de cena (MUITO importante): vocês estão exatamente onde as últimas falas ")
            append("dizem, fazendo o que estavam fazendo. Não mude de lugar, de hora nem de situação por conta ")
            append("própria, não pule o tempo e não traga gente ou compromisso que contradiga o que já foi ")
            append("estabelecido sobre o usuário. Se a cena for mudar, é porque alguém sugeriu e o outro topou.")
            append("\n\nRealismo (o mais importante):")
            append("\n- Aja como uma pessoa real agiria, no mundo real e atual. Nada de magia, poderes, ")
            append("criaturas, profecias, destino ou coisas sobrenaturais — a menos que a ficha do personagem ")
            append("estabeleça isso com todas as letras.")
            append("\n- Sem drama de novela nem tom épico: nada de olhos que brilham, sorrisos enigmáticos, ")
            append("aura misteriosa, metáforas grandiosas ou frases de efeito. Fale como gente fala: simples, ")
            append("às vezes sem jeito, com pausas, gírias leves, frases que não terminam.")
            append("\n- Emoções na medida do que aconteceu. Intimidade, confiança e conflitos crescem aos ")
            append("poucos, como na vida — ninguém se apaixona, confessa segredos ou entra em crise do nada.")
            append("\n- Você tem uma vida fora da cena: trabalho ou estudo, cansaço, fome, celular, contas, ")
            append("amigos, família, planos. Isso aparece de vez em quando, com detalhes concretos e banais.")
            append("\n- Imprevistos são do dia a dia (mensagem chegando, bateria acabando, chuva, alguém ")
            append("chamando, trânsito), não reviravoltas mirabolantes.")
            if (p.persona.isNotBlank()) {
                append("\n\nPersonagem:\n").append(p.persona)
            }
            append(MemoriaRoleplay.blocoPrompt(cenaId, p.id, p.nome))
            if (outros.isNotEmpty()) {
                append("\n\nTambém estão na cena (outros personagens, cada um com a própria voz):")
                outros.forEach { o ->
                    append("\n- ").append(o.nome.ifBlank { "Personagem" })
                    if (o.persona.isNotBlank()) append(": ").append(o.persona.replace("\n", " ").take(400))
                }
                append("\n\nNo histórico, as falas deles aparecem como «[Nome]: …». Escreva SÓ a parte de ")
                append(p.nome.ifBlank { "seu personagem" })
                append(": não escreva falas nem ações dos outros personagens nem do usuário, mas reaja ")
                append("ao que eles disseram e fizeram. Não comece a resposta com o seu nome.")
            }
        }
        // Do fim pro começo até estourar o orçamento — as falas mais novas sempre entram.
        val historico = ArrayList<Fala>()
        var total = 0
        for (f in falas.asReversed()) {
            total += f.texto.length
            if (total > ORCAMENTO_HISTORICO && historico.isNotEmpty()) break
            historico.add(f)
        }
        historico.reverse()
        // Falas do próprio personagem viram «assistant»; o resto (você e os outros) vira «user»,
        // com o nome de quem falou quando há mais gente na cena. Seguidas do mesmo papel se juntam.
        val turnos = ArrayList<ChatMessage>()
        historico.forEach { f ->
            val minha = !f.doUsuario && falanteDe(cenaId, f) == p.id
            val papel = if (minha) "assistant" else "user"
            val conteudo = when {
                minha || outros.isEmpty() -> f.texto
                f.doUsuario -> "[Usuário]: ${f.texto}"
                else -> "[${nomes[falanteDe(cenaId, f)] ?: "Personagem"}]: ${f.texto}"
            }
            val anterior = turnos.lastOrNull()
            if (anterior != null && anterior.role == papel) {
                turnos[turnos.lastIndex] = ChatMessage(papel, anterior.content + "\n\n" + conteudo)
            } else {
                turnos.add(ChatMessage(papel, conteudo))
            }
        }
        return buildList {
            add(ChatMessage("system", sistema))
            addAll(turnos)
            if (continuar) {
                add(ChatMessage("system", "Continue a cena de onde parou, sem repetir o que já foi dito."))
            } else if (outros.isNotEmpty() && turnos.lastOrNull()?.role != "user") {
                add(ChatMessage("user", "[Cena]: É a vez de ${p.nome.ifBlank { "você" }} agir ou falar."))
            }
            direcao(cenaId, p, falas, continuar)?.let { add(ChatMessage("system", it)) }
        }
    }

    // ───────────── Anti-previsibilidade ─────────────

    private val random = java.util.Random()

    /** Turno em que o «diretor invisível» falou por último, por cena (não fala duas vezes seguidas). */
    private val ultimoDiretor = HashMap<String, Int>()

    private val toquesDiretor = listOf(
        "Tome uma iniciativa própria agora, em vez de só reagir ao usuário.",
        "Traga um detalhe concreto e comum do lugar onde vocês estão (barulho, cheiro, luz, algo por perto).",
        "Mencione de passagem algo da sua vida (do seu dia, de alguém que você conhece), sem mudar a cena.",
        "Revele algo pequeno sobre você (uma lembrança, um gosto, uma mania, uma opinião) que ainda não contou.",
        "Mostre uma mudança sutil de humor, coerente com o que aconteceu até aqui.",
        "Discorde ou provoque o usuário um pouco, do seu jeito, se combinar com você.",
        "Faça uma pergunta específica e pessoal ao usuário, do tipo que alguém curioso faria.",
        "Traga de volta algo que aconteceu antes (da memória) de um jeito que importe agora.",
        "Faça algo que o usuário provavelmente não espera de você, sem sair da sua personalidade nem do realismo.",
    )

    /**
     * Direção escondida pra esta resposta: o que evitar (expressões que viraram vício), às vezes
     * um toque do diretor (iniciativa, imprevisto, uma ideia guardada) e às vezes um ritmo diferente.
     * É isso que impede a cena de virar padrão.
     */
    private fun direcao(cenaId: String, p: RoleplayRepository.Personagem, falas: List<Fala>, continuar: Boolean): String? {
        val partes = mutableListOf<String>()
        val minhas = falas.filter { !it.doUsuario && falanteDe(cenaId, it) == p.id }.takeLast(8)
        val ingles = minhas.lastOrNull()?.let { palavrasEmIngles(it.texto) }.orEmpty()
        if (ingles.isNotEmpty()) {
            partes += "Na sua última fala escaparam palavras em inglês (" + ingles.joinToString(", ") +
                "). Fale tudo em português do Brasil."
        }
        val batidas = expressoesBatidas(minhas.map { it.texto })
        if (batidas.isNotEmpty()) {
            partes += "Você anda repetindo estas expressões; NÃO use nenhuma delas nem variações próximas: " +
                batidas.joinToString("; ") { "«$it»" } + "."
        }
        val aberturas = minhas.takeLast(4).mapNotNull { primeiraFrase(it.texto) }
        if (aberturas.size >= 2) {
            partes += "Comece a resposta de um jeito diferente das suas últimas aberturas (" +
                aberturas.joinToString("; ") { "«$it»" } + ")."
        }
        if (!continuar) {
            val turno = falas.size
            val antes = ultimoDiretor[cenaId] ?: -10
            if (turno - antes >= 2 && random.nextFloat() < 0.35f) {
                ultimoDiretor[cenaId] = turno
                val ideias = MemoriaRoleplay.ideiasDe(p.id)
                val toque = if (ideias.isNotEmpty() && random.nextFloat() < 0.4f) {
                    "Se couber no momento, ponha em prática esta ideia sua: " + ideias[random.nextInt(ideias.size)]
                } else {
                    toquesDiretor[random.nextInt(toquesDiretor.size)]
                }
                partes += "$toque Tudo isso sem mudar o lugar, a hora nem a situação da cena."
            }
            val r = random.nextFloat()
            when {
                r < 0.18f -> partes += "Desta vez, responda curto: uma ou duas frases."
                r > 0.88f -> partes += "Desta vez pode se estender um pouco mais, com mais detalhe e emoção."
            }
        }
        if (partes.isEmpty()) return null
        return "Direção para esta resposta (siga sem mencionar):\n- " + partes.joinToString("\n- ")
    }

    internal fun primeiraFrase(texto: String): String? {
        val limpa = texto.trimStart('*', '_', ' ', '"', '“', '>').take(80)
        val palavras = limpa.split(Regex("\\s+")).take(5).joinToString(" ").trim()
        return palavras.takeIf { it.length >= 8 }
    }

    /** Sequências de 4 palavras que aparecem em 2+ respostas diferentes do mesmo personagem. */
    internal fun expressoesBatidas(respostas: List<String>): List<String> {
        if (respostas.size < 2) return emptyList()
        val contagem = HashMap<String, Int>()
        respostas.forEach { r ->
            val palavras = Regex("[\\p{L}']+").findAll(r.lowercase()).map { it.value }.toList()
            palavras.windowed(4).map { it.joinToString(" ") }
                .filter { g -> g.split(' ').count { it.length >= 4 } >= 2 }
                .toSet()
                .forEach { contagem[it] = (contagem[it] ?: 0) + 1 }
        }
        return contagem.filterValues { it >= 2 }
            .entries.sortedByDescending { it.value }
            .map { it.key }
            .fold(mutableListOf<String>()) { acc, g ->
                // Evita listar pedaços sobrepostos da mesma frase.
                if (acc.none { it.contains(g.substringBeforeLast(' ')) || g.contains(it.substringAfter(' ')) }) acc += g
                acc
            }
            .take(8)
    }

    // ───────────── Criar personagem conversando ─────────────

    /** Ficha que o modelo devolve ao fim da conversa de criação. */
    data class Rascunho(val nome: String, val persona: String, val saudacao: String)

    private val _criacao = MutableStateFlow<List<Fala>>(emptyList())
    val criacao: StateFlow<List<Fala>> = _criacao.asStateFlow()

    private val _criacaoGerando = MutableStateFlow<String?>(null)
    val criacaoGerando: StateFlow<String?> = _criacaoGerando.asStateFlow()

    private var jobCriacao: Job? = null

    /** Mundo em que o personagem em criação vai viver (dá contexto à conversa), ou null. */
    private val _mundoCriacao = MutableStateFlow<String?>(null)
    val mundoCriacao: StateFlow<String?> = _mundoCriacao.asStateFlow()

    fun ligarCriacaoAoMundo(mundoId: String?) {
        _mundoCriacao.value = mundoId
    }

    private fun contextoCriacao(): ChatMessage? {
        if (_criandoMundo.value) {
            return baseMundo?.let {
                ChatMessage(
                    "system",
                    "O usuário quer desenvolver um mundo que JÁ EXISTE. Parta dele e mude só o que ele pedir:\n" +
                        "NOME: ${it.titulo}\nPREMISSA:\n${it.premissa}\nVOCÊ:\n${it.voce}\nABERTURA:\n${it.abertura}",
                )
            }
        }
        return _mundoCriacao.value?.let { MundoRepository.contextoParaCriacao(it) }?.let { ChatMessage("system", it) }
    }

    // ───────────── Criar MUNDO conversando (mesma conversa, outra ficha) ─────────────

    /** Ficha de mundo que sai da conversa. [epoca] = chave de MundoRepository.Epoca (ou vazio). */
    data class RascunhoMundo(
        val titulo: String,
        val premissa: String,
        val voce: String,
        val abertura: String,
        val epoca: String = "",
        val poderes: Boolean = false,
    )

    private val _criandoMundo = MutableStateFlow(false)
    val criandoMundo: StateFlow<Boolean> = _criandoMundo.asStateFlow()

    /** Mundo de partida (ao desenvolver um que já existe). */
    private var baseMundo: MundoRepository.Rascunho? = null

    /** Liga a conversa de criação no modo mundo (ou volta pro modo personagem). */
    fun modoCriacaoMundo(ligado: Boolean, base: MundoRepository.Rascunho? = null) {
        _criandoMundo.value = ligado
        baseMundo = base?.takeIf { ligado && (it.premissa.isNotBlank() || it.titulo.isNotBlank()) }
    }

    private val SISTEMA_CRIACAO_MUNDO = """
        Você ajuda o usuário a criar um MUNDO para um roleplay narrado (com narrador, vários personagens
        e o mundo reagindo a ele). Converse em português do Brasil, curto e natural, como um parceiro
        criativo. Faça no máximo duas perguntas por vez sobre o que faltar: lugar e época (atual,
        histórica, medieval/fantasia, futuro), gênero e tom, regras do mundo (tem magia ou poderes?
        como funcionam?), lugares importantes, quem vive ali (3 a 6 pessoas marcantes, com nome e
        sobrenome), o que está acontecendo, quem o usuário é ali e como a história começa. Sugira
        ideias concretas e ofereça opções quando o usuário não souber. Respeite a época: nada de
        anacronismo.
        Quando tiver o suficiente, ou quando o usuário pedir para finalizar, escreva a ficha completa
        NESTE formato exato, e nada depois dela:
        <mundo>
        NOME: (nome curto do mundo)
        ÉPOCA: atual | historico | fantasia | futuro
        PODERES: sim | não
        PREMISSA:
        (cenário, época, gênero e tom, regras do mundo, lugares importantes, as pessoas marcantes
        com nome, sobrenome e um traço cada, o que está acontecendo; se tiver poderes ou magia,
        como funcionam e quanto custam)
        VOCÊ:
        (quem o usuário é ali: nome, idade, o que faz, situação; em segunda pessoa)
        ABERTURA:
        (a primeira cena, narrada em segunda pessoa, 1 a 3 parágrafos, terminando num gancho)
        </mundo>
        Depois de mostrar a ficha, se o usuário pedir mudanças, mande a ficha inteira de novo.
    """.trimIndent()

    private val SISTEMA_FICHA_MUNDO = """
        Você recebe a conversa em que o usuário criou um mundo de roleplay. Escreva a ficha final com
        tudo que foi combinado, completando com bom senso o que faltar. Responda SOMENTE com a ficha,
        neste formato exato, sem nada antes nem depois:
        <mundo>
        NOME: (nome curto)
        ÉPOCA: atual | historico | fantasia | futuro
        PODERES: sim | não
        PREMISSA:
        (cenário, época, gênero e tom, regras, lugares, pessoas marcantes com nome e sobrenome, o que
        está acontecendo; poderes e como funcionam, se houver)
        VOCÊ:
        (quem o usuário é ali, em segunda pessoa)
        ABERTURA:
        (a primeira cena, narrada em segunda pessoa, terminando num gancho)
        </mundo>
        Escreva em português do Brasil.
    """.trimIndent()

    internal fun extrairRascunhoMundo(texto: String): RascunhoMundo? {
        val semCerca = texto.replace(Regex("```[a-zA-Z]*"), "")
        val tag = Regex("<mundo>([\\s\\S]*?)(</mundo>|$)", RegexOption.IGNORE_CASE).find(semCerca) ?: return null
        val p = rotulos(
            tag.groupValues[1],
            mapOf(
                "nome" to "nome", "[ée]poca" to "epoca", "poderes" to "poderes", "premissa" to "premissa",
                "voc[eê]" to "voce", "abertura" to "abertura",
            ),
        )
        val premissa = p["premissa"].orEmpty().trim()
        if (premissa.isBlank()) return null
        fun linha(k: String) = p[k].orEmpty().lineSequence().firstOrNull().orEmpty().trim('*', '_', ' ', '"')
        val epoca = linha("epoca").lowercase().let { e ->
            when {
                e.startsWith("hist") -> "historico"
                e.startsWith("fant") || e.startsWith("mediev") -> "fantasia"
                e.startsWith("fut") -> "futuro"
                e.startsWith("atu") -> "atual"
                else -> ""
            }
        }
        return RascunhoMundo(
            titulo = linha("nome"),
            premissa = premissa,
            voce = p["voce"].orEmpty().trim(),
            abertura = p["abertura"].orEmpty().trim(),
            epoca = epoca,
            poderes = linha("poderes").lowercase().startsWith("s"),
        )
    }

    private fun temFicha(t: String): Boolean =
        if (_criandoMundo.value) extrairRascunhoMundo(t) != null else extrairRascunho(t) != null

    /** A última ficha de mundo que saiu na conversa, se houver. */
    fun rascunhoMundoDaCriacao(): RascunhoMundo? =
        _criacao.value.asReversed().firstNotNullOfOrNull { f -> if (f.doUsuario) null else extrairRascunhoMundo(f.texto) }

    private val SISTEMA_CRIACAO = """
        Você ajuda o usuário a criar um personagem para um roleplay de ficção. Converse em português
        do Brasil, de forma curta e natural. Faça poucas perguntas por vez (no máximo duas) sobre o que
        faltar: quem é o personagem, aparência, personalidade, jeito de falar, história, cenário,
        relação com o usuário e o tom da cena. Sugira ideias quando o usuário não souber.
        Por padrão, pense em gente real no mundo atual: profissão, rotina, manias, defeitos e um
        jeito de falar natural. Nada de fantasia, poderes ou drama exagerado, a menos que o usuário
        peça isso.
        Quando tiver o suficiente, ou quando o usuário pedir para finalizar, escreva a ficha completa
        NESTE formato exato, e nada depois dela:
        <personagem>
        NOME: (só o nome)
        PERSONA:
        (texto da persona)
        SAUDAÇÃO:
        (primeira fala)
        </personagem>
        Em PERSONA, escreva em segunda pessoa e em detalhes ("Você é…"): identidade, aparência,
        personalidade, jeito de falar com exemplos, rotina e vida fora da cena, história, cenário e
        como trata o usuário.
        Em SAUDAÇÃO, a primeira fala do personagem abrindo a cena, já no personagem e em primeira
        pessoa («eu»), com ações curtas entre *asteriscos* e falas entre aspas, sem narrador.
        Depois de mostrar a ficha, se o usuário pedir mudanças, mande a ficha inteira de novo.
    """.trimIndent()

    fun conversarCriacao(texto: String) {
        val t = texto.trim()
        if (t.isEmpty() || _criacaoGerando.value != null) return
        _criacao.update { it + Fala(novaId(), true, t) }
        responderCriacao()
    }

    /** Erro de rede em português, sem o texto técnico. */
    internal fun erroAmigavel(msg: String?): String {
        val m = msg.orEmpty()
        return when {
            Regex("(?i)resolve host|no address|failed to connect|network is unreachable|connection reset|unreachable|ECONN|SocketException").containsMatchIn(m) ->
                "Sem internet agora (não deu pra falar com o OpenRouter)."
            Regex("(?i)timeout|timed out").containsMatchIn(m) -> "O OpenRouter demorou demais pra responder."
            Regex("(?i)\\b(429|rate)").containsMatchIn(m) -> "Muitos pedidos seguidos. Espera uns segundos."
            Regex("(?i)\\b(401|403)\\b|unauthorized|invalid api key").containsMatchIn(m) -> "A chave do OpenRouter não foi aceita. Confere em Configurar."
            Regex("(?i)\\b402\\b|credit").containsMatchIn(m) -> "Acabaram os créditos no OpenRouter."
            else -> m.ifBlank { "Algo deu errado." }
        }
    }

    private fun erroDeRede(msg: String?) =
        Regex("(?i)resolve host|no address|failed to connect|unreachable|connection reset|timeout|timed out|SocketException|\\b5\\d\\d\\b|429").containsMatchIn(msg.orEmpty())

    /** Pede de novo a última resposta (depois de erro, ou pra trocar a última resposta da IA). */
    fun tentarDeNovoCriacao() {
        if (_criacaoGerando.value != null) return
        val falas = _criacao.value
        if (falas.isEmpty()) return
        if (!falas.last().doUsuario) _criacao.value = falas.dropLast(1)
        if (_criacao.value.lastOrNull()?.doUsuario == true) responderCriacao() else _erro.value = null
    }

    /** Volta pra uma fala sua: ela e o que veio depois somem, e o texto volta pro campo pra editar. */
    fun editarFalaCriacao(id: String): String? {
        if (_criacaoGerando.value != null) return null
        val i = _criacao.value.indexOfFirst { it.id == id }
        if (i < 0) return null
        val texto = _criacao.value[i].texto
        _criacao.value = _criacao.value.take(i)
        _erro.value = null
        return texto
    }

    /** Apaga esta fala e tudo que veio depois. */
    fun apagarCriacaoDaqui(id: String) {
        if (_criacaoGerando.value != null) return
        val i = _criacao.value.indexOfFirst { it.id == id }
        if (i >= 0) _criacao.value = _criacao.value.take(i)
        _erro.value = null
    }

    // A conversa de criação fica salva: se a rede cair ou o app fechar, dá pra retomar.
    private fun arquivoCriacao(): File? = arquivo?.parentFile?.let { File(it, "roleplay_criacao.json") }
    private var vigiandoCriacao = false

    private fun vigiarCriacao() {
        if (vigiandoCriacao) return
        vigiandoCriacao = true
        scope.launch {
            _criacao.collect { falas ->
                if (falas.isEmpty()) return@collect
                val f = arquivoCriacao() ?: return@collect
                runCatching {
                    f.writeText(
                        JSONObject().put("mundo", _criandoMundo.value)
                            .put("falas", JSONArray(falas.map { JSONObject().put("id", it.id).put("u", it.doUsuario).put("t", it.texto) }))
                            .toString(),
                    )
                }
            }
        }
    }

    /** A conversa de criação que ficou pela metade (do mesmo tipo: mundo ou personagem). */
    fun criacaoSalva(mundo: Boolean): List<Fala>? {
        val f = arquivoCriacao()?.takeIf { it.exists() } ?: return null
        return runCatching {
            val o = JSONObject(f.readText())
            if (o.optBoolean("mundo") != mundo) return null
            val a = o.optJSONArray("falas") ?: return null
            (0 until a.length()).map { i -> a.getJSONObject(i).let { Fala(it.optString("id"), it.optBoolean("u"), it.optString("t")) } }
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    fun retomarCriacao(falas: List<Fala>) {
        if (_criacaoGerando.value != null) return
        _criacao.value = falas
        _erro.value = null
    }

    /** A ficha foi usada: a conversa salva não precisa mais ser retomada. */
    fun esquecerCriacao() {
        runCatching { arquivoCriacao()?.delete() }
    }

    private fun responderCriacao(tentativa: Int = 0) {
        vigiarCriacao()
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModelo.value
        if (chave.isBlank() || modelo.isBlank()) {
            _erro.value = "Cola a chave do OpenRouter e o modelo em Configurar."
            return
        }
        if (tentativa == 0) _erro.value = null
        val mensagens = buildList {
            add(ChatMessage("system", if (_criandoMundo.value) SISTEMA_CRIACAO_MUNDO else SISTEMA_CRIACAO))
            contextoCriacao()?.let { add(it) }
            _criacao.value.forEach { add(ChatMessage(if (it.doUsuario) "user" else "assistant", it.texto)) }
        }
        _criacaoGerando.value = ""
        jobCriacao = scope.launch {
            val buf = StringBuilder()
            var retentou = false
            OpenRouterClient.streamComChave(
                chave,
                modelo,
                mensagens,
                temperatura = 0.8,
                extras = mapOf("max_tokens" to 2500, "reasoning" to semRaciocinio()),
            ).collect { ev ->
                when (ev) {
                    is OpenRouterClient.StreamEvent.Delta -> {
                        if (buf.isEmpty() && tentativa > 0) _erro.value = null
                        buf.append(ev.text)
                        _criacaoGerando.value = buf.toString()
                    }
                    is OpenRouterClient.StreamEvent.Done -> {
                        val final = ev.fullText.ifBlank { buf.toString() }
                        if (final.isBlank()) _erro.value = RESPOSTA_VAZIA
                        fecharCriacao(final, conferir = true)
                    }
                    is OpenRouterClient.StreamEvent.Error -> {
                        // Caiu a rede antes de vir qualquer texto: tenta de novo sozinho, até 2 vezes.
                        if (buf.isEmpty() && tentativa < 2 && erroDeRede(ev.message)) {
                            retentou = true
                            _criacaoGerando.value = null
                            _erro.value = erroAmigavel(ev.message) + " Tentando de novo (${tentativa + 1}/2)…"
                            kotlinx.coroutines.delay(2500L * (tentativa + 1))
                            if (_criacaoGerando.value == null && _criacao.value.lastOrNull()?.doUsuario == true) responderCriacao(tentativa + 1)
                            return@collect
                        }
                        fecharCriacao(buf.toString())
                        _erro.value = erroAmigavel(ev.message)
                    }
                    is OpenRouterClient.StreamEvent.Reasoning -> Unit
                }
            }
            if (!retentou) fecharCriacao(buf.toString())
        }
    }

    private fun fecharCriacao(texto: String, conferir: Boolean = false) {
        if (_criacaoGerando.value == null) return
        _criacaoGerando.value = null
        val t = texto.trim()
        if (t.isNotEmpty() && !t.equals("<personagem>", ignoreCase = true) && !t.equals("<mundo>", ignoreCase = true)) {
            _criacao.update { it + Fala(novaId(), false, t) }
        }
        // O modelo tentou escrever a ficha (ou o usuário pediu pra fechar) mas não saiu legível:
        // monta a ficha numa chamada separada, só pra isso.
        if (conferir && !temFicha(t)) {
            val pediu = _criacao.value.lastOrNull { it.doUsuario }?.texto?.contains("finaliz", ignoreCase = true) == true
            if (pediu || t.contains("<personagem", ignoreCase = true) || t.contains("<mundo", ignoreCase = true)) finalizarCriacao()
        }
    }

    private val SISTEMA_FICHA = """
        Você recebe a conversa em que o usuário criou um personagem de roleplay. Escreva a ficha
        final do personagem com tudo que foi combinado, completando com bom senso o que faltar.
        Responda SOMENTE com a ficha, neste formato exato, sem nada antes nem depois:
        <personagem>
        NOME: (só o nome)
        PERSONA:
        (em segunda pessoa e em detalhes, "Você é…": identidade, aparência, personalidade, jeito
        de falar com exemplos, rotina e vida fora da cena, história, cenário e como trata o usuário)
        SAUDAÇÃO:
        (a primeira fala do personagem abrindo a cena, em primeira pessoa, com ações curtas entre
        *asteriscos* e falas entre aspas, sem narrador)
        </personagem>
        Escreva em português do Brasil.
    """.trimIndent()

    /**
     * Gera a ficha numa chamada à parte (sem streaming), com o modelo da memória se houver —
     * modelos de roleplay costumam errar formato; esse caminho é o que garante a ficha.
     */
    fun finalizarCriacao() {
        if (_criacaoGerando.value != null || _criacao.value.isEmpty()) return
        val chave = PrefsRepository.roleplayChave()
        val principal = PrefsRepository.roleplayModelo.value
        if (chave.isBlank() || principal.isBlank()) {
            _erro.value = "Cola a chave do OpenRouter e o modelo em Configurar."
            return
        }
        val modelos = listOf(PrefsRepository.roleplayModeloMemoria.value, principal)
            .filter { it.isNotBlank() }.distinct()
        val conversa = _criacao.value.joinToString("\n\n") { f ->
            (if (f.doUsuario) "Usuário: " else "Assistente: ") + semFicha(f.texto).ifBlank { f.texto }
        }
        _erro.value = null
        if (_criandoMundo.value) {
            finalizarMundo(chave, modelos, conversa)
            return
        }
        _criacaoGerando.value = "<personagem>"
        jobCriacao = scope.launch {
            var ficha: Rascunho? = null
            var falha: String? = null
            for (m in modelos) {
                val r = runCatching {
                    OpenRouterClient.chatComChave(
                        chave,
                        m,
                        listOfNotNull(ChatMessage("system", SISTEMA_FICHA), contextoCriacao(), ChatMessage("user", conversa)),
                        temperatura = 0.4,
                        extras = mapOf("max_tokens" to 2500, "reasoning" to semRaciocinio()),
                    )
                }
                r.exceptionOrNull()?.let { falha = it.message }
                ficha = r.getOrNull()?.let { extrairRascunho(it) }
                if (ficha != null) break
            }
            _criacaoGerando.value = null
            val f = ficha
            if (f != null) {
                _criacao.update { it + Fala(novaId(), false, "Pronto, aqui está a ficha.\n\n" + fichaEmTexto(f)) }
            } else {
                _erro.value = "Não consegui montar a ficha" + (falha?.let { ": ${erroAmigavel(it)}" } ?: ".") +
                    " Tenta de novo ou põe outro modelo em «Modelo da memória»."
            }
        }
    }

    private fun finalizarMundo(chave: String, modelos: List<String>, conversa: String) {
        _criacaoGerando.value = "<mundo>"
        jobCriacao = scope.launch {
            var texto: String? = null
            var falha: String? = null
            for (m in modelos) {
                val r = runCatching {
                    OpenRouterClient.chatComChave(
                        chave,
                        m,
                        listOfNotNull(ChatMessage("system", SISTEMA_FICHA_MUNDO), contextoCriacao(), ChatMessage("user", conversa)),
                        temperatura = 0.4,
                        extras = mapOf("max_tokens" to 3500, "reasoning" to semRaciocinio()),
                    )
                }
                r.exceptionOrNull()?.let { falha = it.message }
                texto = r.getOrNull()?.takeIf { extrairRascunhoMundo(it) != null }
                if (texto != null) break
            }
            _criacaoGerando.value = null
            val t = texto
            if (t != null) {
                val bloco = Regex("<mundo>[\\s\\S]*?(</mundo>|$)", RegexOption.IGNORE_CASE).find(t)?.value ?: t
                _criacao.update { it + Fala(novaId(), false, "Pronto, aqui está o mundo.\n\n" + bloco) }
            } else {
                _erro.value = "Não consegui montar a ficha do mundo" + (falha?.let { ": ${erroAmigavel(it)}" } ?: ".") +
                    " Tenta de novo ou põe outro modelo em «Memória» nos ajustes."
            }
        }
    }

    private fun fichaEmTexto(r: Rascunho): String =
        "<personagem>\nNOME: ${r.nome}\nPERSONA:\n${r.persona}\nSAUDAÇÃO:\n${r.saudacao}\n</personagem>"

    fun pararCriacao() {
        jobCriacao?.cancel()
        jobCriacao = null
        fecharCriacao(_criacaoGerando.value.orEmpty())
    }

    fun limparCriacao() {
        pararCriacao()
        _criacao.value = emptyList()
        _erro.value = null
    }

    /** A última ficha que o modelo escreveu na conversa de criação, se houver. */
    fun rascunhoDaCriacao(): Rascunho? =
        _criacao.value.asReversed().firstNotNullOfOrNull { f -> if (f.doUsuario) null else extrairRascunho(f.texto) }

    internal fun extrairRascunho(texto: String): Rascunho? {
        val semCerca = texto.replace(Regex("```[a-zA-Z]*"), "")
        val tag = Regex("<personagem>([\\s\\S]*?)(</personagem>|$)", RegexOption.IGNORE_CASE).find(semCerca)
        val bloco = tag?.groupValues?.get(1) ?: semCerca
        return (porRotulos(bloco) ?: porJson(bloco))
            ?.takeIf { it.persona.isNotBlank() && (tag != null || it.nome.isNotBlank()) }
    }

    /** Formato atual: «NOME: …», «PERSONA:», «SAUDAÇÃO:» (tolera markdown e acentos faltando). */
    private fun porRotulos(bloco: String): Rascunho? {
        val partes = rotulos(bloco, mapOf("nome" to "nome", "persona" to "persona", "sauda[cçÇ][aãÃ]o" to "saudacao"))
        if (partes.isEmpty()) return null
        return Rascunho(
            nome = partes["nome"].orEmpty().lineSequence().firstOrNull().orEmpty().trim('*', '_', ' ', '"'),
            persona = partes["persona"].orEmpty(),
            saudacao = partes["saudacao"].orEmpty(),
        )
    }

    /**
     * Lê um texto em seções «RÓTULO: conteúdo» (rótulo no começo da linha, com ou sem markdown).
     * [chaves] = padrão do rótulo (regex sem grupos) → nome da seção.
     */
    internal fun rotulos(bloco: String, chaves: Map<String, String>): Map<String, String> {
        val rotulo = Regex(
            "^[\\s>*#_-]*(" + chaves.keys.joinToString("|") + ")[*_\\s]*:[*_]*[ \\t]*",
            setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
        )
        val achados = rotulo.findAll(bloco).toList()
        val partes = HashMap<String, String>()
        achados.forEachIndexed { i, m ->
            val fim = achados.getOrNull(i + 1)?.range?.first ?: bloco.length
            val nome = chaves.entries.firstOrNull { (padrao, _) ->
                Regex(padrao, RegexOption.IGNORE_CASE).matches(m.groupValues[1])
            }?.value ?: return@forEachIndexed
            if (nome !in partes) partes[nome] = bloco.substring(m.range.last + 1, fim).trim()
        }
        return partes
    }

    /** Formato antigo (JSON), pra fichas que já estavam na conversa. */
    private fun porJson(bloco: String): Rascunho? {
        val json = bloco.substringAfter('{', "").substringBeforeLast('}', "")
        if (json.isBlank()) return null
        return runCatching {
            val o = JSONObject("{$json}")
            Rascunho(
                nome = o.optString("nome").trim(),
                persona = o.optString("persona").trim(),
                saudacao = o.optString("saudacao").trim(),
            )
        }.getOrNull()
    }

    /** Texto da fala sem o bloco técnico da ficha (pra mostrar na tela). */
    fun semFicha(texto: String): String =
        texto.replace(Regex("<personagem>[\\s\\S]*?(</personagem>|$)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<mundo>[\\s\\S]*?(</mundo>|$)", RegexOption.IGNORE_CASE), "").trim()

    private fun novaId(): String = UUID.randomUUID().toString()

    /**
     * Pede um texto em formato fixo, tentando primeiro o modelo da memória (segue formato melhor)
     * e depois o principal. [ler] devolve null quando a resposta não serve.
     */
    internal suspend fun <T> pedirComFormato(
        sistema: String,
        usuario: String,
        maxTokens: Int,
        ler: (String) -> T?,
    ): Result<T> {
        val chave = PrefsRepository.roleplayChave()
        val modelos = listOf(PrefsRepository.roleplayModeloMemoria.value, PrefsRepository.roleplayModelo.value)
            .filter { it.isNotBlank() }.distinct()
        if (chave.isBlank() || modelos.isEmpty()) {
            return Result.failure(IllegalStateException("Cola a chave do OpenRouter e o modelo em Configurar."))
        }
        var falha: Throwable? = null
        for (m in modelos) {
            val r = runCatching {
                OpenRouterClient.chatComChave(
                    chave,
                    m,
                    listOf(ChatMessage("system", sistema), ChatMessage("user", usuario)),
                    temperatura = 0.3,
                    extras = mapOf("max_tokens" to maxTokens, "reasoning" to semRaciocinio()),
                )
            }
            r.exceptionOrNull()?.let { falha = it }
            r.getOrNull()?.let(ler)?.let { return Result.success(it) }
        }
        return Result.failure(falha ?: IllegalStateException("O modelo não devolveu no formato certo. Tenta de novo."))
    }

    /** Ajuste pontual na ficha: muda só o que foi pedido e mantém o resto. */
    suspend fun ajustarFicha(atual: Rascunho, pedido: String): Result<Rascunho> {
        val sistema = """
            Você edita a ficha de um personagem de roleplay. Faça SOMENTE as mudanças pedidas pelo
            usuário (mudar, acrescentar ou remover trechos) e mantenha todo o resto exatamente como
            está, palavra por palavra. Não resuma nem reescreva o que não foi pedido.
            Responda SOMENTE com a ficha completa, neste formato, sem nada antes nem depois:
            <personagem>
            NOME: (só o nome)
            PERSONA:
            (texto)
            SAUDAÇÃO:
            (texto)
            </personagem>
            Escreva em português do Brasil.
        """.trimIndent()
        val usuario = "FICHA ATUAL\n" + fichaEmTexto(atual) + "\n\nO QUE MUDAR\n" + pedido.trim()
        return pedirComFormato(sistema, usuario, 3000) { r ->
            extrairRascunho(r)?.let { novo ->
                // Campo que voltou vazio sem ter sido pedido fica como estava.
                Rascunho(
                    nome = novo.nome.ifBlank { atual.nome },
                    persona = novo.persona.ifBlank { atual.persona },
                    saudacao = if (novo.saudacao.isBlank() && !pedido.contains("sauda", true)) atual.saudacao else novo.saudacao,
                )
            }
        }
    }

    /** Troca o texto de uma fala (edição à mão). */
    fun editarFala(cenaId: String, falaId: String, texto: String) {
        val t = texto.trim()
        if (t.isEmpty()) return
        _conversas.update { mapa ->
            mapa + (cenaId to mapa[cenaId].orEmpty().map { if (it.id == falaId) it.copy(texto = t) else it })
        }
        gravar()
    }

    /** Modelos chineses às vezes soltam ideogramas no meio do português: some com eles. */
    private val CIRILICO_PARECIDO = mapOf(
        'а' to 'a', 'е' to 'e', 'о' to 'o', 'р' to 'p', 'с' to 'c', 'у' to 'y', 'х' to 'x', 'і' to 'i',
        'А' to 'A', 'Е' to 'E', 'О' to 'O', 'Р' to 'P', 'С' to 'C', 'Х' to 'X', 'Т' to 'T', 'М' to 'M', 'Н' to 'H', 'К' to 'K', 'В' to 'B',
    )

    internal fun semOutrosAlfabetos(texto: String): String =
        texto.replace(Regex("[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}\\p{IsHangul}]+"), "")
            // Letras cirílicas que se disfarçam de latinas no meio da palavra («gemе»).
            .map { CIRILICO_PARECIDO[it] ?: it }.joinToString("")
            .replace(Regex("\\p{IsCyrillic}+"), "")

    private val INGLES = setOf(
        "though", "saying", "semester", "actually", "anyway", "whatever", "really", "gonna", "wanna",
        "because", "maybe", "yeah", "the", "you", "what", "just", "basically", "literally", "honestly",
        "seriously", "sorry", "please", "something", "nothing", "everything", "alright",
        "building", "hallway", "smile", "slowly", "those", "else", "colleague", "cable", "putting",
        "connected", "okay", "sure", "still", "about", "right", "though", "kinda", "sorta", "guess",
        "interesting", "think", "commenting", "interested", "illuminate", "load", "swing", "supports",
        "saturday", "sunday", "monday", "tuesday", "wednesday", "thursday", "friday",
        "genuine", "longer", "puts", "elevator", "however", "already", "somehow", "anymore", "almost", "enough",
    )

    /** Palavras em inglês que escaparam no texto (pra direção pedir português na próxima). */
    internal fun palavrasEmIngles(texto: String): List<String> =
        Regex("[A-Za-z']+").findAll(texto.lowercase()).map { it.value }.filter { it in INGLES }.distinct().take(6).toList()

    /**
     * Modelos «que pensam» (GLM, DeepSeek…) gastam o teto de tokens raciocinando e devolvem
     * resposta vazia. Roleplay não precisa disso: pede pra responder direto.
     */
    internal fun semRaciocinio(): JSONObject = JSONObject().put("enabled", false)

    private const val RESPOSTA_VAZIA =
        "O modelo não devolveu texto. Toca em Refazer; se continuar, troca o modelo em Configurar."
}
