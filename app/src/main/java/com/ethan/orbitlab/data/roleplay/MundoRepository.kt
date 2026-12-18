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
        /** Modo jogo: estado (lugar, hora, inventário, relações…), dado e ações sugeridas. */
        val jogo: Boolean = true,
        /** Modo justo: só vale o que está no estado/premissa; o resto se conquista jogando. */
        val justo: Boolean = false,
        /** Ficção adulta: cenas íntimas explícitas entre adultos são liberadas (o dono que liga). */
        val adulto: Boolean = false,
        /** Época do mundo («atual», «historico», «fantasia», «futuro»). Vazio = deduz pela premissa. */
        val epoca: String = "",
        /** Tem poderes/magia (mana e habilidades no jogo). */
        val poderes: Boolean = false,
    ) {
        /** A época que vale: a escolhida ou a deduzida pela premissa. */
        val epocaReal: Epoca get() = Epoca.de(epoca) ?: Epoca.deduzir(premissa + " " + titulo)

        /** Mana e habilidades no jogo: ligado no editor ou a premissa fala de poderes/magia. */
        val temPoderesNoJogo: Boolean get() = poderes || Epoca.temPoderes(premissa)

        /** Celular de verdade só no mundo atual ou no futuro (lá é comunicador). */
        val temCelular: Boolean get() = epocaReal == Epoca.ATUAL || epocaReal == Epoca.FUTURO
    }

    /** Época do mundo: muda o que existe (celular, banco, foto) e como se fala do tempo e do dinheiro. */
    enum class Epoca(val chave: String, val rotulo: String) {
        ATUAL("atual", "Atual"),
        HISTORICO("historico", "Histórico"),
        FANTASIA("fantasia", "Medieval / fantasia"),
        FUTURO("futuro", "Futuro");

        companion object {
            fun de(chave: String): Epoca? = entries.firstOrNull { it.chave == chave.trim().lowercase() }

            private val FUTURO_PISTAS = Regex(
                "(?i)\\b(nave|espacial|espaço sideral|galáxia|galaxia|planeta|colônia marciana|marte|cyberpunk|ciborgue|androide|" +
                    "implante|neon|distopia|ano (2[1-9]\\d\\d|[3-9]\\d{3})|século (xxi[i-v]|xx[v-x])|futurist\\w*|pós-apocal\\w*)\\b",
            )
            private val FANTASIA_PISTAS = Regex(
                "(?i)\\b(medieval|reino|castelo|cavaleir\\w*|feudo|espada|magia|mago|maga|feiticeir\\w*|bruxa\\w*|dragão|dragões|elfo|elfa|" +
                    "anão|anões|orc\\w*|taverna|estalagem|masmorra|guilda|rei |rainha|príncipe|princesa|vila de|aldeia|" +
                    "fantasia|feudal|samurai|xogunato|vikings?)\\b",
            )
            private val HISTORICO_PISTAS = Regex(
                "(?i)\\b(roma antiga|império romano|imperio romano|legião|legionário|gladiador\\w*|senado romano|césar|cesar|" +
                    "grécia antiga|atenas antiga|esparta|faraó|egito antigo|babilônia|mesopotâmia|era vitoriana|vitorian\\w*|" +
                    "brasil colônia|brasil império|colonial|escravid\\w*|século (x{0,2}i{1,3}|x{0,2}iv|x{0,2}vi{0,3}|x{0,2}ix|x{1,2})|" +
                    "(?:em|ano de|no ano|desde) 1[0-8]\\d\\d|anos (20|30|40) do século passado|velho oeste|faroeste|idade média|renascen\\w*|antiguidade)\\b",
            )

            /** Deduz pela premissa; na dúvida, é o mundo atual. */
            fun deduzir(texto: String): Epoca = when {
                FUTURO_PISTAS.containsMatchIn(texto) -> FUTURO
                HISTORICO_PISTAS.containsMatchIn(texto) -> HISTORICO
                FANTASIA_PISTAS.containsMatchIn(texto) -> FANTASIA
                else -> ATUAL
            }

            private val PODERES_PISTAS = Regex(
                "(?i)\\b(poderes|superpoder\\w*|mutante\\w*|magia|mago|maga|feitiç\\w*|feitic\\w*|mana|chakra|ki |telecin\\w*|" +
                    "telepat\\w*|psíquic\\w*|habilidades especiais|despertad\\w*|herói|heróis|vilão|vilões|bruxa\\w*|feiticeir\\w*)\\b",
            )

            fun temPoderes(texto: String): Boolean = PODERES_PISTAS.containsMatchIn(texto)
        }
    }

    /**
     * Estado do jogo, mantido pelo narrador num bloco `<estado>` no fim de cada narração
     * (o app esconde o bloco e mostra isto no painel). Campos vazios = sem mudança.
     */
    data class Estado(
        val local: String = "",
        val hora: String = "",
        val clima: String = "",
        val dinheiro: String = "",
        /** 0 a 100. */
        val energia: Int? = null,
        val humor: String = "",
        val inventario: List<String> = emptyList(),
        /** «Nome 0-100 descrição», ex.: «Derek 70 amigo de sempre». */
        val relacoes: List<String> = emptyList(),
        val objetivos: List<String> = emptyList(),
        /** Teste deste turno, ex.: «Persuasão — 14/20 — sucesso». Não fica de um turno pro outro. */
        val teste: String = "",
        /** Ações sugeridas pro próximo passo. Não fica de um turno pro outro. */
        val acoes: List<String> = emptyList(),
        /** Compromissos com dia/hora («terça 14:00 aula de Cálculo»). null = não veio no bloco; vazia = limpou. */
        val agenda: List<String>? = null,
        /** Mensagens que chegaram no celular neste turno («Isabella: tá onde?»). Não fica de um turno pro outro. */
        val mensagens: List<String> = emptyList(),
        /** Trabalho/renda do usuário («Garçom no Union — R$15/h — seg, qua, sex 18h-22h»). */
        val trabalho: String = "",
        /** Casa, veículo, coisas grandes. null = não veio no bloco; vazia = não tem nada. */
        val posses: List<String>? = null,
        /** Conquistas novas deste turno. Não ficam no estado (o app guarda no progresso). */
        val conquistas: List<String> = emptyList(),
        /** E-mails que chegaram neste turno: «Remetente — Assunto — texto». */
        val emails: List<String> = emptyList(),
        /** Entradas e saídas de dinheiro deste turno: «-38,00 Lanche no Union». */
        val movimentos: List<String> = emptyList(),
        /** Fotos tiradas/recebidas neste turno (descrição). */
        val fotos: List<String> = emptyList(),
        /** Quem trocou número com o usuário neste turno. */
        val contatos: List<String> = emptyList(),
        /** Mana/foco pra usar poderes, 0 a 100 (só em mundo com poderes). */
        val mana: Int? = null,
        /** Poderes/magias que o usuário sabe usar: «Nome — o que faz». null = não veio no bloco. */
        val habilidades: List<String>? = null,
        /** Custos fixos que o narrador citou («Aluguel — 1.200/mês»). null = não veio. O app cobra (Vida). */
        val custos: List<String>? = null,
        /** «8 horas» quando ele trabalhou neste turno. Não fica de um turno pro outro. */
        val expediente: String = "",
        /** Quem está na cena com o usuário agora. null = não se sabe; vazia = ninguém. */
        val presentes: List<String>? = null,
        /** Rotinas que ficaram claras neste turno: «Ana — seg a sex 08:00-17:00 Faculdade». */
        val rotinas: List<String> = emptyList(),
        /** Data da história («14 de março»), quando o narrador diz. */
        val data: String = "",
        /** «Bia — 12/03». */
        val aniversarios: List<String> = emptyList(),
        /** Deslocamento deste turno: «Ônibus — 25 min». */
        val deslocamento: String = "",
        /** O que ele comeu neste turno. */
        val comeu: String = "",
        /** Quanto dormiu neste turno («7 horas»). */
        val dormiu: String = "",
        /** Machucados novos: «Corte no braço — leve». */
        val ferimentos: List<String> = emptyList(),
        /** Compras comuns deste turno (o app cobra pela tabela): «Almoço; 2 cervejas». */
        val compras: List<String> = emptyList(),
        /** Grupos de mensagem em que ele entrou neste turno: «Nome — 23 pessoas — Marcus, Rachel». */
        val grupos: List<String> = emptyList(),
        /** Quanto tempo a cena deste turno levou («20 min»). O app anda o relógio com isso. */
        val passou: String = "",
    ) {
        val vazio: Boolean get() = local.isBlank() && hora.isBlank() && clima.isBlank() && inventario.isEmpty() && relacoes.isEmpty()

        /** Junta com o anterior: o que veio vazio mantém o que já se sabia. */
        fun sobre(antes: Estado) = Estado(
            local = local.ifBlank { antes.local },
            hora = hora.ifBlank { antes.hora },
            clima = clima.ifBlank { antes.clima },
            dinheiro = dinheiro.ifBlank { antes.dinheiro },
            energia = energia ?: antes.energia,
            mana = mana ?: antes.mana,
            habilidades = habilidades ?: antes.habilidades,
            humor = humor.ifBlank { antes.humor },
            inventario = inventario.ifEmpty { antes.inventario },
            relacoes = relacoes.ifEmpty { antes.relacoes },
            objetivos = objetivos.ifEmpty { antes.objetivos },
            teste = teste,
            acoes = acoes,
            agenda = agenda ?: antes.agenda,
            mensagens = mensagens,
            trabalho = trabalho.ifBlank { antes.trabalho },
            posses = posses ?: antes.posses,
            conquistas = conquistas,
            emails = emails,
            movimentos = movimentos,
            fotos = fotos,
            contatos = contatos,
            presentes = presentes ?: antes.presentes,
        )

        val bens: List<String> get() = posses.orEmpty()

        val compromissos: List<String> get() = agenda.orEmpty()
    }

    /** Atributos do jogador: somam no d20 e sobem com o uso. São do app, não do narrador. */
    data class Jogador(
        val atributos: Map<String, Int> = ATRIBUTOS.associate { it.first to 0 },
        /** Pontos livres pra distribuir (começa com 3). */
        val pontos: Int = 3,
        /** Acertos acumulados por atributo; a cada [XP_POR_NIVEL] o atributo sobe. */
        val xp: Map<String, Int> = emptyMap(),
    ) {
        fun valor(nome: String) = atributos[nome] ?: 0
    }

    /** O que fica da sessão: conquistas e lugares que você já conheceu. */
    data class Progresso(
        val conquistas: List<Conquista> = emptyList(),
        val lugares: List<String> = emptyList(),
    )

    data class Conquista(val titulo: String, val quando: String = "")

    /** Bateria de um aparelho do inventário, calculada pelo app com o tempo da história. */
    data class Bateria(val pct: Double, val carregando: Boolean = false, val noPowerbank: Boolean = false) {
        val inteiro: Int get() = pct.toInt().coerceIn(0, 100)
    }

    /** Baterias de um mundo + a hora da história em que foram calculadas. */
    data class Baterias(val itens: Map<String, Bateria> = emptyMap(), val hora: String = "")

    /** Uma mensagem no celular do jogo. */
    data class MsgCel(
        val deMim: Boolean,
        val texto: String,
        val hora: String = "",
        val id: String = UUID.randomUUID().toString(),
        /** Trecho da mensagem que esta responde (vazio = não é resposta). */
        val citacao: String = "",
        val citacaoDeMim: Boolean = false,
        /** Reação da outra pessoa a esta mensagem (emoji), vazio = nenhuma. */
        val reacao: String = "",
        /** Minhas mensagens: a pessoa já viu. */
        val vista: Boolean = false,
        /** Mensagem que é uma foto da galeria. */
        val fotoId: String = "",
        /** Minuto absoluto do jogo em que a mensagem chegou ou saiu (-1 = mensagem antiga, sem registro). */
        val quando: Long = -1,
    )

    /** Um e-mail no celular/notebook do personagem. */
    /**
     * O narrador às vezes manda dois e-mails na mesma linha («Ashford — Assunto — "texto"; Meridian
     * Realty — Assunto — "texto"»). Separa no «;» que vem antes de um novo «Remetente — Assunto —».
     */
    internal fun separarLinhasDeEmail(linha: String): List<String> =
        linha.split(Regex(";\\s*(?=[^;—\"“”]{2,60}?\\s—\\s[^—]{1,160}?\\s—\\s)")).map { it.trim() }.filter { it.isNotBlank() }

    private fun limparCorpo(t: String) = t.trim().trim(';').trim().trim('"', '“', '”').trim()

    /** «Remetente — Assunto (pode ter —) — "texto"» → (remetente, assunto, texto). */
    internal fun lerLinhaEmail(linha: String): Triple<String, String, String>? {
        val x = linha.split(" — ", limit = 3).map { it.trim() }
        if (x.size < 2) return null
        if (x.size == 2) return Triple(x[0], x[1], limparCorpo(x[1]))
        var assunto = x[1]
        var corpo = x[2]
        // Assunto com travessão: o texto é o que vem entre aspas no fim.
        val i = Regex("\\s—\\s[\"“]").find(corpo)?.range?.first
        if (i != null && !corpo.startsWith("\"") && !corpo.startsWith("“")) {
            assunto = assunto + " — " + corpo.substring(0, i).trim()
            corpo = corpo.substring(i).trim().removePrefix("—").trim()
        }
        return Triple(x[0], assunto, limparCorpo(corpo))
    }

    /** Conserta e-mail salvo grudado com outro (versões antigas): vira dois. */
    private fun separarEmailsGrudados(e: Email): List<Email> {
        if (e.deMim) return listOf(e)
        val partes = separarLinhasDeEmail(e.corpo)
        if (partes.size < 2) return listOf(e.copy(corpo = limparCorpo(e.corpo)))
        val primeiro = e.copy(corpo = limparCorpo(partes.first()))
        val outros = partes.drop(1).mapNotNull { linha ->
            val (de, assunto, corpo) = lerLinhaEmail(linha) ?: return@mapNotNull null
            Email(e.id + "_" + de.hashCode().toUInt(), false, de, assunto, corpo, e.hora, e.lido)
        }
        return listOf(primeiro) + outros
    }

    data class Email(
        val id: String,
        val deMim: Boolean,
        /** Quem mandou (se não é meu) ou pra quem (se é meu). */
        val contato: String,
        val assunto: String,
        val corpo: String,
        val hora: String = "",
        val lido: Boolean = true,
    )

    /** Conta do banco (ou a carteira), com saldo exato em centavos. */
    data class Conta(val nome: String, val centavos: Long)

    /** Cartão, limite, crédito ou fatura: aparece no banco, mas não é dinheiro seu. */
    fun ehLimite(nome: String): Boolean = Regex("cart[aã]o|limite|cr[eé]dito|fatura", RegexOption.IGNORE_CASE).containsMatchIn(nome)

    private val MULTIPLICADOR = Regex("\\s*\\b(bilh[õo]es|bilh[ãa]o|billions?|milh[õo]es|milh[ãa]o|millions?|mil)\\b\\s*", RegexOption.IGNORE_CASE)

    /**
     * Conserta conta de versões antigas que leram «US$ 2 bilhões» como US$ 2,00 e deixaram
     * «bilhões» no nome: tira a palavra do nome e multiplica o valor.
     */
    private fun consertarConta(c: Conta): Conta {
        val m = MULTIPLICADOR.find(c.nome) ?: return c
        val palavra = m.groupValues[1].lowercase()
        val vezes = when {
            palavra.startsWith("bilh") || palavra.startsWith("billion") -> 1_000_000_000L
            palavra.startsWith("milh") || palavra.startsWith("million") -> 1_000_000L
            else -> 1_000L
        }
        val nome = c.nome.replace(MULTIPLICADOR, " ").replace(Regex("\\s+"), " ").trim().ifBlank { "Conta" }
        val valor = if (kotlin.math.abs(c.centavos) < 1_000_00L) c.centavos * vezes else c.centavos
        return Conta(nome, valor)
    }

    /** Uma linha do extrato. Valor negativo = saída. */
    data class Movimento(val id: String, val conta: String, val centavos: Long, val descricao: String, val hora: String)

    /** Foto da galeria (descrita em texto). [deQuem] vazio = foi você que tirou. */
    data class Foto(
        val id: String,
        val descricao: String,
        val hora: String,
        val local: String,
        val deQuem: String = "",
        /** Caminho da imagem gerada no aparelho (vazio = só a descrição). */
        val arquivo: String = "",
        /** Quem aparece na foto (nomes; «Você» é o usuário). Os rostos saem das fotos de perfil. */
        val pessoas: List<String> = emptyList(),
    )

    /** Como o celular está personalizado. */
    data class Aparencia(
        val papel: Int = 0,
        val coloridos: Boolean = true,
        val esconderSaldo: Boolean = false,
        val nomeDono: String = "",
    )

    data class Celular(
        val conversas: Map<String, List<MsgCel>> = emptyMap(),
        val naoLidas: Map<String, Int> = emptyMap(),
        val emails: List<Email> = emptyList(),
        val notas: String = "",
        val contas: List<Conta> = emptyList(),
        val extrato: List<Movimento> = emptyList(),
        val fotos: List<Foto> = emptyList(),
        val aparencia: Aparencia = Aparencia(),
        /** Só quem você tem o número de verdade. */
        val contatos: List<String> = emptyList(),
        /** O que ficou estabelecido em conversas com cada pessoa (pra não contradizer depois). */
        val fatosContato: Map<String, List<String>> = emptyMap(),
        /** Foto de perfil gerada de cada pessoa (nome → arquivo). Serve de rosto de referência. */
        val retratos: Map<String, String> = emptyMap(),
    ) {
        /** Soma só o que é dinheiro: limite de cartão não é saldo. */
        val saldoTotal: Long get() = contas.filterNot { ehLimite(it.nome) }.sumOf { it.centavos }
        val totalNaoLidas: Int get() = naoLidas.values.sum() + emails.count { !it.lido }
        val emailsNaoLidos: Int get() = emails.count { !it.lido }
        val mensagensNaoLidas: Int get() = naoLidas.values.sum()
    }

    /** Nome, pra que serve. */
    val ATRIBUTOS = listOf(
        "Carisma" to "convencer, charme, conversar com gente nova",
        "Físico" to "força, corrida, aguentar o tranco",
        "Foco" to "estudar, prestar atenção, trabalho de precisão",
        "Esperteza" to "perceber coisas, improvisar, se virar",
    )
    const val XP_POR_NIVEL = 3
    const val ATRIBUTO_MAX = 5

    data class Memoria(
        val resumo: String = "",
        val local: String = "",
        val fatos: List<String> = emptyList(),
        /** «Nome — quem é e como está com você». */
        val personagens: List<String> = emptyList(),
        /** Fios soltos, planos e ganchos que o mestre quer puxar. */
        val ganchos: List<String> = emptyList(),
        val lembradas: Int = 0,
        /** Linha do tempo: um capítulo detalhado por atualização da memória. Nunca é reescrita. */
        val capitulos: List<String> = emptyList(),
    )

    data class Gerando(val mundoId: String, val texto: String)

    /** Rascunho de mundo desenvolvido pela IA a partir de uma ideia. */
    data class Rascunho(val titulo: String, val premissa: String, val voce: String, val abertura: String)

    private const val ARQUIVO = "roleplay_mundos.json"
    private const val ORCAMENTO_HISTORICO = 26_000
    /** Com a memória de busca ligada, vai menos história bruta (mais barato) e as lembranças certas. */
    private const val ORCAMENTO_COM_BUSCA = 12_000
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

    private val _estados = MutableStateFlow<Map<String, Estado>>(emptyMap())
    val estados: StateFlow<Map<String, Estado>> = _estados.asStateFlow()

    private val _jogadores = MutableStateFlow<Map<String, Jogador>>(emptyMap())
    val jogadores: StateFlow<Map<String, Jogador>> = _jogadores.asStateFlow()

    private val _celulares = MutableStateFlow<Map<String, Celular>>(emptyMap())
    val celulares: StateFlow<Map<String, Celular>> = _celulares.asStateFlow()

    private val _baterias = MutableStateFlow<Map<String, Baterias>>(emptyMap())
    val baterias: StateFlow<Map<String, Baterias>> = _baterias.asStateFlow()

    private val _progressos = MutableStateFlow<Map<String, Progresso>>(emptyMap())
    val progressos: StateFlow<Map<String, Progresso>> = _progressos.asStateFlow()

    /** Aviso rápido pra tela (ex.: «Carisma subiu para +2»). */
    private val _aviso = MutableStateFlow<String?>(null)
    val aviso: StateFlow<String?> = _aviso.asStateFlow()

    private val _lembrando = MutableStateFlow<Set<String>>(emptySet())
    val lembrando: StateFlow<Set<String>> = _lembrando.asStateFlow()

    private val _erro = MutableStateFlow<String?>(null)
    val erro: StateFlow<String?> = _erro.asStateFlow()

    // ───────────── Arquivo ─────────────

    fun carregar(context: Context) {
        if (arquivo != null) return
        val f = File(context.applicationContext.filesDir, ARQUIVO)
        arquivo = f
        Lembrancas.iniciar(context.applicationContext.filesDir)
        Vida.iniciar(context.applicationContext.filesDir)
        FichaDoTurno.iniciar(context.applicationContext.filesDir)
        MundoVivo.iniciar(context.applicationContext.filesDir)
        Corpo.iniciar(context.applicationContext.filesDir)
        Investimentos.iniciar(context.applicationContext.filesDir)
        Cidade.iniciar(context.applicationContext.filesDir)
        Lojas.iniciar(context.applicationContext.filesDir)
        carregarFichas()
        carregarPessoas()
        carregarNoticias()
        carregarMurais()
        carregarRecentes()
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
                    jogo = o.optBoolean("jogo", true),
                    justo = o.optBoolean("justo", false),
                    adulto = o.optBoolean("adulto", false),
                    epoca = o.optString("epoca"),
                    poderes = o.optBoolean("poderes", false),
                )
            }
            val ss = raiz.optJSONObject("sessoes") ?: JSONObject()
            _sessoes.value = ss.keys().asSequence().associateWith { id ->
                val arr = ss.getJSONArray(id)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    Fala(o.getString("id"), o.optBoolean("usuario"), o.optString("texto"), o.optString("falante").ifBlank { null })
                }
            }
            val es = raiz.optJSONObject("estados") ?: JSONObject()
            _estados.value = es.keys().asSequence().associateWith { id ->
                val o = es.getJSONObject(id)
                Estado(
                    local = o.optString("local"),
                    hora = o.optString("hora"),
                    clima = o.optString("clima"),
                    dinheiro = o.optString("dinheiro"),
                    energia = if (o.has("energia")) o.optInt("energia") else null,
                    humor = o.optString("humor"),
                    inventario = lista(o.optJSONArray("inventario")),
                    relacoes = lista(o.optJSONArray("relacoes")),
                    objetivos = lista(o.optJSONArray("objetivos")),
                    acoes = lista(o.optJSONArray("acoes")),
                    agenda = lista(o.optJSONArray("agenda")),
                    trabalho = o.optString("trabalho"),
                    posses = lista(o.optJSONArray("posses")),
                    mana = if (o.has("mana")) o.optInt("mana") else null,
                    habilidades = if (o.has("habilidades")) lista(o.optJSONArray("habilidades")) else null,
                    presentes = if (o.has("presentes")) lista(o.optJSONArray("presentes")) else null,
                )
            }
            val js = raiz.optJSONObject("jogadores") ?: JSONObject()
            _jogadores.value = js.keys().asSequence().associateWith { id ->
                val o = js.getJSONObject(id)
                fun mapa(x: JSONObject?) = x?.keys()?.asSequence()?.associateWith { x.optInt(it) }.orEmpty()
                Jogador(
                    atributos = ATRIBUTOS.associate { it.first to 0 } + mapa(o.optJSONObject("atributos")),
                    pontos = o.optInt("pontos", 0),
                    xp = mapa(o.optJSONObject("xp")),
                )
            }
            val bs = raiz.optJSONObject("baterias") ?: JSONObject()
            _baterias.value = bs.keys().asSequence().associateWith { id ->
                val o = bs.getJSONObject(id)
                val it = o.optJSONObject("itens") ?: JSONObject()
                Baterias(
                    itens = it.keys().asSequence().associateWith { k ->
                        val b = it.getJSONObject(k)
                        Bateria(b.optDouble("pct", 50.0), b.optBoolean("carregando"), b.optBoolean("pb"))
                    },
                    hora = o.optString("hora"),
                )
            }
            val ps = raiz.optJSONObject("progressos") ?: JSONObject()
            _progressos.value = ps.keys().asSequence().associateWith { id ->
                val o = ps.getJSONObject(id)
                val cq = o.optJSONArray("conquistas") ?: JSONArray()
                Progresso(
                    conquistas = (0 until cq.length()).map { i ->
                        val c = cq.getJSONObject(i)
                        Conquista(c.optString("titulo"), c.optString("quando"))
                    },
                    lugares = lista(o.optJSONArray("lugares")),
                )
            }
            val cs = raiz.optJSONObject("celulares") ?: JSONObject()
            _celulares.value = cs.keys().asSequence().associateWith { id ->
                val o = cs.getJSONObject(id)
                val conv = o.optJSONObject("conversas") ?: JSONObject()
                val nl = o.optJSONObject("naoLidas") ?: JSONObject()
                Celular(
                    conversas = conv.keys().asSequence().associateWith { c ->
                        val arr = conv.getJSONArray(c)
                        (0 until arr.length()).map { i ->
                            val m = arr.getJSONObject(i)
                            MsgCel(
                                m.optBoolean("eu"), m.optString("texto"), m.optString("hora"),
                                id = m.optString("id").ifBlank { novaId() },
                                citacao = m.optString("cit"),
                                citacaoDeMim = m.optBoolean("citEu"),
                                reacao = m.optString("reacao"),
                                vista = m.optBoolean("vista", true),
                                fotoId = m.optString("foto"),
                                quando = m.optLong("q", -1),
                            )
                        }
                    },
                    naoLidas = nl.keys().asSequence().associateWith { nl.optInt(it) },
                    emails = (o.optJSONArray("emails") ?: JSONArray()).let { arr ->
                        (0 until arr.length()).flatMap { i ->
                            val m = arr.getJSONObject(i)
                            separarEmailsGrudados(
                                Email(
                                    m.optString("id").ifBlank { novaId() },
                                    m.optBoolean("eu"),
                                    m.optString("contato"),
                                    m.optString("assunto"),
                                    m.optString("corpo"),
                                    m.optString("hora"),
                                    m.optBoolean("lido", true),
                                ),
                            )
                        }
                    },
                    notas = o.optString("notas"),
                    contas = (o.optJSONArray("contas") ?: JSONArray()).let { arr ->
                        (0 until arr.length()).map { i -> arr.getJSONObject(i).let { consertarConta(Conta(it.optString("nome"), it.optLong("centavos"))) } }
                            .fold(emptyList<Conta>()) { acc, conta ->
                                // Limpa contas duplicadas por nome parecido (bug de versões anteriores).
                                if (acc.any { mesmaConta(it.nome, conta.nome) || (conta.centavos != 0L && it.centavos == conta.centavos) }) acc else acc + conta
                            }
                    },
                    extrato = (o.optJSONArray("extrato") ?: JSONArray()).let { arr ->
                        (0 until arr.length()).map { i ->
                            arr.getJSONObject(i).let {
                                Movimento(it.optString("id").ifBlank { novaId() }, it.optString("conta"), it.optLong("centavos"), it.optString("descricao"), it.optString("hora"))
                            }
                        }
                    },
                    fotos = (o.optJSONArray("fotos") ?: JSONArray()).let { arr ->
                        (0 until arr.length()).map { i ->
                            arr.getJSONObject(i).let {
                                Foto(
                                    it.optString("id").ifBlank { novaId() }, it.optString("descricao"), it.optString("hora"),
                                    it.optString("local"), it.optString("deQuem"), it.optString("arquivo"),
                                    lista(it.optJSONArray("pessoas")),
                                )
                            }
                        }
                    },
                    aparencia = o.optJSONObject("aparencia")?.let {
                        Aparencia(it.optInt("papel"), it.optBoolean("coloridos", true), it.optBoolean("esconderSaldo"), it.optString("nomeDono"))
                    } ?: Aparencia(),
                    contatos = o.optJSONArray("contatos")?.let { arr -> (0 until arr.length()).map { arr.getString(it) } }
                        ?: conv.keys().asSequence().toList(),
                    retratos = (o.optJSONObject("retratos") ?: JSONObject()).let { r -> r.keys().asSequence().associateWith { r.optString(it) } },
                    fatosContato = (o.optJSONObject("fatosContato") ?: JSONObject()).let { fc ->
                        fc.keys().asSequence().associateWith { n ->
                            val arr = fc.getJSONArray(n)
                            (0 until arr.length()).map { arr.getString(it) }
                        }
                    },
                ).limparContatos()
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
                    capitulos = lista(o.optJSONArray("capitulos")),
                )
            }
            _celulares.value.keys.forEach { runCatching { repararContatosQuebrados(it) }; runCatching { migrarConversasDeGrupo(it) } }
        }
    }

    private fun lista(arr: JSONArray?): List<String> =
        if (arr == null) emptyList() else (0 until arr.length()).map { arr.optString(it).trim() }.filter { it.isNotBlank() }

    private fun gravar() {
        val f = arquivo ?: return
        val ms = _mundos.value
        val ss = _sessoes.value
        val mem = _memorias.value
        val es = _estados.value
        val js = _jogadores.value
        val cs = _celulares.value
        val ps = _progressos.value
        val bs = _baterias.value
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
                                .put("elenco", JSONArray(it.elenco))
                                .put("jogo", it.jogo)
                                .put("justo", it.justo).put("adulto", it.adulto)
                                .put("epoca", it.epoca).put("poderes", it.poderes),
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
                                    put(JSONObject().put("id", it.id).put("usuario", it.doUsuario).put("texto", it.texto).apply { it.falanteId?.let { f -> put("falante", f) } })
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
                                .put("lembradas", m.lembradas)
                                .put("capitulos", JSONArray(m.capitulos)),
                        )
                    }
                },
            )
            raiz.put(
                "estados",
                JSONObject().apply {
                    es.forEach { (id, e) ->
                        val o = JSONObject()
                            .put("local", e.local)
                            .put("hora", e.hora)
                            .put("clima", e.clima)
                            .put("dinheiro", e.dinheiro)
                            .put("humor", e.humor)
                            .put("inventario", JSONArray(e.inventario))
                            .put("relacoes", JSONArray(e.relacoes))
                            .put("objetivos", JSONArray(e.objetivos))
                            .put("acoes", JSONArray(e.acoes))
                            .put("agenda", JSONArray(e.compromissos))
                            .put("trabalho", e.trabalho)
                            .put("posses", JSONArray(e.bens))
                        e.energia?.let { o.put("energia", it) }
                        e.mana?.let { o.put("mana", it) }
                        e.habilidades?.let { o.put("habilidades", JSONArray(it)) }
                        e.presentes?.let { o.put("presentes", JSONArray(it)) }
                        put(id, o)
                    }
                },
            )
            raiz.put(
                "jogadores",
                JSONObject().apply {
                    js.forEach { (id, j) ->
                        put(
                            id,
                            JSONObject()
                                .put("atributos", JSONObject(j.atributos as Map<*, *>))
                                .put("pontos", j.pontos)
                                .put("xp", JSONObject(j.xp as Map<*, *>)),
                        )
                    }
                },
            )
            raiz.put(
                "baterias",
                JSONObject().apply {
                    bs.forEach { (id, b) ->
                        val itens = JSONObject()
                        b.itens.forEach { (k, v) -> itens.put(k, JSONObject().put("pct", v.pct).put("carregando", v.carregando).put("pb", v.noPowerbank)) }
                        put(id, JSONObject().put("itens", itens).put("hora", b.hora))
                    }
                },
            )
            raiz.put(
                "progressos",
                JSONObject().apply {
                    ps.forEach { (id, p) ->
                        put(
                            id,
                            JSONObject()
                                .put(
                                    "conquistas",
                                    JSONArray().apply { p.conquistas.forEach { put(JSONObject().put("titulo", it.titulo).put("quando", it.quando)) } },
                                )
                                .put("lugares", JSONArray(p.lugares)),
                        )
                    }
                },
            )
            raiz.put(
                "celulares",
                JSONObject().apply {
                    cs.forEach { (id, c) ->
                        val conv = JSONObject()
                        c.conversas.forEach { (nome, msgs) ->
                            conv.put(
                                nome,
                                JSONArray().apply {
                                    msgs.takeLast(120).forEach {
                                        put(
                                            JSONObject().put("eu", it.deMim).put("texto", it.texto).put("hora", it.hora)
                                                .put("id", it.id).put("cit", it.citacao).put("citEu", it.citacaoDeMim)
                                                .put("reacao", it.reacao).put("vista", it.vista).put("foto", it.fotoId).put("q", it.quando),
                                        )
                                    }
                                },
                            )
                        }
                        val emails = JSONArray().apply {
                            c.emails.takeLast(60).forEach {
                                put(
                                    JSONObject().put("id", it.id).put("eu", it.deMim).put("contato", it.contato)
                                        .put("assunto", it.assunto).put("corpo", it.corpo).put("hora", it.hora).put("lido", it.lido),
                                )
                            }
                        }
                        put(
                            id,
                            JSONObject().put("conversas", conv).put("naoLidas", JSONObject(c.naoLidas as Map<*, *>))
                                .put("emails", emails).put("notas", c.notas)
                                .put("contas", JSONArray().apply { c.contas.forEach { put(JSONObject().put("nome", it.nome).put("centavos", it.centavos)) } })
                                .put(
                                    "extrato",
                                    JSONArray().apply {
                                        c.extrato.takeLast(200).forEach {
                                            put(JSONObject().put("id", it.id).put("conta", it.conta).put("centavos", it.centavos).put("descricao", it.descricao).put("hora", it.hora))
                                        }
                                    },
                                )
                                .put(
                                    "fotos",
                                    JSONArray().apply {
                                        c.fotos.takeLast(150).forEach {
                                            put(
                                                JSONObject().put("id", it.id).put("descricao", it.descricao).put("hora", it.hora)
                                                    .put("local", it.local).put("deQuem", it.deQuem).put("arquivo", it.arquivo)
                                                    .put("pessoas", JSONArray(it.pessoas)),
                                            )
                                        }
                                    },
                                )
                                .put("contatos", JSONArray().apply { c.contatos.forEach { put(it) } })
                                .put("retratos", JSONObject().apply { c.retratos.forEach { (n, a) -> put(n, a) } })
                                .put(
                                    "fatosContato",
                                    JSONObject().apply {
                                        c.fatosContato.forEach { (n, l) -> put(n, JSONArray().apply { l.takeLast(20).forEach { put(it) } }) }
                                    },
                                )
                                .put(
                                    "aparencia",
                                    JSONObject().put("papel", c.aparencia.papel).put("coloridos", c.aparencia.coloridos)
                                        .put("esconderSaldo", c.aparencia.esconderSaldo).put("nomeDono", c.aparencia.nomeDono),
                                ),
                        )
                    }
                },
            )
            synchronized(this@MundoRepository) {
                val tmp = File(f.parentFile, "$ARQUIVO.tmp")
                tmp.writeText(raiz.toString())
                tmp.renameTo(f)
            }
            RoleplaySync.agendar(f.parentFile)
        }
    }

    /** Pasta onde o roleplay grava os arquivos (pro sync de diagnóstico). */
    fun pasta(): File? = arquivo?.parentFile

    // ───────────── Mundos ─────────────

    fun salvarMundo(
        id: String?,
        titulo: String,
        premissa: String,
        voce: String,
        abertura: String,
        elenco: List<String>,
        jogo: Boolean = true,
        justo: Boolean = false,
        adulto: Boolean = false,
        epoca: String = "",
        poderes: Boolean = false,
    ): String {
        val novoId = id ?: novaId()
        val m = Mundo(novoId, titulo.trim(), premissa.trim(), voce.trim(), abertura.trim(), elenco.distinct(), jogo, justo, adulto, epoca, poderes)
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
        Lembrancas.apagarMundo(id)
        _memorias.update { it - id }
        _estados.update { it - id }
        _jogadores.update { it - id }
        _celulares.update { it - id }
        _progressos.update { it - id }
        _baterias.update { it - id }
        _pessoas.update { it - id }
        gravarPessoas()
        _noticias.update { it - id }
        gravarNoticias()
        _murais.update { it - id }
        gravarMurais()
        _fichas.update { it - id }
        gravarFichas()
        Vida.apagar(id)
        FichaDoTurno.apagar(id)
        MundoVivo.apagar(id)
        Corpo.apagar(id)
        Investimentos.apagar(id)
        Cidade.apagar(id)
        Lojas.apagar(id)
        esquecerControles(id)
        gravar()
    }

    /** Some com a história e a memória e volta pra abertura. O mundo (premissa, elenco) fica. */
    fun recomecar(id: String) {
        if (_gerando.value?.mundoId == id) parar()
        val m = _mundos.value.firstOrNull { it.id == id } ?: return
        _sessoes.update { it + (id to if (m.abertura.isNotBlank()) listOf(Fala(novaId(), false, m.abertura)) else emptyList()) }
        _memorias.update { it - id }
        _estados.update { it - id }
        _jogadores.update { it - id }
        _celulares.update { it - id }
        _progressos.update { it - id }
        _baterias.update { it - id }
        // O que veio da história antiga não pode vazar pra nova: lembranças, capítulos e as fichas
        // das pessoas montadas a partir das cenas. A ficha fixa do mundo (premissa, elenco) fica.
        Lembrancas.apagarMundo(id)
        _pessoas.update { it - id }
        gravarPessoas()
        _noticias.update { it - id }
        gravarNoticias()
        _murais.update { it - id }
        gravarMurais()
        Vida.apagar(id)
        FichaDoTurno.apagar(id)
        MundoVivo.apagar(id)
        Corpo.apagar(id)
        Investimentos.apagar(id)
        Cidade.apagar(id)
        Lojas.apagar(id)
        esquecerControles(id)
        instantaneos.remove(id)
        gravar()
    }

    /** Zera os controles em memória de um mundo (avisos já dados, ritmo das mensagens do narrador). */
    private fun esquecerControles(id: String) {
        ultimaMsgDoNarrador.remove(id)
        synchronized(avisados) { avisados.removeAll { it.startsWith("$id|") } }
    }

    /**
     * Uma fala da história saiu (apagada ou refeita) a partir de [i]: as lembranças dela saem e,
     * se ela já tinha virado capítulo, esse capítulo sai e a memória volta a resumir dali.
     */
    private fun desfazerMemoriaDesde(mundoId: String, i: Int) {
        Lembrancas.esquecerDesde(mundoId, i)
        if (_noticias.value[mundoId].orEmpty().any { it.ordem > i }) {
            _noticias.update { m -> m + (mundoId to m[mundoId].orEmpty().filter { it.ordem <= i }) }
            gravarNoticias()
        }
        val mem = _memorias.value[mundoId] ?: return
        if (i >= mem.lembradas) return
        val tirados = Lembrancas.esquecerCapitulosDepois(mundoId, i)
        if (tirados.isEmpty()) {
            _memorias.update { m -> m + (mundoId to mem.copy(lembradas = minOf(mem.lembradas, i))) }
            return
        }
        val restantes = mem.capitulos.filterNot { c -> c.trim().take(2500) in tirados }
        // A memória volta pro fim do último capítulo que ficou (o próximo resumo cobre o resto).
        val volta = Lembrancas.de(mundoId).filter { it.tipo == "capitulo" }.maxOfOrNull { it.ordem } ?: 0
        _memorias.update { m -> m + (mundoId to mem.copy(capitulos = restantes, lembradas = minOf(volta, i))) }
    }

    fun apagarFala(mundoId: String, falaId: String) {
        desfazerEstadoDe(mundoId, falaId)
        _sessoes.value[mundoId].orEmpty().indexOfFirst { it.id == falaId }.takeIf { it >= 0 }?.let { desfazerMemoriaDesde(mundoId, it) }
        _sessoes.update { s -> s + (mundoId to s[mundoId].orEmpty().filterNot { it.id == falaId }) }
        val total = _sessoes.value[mundoId].orEmpty().size
        _memorias.update { m -> m[mundoId]?.let { m + (mundoId to it.copy(lembradas = minOf(it.lembradas, total))) } ?: m }
        gravar()
    }

    /** Tira um fio solto da memória (já fechou na história). */
    fun resolverFio(mundoId: String, fio: String) {
        val mem = _memorias.value[mundoId] ?: return
        _memorias.update { it + (mundoId to mem.copy(ganchos = mem.ganchos.filterNot { g -> g == fio })) }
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
                    capitulos = atual.capitulos,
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

    // ───────────── Atributos e celular ─────────────

    fun jogador(mundoId: String) = _jogadores.value[mundoId] ?: Jogador()

    /** Distribui (+1) ou devolve (−1) um ponto livre num atributo. */
    fun ajustarAtributo(mundoId: String, nome: String, delta: Int) {
        val j = jogador(mundoId)
        val atual = j.valor(nome)
        val novo = when {
            delta > 0 && j.pontos > 0 && atual < ATRIBUTO_MAX -> j.copy(atributos = j.atributos + (nome to atual + 1), pontos = j.pontos - 1)
            delta < 0 && atual > 0 -> j.copy(atributos = j.atributos + (nome to atual - 1), pontos = j.pontos + 1)
            else -> return
        }
        _jogadores.update { it + (mundoId to novo) }
        gravar()
    }

    fun limparAviso() {
        _aviso.value = null
    }

    private fun celular(mundoId: String) = _celulares.value[mundoId] ?: Celular()

    /**
     * Guarda a mensagem no celular. Com [naLinha], ela também entra na linha do tempo da sessão
     * (uma fala [CELULAR]), pra o narrador e as pessoas saberem que a troca aconteceu e em que
     * ordem. Fica de fora só o que já está escrito na narração (o narrador que mandou chegar).
     */
    /** «[foto: …]», «[Foto - …]», «[imagem: …]», «[selfie: …]» em qualquer lugar da mensagem. */
    private val FOTO_EM_TEXTO = Regex("\\[\\s*(?:foto|imagem|selfie|print|📷)\\s*[:\\-–—]\\s*(.+?)\\s*\\]", RegexOption.IGNORE_CASE)

    private fun registrarMsg(mundoId: String, contato: String, msgOriginal: MsgCel, naoLida: Boolean, naLinha: Boolean = true) {
        val msg = if (msgOriginal.quando >= 0) msgOriginal else msgOriginal.copy(quando = agoraAbsoluto(mundoId))
        // Foto que a pessoa mandou escrita como texto: vira foto de verdade (e imagem, se as fotos com IA estiverem ligadas).
        if (!msg.deMim && msg.fotoId.isBlank()) {
            FOTO_EM_TEXTO.find(msg.texto)?.let { m ->
                val desc = m.groupValues[1].trim().trim('"', '\'', '«', '»')
                if (desc.isNotBlank()) {
                    val resto = msg.texto.removeRange(m.range).replace(Regex("\\s+"), " ").trim()
                    if (resto.any { it.isLetterOrDigit() }) registrarMsg(mundoId, contato, msg.copy(id = novaId(), texto = resto), naoLida, naLinha)
                    val f = Foto(novaId(), desc, msg.hora, "", deQuem = contato)
                    adicionarFoto(mundoId, f)
                    registrarMsg(mundoId, contato, msg.copy(texto = "📷 Foto: $desc", fotoId = f.id), naoLida, naLinha)
                    return
                }
            }
        }
        if (naLinha) registrarNaLinha(mundoId, contato, msg)
        semMensagemDesde = 0
        // Quem te manda mensagem tem seu número e aparece no seu celular.
        if (!msg.deMim) salvarContato(mundoId, contato)
        val c = celular(mundoId)
        val chave = c.conversas.keys.firstOrNull { it.equals(contato, ignoreCase = true) } ?: contato
        val novo = c.copy(
            conversas = c.conversas + (chave to c.conversas[chave].orEmpty() + msg),
            naoLidas = if (naoLida) c.naoLidas + (chave to (c.naoLidas[chave] ?: 0) + 1) else c.naoLidas,
        )
        _celulares.update { it + (mundoId to novo) }
    }

    /** Põe a mensagem na linha do tempo; mensagens seguidas se juntam na mesma fala [CELULAR]. */
    private fun registrarNaLinha(mundoId: String, contato: String, msg: MsgCel) {
        val linha = linhaCelular(contato, msg.deMim, msg.texto, msg.hora)
        _sessoes.update { s ->
            val falas = s[mundoId].orEmpty()
            val ultima = falas.lastOrNull()
            val nova = if (ultima?.falanteId == CELULAR) {
                falas.dropLast(1) + ultima.copy(texto = ultima.texto + "\n" + linha)
            } else {
                falas + Fala(novaId(), false, linha, falanteId = CELULAR)
            }
            s + (mundoId to nova)
        }
    }

    /**
     * Nome de contato de verdade: começa com letra maiúscula, é curto e não é um pedaço de
     * observação («sem redirecionamento)», «número direto», «—»).
     */
    internal fun nomeDeContatoValido(nome: String): Boolean {
        val n = nome.trim()
        if (n.length !in 2..40 || n.none { it.isLetter() }) return false
        if (n.any { it in "()[]{}:" }) return false
        if (!n.first().isUpperCase() && !n.first().isDigit()) return false
        if (n.split(Regex("\\s+")).size > 5) return false
        // «Computação 2024/25 — Jin-Su» é grupo com autor; «O celular vibra no grupo» é frase.
        if (" — " in n || " – " in n || " › " in n || '/' in n) return false
        val minusculas = n.split(Regex("\\s+")).drop(1).count { w ->
            w.firstOrNull()?.isLowerCase() == true && w.lowercase() !in setOf("de", "da", "do", "dos", "das", "e", "van", "von", "der", "del", "la", "le", "di", "du", "no", "na")
        }
        if (minusculas >= 3) return false
        return true
    }

    /**
     * «Derek, Isabella, —, Luna» numa linha só vira quatro nomes, sem o traço. O que está entre
     * parênteses é observação («Marina (corretora, número direto)») e sai antes de separar.
     */
    internal fun separarNomesDeContato(linha: String): List<String> =
        linha.replace(Regex("\\([^)]*\\)?"), " ").replace(Regex("\\[[^]]*]?"), " ")
            .split(',', ';').map { it.trim().trim('*', '"', '-', '—', '–', ' ', '.') }
            .map { it.substringBefore(" — ").substringBefore(" - ").trim() }
            .filter { nomeDeContatoValido(it) }

    /** Conserta agendas antigas: separa nomes grudados por vírgula e tira os que não têm letra. */
    private fun Celular.limparContatos(): Celular {
        val novos = contatos.flatMap { separarNomesDeContato(it) }
            .fold(emptyList<String>()) { acc, n -> if (acc.any { it.equals(n, ignoreCase = true) }) acc else acc + n }
        val novasFotos = mutableListOf<Foto>()
        val conv = conversas.filter { (k, v) -> v.isNotEmpty() || nomeDeContatoValido(k) }
            .mapValues { (contato, msgs) ->
                msgs.map { m ->
                    val achado = if (!m.deMim && m.fotoId.isBlank()) FOTO_EM_TEXTO.matchEntire(m.texto.trim()) else null
                    val desc = achado?.groupValues?.get(1)?.trim().orEmpty()
                    if (desc.isBlank()) m else {
                        val f = Foto(novaId(), desc, m.hora, "", deQuem = contato)
                        novasFotos += f
                        m.copy(texto = "📷 Foto: $desc", fotoId = f.id)
                    }
                }
            }
        return copy(contatos = novos, conversas = conv, naoLidas = naoLidas.filterKeys { it in conv }, fotos = fotos + novasFotos)
    }

    /** Salva um número na agenda do celular (sem repetir). */
    fun salvarContato(mundoId: String, nome: String) {
        val n = nome.trim().trim('*', '"').takeIf { it.isNotBlank() && nomeDeContatoValido(it) } ?: return
        val c = celular(mundoId)
        if (c.contatos.any { it.equals(n, ignoreCase = true) || it.substringBefore(' ').equals(n, ignoreCase = true) }) return
        _celulares.update { it + (mundoId to c.copy(contatos = c.contatos + n)) }
        gravar()
    }

    fun apagarContato(mundoId: String, nome: String) {
        val c = celular(mundoId)
        _celulares.update { it + (mundoId to c.copy(contatos = c.contatos.filterNot { it.equals(nome, ignoreCase = true) })) }
        gravar()
    }

    /** Muda o nome de um contato (junta com quem já tem esse nome): conversa, fotos de perfil e fatos vão junto. */
    fun renomearContato(mundoId: String, de: String, para: String, esquecerRetrato: Boolean = false) {
        val novo = para.trim().trim('*', '"')
        if (novo.isBlank() || novo.equals(de, ignoreCase = true)) return
        val c = celular(mundoId)
        val alvo = (c.contatos + c.conversas.keys).firstOrNull { it.equals(novo, ignoreCase = true) } ?: novo
        fun <T> moverChave(m: Map<String, T>, juntar: (T, T) -> T): Map<String, T> {
            val k = m.keys.firstOrNull { it.equals(de, ignoreCase = true) } ?: return m
            val v = m.getValue(k)
            val r = m - k
            return r + (alvo to (r[alvo]?.let { juntar(it, v) } ?: v))
        }
        val novoC = c.copy(
            contatos = (c.contatos.map { if (it.equals(de, ignoreCase = true)) alvo else it } + alvo)
                .fold(emptyList<String>()) { acc, n -> if (acc.any { it.equals(n, ignoreCase = true) } || !nomeDeContatoValido(n)) acc else acc + n },
            conversas = moverChave(c.conversas) { a, b -> (a + b).sortedBy { c.conversas.values.flatten().indexOf(it) } },
            naoLidas = moverChave(c.naoLidas) { a, b -> a + b },
            fatosContato = moverChave(c.fatosContato) { a, b -> (a + b).distinct() },
            retratos = if (esquecerRetrato) c.retratos.filterKeys { !it.equals(de, ignoreCase = true) } else moverChave(c.retratos) { a, _ -> a },
            fotos = c.fotos.map { if (it.deQuem.equals(de, ignoreCase = true)) it.copy(deQuem = alvo) else it },
        )
        _celulares.update { it + (mundoId to novoC) }
        gravar()
    }

    /**
     * Agendas estragadas por versões antigas (contato salvo como «sem redirecionamento)» ou «número direto»):
     * acha na narração a linha de contatos de onde veio o pedaço e recupera o nome de verdade.
     */
    private fun repararContatosQuebrados(mundoId: String) {
        val c = celular(mundoId)
        val quebrados = c.conversas.keys.filterNot { nomeDeContatoValido(it) }
        if (quebrados.isEmpty()) return
        val textos = _sessoes.value[mundoId].orEmpty().filter { ehNarracao(it) }.asReversed().map { it.texto }
        quebrados.forEach { q ->
            val pedaco = q.trim().trimEnd(')').trim()
            if (pedaco.isBlank()) return@forEach
            val nome = textos.asSequence().flatMap { it.lineSequence() }
                .filter { it.contains(pedaco, ignoreCase = true) && it.contains('(') }
                .mapNotNull { linha ->
                    val i = linha.indexOf(pedaco, ignoreCase = true)
                    val abre = linha.lastIndexOf('(', i)
                    if (abre < 0) return@mapNotNull null
                    linha.substring(0, abre).split(',', ';', ':').lastOrNull()?.trim()?.trim('*', '"', '-', '—', '–', ' ', '.')
                        ?.takeIf { nomeDeContatoValido(it) }
                }.firstOrNull()
            if (nome != null) {
                // A foto de perfil antiga foi gerada com a descrição errada (de outra pessoa): sai.
                renomearContato(mundoId, q, nome, esquecerRetrato = true)
                salvarContato(mundoId, nome)
            }
        }
    }

    fun marcarLidas(mundoId: String, contato: String) {
        val c = celular(mundoId)
        if ((c.naoLidas[contato] ?: 0) == 0) return
        _celulares.update { it + (mundoId to c.copy(naoLidas = c.naoLidas - contato)) }
        gravar()
    }

    // ───────────── Celular: conversa direta (sem narrador) ─────────────

    private val _digitando = MutableStateFlow<Set<String>>(emptySet())
    /** «mundoId|contato» de quem está digitando uma resposta agora. */
    val digitando: StateFlow<Set<String>> = _digitando.asStateFlow()

    /** Manda mensagem pelo celular: a pessoa responde direto, como num chat de verdade. */
    fun conversarPeloCelular(mundoId: String, contato: String, texto: String, respondendo: MsgCel? = null) {
        val t = texto.trim()
        if (t.isEmpty()) return
        val msg = MsgCel(
            true, t, _estados.value[mundoId]?.hora.orEmpty(),
            citacao = respondendo?.texto?.take(160).orEmpty(),
            citacaoDeMim = respondendo?.deMim == true,
        )
        registrarMsg(mundoId, contato, msg, naoLida = false)
        gravar()
        usuarioMexeu(mundoId, contato)
        responderPeloCelular(mundoId, contato)
    }

    /** Último envio ou toque no teclado do usuário em cada conversa (mundo|contato → ms). */
    private val ultimoToqueDoUsuario = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /** O usuário mandou ou está digitando: o contato espera ele terminar antes de responder. */
    fun usuarioMexeu(mundoId: String, contato: String) {
        ultimoToqueDoUsuario["$mundoId|$contato"] = System.currentTimeMillis()
    }

    /**
     * Espera o usuário terminar de mandar (várias mensagens seguidas viram um bloco só): pelo menos
     * [PAUSA_DO_USUARIO_MS] sem enviar nem digitar, até no máximo 45 s.
     */
    private suspend fun esperarUsuarioTerminar(k: String) {
        val limite = System.currentTimeMillis() + 45_000
        while (System.currentTimeMillis() < limite) {
            val desde = System.currentTimeMillis() - (ultimoToqueDoUsuario[k] ?: 0L)
            if (desde >= PAUSA_DO_USUARIO_MS) return
            kotlinx.coroutines.delay((PAUSA_DO_USUARIO_MS - desde).coerceIn(200, 1500))
        }
    }

    private const val PAUSA_DO_USUARIO_MS = 4_500L

    private fun mexerNaConversa(mundoId: String, contato: String, f: (List<MsgCel>) -> List<MsgCel>) {
        val c = celular(mundoId)
        val chave = c.conversas.keys.firstOrNull { it.equals(contato, ignoreCase = true) } ?: return
        _celulares.update { it + (mundoId to c.copy(conversas = c.conversas + (chave to f(c.conversas[chave].orEmpty())))) }
    }

    /** Você reage a uma mensagem da pessoa (o mesmo emoji de novo tira a reação). */
    fun reagir(mundoId: String, contato: String, msgId: String, emoji: String) {
        mexerNaConversa(mundoId, contato) { l ->
            l.map { if (it.id == msgId) it.copy(reacao = if (it.reacao == emoji) "" else emoji) else it }
        }
        gravar()
    }

    /** Apaga uma mensagem só do seu celular. */
    fun apagarMensagem(mundoId: String, contato: String, msgId: String) {
        mexerNaConversa(mundoId, contato) { l -> l.filterNot { it.id == msgId } }
        gravar()
    }

    /**
     * Volta a conversa até [msgId] e pede a resposta de novo. Mensagem da pessoa: ela some (com tudo
     * depois) e a pessoa responde outra vez. Mensagem sua: fica, e some só o que veio depois.
     * O que sai da conversa sai também da linha do tempo da história.
     */
    fun refazerDaqui(mundoId: String, contato: String, msgId: String) {
        val c = celular(mundoId)
        val chave = c.conversas.keys.firstOrNull { it.equals(contato, ignoreCase = true) } ?: return
        val l = c.conversas[chave].orEmpty()
        val i = l.indexOfFirst { it.id == msgId }.takeIf { it >= 0 } ?: return
        val corte = if (l[i].deMim) i + 1 else i
        val saem = l.drop(corte)
        if (saem.isEmpty() && !l[i].deMim) return
        val k = "$mundoId|$chave"
        synchronized(respondendoAgora) { deNovo.remove(k) }
        _digitando.update { it - k }
        mexerNaConversa(mundoId, chave) { it.take(corte).map { m -> if (m.deMim) m.copy(vista = false) else m } }
        _celulares.update { m -> m[mundoId]?.let { cel -> m + (mundoId to cel.copy(naoLidas = cel.naoLidas - chave)) } ?: m }
        // Tira da linha do tempo as linhas dessas mensagens.
        val linhas = saem.map { linhaCelular(chave, it.deMim, it.texto, it.hora) }.toMutableList()
        if (linhas.isNotEmpty()) {
            _sessoes.update { s ->
                val falas = s[mundoId].orEmpty().asReversed().mapNotNull { f ->
                    if (f.falanteId != CELULAR || linhas.isEmpty()) return@mapNotNull f
                    val sobra = f.texto.lines().asReversed().filter { ln -> !linhas.remove(ln) }.asReversed()
                    if (sobra.isEmpty()) null else f.copy(texto = sobra.joinToString("\n"))
                }.asReversed()
                s + (mundoId to falas)
            }
        }
        anotarSemResposta(k, null)
        gravar()
        responderPeloCelular(mundoId, chave, deNovoAgora = true)
    }

    private fun marcarVistas(mundoId: String, contato: String) {
        mexerNaConversa(mundoId, contato) { l -> l.map { if (it.deMim && !it.vista) it.copy(vista = true) else it } }
    }

    private val CITACAO_VAZADA = Regex("(?i)^\\s*[(\\[]\\s*(respondendo|em resposta|re:|citando|replying)[^)\\]]*[)\\]]\\s*")
    private val RUBRICA = Regex("(?<!\\*)\\*(?!\\*)([^*\\n]{1,40}?)(?<!\\*)\\*(?!\\*)")

    /**
     * O que o modelo escreve na mensagem às vezes não é mensagem: o contexto da citação («(respondendo à mensagem
     * sua: …)») e rubricas de cena («*pausa*», «*ri*»). Ninguém digita isso no celular: sai.
     */
    internal fun limparTextoDeMensagem(t: String): String {
        var x = t.trim()
        repeat(2) { x = CITACAO_VAZADA.replace(x, "") }
        x = RUBRICA.replace(x, " ")
        return x.replace(Regex("[ \\t]{2,}"), " ").replace(Regex("\\s+([,.!?…])"), "$1").trim()
    }

    /** Como a mensagem aparece pro modelo: com a citação e a reação, se houver. */
    private fun msgParaModelo(m: MsgCel, fotos: List<Foto> = emptyList()): String = buildString {
        if (m.citacao.isNotBlank()) {
            append("(respondendo à mensagem ").append(if (m.citacaoDeMim == m.deMim) "própria" else "sua")
            append(": \"").append(m.citacao.take(100)).append("\") ")
        }
        val foto = m.fotoId.takeIf { it.isNotBlank() }?.let { id -> fotos.firstOrNull { it.id == id } }
        if (m.deMim && (foto != null || m.texto.startsWith("📷"))) {
            // A pessoa vê a foto: diz com clareza o que aparece nela (não é imagem quebrada).
            val o = foto?.descricao?.ifBlank { null } ?: m.texto.removePrefix("📷").removePrefix(" Foto:").trim()
            append("[O usuário te mandou uma FOTO e ela abriu normal no seu celular. Você está vendo nitidamente: ")
            append(o.ifBlank { "uma foto do lugar onde ele está" })
            foto?.local?.takeIf { it.isNotBlank() }?.let { append(" (tirada em ").append(it).append(")") }
            append(". Reaja ao que aparece nela.]")
        } else {
            append(m.texto)
        }
        if (m.reacao.isNotBlank()) {
            append(if (m.deMim) "\n[você reagiu a essa mensagem com " else "\n[o usuário reagiu a essa mensagem com ")
            append(m.reacao).append("]")
        }
    }

    // ───────────── Banco (saldo exato, em centavos) ─────────────

    /** «R$ 1.234,56», «134», «38,9», «12.90», «2 bilhões», «2B», «3,5 mil» → centavos. Null se não tiver número. */
    fun centavosDe(texto: String): Long? = centavosSemMultiplicador(texto)?.let { it * multiplicadorDe(texto) }

    /** Só o número, sem o «bilhões»/«B»/«mil» depois dele. */
    internal fun centavosSemMultiplicador(texto: String): Long? {
        val t = texto.replace(" ", "")
        val m = Regex("\\d[\\d.,]*").find(t) ?: return null
        val v = m.value.trimEnd('.', ',')
        val ultimoPonto = v.lastIndexOf('.')
        val ultimaVirgula = v.lastIndexOf(',')
        // Qual é o separador decimal? O último, se os dois aparecem; sozinho, só se tiver 1-2 dígitos depois.
        val decimal = when {
            ultimoPonto >= 0 && ultimaVirgula >= 0 -> if (ultimoPonto > ultimaVirgula) '.' else ','
            ultimaVirgula >= 0 && v.length - ultimaVirgula - 1 in 1..2 -> ','
            ultimoPonto >= 0 && v.length - ultimoPonto - 1 in 1..2 && v.count { it == '.' } == 1 -> '.'
            else -> null
        }
        val (inteiro, frac) = if (decimal == null) v.filter { it.isDigit() } to "" else {
            v.substringBeforeLast(decimal).filter { it.isDigit() } to v.substringAfterLast(decimal)
        }
        return (inteiro.toLongOrNull() ?: return null) * 100 + ((frac + "00").take(2).toLongOrNull() ?: 0)
    }

    private const val FIM_PALAVRA = "(?![\\p{L}])"

    /** O que vem logo depois do primeiro número: «bilhões», «bi», «B», «bn», «milhões», «M», «mil», «k»… */
    internal fun multiplicadorDe(texto: String): Long {
        val m = Regex("\\d[\\d.,]*").find(texto) ?: return 1
        val depois = texto.substring(m.range.last + 1).trimStart().take(14)
        val d = depois.lowercase()
        fun comeca(r: String, alvo: String = d) = Regex("^(?:$r)").containsMatchIn(alvo)
        return when {
            comeca("trilh|trillion") || comeca("(?:tri|tn)$FIM_PALAVRA") -> 1_000_000_000_000L
            comeca("bilh|billion") || comeca("(?:bi|bn|b)$FIM_PALAVRA") -> 1_000_000_000L
            comeca("milh|million") || comeca("(?:mi|mm)$FIM_PALAVRA") || comeca("M$FIM_PALAVRA", depois) -> 1_000_000L
            comeca("(?:mil|thousand|k)$FIM_PALAVRA") -> 1_000L
            else -> 1L
        }
    }

    /**
     * Conta que ficou salva só com o número (US$ 2,00 no lugar de US$ 2 bi, «2B»): procura na história
     * o valor dela com o multiplicador e conserta. Só mexe quando o número bate exatamente.
     */
    private fun repararSaldosPequenos(mundoId: String) {
        val c = celular(mundoId)
        fun suspeita(conta: Conta) = !ehLimite(conta.nome) && conta.centavos in 1 until 1_000_00
        if (c.contas.none { suspeita(it) }) return
        val falas = _sessoes.value[mundoId].orEmpty()
        val doEstado = falas.filter { ehNarracao(it) }.mapNotNull { lerEstado(it.texto)?.dinheiro }.flatMap { it.split(';') }
        // Também o que foi dito na história e no seu personagem («tenho 2B na conta secundária»).
        val mundo = _mundos.value.firstOrNull { it.id == mundoId }
        val textos = falas.filter { ehNarracao(it) || it.doUsuario }.map { semEstado(it.texto) } + listOfNotNull(mundo?.voce, mundo?.premissa)
        val ditos = textos.flatMap { it.split(Regex("\\n|;|\\.\\s")) }.filter { linha -> multiplicadorDe(linha) > 1 }
        val segmentos = (ditos + doEstado).map { it.trim() }.filter { it.isNotBlank() }
        if (segmentos.isEmpty()) return
        var mudou = false
        val contas = c.contas.map { conta ->
            if (!suspeita(conta)) return@map conta
            val achado = segmentos.asReversed().firstNotNullOfOrNull { seg ->
                val vezes = multiplicadorDe(seg)
                val base = centavosSemMultiplicador(seg)
                if (vezes > 1 && base == conta.centavos && mesmaConta(nomeDaConta(seg), conta.nome)) base * vezes else null
            }
            if (achado != null) {
                mudou = true
                conta.copy(centavos = achado)
            } else conta
        }
        if (mudou) aplicarBanco(mundoId, contas, c.extrato)
    }

    fun emReais(centavos: Long, simbolo: String = "R$"): String {
        val f = java.text.NumberFormat.getNumberInstance(java.util.Locale("pt", "BR"))
        f.minimumFractionDigits = 2
        f.maximumFractionDigits = 2
        return (if (centavos < 0) "−$simbolo " else "$simbolo ") + f.format(kotlin.math.abs(centavos) / 100.0)
    }

    /** Moeda do mundo (pela ficha fixa); R$ quando não se sabe. */
    fun moeda(mundoId: String): String {
        val mundo = _mundos.value.firstOrNull { it.id == mundoId }
        if (mundo != null && mundo.epocaReal != Epoca.ATUAL) return moedaDaEpoca(mundo)
        return _fichas.value[mundoId]?.moeda?.ifBlank { null } ?: "R$"
    }

    // ───────────── Pessoas: um dossiê vivo de cada personagem ─────────────

    /** Tudo o que o mundo sabe de alguém. Cresce sozinho a cada cena. */
    data class Pessoa(
        val nome: String,
        val quem: String = "",
        val aparencia: String = "",
        /** Jeito de falar e de agir. */
        val jeito: String = "",
        /** Como está com o usuário agora. */
        val relacao: String = "",
        val fatos: List<String> = emptyList(),
        /** Momentos vividos (com a hora da história). */
        val momentos: List<String> = emptyList(),
        val primeiraVez: String = "",
        val ultimaVez: String = "",
        /** Laço fixo com o usuário, nos dois sentidos («mãe da Isabella; sogra do usuário, que é o genro dela»). */
        val vinculo: String = "",
    ) {
        val primeiro: String get() = nome.substringBefore(' ')
    }

    private val _pessoas = MutableStateFlow<Map<String, List<Pessoa>>>(emptyMap())
    val pessoas: StateFlow<Map<String, List<Pessoa>>> = _pessoas.asStateFlow()

    private fun arquivoPessoas(): File? = arquivo?.parentFile?.let { File(it, "roleplay_pessoas.json") }

    private fun carregarPessoas() {
        val f = arquivoPessoas() ?: return
        if (!f.exists()) return
        runCatching {
            val o = JSONObject(f.readText())
            _pessoas.value = o.keys().asSequence().associateWith { k ->
                val arr = o.getJSONArray(k)
                (0 until arr.length()).map { i ->
                    val x = arr.getJSONObject(i)
                    Pessoa(
                        x.optString("nome"), x.optString("quem"), x.optString("aparencia"), x.optString("jeito"),
                        x.optString("relacao"), lista(x.optJSONArray("fatos")), lista(x.optJSONArray("momentos")),
                        x.optString("primeiraVez"), x.optString("ultimaVez"), x.optString("vinculo"),
                    )
                }
            }
        }
    }

    private fun gravarPessoas() {
        val f = arquivoPessoas() ?: return
        val o = JSONObject()
        _pessoas.value.forEach { (k, l) ->
            o.put(
                k,
                JSONArray().apply {
                    l.forEach { p ->
                        put(
                            JSONObject().put("nome", p.nome).put("quem", p.quem).put("aparencia", p.aparencia)
                                .put("jeito", p.jeito).put("relacao", p.relacao).put("fatos", JSONArray(p.fatos))
                                .put("momentos", JSONArray(p.momentos)).put("primeiraVez", p.primeiraVez).put("ultimaVez", p.ultimaVez)
                                .put("vinculo", p.vinculo),
                        )
                    }
                },
            )
        }
        scope.launch { runCatching { f.writeText(o.toString()) } }
    }

    // ───────────── Boca a boca ─────────────

    /**
     * Um acontecimento marcante (beijo, briga, segredo, presente caro…) e quem sabe dele.
     * [sabem]: nome → como soube («estava lá», «a Isabella contou»). [vaoSaber]: quem tem um motivo
     * concreto pra ficar sabendo depois, e qual. Ninguém fica sabendo sem motivo.
     */
    data class Noticia(
        val id: String,
        val fato: String,
        val sabem: Map<String, String>,
        val vaoSaber: Map<String, String> = emptyMap(),
        /** Total de falas quando aconteceu (pra desfazer junto com a história). */
        val ordem: Int,
        /** Quantas narrações tinha quando foi registrada (o boato anda com as cenas). */
        val narracao: Int,
        /** Quem já reagiu a isso (na cena ou no celular). */
        val reagiram: List<String> = emptyList(),
    )

    private val _noticias = MutableStateFlow<Map<String, List<Noticia>>>(emptyMap())
    val noticias: StateFlow<Map<String, List<Noticia>>> = _noticias.asStateFlow()

    private fun arquivoNoticias(): File? = arquivo?.parentFile?.let { File(it, "roleplay_noticias.json") }

    private fun mapa(o: JSONObject?): Map<String, String> =
        o?.let { x -> x.keys().asSequence().associateWith { x.optString(it) } }.orEmpty()

    private fun carregarNoticias() {
        val f = arquivoNoticias() ?: return
        if (!f.exists()) return
        runCatching {
            val o = JSONObject(f.readText())
            _noticias.value = o.keys().asSequence().associateWith { k ->
                val arr = o.getJSONArray(k)
                (0 until arr.length()).map { i ->
                    val x = arr.getJSONObject(i)
                    Noticia(
                        x.optString("id"), x.optString("fato"), mapa(x.optJSONObject("sabem")), mapa(x.optJSONObject("vaoSaber")),
                        x.optInt("ordem"), x.optInt("narracao"), lista(x.optJSONArray("reagiram")),
                    )
                }
            }
        }
    }

    private fun gravarNoticias() {
        val f = arquivoNoticias() ?: return
        val o = JSONObject()
        _noticias.value.forEach { (k, l) ->
            o.put(
                k,
                JSONArray().apply {
                    l.forEach { n ->
                        put(
                            JSONObject().put("id", n.id).put("fato", n.fato).put("sabem", JSONObject(n.sabem))
                                .put("vaoSaber", JSONObject(n.vaoSaber)).put("ordem", n.ordem).put("narracao", n.narracao)
                                .put("reagiram", JSONArray(n.reagiram)),
                        )
                    }
                },
            )
        }
        scope.launch { runCatching { f.writeText(o.toString()) } }
    }

    /** Mesma pessoa, também quando chamada por título e sobrenome («Professora Lang» = Eleanor Lang). */
    private fun mesmaPessoa(a: String, b: String) = Conhecimento.mesma(a, b)

    /** O que [nome] sabe (e como), dos acontecimentos marcantes. */
    fun noticiasDe(mundoId: String, nome: String): List<Pair<Noticia, String>> =
        _noticias.value[mundoId].orEmpty().mapNotNull { n -> n.sabem.entries.firstOrNull { mesmaPessoa(it.key, nome) }?.let { n to it.value } }

    private fun ehTestemunha(como: String) = como.isBlank() || como.contains("estava lá", ignoreCase = true)

    /** Notícias que [nome] ficou sabendo (sem estar lá) e ainda não comentou. */
    private fun novidadesPara(mundoId: String, nome: String): List<Pair<Noticia, String>> =
        noticiasDe(mundoId, nome).filter { (n, como) -> !ehTestemunha(como) && n.reagiram.none { mesmaPessoa(it, nome) } }

    private fun marcarReagiu(mundoId: String, nome: String, ids: Collection<String>) {
        if (ids.isEmpty()) return
        _noticias.update { m ->
            m + (mundoId to m[mundoId].orEmpty().map { n -> if (n.id in ids && n.reagiram.none { mesmaPessoa(it, nome) }) n.copy(reagiram = n.reagiram + nome) else n })
        }
        gravarNoticias()
    }

    /** Guarda os marcos que a memória achou nas falas novas. */
    private fun registrarMarcos(mundoId: String, arr: JSONArray?, ordem: Int) {
        if (arr == null || arr.length() == 0) return
        val nNarr = _sessoes.value[mundoId].orEmpty().count { ehNarracao(it) }
        val novas = (0 until arr.length()).mapNotNull { i ->
            val x = arr.optJSONObject(i) ?: return@mapNotNull null
            val fato = x.optString("fato").trim().takeIf { it.length > 8 } ?: return@mapNotNull null
            val la = lista(x.optJSONArray("estavam_la")).filterNot { ehVoce(it) }
            val vao = x.optJSONArray("vao_saber")?.let { v ->
                (0 until v.length()).mapNotNull { j ->
                    val y = v.optJSONObject(j) ?: return@mapNotNull null
                    val nome = y.optString("nome").trim()
                    val como = y.optString("como").trim()
                    if (nome.isBlank() || como.isBlank() || ehVoce(nome) || la.any { mesmaPessoa(it, nome) }) null else nome to como
                }.toMap()
            }.orEmpty()
            Noticia(novaId(), fato.take(300), la.associateWith { "estava lá" }, vao, ordem, nNarr)
        }.take(3)
        if (novas.isEmpty()) return
        _noticias.update { m -> m + (mundoId to (m[mundoId].orEmpty() + novas).takeLast(40)) }
        gravarNoticias()
    }

    private fun ehVoce(nome: String) = nome.trim().lowercase() in setOf("você", "voce", "eu", "usuário", "usuario", "o usuário")

    /**
     * O boato anda com as cenas: depois de umas narrações, quem tinha motivo fica sabendo. Quem
     * aparece na cena junto de alguém que sabe também pode ficar sabendo ali (já está na lista de motivos).
     * Às vezes, quem soube e não está perto puxa o assunto pelo celular.
     */
    private fun espalharNoticias(mundoId: String) {
        val todas = _noticias.value[mundoId].orEmpty()
        if (todas.none { it.vaoSaber.isNotEmpty() }) return
        val nNarr = _sessoes.value[mundoId].orEmpty().count { ehNarracao(it) }
        val souberam = mutableListOf<String>()
        val novas = todas.map { n ->
            if (n.vaoSaber.isEmpty() || nNarr - n.narracao < 4) return@map n
            // Um de cada vez, pra não chegar todo mundo sabendo junto.
            val (nome, como) = n.vaoSaber.entries.first().toPair()
            souberam += nome
            n.copy(sabem = n.sabem + (nome to como), vaoSaber = n.vaoSaber - nome, narracao = nNarr)
        }
        if (souberam.isEmpty()) return
        _noticias.update { it + (mundoId to novas) }
        gravarNoticias()
        if (!PrefsRepository.roleplayIniciativa.value) return
        val cel = celular(mundoId)
        val quem = souberam.firstOrNull { nome ->
            val contato = (cel.contatos + cel.conversas.keys).firstOrNull { mesmaPessoa(it, nome) } ?: return@firstOrNull false
            "$mundoId|$contato" !in _digitando.value && cel.conversas[contato].orEmpty().lastOrNull()?.deMim != false &&
                !pertoDeVoce(mundoId, contato)
        } ?: return
        if (random.nextInt(100) < 60) {
            val contato = (cel.contatos + cel.conversas.keys).first { mesmaPessoa(it, quem) }
            responderPeloCelular(mundoId, contato, iniciativa = true)
        }
    }

    fun pessoa(mundoId: String, nome: String): Pessoa? {
        val primeiro = nome.trim().substringBefore(' ')
        val l = _pessoas.value[mundoId].orEmpty()
        return l.firstOrNull { it.primeiro.equals(primeiro, ignoreCase = true) } ?: l.firstOrNull { Conhecimento.mesma(it.nome, nome) }
    }

    /** Junta informação nova no dossiê (cria a pessoa se for nova). */
    private fun mexerPessoa(mundoId: String, nome: String, f: (Pessoa) -> Pessoa) {
        val n = nome.trim().trim('*', '"').takeIf { it.isNotBlank() && it.length <= 50 } ?: return
        _pessoas.update { m ->
            val l = m[mundoId].orEmpty()
            val i = l.indexOfFirst { it.primeiro.equals(n.substringBefore(' '), ignoreCase = true) }
                .takeIf { it >= 0 } ?: l.indexOfFirst { Conhecimento.mesma(it.nome, n) }
            val nova = if (i >= 0) {
                val atual = l[i]
                // Nome mais completo ganha («Isabella» → «Isabella Moreau»).
                f(if (n.length > atual.nome.length && n.startsWith(atual.primeiro, ignoreCase = true)) atual.copy(nome = n) else atual)
            } else {
                f(Pessoa(n))
            }
            m + (mundoId to if (i >= 0) l.toMutableList().also { it[i] = nova } else l + nova)
        }
    }

    /** O dono corrige o laço de alguém com ele (o narrador segue isso à risca). */
    fun definirVinculo(mundoId: String, nome: String, texto: String) {
        mexerPessoa(mundoId, nome) { it.copy(vinculo = texto.trim().take(200)) }
        gravarPessoas()
    }

    /** Laços conhecidos (nome → laço), pra ficha do turno. */
    fun vinculos(mundoId: String): Map<String, String> =
        _pessoas.value[mundoId].orEmpty().filter { it.vinculo.isNotBlank() }.associate { it.nome to it.vinculo }

    /** Texto do dossiê pra pôr num prompt. [curto] = só o essencial. */
    fun dossie(p: Pessoa, curto: Boolean = false): String = buildString {
        append(p.nome)
        if (p.quem.isNotBlank()) append(" — ").append(p.quem)
        if (p.aparencia.isNotBlank() && !curto) append("\n  aparência: ").append(p.aparencia)
        if (p.jeito.isNotBlank()) append("\n  jeito: ").append(p.jeito)
        if (p.vinculo.isNotBlank()) append("\n  laço com o usuário (fixo, não inverta): ").append(p.vinculo)
        if (p.relacao.isNotBlank()) append("\n  com o usuário: ").append(p.relacao)
        val fs = if (curto) p.fatos.takeLast(5) else p.fatos.takeLast(15)
        if (fs.isNotEmpty()) append("\n  fatos: ").append(fs.joinToString("; "))
        val ms = if (curto) p.momentos.takeLast(3) else p.momentos.takeLast(10)
        if (ms.isNotEmpty()) append("\n  momentos: ").append(ms.joinToString("; "))
    }

    /**
     * Depois de cada cena, um modelo lê a narração e atualiza o dossiê de quem apareceu:
     * gente nova entra sozinha na lista; quem já existe ganha fatos, momentos e jeito.
     */
    private fun atualizarPessoas(mundoId: String, narracao: String, falaUsuario: String) {
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModeloMemoria.value.ifBlank { PrefsRepository.roleplayModelo.value }
        if (chave.isBlank() || modelo.isBlank()) return
        val cena = semEstado(narracao).take(5000)
        val conhecidas = _pessoas.value[mundoId].orEmpty()
        val citadas = conhecidas.filter { Conhecimento.cita(cena + " " + falaUsuario, it.nome) }
        val hora = _estados.value[mundoId]?.hora.orEmpty()
        // Quem estava na cena de verdade (presentes do bloco de estado + quem falou + quem estava quando o usuário falou).
        // Só essa gente ganha fatos, momento e lembrança: quem foi só CITADO não ficou sabendo de nada.
        val falasAgora = _sessoes.value[mundoId].orEmpty()
        val ordemDaCena = (falasAgora.size - 1).coerceAtLeast(0)
        val estavam: List<String>? = runCatching {
            val ouv = testemunhas(mundoId, falasAgora).second
            (ouv.getOrNull(ordemDaCena).orEmpty() + ouv.getOrNull(ordemDaCena - 1).orEmpty()).distinct()
        }.getOrNull()
        fun estava(nome: String) = estavam == null || estavam.any { mesmaPessoa(it, nome) }
        val pedido = buildString {
            append("Você mantém o dossiê dos personagens de um roleplay. Leia a cena e devolva SÓ um JSON:\n")
            append("{\"pessoas\":[{\"nome\":\"Nome Sobrenome\",\"quem\":\"\",\"aparencia\":\"\",\"jeito\":\"\",")
            append("\"vinculo\":\"\",\"relacao\":\"\",\"fatos_novos\":[],\"momento\":\"\"}],")
            append("\"lembrancas\":[{\"texto\":\"\",\"quem\":[\"Nome\"],\"importancia\":3}]}\n")
            append("lembrancas: de 1 a 5 lembranças curtas e autossuficientes do que aconteceu NESTA cena e pode importar ")
            append("depois (descobertas, segredos, combinados, objetos, conflitos, o que alguém revelou, sentimentos). Cada uma ")
            append("com nomes (nunca «ele/ela» solto), no passado, até 2 frases. quem: só quem ESTAVA NA CENA e viu ou ouviu ")
            append("(o usuário sempre sabe; não ponha ele). Quem só foi CITADO na conversa (falaram dela, mas ela não estava) NÃO ")
            append("entra em quem. importancia: 1 detalhe, 3 relevante, 5 marcante.\n")
            append("Regras: inclua só quem APARECE ou é citado nesta cena (nunca o usuário, que é «você» na narração). ")
            append("Pessoa sem nome («moça do caixa») só entra se tiver papel que vá voltar. Campos vazios = sem mudança. ")
            append("quem: quem é (idade, ocupação, de onde é), curto. jeito: como fala e age (vocabulário, humor, manias). ")
            append("vinculo: o laço FIXO com o usuário nos dois sentidos, curto e sem ambiguidade, ex.: «mãe da Isabella; sogra do usuário, ")
            append("e ele é o genro dela (namorado da filha)», «namorada do usuário», «colega de apartamento ")
            append("do usuário». Só preencha se for novo ou se a cena mudou o laço (começou namoro, terminou, casou); o usuário ")
            append("chamar alguém de «sogra» por carinho mostra quem ELA é pra ELE, nunca o contrário. ")
            append("relacao: como está com o usuário agora. fatos_novos: fatos concretos NOVOS desta cena que ESSA pessoa viveu, ")
            append("disse ou ouviu (combinados, gostos, segredos, o que disse que faria). Quem não estava na cena e só foi citado ")
            append("não ganha fatos_novos nem momento: o que disseram SOBRE ela longe dela (planos do usuário, valores, segredos) ")
            append("ela NÃO sabe, então não vai pro dossiê dela. momento: o que aconteceu com ela nesta cena, numa frase. ")
            if (estavam != null) append("\nEstavam na cena: ").append(estavam.joinToString(", ").ifBlank { "ninguém além do usuário" }).append(". ")
            append("Não contradiga o dossiê; não invente nada que a cena não mostre. Português do Brasil.")
            _fichas.value[mundoId]?.texto?.let { append("\n\nFicha fixa do mundo:\n").append(it.take(2000)) }
            if (citadas.isNotEmpty()) {
                append("\n\nDossiê atual de quem aparece:")
                citadas.forEach { append("\n").append(dossie(it, curto = true)) }
            }
            if (conhecidas.isNotEmpty()) append("\n\nOutras pessoas já conhecidas: ").append(conhecidas.joinToString(", ") { it.nome })
            if (falaUsuario.isNotBlank()) append("\n\nO que o usuário fez/disse: ").append(falaUsuario.take(800))
            append("\n\nCena:\n").append(cena)
        }
        scope.launch {
            val resposta = runCatching {
                kotlinx.coroutines.withTimeoutOrNull(60_000) {
                    OpenRouterClient.chatComChave(
                        chave, modelo, listOf(ChatMessage("user", pedido)), temperatura = 0.2,
                        extras = mapOf("max_tokens" to 1600, "reasoning" to RoleplayRepository.semRaciocinio()),
                    )
                }
            }.getOrNull().orEmpty()
            val raiz = JsonTolerante.objeto(resposta) ?: return@launch
            raiz.optJSONArray("lembrancas")?.let { ls ->
                val ordem = ordemDaCena
                Lembrancas.guardar(
                    mundoId,
                    (0 until ls.length()).mapNotNull { ls.optJSONObject(it) }.take(6).map { x ->
                        Lembrancas.nova(
                            RoleplayRepository.semOutrosAlfabetos(x.optString("texto")), lista(x.optJSONArray("quem")).filter { estava(it) },
                            hora, x.optInt("importancia", 2), ordem,
                        )
                    },
                )
            }
            val arr = raiz.optJSONArray("pessoas") ?: return@launch
            for (i in 0 until arr.length()) {
                val x = arr.optJSONObject(i) ?: continue
                val nome = RoleplayRepository.semOutrosAlfabetos(x.optString("nome")).trim()
                if (nome.isBlank() || nome.equals("você", ignoreCase = true) || nome.equals("usuário", ignoreCase = true)) continue
                fun t(k: String) = RoleplayRepository.semOutrosAlfabetos(x.optString(k)).trim()
                // Citada sem estar lá: só o que é dela (quem é, aparência, laço); nada do que ela «saberia».
                val presente = estava(nome)
                val novos = if (presente) lista(x.optJSONArray("fatos_novos")) else emptyList()
                val momento = if (presente) t("momento") else ""
                mexerPessoa(mundoId, nome) { p ->
                    p.copy(
                        quem = t("quem").ifBlank { p.quem },
                        aparencia = t("aparencia").ifBlank { p.aparencia },
                        jeito = t("jeito").ifBlank { p.jeito },
                        relacao = (if (presente) t("relacao") else "").ifBlank { p.relacao },
                        vinculo = t("vinculo").ifBlank { p.vinculo },
                        fatos = (p.fatos + novos.filter { n -> p.fatos.none { it.equals(n, ignoreCase = true) } }).takeLast(40),
                        momentos = (if (momento.isNotBlank()) p.momentos + (if (hora.isNotBlank()) "$hora — $momento" else momento) else p.momentos).takeLast(50),
                        primeiraVez = p.primeiraVez.ifBlank { hora },
                        ultimaVez = if (presente) hora.ifBlank { p.ultimaVez } else p.ultimaVez,
                    )
                }
            }
            gravarPessoas()
        }
    }

    // ───────────── Ficha fixa do mundo (quem é quem, nomes, moeda) ─────────────

    data class Ficha(val texto: String, val moeda: String, val chave: String)

    private val _fichas = MutableStateFlow<Map<String, Ficha>>(emptyMap())
    val fichas: StateFlow<Map<String, Ficha>> = _fichas.asStateFlow()
    private val gerandoFicha = mutableSetOf<String>()

    private fun arquivoFichas(): File? = arquivo?.parentFile?.let { File(it, "roleplay_fichas.json") }

    private fun carregarFichas() {
        val f = arquivoFichas() ?: return
        if (!f.exists()) return
        runCatching {
            val o = JSONObject(f.readText())
            _fichas.value = o.keys().asSequence().associateWith { k ->
                val x = o.getJSONObject(k)
                Ficha(x.optString("texto"), x.optString("moeda"), x.optString("chave"))
            }
        }
    }

    private fun gravarFichas() {
        val f = arquivoFichas() ?: return
        val o = JSONObject()
        _fichas.value.forEach { (k, v) -> o.put(k, JSONObject().put("texto", v.texto).put("moeda", v.moeda).put("chave", v.chave)) }
        scope.launch { runCatching { f.writeText(o.toString()) } }
    }

    private fun chaveFicha(m: Mundo) = (m.premissa + "|" + m.voce + "|" + m.elenco.joinToString(",")).hashCode().toString()

    /** Monta (uma vez, ou quando a premissa muda) a ficha fixa: elenco, nomes, cursos, relações, moeda, regras. */
    private fun garantirFicha(mundo: Mundo) {
        if (_fichas.value[mundo.id]?.chave == chaveFicha(mundo) || mundo.id in gerandoFicha) return
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModeloMemoria.value.ifBlank { PrefsRepository.roleplayModelo.value }
        if (chave.isBlank() || modelo.isBlank()) return
        gerandoFicha += mundo.id
        val biblioteca = RoleplayRepository.personagens.value.associateBy { it.id }
        val dono = celular(mundo.id).aparencia.nomeDono
        val pedido = buildString {
            append("Monte a FICHA FIXA deste mundo de roleplay, em português do Brasil, só com o que está escrito ")
            append("abaixo (ou consequência direta). Não invente. Formato exato, linhas curtas:\n")
            append("MOEDA: símbolo da moeda do lugar onde a história se passa (EUA = US$, Brasil = R$, Europa = €, Reino Unido = £)\n")
            append("JOGADOR: nome (se souber) — quem é — curso/ocupação e semestre/ano — onde mora\n")
            append("PESSOAS:\n- Nome Sobrenome — idade — curso/ocupação e semestre — de onde é — onde mora — relação com o jogador — como chamar (ex.: Professora Ashford)\n")
            append("LUGARES:\n- Nome — o que é\n")
            append("REGRAS:\n- fatos que nunca mudam (ex.: o sobrenome Callum é só do Derek; o jogador não tem esse sobrenome)\n")
            append("\nPremissa:\n").append(mundo.premissa.take(5000))
            append("\n\nQuem é o jogador:\n").append(mundo.voce.take(1500))
            if (dono.isNotBlank()) append("\nNome do jogador: ").append(dono)
            mundo.elenco.mapNotNull { biblioteca[it] }.forEach { p ->
                append("\n\nPersonagem ").append(p.nome).append(":\n").append(p.persona.take(1200))
            }
        }
        scope.launch {
            val resposta = runCatching {
                kotlinx.coroutines.withTimeoutOrNull(60_000) {
                    OpenRouterClient.chatComChave(
                        chave, modelo, listOf(ChatMessage("user", pedido)), temperatura = 0.1,
                        extras = mapOf("max_tokens" to 1200, "reasoning" to RoleplayRepository.semRaciocinio()),
                    )
                }
            }.getOrNull().orEmpty()
            gerandoFicha -= mundo.id
            val texto = RoleplayRepository.semOutrosAlfabetos(resposta).trim()
            if (texto.length < 40) return@launch
            val moeda = Regex("MOEDA:\\s*([^\\s\\n]+)", RegexOption.IGNORE_CASE).find(texto)?.groupValues?.get(1)
                ?.trim()?.take(4).orEmpty()
            _fichas.update { it + (mundo.id to Ficha(texto.take(3500), moeda, chaveFicha(mundo))) }
            gravarFichas()
            // Reescreve o dinheiro do estado com a moeda certa.
            val cel = celular(mundo.id)
            if (cel.contas.isNotEmpty()) {
                _estados.update { m -> m[mundo.id]?.let { m + (mundo.id to it.copy(dinheiro = textoDinheiro(cel.contas, moeda.ifBlank { "R$" }))) } ?: m }
            }
        }
    }

    private val APROXIMADO = Regex("~|aprox|uns |umas |cerca|quase|mais ou menos|por volta", RegexOption.IGNORE_CASE)
    private val CARTEIRA = Regex("carteira|dinheiro vivo|esp[eé]cie|em notas|no bolso", RegexOption.IGNORE_CASE)

    /** «R$ 134 (banco principal)» → «Banco principal». */
    private fun nomeDaConta(segmento: String): String {
        val limpo = segmento
            .replace(Regex("\\d[\\d.,]*\\s*(?:tri|tn|bn|bi|b|mi|mm|m|k)(?![\\p{L}])", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("~?\\s*R\\$\\s*[\\d.,]+|[\\d.,]+\\s*reais|\\b\\d[\\d.,]*\\b"), " ")
            .replace(MULTIPLICADOR, " ").replace(Regex("\\b(US|R|U)\\$|[$€£]"), " ")
            .replace(Regex("[()~:—–-]"), " ")
            .replace(Regex("^\\s*(na|no|em|de|da|do)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ").trim()
        return when {
            limpo.isBlank() -> "Conta principal"
            CARTEIRA.containsMatchIn(limpo) -> "Carteira"
            else -> limpo.replaceFirstChar { it.uppercase() }
        }
    }

    private fun mesmaConta(a: String, b: String): Boolean {
        // «Conta secundária ▪▪4821» = «conta secundária»: tira números, pontos e símbolos.
        fun limpo(t: String) = semAcento(t.lowercase()).replace(Regex("[^a-z ]"), " ").replace(Regex("\\s+"), " ").trim()
        val x = limpo(a)
        val y = limpo(b)
        if (x == y) return true
        val chaves = listOf(
            "carteira", "poupan", "principal", "corrente", "salario", "secund", "reserva", "invest",
            "nubank", "inter", "itau", "bradesco", "caixa", "santander",
        )
        return chaves.any { x.contains(it) && y.contains(it) }
    }

    /** Escreve o «dinheiro» do estado a partir das contas (o app é a verdade). */
    private fun textoDinheiro(contas: List<Conta>, simbolo: String = "R$") = contas.joinToString("; ") { "${emReais(it.centavos, simbolo)} (${it.nome})" }

    /**
     * O dinheiro é do app: contas com centavos e extrato. O narrador só manda «movimentos»
     * (entradas/saídas com valor exato); se ainda não houver contas, elas nascem do «dinheiro».
     */
    /** Já existe saldo de verdade (conta com dinheiro ou algum movimento)? */
    private fun saldoDefinido(c: Celular) = c.contas.isNotEmpty() && (c.contas.any { it.centavos != 0L } || c.extrato.isNotEmpty())

    private fun sincronizarDinheiro(mundoId: String, novo: Estado, e: Estado): Estado {
        val c = celular(mundoId)
        var contas = c.contas
        val extrato = c.extrato.toMutableList()
        val segmentos = e.dinheiro.split(';').map { it.trim() }.filter {
            it.isNotBlank() && Regex("\\d").containsMatchIn(it) &&
                // Cartão de crédito, limite e fatura não são saldo.
                !Regex("cart[aã]o|limite|cr[eé]dito|fatura|final \\d|••|▪▪", RegexOption.IGNORE_CASE).containsMatchIn(it)
        }
        if (!saldoDefinido(c)) {
            // Saldo ainda não existe: nasce do que a história disser, com números.
            val nascidas = segmentos.mapNotNull { seg -> centavosDe(seg)?.let { Conta(nomeDaConta(seg), it) } }
                .distinctBy { it.nome.lowercase() }
            if (nascidas.isEmpty() || nascidas.all { it.centavos == 0L }) return e
            contas = nascidas
            // «dinheiro» já é o saldo final: movimentos do mesmo turno não entram de novo.
        } else {
            val vida = Vida.de(mundoId)
            // O que o usuário já fez pelo app (Pix, transferência, aplicação): se o narrador repetir, não conta de novo.
            val doApp = c.extrato.takeLast(10).filter { MOV_DO_APP.containsMatchIn(it.descricao) }.toMutableList()
            novo.movimentos.forEach { linha ->
                val valor = centavosDe(linha) ?: return@forEach
                val t = linha.trim()
                val entrada = t.startsWith("+") || (!t.startsWith("-") && !t.startsWith("−") &&
                    Regex("receb|sal[aá]rio|ganh|entrada|dep[oó]sito|pagaram|reembolso|achei", RegexOption.IGNORE_CASE).containsMatchIn(t))
                // Salário e contas fixas são do app (Vida): o narrador não paga nem cobra de novo.
                if (entrada && (vida.emprego?.centavos ?: 0L) > 0 && SALARIO.containsMatchIn(t)) return@forEach
                if (!entrada && vida.custos.any { c -> c.nome.length >= 4 && t.contains(c.nome, ignoreCase = true) }) return@forEach
                val igual = doApp.firstOrNull { kotlin.math.abs(it.centavos) == valor && (it.centavos > 0) == entrada }
                if (igual != null) { doApp.remove(igual); return@forEach }
                // Compra que o app já cobra pela tabela de preços.
                if (!entrada && novo.compras.any { c ->
                        val chave = c.lowercase().split(' ').firstOrNull { it.length >= 4 } ?: return@any false
                        t.lowercase().contains(chave)
                    }
                ) return@forEach
                val descricao = t.trimStart('+', '-', '−', ' ').replace(Regex("^R\\$\\s*"), "")
                    .replace(Regex("^[\\d.,]+\\s*"), "").trim().trimStart('—', '-', ':', ' ')
                    .ifBlank { if (entrada) "Entrada" else "Gasto" }
                val alvo = contas.firstOrNull { conta -> descricao.contains(conta.nome, ignoreCase = true) || (CARTEIRA.containsMatchIn(descricao) && conta.nome == "Carteira") }
                    ?: if (CARTEIRA.containsMatchIn(descricao)) null else contas.firstOrNull { it.nome != "Carteira" } ?: contas.first()
                val nomeAlvo = alvo?.nome ?: "Carteira"
                if (alvo == null) contas = contas + Conta("Carteira", 0)
                val delta = if (entrada) valor else -valor
                contas = contas.map { if (it.nome == nomeAlvo) it.copy(centavos = it.centavos + delta) else it }
                extrato += Movimento(novaId(), nomeAlvo, delta, descricao.replaceFirstChar { it.uppercase() }, novo.hora.ifBlank { e.hora })
            }
            // Conta nova que o narrador citou com valor exato.
            if (novo.movimentos.isEmpty()) {
                segmentos.forEach { seg ->
                    if (APROXIMADO.containsMatchIn(seg)) return@forEach
                    val v = centavosDe(seg) ?: return@forEach
                    val nome = nomeDaConta(seg)
                    val naoCarteira = segmentos.count { !CARTEIRA.containsMatchIn(it) }
                    val existente = contas.firstOrNull { mesmaConta(it.nome, nome) }
                        ?: contas.firstOrNull { it.centavos == v && v != 0L }
                        // Só uma conta e o narrador chamou por outro nome: é a mesma.
                        ?: if (nome != "Carteira" && naoCarteira == 1) contas.singleOrNull { it.nome != "Carteira" } else null
                    if (existente == null) {
                        // Conta nova só se a história citar mais contas do que o app já tem.
                        if (segmentos.size > contas.size) contas = contas + Conta(nome, v)
                    } else if (existente.centavos != v && novo.dinheiro.isNotBlank()) {
                        // Mudou o saldo sem dizer o movimento: registra como ajuste da história.
                        extrato += Movimento(novaId(), existente.nome, v - existente.centavos, "Movimentação na história", novo.hora.ifBlank { e.hora })
                        contas = contas.map { if (it.nome == existente.nome) it.copy(centavos = v) else it }
                    }
                }
            }
        }
        _celulares.update { it + (mundoId to c.copy(contas = contas, extrato = extrato)) }
        return e.copy(dinheiro = textoDinheiro(contas, moeda(mundoId)))
    }

    private fun aplicarBanco(mundoId: String, contas: List<Conta>, extrato: List<Movimento>) {
        _celulares.update { it + (mundoId to celular(mundoId).copy(contas = contas, extrato = extrato)) }
        _estados.update { m -> m[mundoId]?.let { m + (mundoId to it.copy(dinheiro = textoDinheiro(contas, moeda(mundoId)))) } ?: m }
        gravar()
    }

    /** Pix pelo app do banco: saldo exato, extrato, e a pessoa reage no chat. Devolve o erro, se tiver. */
    fun fazerPix(mundoId: String, contato: String, valor: String, deConta: String? = null, mensagem: String = ""): String? {
        val v = centavosDe(valor)?.takeIf { it > 0 } ?: return "Valor inválido."
        val c = celular(mundoId)
        if (c.contas.isEmpty()) return "Você ainda não tem conta no banco. Defina o saldo em «Ajustar»."
        val conta = c.contas.firstOrNull { it.nome == deConta } ?: c.contas.firstOrNull { it.nome != "Carteira" } ?: c.contas.first()
        if (conta.nome == "Carteira") return "Pix sai de uma conta, não da carteira."
        if (conta.centavos < v) return "Saldo insuficiente em ${conta.nome} (${emReais(conta.centavos, moeda(mundoId))})."
        val hora = _estados.value[mundoId]?.hora.orEmpty()
        aplicarBanco(
            mundoId,
            c.contas.map { if (it.nome == conta.nome) it.copy(centavos = it.centavos - v) else it },
            c.extrato + Movimento(novaId(), conta.nome, -v, (if (moeda(mundoId) == "R$") "Pix enviado · " else "Transferência pra ") + contato, hora),
        )
        registrarMsg(mundoId, contato, MsgCel(true, "💸 " + (if (moeda(mundoId) == "R$") "Pix" else "Transferência") + " de ${emReais(v, moeda(mundoId))}" + (if (mensagem.isNotBlank()) " — $mensagem" else ""), hora), naoLida = false)
        gravar()
        responderPeloCelular(mundoId, contato)
        return null
    }

    fun transferir(mundoId: String, de: String, para: String, valor: String): String? {
        val v = centavosDe(valor)?.takeIf { it > 0 } ?: return "Valor inválido."
        if (de == para) return "Escolha contas diferentes."
        val c = celular(mundoId)
        val origem = c.contas.firstOrNull { it.nome == de } ?: return "Conta não encontrada."
        if (origem.centavos < v) return "Saldo insuficiente em ${origem.nome}."
        val hora = _estados.value[mundoId]?.hora.orEmpty()
        aplicarBanco(
            mundoId,
            c.contas.map {
                when (it.nome) {
                    de -> it.copy(centavos = it.centavos - v)
                    para -> it.copy(centavos = it.centavos + v)
                    else -> it
                }
            },
            c.extrato + Movimento(novaId(), de, -v, "Transferência pra $para", hora) + Movimento(novaId(), para, v, "Transferência de $de", hora),
        )
        return null
    }

    /** Ajuste manual (modo livre): define o saldo exato de uma conta, cria ou apaga. */
    fun ajustarConta(mundoId: String, nomeAntigo: String?, nome: String, valor: String): String? {
        if (_mundos.value.firstOrNull { it.id == mundoId }?.justo == true) return "No modo justo o saldo só muda jogando."
        val v = centavosDe(valor) ?: return "Valor inválido."
        val n = nome.trim().ifBlank { return "Dê um nome pra conta." }
        val c = celular(mundoId)
        val antes = c.contas.firstOrNull { it.nome == (nomeAntigo ?: n) }
        val contas = if (antes != null) c.contas.map { if (it.nome == antes.nome) Conta(n, v) else it } else c.contas + Conta(n, v)
        val delta = v - (antes?.centavos ?: 0)
        val extrato = if (delta != 0L) c.extrato + Movimento(novaId(), n, delta, "Ajuste de saldo", _estados.value[mundoId]?.hora.orEmpty()) else c.extrato
        aplicarBanco(mundoId, contas, extrato)
        return null
    }

    fun apagarConta(mundoId: String, nome: String) {
        if (_mundos.value.firstOrNull { it.id == mundoId }?.justo == true) return
        val c = celular(mundoId)
        aplicarBanco(mundoId, c.contas.filterNot { it.nome == nome }, c.extrato)
    }

    // ───────────── Galeria, perfil e aparência ─────────────

    /** Quem dá pra pôr numa foto: você e as pessoas que o jogo conhece (com foto de perfil primeiro). */
    fun pessoasParaFoto(mundoId: String): List<String> {
        val c = celular(mundoId)
        val nomes = (c.retratos.keys + c.contatos + c.conversas.keys + _pessoas.value[mundoId].orEmpty().map { it.nome })
            .filter { it.isNotBlank() && !it.contains('@') }
            .distinctBy { it.substringBefore(' ').lowercase() }
        return listOf(VOCE_NA_FOTO) + nomes.sortedByDescending { n -> c.retratos.keys.any { mesmaPessoa(it, n) } }
    }

    const val VOCE_NA_FOTO = "Você"

    /** Quem a descrição cita pelo nome (e «eu», «selfie», «comigo» = você). */
    fun pessoasNaDescricao(mundoId: String, descricao: String): List<String> {
        val voce = celular(mundoId).aparencia.nomeDono.substringBefore(' ')
        val achadas = pessoasParaFoto(mundoId).drop(1).filter { n ->
            Regex("\\b" + Regex.escape(n.substringBefore(' ')) + "\\b", RegexOption.IGNORE_CASE).containsMatchIn(descricao) &&
                !(voce.isNotBlank() && mesmaPessoa(n, voce))
        }
        val euTambem = Regex("\\b(eu|selfie|comigo|n[oó]s|a gente)\\b", RegexOption.IGNORE_CASE).containsMatchIn(descricao) ||
            (voce.isNotBlank() && Regex("\\b" + Regex.escape(voce) + "\\b", RegexOption.IGNORE_CASE).containsMatchIn(descricao))
        return (if (euTambem) listOf(VOCE_NA_FOTO) else emptyList()) + achadas
    }

    fun tirarFoto(mundoId: String, descricao: String, pessoas: List<String>? = null) {
        val d = descricao.trim().ifBlank { return }
        val e = _estados.value[mundoId] ?: Estado()
        val quem = (pessoas ?: pessoasNaDescricao(mundoId, d)).distinct().take(5)
        adicionarFoto(mundoId, Foto(novaId(), d, e.hora, lugarCurto(e.local), pessoas = quem))
    }

    /** Põe a foto na galeria e, se tiver modelo de imagem ligado, gera a imagem dela. */
    private fun adicionarFoto(mundoId: String, foto: Foto) {
        _celulares.update { m -> m + (mundoId to celular(mundoId).let { it.copy(fotos = it.fotos + foto) }) }
        gravar()
        gerarImagemDaFoto(mundoId, foto)
    }

    fun apagarFoto(mundoId: String, id: String) {
        celular(mundoId).fotos.firstOrNull { it.id == id }?.arquivo?.takeIf { it.isNotBlank() }?.let { runCatching { File(it).delete() } }
        _celulares.update { m -> m + (mundoId to celular(mundoId).let { it.copy(fotos = it.fotos.filterNot { f -> f.id == id }) }) }
        gravar()
    }

    // ───────────── Fotos com IA (modelo de imagem do OpenRouter, chave do dono) ─────────────

    private val _gerandoFotos = MutableStateFlow<Set<String>>(emptySet())
    /** Ids de foto (ou «retrato|Nome») sendo geradas agora. */
    val gerandoFotos: StateFlow<Set<String>> = _gerandoFotos.asStateFlow()

    private fun pastaFotos(): File? = arquivo?.parentFile?.let { File(it, "roleplay_fotos").apply { mkdirs() } }

    private fun podeGerarImagem(): Boolean =
        PrefsRepository.roleplayModeloImagem.value.isNotBlank() && PrefsRepository.roleplayChaveOpenRouter().isNotBlank() &&
            PrefsRepository.roleplayImagensRestantes() > 0

    private fun aparenciaDe(mundo: Mundo, nome: String): String {
        val primeiro = nome.substringBefore(' ')
        val p = RoleplayRepository.personagens.value.firstOrNull {
            it.id in mundo.elenco && it.nome.substringBefore(' ').equals(primeiro, ignoreCase = true)
        }
        val mem = _memorias.value[mundo.id]?.personagens.orEmpty().firstOrNull {
            primeiro.length >= 2 && Regex("(?i)(?<![\\p{L}])" + Regex.escape(primeiro) + "(?![\\p{L}])").containsMatchIn(it.substringBefore(" — "))
        }
        return listOfNotNull(p?.persona?.take(500), mem).joinToString(" ")
    }

    /** Aparência do usuário (pelo «quem é você» do mundo). */
    private fun aparenciaDoUsuario(mundo: Mundo): String = mundo.voce.take(500)

    private const val TERMO_NAO_HUMANO =
        "(?:\\bIA\\b|\\bI\\.A\\.|(?i:intelig[eê]ncia artificial|assistente virtual|\\brob[ôo]\\b|\\bandroide\\b|\\bchatbot\\b|\\bholograma\\b))"

    /**
     * Se alguém não é gente (uma IA, um robô…), diz como aparece no mundo. Só conta quando o termo
     * está colado no nome («Luna, a IA do campus», «a IA Luna»), pra não confundir quem estuda IA.
     * Null = é uma pessoa.
     */
    private fun naoHumano(mundo: Mundo, nome: String): String? {
        val primeiro = Regex.escape(nome.substringBefore(' '))
        val texto = listOf(aparenciaDe(mundo, nome), mundo.premissa, _fichas.value[mundo.id]?.texto.orEmpty()).joinToString("\n")
        val depois = Regex("(?i:\\b$primeiro\\b)[\\s,(:—–-]*(?i:que\\s+)?(?i:é|era|sendo|como)?\\s*(?i:uma|a|um|o)?\\s*$TERMO_NAO_HUMANO")
        val antes = Regex("$TERMO_NAO_HUMANO\\s*(?i:chamad[ao]|de nome)?\\s*(?i:\\b$primeiro\\b)")
        val m = depois.find(texto) ?: antes.find(texto) ?: return null
        val tipo = Regex(TERMO_NAO_HUMANO).find(m.value)?.value ?: "uma IA"
        val p = nome.substringBefore(' ')
        return "$p não é uma pessoa: é $tipo. Nunca mostre $p como um ser humano; mostre como existe no mundo " +
            "(por exemplo, a interface, o avatar ou o rosto digital numa tela de celular, computador ou painel, " +
            "ou o corpo de máquina, se for um robô)."
    }

    /** Arquivo do retrato de alguém (pra mostrar o rosto na cena e na lista), se já existe. */
    fun retrato(mundoId: String, nome: String): String? = retratoDe(mundoId, nome)

    private fun retratoDe(mundoId: String, nome: String): String? {
        val primeiro = nome.substringBefore(' ')
        return celular(mundoId).retratos.entries.firstOrNull { it.key.substringBefore(' ').equals(primeiro, ignoreCase = true) }
            ?.value?.takeIf { File(it).exists() }
    }

    private fun dataUrl(caminho: String): String? = runCatching {
        val bytes = File(caminho).readBytes()
        "data:image/png;base64," + android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
    }.getOrNull()

    private suspend fun gerarESalvar(prompt: String, proporcao: String, referencias: List<String>, nome: String): String? {
        val pasta = pastaFotos() ?: return null
        val bytes = runCatching {
            kotlinx.coroutines.withTimeoutOrNull(90_000) {
                OpenRouterClient.gerarImagem(
                    PrefsRepository.roleplayChaveOpenRouter(), PrefsRepository.roleplayModeloImagem.value, prompt, proporcao, referencias,
                )
            }
        }.getOrNull() ?: return null
        PrefsRepository.contarRoleplayImagem()
        val f = File(pasta, "$nome.img")
        return runCatching { f.writeBytes(bytes); f.absolutePath }.getOrNull()
    }

    private fun gerarImagemDaFoto(mundoId: String, foto: Foto) {
        if (!podeGerarImagem()) return
        val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return
        val e = _estados.value[mundoId] ?: Estado()
        val prompt = buildString {
            append("Foto realista tirada com a câmera de um celular: enquadramento casual, luz natural do ambiente, ")
            append("sem texto, legenda ou marca d'água. ")
            append("O que aparece: ").append(foto.descricao).append(". ")
            val lugar = foto.local.ifBlank { lugarCurto(e.local) }
            if (lugar.isNotBlank()) append("Lugar: ").append(lugar).append(". ")
            if (foto.hora.isNotBlank() || e.clima.isNotBlank()) append("Momento: ").append(listOf(foto.hora, e.clima).filter { it.isNotBlank() }.joinToString(", ")).append(". ")
            if (foto.deQuem.isNotBlank()) {
                append("Foi ").append(foto.deQuem).append(" que tirou. ")
                val ap = aparenciaDe(mundo, foto.deQuem)
                if (ap.isNotBlank()) append("Se ").append(foto.deQuem.substringBefore(' ')).append(" aparecer, é assim: ").append(ap.take(500)).append(" ")
            }
        }
        // Quem aparece: cada um com o rosto da foto de perfil (referência) e a aparência por escrito.
        val refs = mutableListOf<String>()
        val prompt2 = buildString {
            append(prompt)
            val quem = foto.pessoas.ifEmpty { listOfNotNull(foto.deQuem.takeIf { it.isNotBlank() }) }
            if (quem.isNotEmpty()) {
                append("\nQuem aparece na foto, e só essas pessoas em destaque:")
                quem.forEach { n ->
                    val voce = n == VOCE_NA_FOTO
                    val nome = if (voce) celular(mundoId).aparencia.nomeDono.ifBlank { "o dono do celular" } else n
                    append("\n- ").append(nome).append(if (voce) " (o dono do celular)" else "").append(": ")
                    val estranho = if (voce) null else naoHumano(mundo, n)
                    if (estranho != null) {
                        append(estranho)
                    } else {
                        val ap = if (voce) aparenciaDoUsuario(mundo) else aparenciaDe(mundo, n)
                        if (ap.isNotBlank()) append(ap.take(350)).append(" ")
                        val ref = retratoDe(mundoId, if (voce) celular(mundoId).aparencia.nomeDono.ifBlank { n } else n)
                            ?.takeIf { refs.size < 4 }?.let { dataUrl(it) }
                        if (ref != null) {
                            refs += ref
                            append("O rosto é o da imagem de referência ${refs.size}: mantenha exatamente o mesmo rosto, cabelo e tom de pele.")
                        }
                    }
                }
            }
        }
        _gerandoFotos.update { it + foto.id }
        scope.launch {
            val caminho = gerarESalvar(prompt2, "3:4", refs, foto.id)
            _gerandoFotos.update { it - foto.id }
            if (caminho != null) {
                _celulares.update { m ->
                    val c = m[mundoId] ?: return@update m
                    m + (mundoId to c.copy(fotos = c.fotos.map { if (it.id == foto.id) it.copy(arquivo = caminho) else it }))
                }
                gravar()
            }
        }
    }

    /** Gera de novo a imagem de uma foto que ficou só na descrição. */
    fun gerarImagemDeNovo(mundoId: String, fotoId: String) {
        celular(mundoId).fotos.firstOrNull { it.id == fotoId }?.let { gerarImagemDaFoto(mundoId, it) }
    }

    /** Foto de perfil de alguém: vira o rosto de referência das fotos que a pessoa mandar. */
    fun gerarRetrato(mundoId: String, nome: String) {
        if (!podeGerarImagem()) return
        val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return
        val k = "retrato|$nome"
        if (k in _gerandoFotos.value) return
        val dono = celular(mundoId).aparencia.nomeDono
        val ehVoce = dono.isNotBlank() && mesmaPessoa(dono, nome)
        val ap = (if (ehVoce) aparenciaDoUsuario(mundo) else aparenciaDe(mundo, nome)).ifBlank { perfil(mundoId, nome).sobre }
        val estranho = if (ehVoce) null else naoHumano(mundo, nome)
        val prompt = if (estranho != null) {
            "Imagem de perfil de $nome, sem texto. $estranho " + ap.take(500) + " Contexto do mundo: " + mundo.premissa.take(300)
        } else {
            "Foto de perfil realista, estilo selfie de rede social, rosto bem visível, luz natural, fundo simples e " +
                "desfocado, sem texto. A pessoa: $nome. " + ap.take(700) +
                " Contexto do mundo: " + mundo.premissa.take(300)
        }
        _gerandoFotos.update { it + k }
        scope.launch {
            val caminho = gerarESalvar(prompt, "1:1", emptyList(), "retrato_" + novaId())
            _gerandoFotos.update { it - k }
            if (caminho != null) {
                _celulares.update { m ->
                    val c = m[mundoId] ?: Celular()
                    c.retratos[nome]?.let { velho -> runCatching { File(velho).delete() } }
                    m + (mundoId to c.copy(retratos = c.retratos + (nome to caminho)))
                }
                gravar()
            }
        }
    }

    fun mandarFoto(mundoId: String, contato: String, foto: Foto) {
        registrarMsg(mundoId, contato, MsgCel(true, "📷 Foto: ${foto.descricao}", _estados.value[mundoId]?.hora.orEmpty(), fotoId = foto.id), naoLida = false)
        gravar()
        responderPeloCelular(mundoId, contato)
    }

    fun salvarAparencia(mundoId: String, a: Aparencia) {
        _celulares.update { m -> m + (mundoId to celular(mundoId).copy(aparencia = a)) }
        gravar()
    }

    data class Perfil(val nome: String, val sobre: String, val relacao: Int?, val comoEsta: String, val fatos: List<String>)

    /** O que o jogo sabe de uma pessoa, pra tela de perfil. */
    fun perfil(mundoId: String, nome: String): Perfil {
        val mundo = _mundos.value.firstOrNull { it.id == mundoId }
        val primeiro = nome.split(' ').first()
        // Palavra inteira: «sem» não pode achar «sem rascunho» na ficha de outra pessoa.
        val ehEla = Regex("(?i)(?<![\\p{L}])" + Regex.escape(primeiro) + "(?![\\p{L}])")
        val nomeOk = nomeDeContatoValido(nome) && primeiro.length >= 2
        val p = RoleplayRepository.personagens.value.firstOrNull {
            mundo != null && it.id in mundo.elenco && it.nome.split(' ').first().equals(primeiro, ignoreCase = true)
        }
        val mem = _memorias.value[mundoId]
        val linha = mem?.personagens.orEmpty().firstOrNull { nomeOk && ehEla.containsMatchIn(it.substringBefore(" — ")) }
        val rel = _estados.value[mundoId]?.relacoes.orEmpty().firstOrNull { nomeOk && ehEla.containsMatchIn(it) }
        val m = rel?.let { Regex("^(.+?)\\s*[:—–-]?\\s*(\\d{1,3})\\b\\s*[:—–-]?\\s*(.*)$").find(it.trim()) }
        val sobre = linha?.substringAfter(" — ", linha)?.trim()
            ?: p?.persona?.let { RoleplayRepository.primeiraFrase(it) ?: it.take(240) }.orEmpty()
        val d = if (nomeOk) pessoa(mundoId, nome) else null
        val fatos = ((d?.fatos.orEmpty().reversed()) + fatosDe(mundoId, nome) + mem?.fatos.orEmpty().filter { nomeOk && ehEla.containsMatchIn(it) })
            .distinctBy { it.lowercase() }.take(12)
        return Perfil(
            nome, d?.quem?.ifBlank { null } ?: sobre, m?.groupValues?.get(2)?.toIntOrNull(),
            d?.relacao?.ifBlank { null } ?: m?.groupValues?.get(3)?.trim().orEmpty(), fatos,
        )
    }

    fun enviarEmail(mundoId: String, para: String, assunto: String, corpo: String) {
        if (para.isBlank() || corpo.isBlank()) return
        val email = Email(novaId(), true, para.trim(), assunto.trim().ifBlank { "(sem assunto)" }, corpo.trim(), _estados.value[mundoId]?.hora.orEmpty())
        _celulares.update { m -> m + (mundoId to celular(mundoId).let { it.copy(emails = it.emails + email) }) }
        gravar()
        responderEmail(mundoId, email)
    }

    fun marcarEmailLido(mundoId: String, emailId: String) {
        val c = celular(mundoId)
        if (c.emails.none { it.id == emailId && !it.lido }) return
        _celulares.update { it + (mundoId to c.copy(emails = c.emails.map { e -> if (e.id == emailId) e.copy(lido = true) else e })) }
        gravar()
    }

    fun salvarNotas(mundoId: String, texto: String) {
        val c = celular(mundoId)
        if (c.notas == texto) return
        _celulares.update { it + (mundoId to c.copy(notas = texto)) }
        gravar()
    }

    private fun fatosDe(mundoId: String, contato: String): List<String> {
        val primeiro = contato.substringBefore(' ')
        return celular(mundoId).fatosContato.entries
            .filter { it.key.substringBefore(' ').equals(primeiro, ignoreCase = true) }
            .flatMap { it.value }
    }

    /** Guarda o que a pessoa estabeleceu na conversa ([lembrar: …]); a versão nova de algo substitui a antiga. */
    private fun lembrarFato(mundoId: String, contato: String, fato: String) {
        val f = fato.trim().trimEnd('.').take(200).ifBlank { return }
        mexerPessoa(mundoId, contato) { p -> if (p.fatos.any { it.equals(f, ignoreCase = true) }) p else p.copy(fatos = (p.fatos + f).takeLast(40)) }
        gravarPessoas()
        val c = celular(mundoId)
        val chave = c.fatosContato.keys.firstOrNull { it.equals(contato, ignoreCase = true) } ?: contato
        val antes = c.fatosContato[chave].orEmpty()
        val palavras = f.lowercase().split(' ').filter { it.length > 4 }.toSet()
        // Se o fato novo fala quase da mesma coisa que um antigo, é atualização: tira o antigo.
        val semVelho = antes.filterNot { velho ->
            velho.equals(f, ignoreCase = true) ||
                (palavras.size >= 2 && velho.lowercase().split(' ').count { it.length > 4 && it in palavras } >= (palavras.size * 0.6).toInt().coerceAtLeast(2))
        }
        _celulares.update { it + (mundoId to c.copy(fatosContato = c.fatosContato + (chave to (semVelho + f).takeLast(20)))) }
    }

    private val LEMBRAR = Regex("\\[lembrar:\\s*(.+?)\\]", RegexOption.IGNORE_CASE)
    private val COMBINADO = Regex("\\[combinado:\\s*(.+?)\\]", RegexOption.IGNORE_CASE)

    /** Quem é essa pessoa, pelo que o mundo sabe dela. */
    private fun quemE(mundo: Mundo, contato: String, sabe: Set<Long>? = null): String {
        val biblioteca = RoleplayRepository.personagens.value
        val p = biblioteca.firstOrNull { it.id in mundo.elenco && it.nome.split(' ').first().equals(contato.split(' ').first(), ignoreCase = true) }
        val mem = _memorias.value[mundo.id]?.personagens.orEmpty().firstOrNull { it.contains(contato.split(' ').first(), ignoreCase = true) }
        val rel = _estados.value[mundo.id]?.relacoes.orEmpty().firstOrNull { it.contains(contato.split(' ').first(), ignoreCase = true) }
        val doss = pessoa(mundo.id, contato)?.let { d -> if (sabe == null) d else d.copy(fatos = semValoresQueNaoSabe(d.fatos, sabe)) }
        return buildString {
            if (doss != null) append("Seu dossiê (é a verdade sobre você nesta história):\n").append(dossie(doss)).append("\n\n")
            if (p != null && p.persona.isNotBlank()) append(p.persona.take(1500))
            if (mem != null && (sabe == null || semValoresQueNaoSabe(listOf(mem), sabe).isNotEmpty())) append("\nO que se sabe: ").append(mem)
            if (rel != null) append("\nComo está com o usuário (0-100): ").append(rel)
            if (isBlank()) append("Alguém do mundo abaixo. Deduza quem é pelo contexto e seja coerente com isso.")
        }
    }

    /**
     * A pessoa está na mesma cena que o usuário agora? (Aparece na última narração ou num gesto depois dela.)
     * Aí a mensagem vira papo escondido: ela lê ali do lado e reage com o corpo também.
     */
    fun pertoDeVoce(mundoId: String, contato: String): Boolean {
        val primeiro = contato.trim().substringBefore(' ').ifBlank { return false }
        val re = Regex("\\b" + Regex.escape(primeiro) + "\\b", RegexOption.IGNORE_CASE)
        // O narrador marca quem está com o usuário: essa lista manda (nada de adivinhar pelo texto).
        _estados.value[mundoId]?.presentes?.let { lista ->
            return lista.any { it.trim().substringBefore(' ').equals(primeiro, ignoreCase = true) }
        }
        val falas = _sessoes.value[mundoId].orEmpty()
        val iUlt = falas.indexOfLast { ehNarracao(it) }
        if (iUlt < 0) return false
        // Mensagem de celular citada na narração não põe ninguém do lado.
        val ult = semEstado(falas[iUlt].texto).lines().filterNot { it.trimStart().startsWith("📱") }.joinToString("\n")
        // Saiu de cena no fim da narração? («Isabella vai embora», «se despede»)
        val fim = ult.takeLast(400)
        val saiu = re.containsMatchIn(fim) && Regex("(vai embora|foi embora|se despede|sai da sala|saiu|se afasta|desaparece)", RegexOption.IGNORE_CASE).containsMatchIn(fim)
        return !saiu && (re.containsMatchIn(ult) || falas.drop(iUlt + 1).any { it.falanteId == GESTO && re.containsMatchIn(it.texto) })
    }

    /** Nome do contato (como está no celular) a partir do primeiro nome; senão o próprio nome. */
    fun contatoPorNome(mundoId: String, primeiro: String): String {
        val c = celular(mundoId)
        return (c.conversas.keys + c.contatos).firstOrNull { it.substringBefore(' ').equals(primeiro, ignoreCase = true) } ?: primeiro
    }

    /** Marca das falas curtas de gesto (quem está na cena reagindo a uma mensagem). */
    const val GESTO = "gesto"

    /** Marca das falas que registram mensagens de celular na linha do tempo da sessão. */
    const val CELULAR = "celular"

    /** Narração de verdade: não é fala sua, nem gesto, nem registro de mensagem de celular. */
    fun ehNarracao(f: Fala): Boolean = !f.doUsuario && f.falanteId != GESTO && f.falanteId != CELULAR

    /** Uma linha da fala [CELULAR]: «📱 [hora] Você → Isabella: texto». */
    internal fun linhaCelular(contato: String, deMim: Boolean, texto: String, hora: String): String =
        "📱 " + (if (hora.isNotBlank()) "[$hora] " else "") +
            (if (deMim) "Você → $contato" else "$contato → você") + ": " +
            texto.replace('\n', ' ').trim().take(400)

    private val LINHA_CELULAR = Regex("^📱\\s*(?:\\[[^\\]]*\\]\\s*)?(.+?)\\s*→\\s*(.+?):\\s*(.*)$")

    /** Lê uma linha de [linhaCelular]: (contato, foi você que mandou, texto). */
    fun lerLinhaCelular(linha: String): Triple<String, Boolean, String>? {
        val m = LINHA_CELULAR.find(linha.trim()) ?: return null
        val de = m.groupValues[1].trim()
        val minha = de.equals("Você", ignoreCase = true)
        return Triple(if (minha) m.groupValues[2].trim() else de, minha, m.groupValues[3].trim())
    }

    /** Rótulo de uma fala no texto que vai pros modelos de memória. */
    internal fun rotulo(f: Fala): String = when {
        f.doUsuario -> "[Usuário]: "
        f.falanteId == CELULAR -> "[Celular]: "
        else -> "[Narrador]: "
    }

    /**
     * O que uma pessoa do celular precisa saber da história pra responder: a última cena em que ela
     * ESTAVA (com o que o usuário disse e fez logo antes e depois) e, do fim da história, só o que ela
     * presenciou. Ser citada não é estar lá: o que o usuário falou dela pra outra pessoa, longe dela,
     * ela não sabe. Entram as falas do usuário, não só a narração. Mensagens de celular ficam de fora
     * (cada conversa é privada; a dela já vai como histórico). Devolve o texto e a primeira fala usada.
     */
    internal fun trechoParaContato(falas: List<Fala>, contato: String, orcamento: Int = 5000): Pair<String, Int> {
        val primeiro = contato.trim().substringBefore(' ')
        if (falas.isEmpty() || primeiro.isBlank()) return "" to falas.size
        val nomeRe = Regex("\\b" + Regex.escape(primeiro) + "\\b", RegexOption.IGNORE_CASE)
        val ouv = Conhecimento.ouvintes(trechos(falas), listOf(contato))
        fun estava(i: Int) = Conhecimento.presenciou(ouv.getOrNull(i).orEmpty(), contato)
        val iPresenca = falas.indices.lastOrNull { ehNarracao(falas[it]) && estava(it) } ?: -1
        val indices = sortedSetOf<Int>()
        if (iPresenca >= 0) ((iPresenca - 1)..(iPresenca + 1)).filter { it in falas.indices }.forEach { indices += it }
        ((falas.size - 4).coerceAtLeast(0) until falas.size).filter { estava(it) }.forEach { indices += it }
        fun texto(i: Int): String? {
            val f = falas[i]
            val t = when {
                f.falanteId == CELULAR -> return null
                f.doUsuario -> "[O usuário]: " + f.texto.trim().take(800)
                else -> {
                    val n = MSG_NA_NARRACAO.replace(semEstado(f.texto), "").trim()
                    if (n.length <= 1800) n else {
                        // Narração longa: o pedaço em volta dela, se ela aparece; senão o fim.
                        val k = nomeRe.find(n)?.range?.first
                        if (k == null) n.takeLast(1800) else n.substring((k - 600).coerceAtLeast(0), (k + 1200).coerceAtMost(n.length))
                    }
                }
            }
            return t.takeIf { it.isNotBlank() }
        }
        // Do mais novo pro mais velho, até o orçamento: o agora sempre entra.
        val escolhidos = ArrayList<Pair<Int, String>>()
        var total = 0
        for (i in indices.toList().asReversed()) {
            val t = texto(i) ?: continue
            if (total + t.length > orcamento && escolhidos.isNotEmpty()) break
            total += t.length
            escolhidos += i to t
        }
        escolhidos.reverse()
        if (escolhidos.isEmpty()) return "" to falas.size
        val saida = StringBuilder()
        escolhidos.forEachIndexed { k, (i, t) ->
            if (k > 0) saida.append(if (i - escolhidos[k - 1].first > 1) "\n\n[…mais tarde…]\n\n" else "\n\n")
            saida.append(t)
        }
        return saida.toString() to escolhidos.first().first
    }

    private fun contextoDoContato(mundo: Mundo, contato: String, email: Boolean, lembra: String = ""): String {
        val e = _estados.value[mundo.id] ?: Estado()
        val falasMundo = _sessoes.value[mundo.id].orEmpty()
        val narracoes = falasMundo.filter { ehNarracao(it) }
        // A última cena com ela e o fim da história, com o que o usuário disse e fez (não só o narrador).
        val (recentes, inicioRecentes) = trechoParaContato(falasMundo, contato)
        val primeiro = contato.substringBefore(' ')
        val nomeRe = Regex("\\b" + Regex.escape(primeiro) + "\\b", RegexOption.IGNORE_CASE)
        // Cenas mais antigas em que essa pessoa apareceu de verdade (as recentes já vão inteiras abaixo).
        val (trs, ouv) = testemunhas(mundo.id, falasMundo)
        val cenas = falasMundo.take(inicioRecentes).withIndex()
            .filter { (i, f) -> ehNarracao(f) && Conhecimento.presenciou(ouv.getOrNull(i).orEmpty(), contato) }.takeLast(3)
            .joinToString("\n…\n") { (_, f) ->
                val t = Conhecimento.vistoPor(Conhecimento.Trecho(Conhecimento.Tipo.NARRACAO, semEstado(f.texto)), contato)
                val i = nomeRe.find(t)?.range?.first ?: 0
                t.substring((i - 350).coerceAtLeast(0), (i + 550).coerceAtMost(t.length))
            }
        val historico = celular(mundo.id).conversas.entries.firstOrNull { it.key.equals(contato, ignoreCase = true) }?.value.orEmpty()
        val primeiraVez = historico.none { !it.deMim }
        // O que ela tem como saber de valores: o que viu, ouviu e trocou com o usuário. Fato da memória que só CITA
        // o nome dela (ex.: quanto o usuário vai doar pra ela, dito a outra pessoa) sai se tem valor que ela não ouviu.
        val sabe = Conhecimento.valoresQueSabe(trs, ouv, contato, extrasDe(mundo.id, contato))
        val fatos = fatosDe(mundo.id, contato) +
            semValoresQueNaoSabe(_memorias.value[mundo.id]?.fatos.orEmpty().filter { Conhecimento.cita(it, contato) }, sabe).take(6)
        return buildString {
            append("Você é ").append(contato).append(", ")
            append(
                when {
                    !mundo.temCelular -> "escrevendo uma carta ou bilhete pro usuário. É a época da premissa: não existe " +
                        "celular, e-mail nem foto. Escreva como se escreve à mão nessa época (saudação, o assunto, despedida), " +
                        "curto, no seu jeito, em português claro de hoje. Dinheiro na moeda da época (${moedaDaEpoca(mundo)})."
                    email -> "respondendo um e-mail do usuário."
                    else -> "trocando mensagens de celular com o usuário."
                },
            )
            append("\n\nQuem você é:\n").append(quemE(mundo, contato, sabe))
            // Mesma pessoa da história: o que a ficha fixa diz dela e como ela fala nas cenas.
            _fichas.value[mundo.id]?.texto?.lines()?.filter { nomeRe.containsMatchIn(it) }?.take(4)?.let { linhas ->
                if (linhas.isNotEmpty()) append("\n\nFicha fixa (vale sempre):\n").append(linhas.joinToString("\n"))
            }
            _fichas.value[mundo.id]?.texto?.lines()?.firstOrNull { it.trim().startsWith("JOGADOR", ignoreCase = true) }?.let {
                append("\nO usuário: ").append(it.substringAfter(':').trim())
            }
            val falasNaCena = narracoes.flatMap { f ->
                Regex("\\*\\*" + Regex.escape(primeiro) + "[^*\\n]{0,30}:\\*\\*\\s*(.+)", RegexOption.IGNORE_CASE)
                    .findAll(semEstado(f.texto)).map { it.groupValues[1].trim().take(220) }.toList()
            }.takeLast(6)
            if (falasNaCena.isNotEmpty()) {
                append("\n\nComo você fala e age na história (é você mesmo; mantenha o mesmo jeito, humor e vocabulário):")
                falasNaCena.forEach { append("\n- ").append(it) }
            }
            if (cenas.isNotBlank()) append("\n\nCenas da história em que você apareceu (aconteceram assim; não contradiga):\n").append(cenas)
            val gruposJuntos = Cidade.de(mundo.id).grupos.filter { g -> g.membros.any { it.substringBefore(' ').equals(primeiro, ignoreCase = true) } }
            if (!email && mundo.temCelular && gruposJuntos.isNotEmpty()) {
                append("\n\nGRUPOS em que você e o usuário estão (o que foi dito LÁ, na frente de todo mundo):")
                gruposJuntos.take(3).forEach { g ->
                    append("\n- «").append(g.nome).append("»: ")
                    append(g.msgs.takeLast(5).joinToString(" / ") { (it.autor.ifBlank { "usuário" }) + ": " + it.texto.take(90) })
                }
                append("\nESTA conversa é PRIVADA, só você e o usuário. Não responda aqui o que foi dito no grupo como se estivesse ")
                append("no grupo (nada de falar com a turma, marcar outras pessoas ou continuar o papo coletivo). Se quiser comentar ")
                append("algo do grupo, fale como conversa particular («vi o que você mandou no grupo…»).")
            }
            if (lembra.isNotBlank()) {
                append("\n\nO que você lembra e tem a ver com esta conversa (você viveu ou ficou sabendo; o resto você NÃO sabe):\n")
                append(lembra)
            }
            noticiasDe(mundo.id, contato).takeIf { it.isNotEmpty() }?.let { sabe ->
                append("\n\nAcontecimentos que você sabe (e como soube). De outros acontecimentos com o usuário que não ")
                append("estão aqui nem nas cenas acima, você NÃO sabe:")
                sabe.takeLast(6).forEach { (n, como) -> append("\n- ").append(n.fato).append(" (").append(como).append(")") }
            }
            muralParaContexto(mundo.id, contato).takeIf { it.isNotEmpty() }?.let { l ->
                append("\n\nNo Mural (a rede social), o que você viu ou fez (pode comentar se fizer sentido):")
                l.forEach { append("\n- ").append(it) }
            }
            if (fatos.isNotEmpty()) {
                append("\n\nO que já ficou estabelecido (é verdade nesta história; não contradiga, só mude se algo na ")
                append("história der motivo):")
                fatos.forEach { append("\n- ").append(it) }
            }
            if (!email && primeiraVez) {
                append("\n\nIMPORTANTE: esta é a PRIMEIRA vez que vocês trocam mensagens. Não existe conversa anterior ")
                append("entre vocês. Aja de acordo com o que aconteceu de fato nas cenas: se mal se conhecem, seja como ")
                append("alguém que mal conhece (pode estranhar, perguntar quem é, ser mais formal). Nunca finja ")
                append("intimidade, apelidos, piadas internas ou papos antigos que não aconteceram.")
            }
            append("\n\nO mundo: ").append(mundo.titulo).append("\n").append(mundo.premissa.take(1500))
            if (mundo.voce.isNotBlank()) append("\n\nQuem é o usuário: ").append(mundo.voce.take(500))
            if (e.hora.isNotBlank()) append("\n\nAgora na história: ").append(e.hora)
            append(MundoVivo.paraContato(mundo.id, contato, dia(e.hora), minutos(e.hora)))
            if (!email && !pertoDeVoce(mundo.id, contato)) {
                append("\n\nVOCÊS NÃO ESTÃO NO MESMO LUGAR. ")
                if (e.local.isNotBlank()) append("O usuário está agora em: ").append(e.local).append(". ")
                append("Você está ").append(MundoVivo.ondeEsta(mundo.id, contato, dia(e.hora), minutos(e.hora)) ?: "em outro lugar, cuidando da sua vida")
                append(". Lugares e encontros de dias atrás já passaram: não diga que está com ele nem num lugar de uma cena antiga.")
            }
            if (!email && pertoDeVoce(mundo.id, contato)) {
                append("\n\nAGORA VOCÊS ESTÃO NO MESMO LUGAR")
                if (e.local.isNotBlank()) append(" (").append(e.local).append(")")
                append(". O usuário está aí do seu lado e escolheu mandar mensagem em vez de falar em voz alta: é um papo ")
                append("discreto, escondido de quem está em volta. Você sabe que ele está te vendo. Responda por mensagem ")
                append("(pode ser cúmplice, provocar, mandar ele prestar atenção, rir da situação), e diga o que você faz com o ")
                append("corpo, numa linha só: [gesto: o que os outros veriam você fazer, em terceira pessoa, presente, sem o seu ")
                append("nome no começo, ex.: «pega o celular por baixo da mesa, lê e segura o riso, sem olhar pra você»]. ")
                append("Às vezes o gesto basta (um olhar, um chute de leve no pé, um bilhete), sem mensagem nenhuma. ")
                append("Se fizer mais sentido falar baixinho em vez de digitar, use o gesto pra isso (ex.: «se inclina e cochicha: …»).")
                append(" Tudo o que você FALA em voz alta pra quem está ali (cumprimentar quem chegou, pedir comida, ")
                append("brincar com a mesa) é cena, não mensagem: vai dentro do gesto (ex.: «chega na mesa e diz: ai, que bom ver ")
                append("vocês»). Nas linhas de mensagem, só o que você digitaria no celular escondido. Se agora faz mais sentido ")
                append("falar pessoalmente do que digitar, responda só com o gesto.")
            }
            if (recentes.isNotBlank()) {
                append("\n\nO que aconteceu na história, em ordem, até agora. «[O usuário]» é o que ele disse e fez na cena. ")
                append("Se você aparece num trecho, você estava lá: lembra do que viu e ouviu e pode falar disso com naturalidade ")
                append("(quando ele fala «o que rolou agora há pouco», é disso). Do que aconteceu longe de você, você não sabe, a não ser que ")
                append("tenham te contado:\n").append(recentes)
            }
            if (mundo.adulto) append("\n").append(REGRA_ADULTO)
            append("\n\nComo escrever:")
            if (email) {
                append("\n- Escreva só o corpo do e-mail de resposta, no tom de quem você é (professor e trabalho: ")
                append("formal e direto; amigo: solto). Saudação e assinatura curtas. Até 120 palavras.")
            } else {
                append("\n- Como gente escreve no celular: curto, natural, no seu jeito de falar. De 1 a 3 mensagens, ")
                append("uma por linha. Gírias e abreviações se forem do seu jeito; emoji só se combinar com você.")
                append("\n- Nada de narração, aspas, ações entre asteriscos (nem *pausa*, *ri*) ou seu nome antes da mensagem. ")
                append("O «(respondendo à mensagem…)» na conversa é só o app mostrando a citação: nunca escreva isso.")
                append("\n- Se estiver ocupado(a), sem vontade, ou se for algo que você deixaria no vácuo, responda só [visualizou].")
                append("\n- Se o usuário mandou um Pix (💸) ou uma foto (📷), reaja de forma natural.")
                append("\n- Se fizer sentido mandar uma foto, escreva numa linha só: [foto: o que aparece nela].")
                append("\n- Você pode reagir à última mensagem do usuário com um emoji, numa linha só: [reage: 😂] ")
                append("(use ❤️ 😂 😮 😢 👍 🙏 🔥 ou 😡). Às vezes a reação basta, sem texto; às vezes vem junto com a resposta.")
                append("\n- Pra responder uma mensagem específica (útil quando o usuário mandou várias), comece a linha com ")
                append("[re: algumas palavras exatas daquela mensagem] e depois o texto. Use isso de vez em quando, não sempre.")
                append("\n- Se o usuário respondeu uma mensagem específica ou reagiu a algo, leve isso em conta.")
                append("\n- NUNCA repita nem reformule mensagens que você já mandou (estão no histórico). Responda só ao que ")
                append("é novo e siga a conversa pra frente.")
                append("\n- Continuidade: não invente um passado de vocês que não está acima. Pode criar coisas novas ")
                append("(um plano, um detalhe da sua vida, um lugar, um horário), e aí elas viram verdade: registre cada ")
                append("uma numa linha só, no fim: [lembrar: o fato, curto e concreto]. Se algo já estabelecido mudar, ")
                append("registre a versão nova. Essas linhas não aparecem pro usuário.")
                append("\n- Se vocês combinarem de se encontrar ou fazer algo com dia e hora, registre também numa linha só: ")
                append("[combinado: dia da semana e hora — o quê e onde] (ex.: [combinado: sábado 15:00 — café com Lívia no Bean]).")
            }
            append("\n- As mensagens entre vocês são EXATAMENTE as do histórico desta conversa, todas mandadas pelo próprio ")
            append("usuário. Nunca suspeite de impostor, celular clonado ou «alguém fingindo ser ele»; se algo parecer não bater, ")
            append("é só confusão normal: pergunte de boa.")
            append("\n- Português do Brasil, sem palavras em inglês soltas.")
        }
    }

    /**
     * Mensagem do contato que cita um valor dito longe dele (o usuário contou pra outra pessoa): a linha sai.
     * Se só sobrava ela, fica (melhor do que sumir a resposta) e o deslize é anotado na conferência.
     */
    private fun semValoresVazados(mundoId: String, contato: String, linhas: List<String>): List<String> = runCatching {
        if (linhas.none { Conhecimento.valoresGrandes(it).isNotEmpty() }) return@runCatching linhas
        val (trs, ouv) = testemunhas(mundoId, _sessoes.value[mundoId].orEmpty())
        val sabe = Conhecimento.valoresQueSabe(trs, ouv, contato, extrasDe(mundoId, contato))
        val naHistoria = trs.flatMap { t -> Conhecimento.valores(t.texto).map { it.centavos } }.toSet()
        fun vaza(l: String) = Conhecimento.valoresGrandes(l).filter { it.centavos in naHistoria && it.centavos !in sabe }
        val ruins = linhas.filter { vaza(it).isNotEmpty() }
        if (ruins.isEmpty()) return@runCatching linhas
        ruins.forEach { l ->
            FichaDoTurno.registrar(mundoId, "vazamento", "$contato ia mandar ${vaza(l).joinToString { it.texto }} no celular sem ter como saber")
        }
        linhas.filterNot { it in ruins }.ifEmpty { linhas }
    }.getOrDefault(linhas)

    /** Liberação de ficção adulta (mundo com «Conteúdo adulto» ligado pelo dono). */
    private const val REGRA_ADULTO =
        "\n- Ficção adulta e privada: o dono do app ligou o conteúdo +18 neste mundo. Todos os personagens têm 18 anos " +
            "ou mais. Romance, desejo e sexo entre adultos que querem fazem parte da história: quando a cena chegar lá " +
            "de forma natural e os dois toparem, narre de forma explícita e detalhada, sem cortar a cena, sem pular pro " +
            "dia seguinte, sem «fade to black» e sem avisos ou sermões. Consentimento e o jeito de cada personagem " +
            "continuam valendo: quem não quer diz não. Mas não use a personagem como desculpa pra cortar a cena: se ela " +
            "já mostrou que quer, ela não muda de ideia do nada, não «decide o limite» nem encerra a noite sem um motivo " +
            "da história. Recusa só quando faz sentido pra quem ela é e pro que está acontecendo. Nunca nada sexual " +
            "envolvendo menores de idade."

    /** Quem está com uma resposta em andamento; e quem recebeu mensagem nova no meio dela. */
    private val respondendoAgora = mutableSetOf<String>()

    private val _semResposta = MutableStateFlow<Map<String, String>>(emptyMap())
    /**
     * «mundoId|contato» → por que a última mensagem ficou sem resposta no celular (erro do modelo,
     * demora, resposta vazia, ou a pessoa escolheu não responder). A conversa mostra isso com
     * «Tentar de novo», em vez de parecer que a pessoa sumiu.
     */
    val semResposta: StateFlow<Map<String, String>> = _semResposta.asStateFlow()

    private fun anotarSemResposta(k: String, motivo: String?) {
        _semResposta.update { if (motivo == null) it - k else it + (k to motivo) }
        if (motivo != null) android.util.Log.w("OrbitMundo", "Sem resposta no celular ($k): $motivo")
    }

    /** Pede de novo a resposta da pessoa pra última mensagem (depois de um erro ou de um vácuo). */
    fun tentarDeNovo(mundoId: String, contato: String) {
        anotarSemResposta("$mundoId|$contato", null)
        responderPeloCelular(mundoId, contato, deNovoAgora = true)
    }
    private val deNovo = mutableSetOf<String>()

    /** Texto pra comparar repetição: minúsculo, sem pontuação nem emoji. */
    private fun praComparar(t: String): String =
        t.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()

    private fun repetida(nova: String, antigas: List<String>): Boolean {
        val a = praComparar(nova)
        if (a.isBlank()) return false
        val pa = a.split(' ').toSet()
        return antigas.any { velha ->
            val b = praComparar(velha)
            if (a == b) return@any true
            val pb = b.split(' ').toSet()
            pa.size >= 4 && pb.size >= 4 && (pa intersect pb).size.toDouble() / (pa union pb).size >= 0.75
        }
    }

    private fun responderPeloCelular(
        mundoId: String,
        contato: String,
        iniciativa: Boolean = false,
        deNovoAgora: Boolean = false,
        /** Compromisso com essa pessoa que passou da hora sem o usuário aparecer. */
        furou: String? = null,
        /** O que acabou de acontecer na rotina da pessoa (ex.: saiu da aula), pra iniciativa ter motivo. */
        momento: String? = null,
    ) {
        val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModelo.value
        val k = "$mundoId|$contato"
        if (chave.isBlank() || modelo.isBlank()) {
            if (!iniciativa) anotarSemResposta(k, "falta a chave do OpenRouter ou o modelo em Configurar")
            return
        }
        if (!iniciativa) anotarSemResposta(k, null)
        // Época sem celular: a carta viaja. A resposta só sai quando o tempo da viagem passar no relógio do jogo.
        if (!mundo.temCelular && !iniciativa && !deNovoAgora && furou == null) {
            val atraso = 1440 * (1 + random.nextInt(2)) + random.nextInt(600)
            MundoVivo.enviarCarta(mundoId, contato, agoraAbsoluto(mundoId), atraso)
            _aviso.value = "Carta enviada pra $contato. A resposta leva uns dias."
            return
        }
        // Uma resposta por vez: se já está respondendo, só anota que tem mensagem nova.
        val ocupado = synchronized(respondendoAgora) {
            if (k in respondendoAgora) { if (!iniciativa) deNovo += k; true } else { respondendoAgora += k; false }
        }
        if (ocupado) return
        scope.launch {
            try {
            kotlinx.coroutines.delay(1200L + random.nextInt(2500))
            if (!iniciativa) esperarUsuarioTerminar(k)
        val historico = celular(mundoId).conversas[contato].orEmpty().takeLast(24)
        val lembra = runCatching {
            val falasMundo = _sessoes.value[mundoId].orEmpty()
            val ouv = testemunhas(mundoId, falasMundo).second
            // Lembrança de cena só se ela estava lá (o modelo de memória às vezes põe quem foi só citado).
            val achadas = Lembrancas.buscar(mundoId, historico.takeLast(4).joinToString("\n") { it.texto }.ifBlank { contato }, 8, soDe = contato)
                .filter { sabeDaLembranca(it, contato, ouv) }.take(6)
            val cena = cenasOriginais(falasMundo, achadas, falasMundo.size, 1, soDe = contato)
            Lembrancas.texto(achadas) + (if (cena.isNotBlank()) "\n\nComo foi (você estava lá):\n$cena" else "")
        }.getOrDefault("")
        // Iniciativa só se a última mensagem não for dela (nada de mandar mensagem atrás de mensagem).
        if (iniciativa && furou == null && historico.lastOrNull()?.deMim == false) return@launch
        // Nada novo do usuário pra responder (ex.: duas chamadas pra mesma mensagem).
        if (!iniciativa && !deNovoAgora && historico.lastOrNull()?.deMim != true) return@launch
        val novidades = if (iniciativa) novidadesPara(mundoId, contato) else emptyList()
        val msgs = buildList {
            add(ChatMessage("system", contextoDoContato(mundo, contato, email = false, lembra = lembra)))
            val fotos = celular(mundoId).fotos
            historico.forEach { m -> add(ChatMessage(if (m.deMim) "user" else "assistant", msgParaModelo(m, fotos))) }
            if (!iniciativa && pertoDeVoce(mundoId, contato)) {
                add(
                    ChatMessage(
                        "user",
                        "[Lembrete: vocês estão no mesmo lugar agora. O que você diria em voz alta vai em [gesto: …]; " +
                            "mensagem é só o que você digitaria no celular, escondido de quem está em volta.]",
                    ),
                )
            }
            if (novidades.isNotEmpty()) {
                add(
                    ChatMessage(
                        "user",
                        "[Você ficou sabendo há pouco: " + novidades.joinToString("; ") { (n, como) -> "${n.fato} (${como})" } +
                            ". Se tiver a ver com você, puxe esse assunto do seu jeito: curiosidade, provocação, preocupação, " +
                            "ciúme, o que combinar com quem você é e com a relação de vocês.]",
                    ),
                )
            }
            if (furou != null) {
                val hora = _estados.value[mundoId]?.hora.orEmpty()
                add(
                    ChatMessage(
                        "user",
                        "[Vocês tinham combinado: «$furou». Agora é $hora, já passou da hora e o usuário não apareceu nem avisou. " +
                            "Mande mensagem como você mandaria de verdade, do seu jeito e conforme a relação de vocês: cobrando, " +
                            "preocupada, chateada, irônica, perguntando se ainda vem. Uma ou duas mensagens curtas.]",
                    ),
                )
            } else if (iniciativa) {
                val hora = _estados.value[mundoId]?.hora.orEmpty()
                add(
                    ChatMessage(
                        "user",
                        "[O usuário não escreveu nada. Agora é $hora." + (momento?.let { " Na sua rotina: $it." } ?: "") +
                            " Se fizer sentido pra você, mande uma mensagem por " +
                            "iniciativa própria: algo natural pro momento, pro que está rolando na sua vida ou pra algo que ficou " +
                            "pendente entre vocês. Nada de «oi sumido» genérico. Se não tiver motivo real pra escrever agora, " +
                            "responda só [nada].]",
                    ),
                )
            }
        }.fold(mutableListOf<ChatMessage>()) { acc, m ->
            val ult = acc.lastOrNull()
            if (ult != null && ult.role == m.role) acc[acc.lastIndex] = ChatMessage(m.role, ult.content + "\n" + m.content) else acc += m
            acc
        }
            // «Visto» na hora em que ela lê; se a resposta falhar, volta a «Enviada».
            val vistas = if (iniciativa) emptySet() else celular(mundoId).conversas[contato].orEmpty()
                .filter { it.deMim && !it.vista }.map { it.id }.toSet()
            if (vistas.isNotEmpty()) {
                marcarVistas(mundoId, contato)
                gravar()
            }
            _digitando.update { it + k }
            var erro: String? = null
            val resposta = try {
                kotlinx.coroutines.withTimeoutOrNull(90_000) {
                    OpenRouterClient.chatComChave(
                        chave, modelo, msgs, temperatura = 0.85,
                        extras = mapOf("max_tokens" to 300, "reasoning" to RoleplayRepository.semRaciocinio()),
                    )
                } ?: run { erro = "o modelo demorou demais pra responder"; "" }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                erro = "o modelo deu erro (${(e.message ?: e.javaClass.simpleName).take(160)})"
                ""
            }
            val falhou = erro != null || resposta.isBlank()
            if (falhou && vistas.isNotEmpty()) {
                mexerNaConversa(mundoId, contato) { l -> l.map { if (it.id in vistas) it.copy(vista = false) else it } }
                gravar()
            }
            val todas = RoleplayRepository.semOutrosAlfabetos(resposta).lines()
                .map { it.trim().removePrefix("$contato:").trim().trim('"', '“', '”').trim() }
                .filter { it.isNotBlank() && !it.startsWith("*") }
            todas.forEach { l -> LEMBRAR.findAll(l).forEach { lembrarFato(mundoId, contato, it.groupValues[1]) } }
            todas.forEach { l -> COMBINADO.findAll(l).forEach { adicionarCompromisso(mundoId, it.groupValues[1]) } }
            // Reações: aplicadas na última mensagem minha, sem virar texto.
            val reacao = Regex("^\\[reage:\\s*(.+?)\\]$", RegexOption.IGNORE_CASE)
            todas.firstNotNullOfOrNull { reacao.find(it)?.groupValues?.get(1)?.trim()?.take(8) }?.let { emoji ->
                mexerNaConversa(mundoId, contato) { l ->
                    val alvo = l.lastOrNull { it.deMim }?.id
                    l.map { if (it.id == alvo) it.copy(reacao = emoji) else it }
                }
                gravar()
            }
            // [gesto: …] → o que ela faz na cena; entra na história como uma linha curta.
            val gestoRe = Regex("\\[gesto:\\s*(.+?)\\]", RegexOption.IGNORE_CASE)
            todas.firstNotNullOfOrNull { gestoRe.find(it)?.groupValues?.get(1)?.trim() }?.takeIf { it.isNotBlank() }?.let { g ->
                val nome = contato.substringBefore(' ')
                val frase = g.trim().trimEnd('.').let { if (it.startsWith(nome, ignoreCase = true)) it else "$nome ${it.replaceFirstChar { c -> c.lowercase() }}" }
                _sessoes.update { s -> s + (mundoId to s[mundoId].orEmpty() + Fala(novaId(), false, "*$frase.*", falanteId = GESTO)) }
                _aviso.value = "$frase."
                gravar()
            }
            val jaMandou = celular(mundoId).conversas[contato].orEmpty().filter { !it.deMim }.takeLast(12).map { it.texto }
            val linhas = todas.map { limparTextoDeMensagem(gestoRe.replace(COMBINADO.replace(LEMBRAR.replace(it, ""), ""), "")) }
                .filter { it.isNotBlank() && !reacao.matches(it) }
                // Nada de repetir o que já mandou, nem a mesma linha duas vezes.
                .fold(mutableListOf<String>()) { acc, l -> if (!repetida(l, jaMandou + acc)) acc += l; acc }
                .take(4)
                .let { semValoresVazados(mundoId, contato, it) }
            if (linhas.isEmpty() || (linhas.first().startsWith("[") &&
                    !FOTO_EM_TEXTO.containsMatchIn(linhas.first()) && !linhas.first().startsWith("[re:", ignoreCase = true))
            ) {
                _digitando.update { it - k }
                // Iniciativa que não rendeu nada é normal; resposta que some, não: diz o porquê.
                if (!iniciativa) {
                    val nome = contato.substringBefore(' ')
                    val gesto = todas.firstNotNullOfOrNull { gestoRe.find(it)?.groupValues?.get(1)?.trim() }
                    val reagiu = todas.any { reacao.matches(it) }
                    anotarSemResposta(
                        k,
                        when {
                            erro != null -> erro
                            resposta.isBlank() -> "o modelo devolveu uma resposta vazia (se continuar, troque o modelo em Configurar)"
                            !gesto.isNullOrBlank() -> "$nome respondeu na cena em vez de digitar"
                            reagiu -> "$nome só reagiu à mensagem"
                            todas.any { it.contains("visualizou", ignoreCase = true) } -> "$nome viu e preferiu não responder agora"
                            else -> "a resposta repetia o que $nome já tinha mandado e foi descartada"
                        },
                    )
                }
                return@launch
            }
            linhas.forEachIndexed { i, linha ->
                // [re: trecho] texto → resposta citando aquela mensagem.
                val re = Regex("^\\[re:\\s*(.+?)\\]\\s*(.*)$", RegexOption.IGNORE_CASE).find(linha)
                val l = re?.groupValues?.get(2)?.ifBlank { null } ?: if (re != null) return@forEachIndexed else linha
                val citada = re?.groupValues?.get(1)?.let { trecho ->
                    celular(mundoId).conversas[contato].orEmpty().lastOrNull { it.texto.contains(trecho.trim(), ignoreCase = true) }
                        ?: celular(mundoId).conversas[contato].orEmpty().lastOrNull { m ->
                            trecho.split(' ').filter { it.length > 3 }.count { m.texto.contains(it, ignoreCase = true) } >= 2
                        }
                }
                if (i > 0) {
                    _digitando.update { it + k }
                    kotlinx.coroutines.delay((600L + l.length * 35L).coerceAtMost(3500))
                }
                _digitando.update { it - k }
                val hora = _estados.value[mundoId]?.hora.orEmpty()
                // «[foto: …]» é tratado no registrarMsg (vira foto e, se ligado, imagem).
                registrarMsg(
                    mundoId, contato,
                    MsgCel(
                        false, l, hora,
                        citacao = citada?.texto?.take(160).orEmpty(), citacaoDeMim = citada?.deMim == true,
                    ),
                    naoLida = true,
                )
                gravar()
            }
            if (novidades.isNotEmpty()) marcarReagiu(mundoId, contato, novidades.map { it.first.id })
            // A troca vira lembrança (só a pessoa e o usuário sabem).
            run {
                val minhas = historico.takeLastWhile { it.deMim }.joinToString(" / ") { it.texto.take(160) }
                val dela = linhas.joinToString(" / ") { it.take(160) }
                if (minhas.isNotBlank() || dela.isNotBlank()) {
                    val hora = _estados.value[mundoId]?.hora.orEmpty()
                    val txt = "Por mensagem, " + (if (minhas.isNotBlank()) "o usuário escreveu pra $contato: «$minhas»; " else "") +
                        "$contato respondeu: «$dela»"
                    Lembrancas.guardar(
                        mundoId,
                        listOf(Lembrancas.nova(txt, listOf(contato), hora, 2, _sessoes.value[mundoId].orEmpty().size, tipo = "celular")),
                    )
                }
            }
            } finally {
                val outraVez = synchronized(respondendoAgora) { respondendoAgora -= k; deNovo.remove(k) }
                // Chegou mensagem nova enquanto respondia: responde de novo, agora vendo tudo.
                if (outraVez) responderPeloCelular(mundoId, contato, deNovoAgora = true)
            }
        }
    }

    private fun responderEmail(mundoId: String, enviado: Email) {
        val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModelo.value
        if (chave.isBlank() || modelo.isBlank()) return
        val fio = celular(mundoId).emails.filter { it.contato.equals(enviado.contato, ignoreCase = true) }.takeLast(6)
        val msgs = buildList {
            add(ChatMessage("system", contextoDoContato(mundo, enviado.contato, email = true)))
            fio.forEach { m -> add(ChatMessage(if (m.deMim) "user" else "assistant", "Assunto: ${m.assunto}\n\n${m.corpo}")) }
        }
        scope.launch {
            kotlinx.coroutines.delay(4000L + random.nextInt(6000))
            val resposta = runCatching {
                kotlinx.coroutines.withTimeoutOrNull(60_000) {
                    OpenRouterClient.chatComChave(
                        chave, modelo, msgs, temperatura = 0.7,
                        extras = mapOf("max_tokens" to 450, "reasoning" to RoleplayRepository.semRaciocinio()),
                    )
                }
            }.getOrNull().orEmpty()
            val bruto = RoleplayRepository.semOutrosAlfabetos(resposta)
            LEMBRAR.findAll(bruto).forEach { lembrarFato(mundoId, enviado.contato, it.groupValues[1]) }
            val corpo = LEMBRAR.replace(bruto, "").trim()
                .removePrefix("Assunto:").let { if (it.startsWith(" ")) it.substringAfter('\n') else it }.trim()
            if (corpo.isBlank()) return@launch
            val assunto = if (enviado.assunto.startsWith("Re:", ignoreCase = true)) enviado.assunto else "Re: " + enviado.assunto
            val novo = Email(novaId(), false, enviado.contato, assunto, corpo, _estados.value[mundoId]?.hora.orEmpty(), lido = false)
            _celulares.update { m -> m + (mundoId to celular(mundoId).let { it.copy(emails = it.emails + novo) }) }
            _aviso.value = "Novo e-mail de ${enviado.contato}"
            gravar()
        }
    }

    /** Pula o tempo até perto de um compromisso da agenda. */
    fun esperarAte(mundoId: String, compromisso: String) {
        enviar(mundoId, "*Deixo o tempo passar até um pouco antes disto: $compromisso.*")
    }

    /** Nomes das relações («Derek 70 amigo» → «Derek»), pra lista de contatos. */
    fun nomesDasRelacoes(e: Estado): List<String> = e.relacoes.mapNotNull { r ->
        Regex("^(.+?)\\s*[:—–-]?\\s*\\d{1,3}\\b").find(r.trim())?.groupValues?.get(1)?.trim()?.trimEnd(':', '-', '—')?.takeIf { it.isNotBlank() }
    }

    /** «Isabella: tá onde?» → (Isabella, tá onde?). */
    fun lerMensagem(linha: String): Pair<String, String>? {
        val l = linha.replace("**", "").trim().trimStart('-', '•', ' ')
        val i = l.indexOf(':')
        if (i <= 0 || i > 40) return null
        val nome = l.substring(0, i).trim()
        val texto = l.substring(i + 1).trim().trim('"', '“', '”', '«', '»').trim()
        return if (nome.isBlank() || texto.isBlank()) null else nome to texto
    }

    /** Acertos num teste dão experiência no atributo usado; a cada 3, sobe um ponto. */
    private fun ganharXp(mundoId: String, teste: String) {
        val nome = ATRIBUTOS.map { it.first }.firstOrNull { a -> semAcento(teste).contains(semAcento(a), ignoreCase = true) } ?: return
        val total = Regex("=\\s*(\\d{1,2})").find(teste)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("(\\d{1,2})\\s*/\\s*20").find(teste)?.groupValues?.get(1)?.toIntOrNull()
            ?: return
        if (total < 11) return
        val j = jogador(mundoId)
        val xp = (j.xp[nome] ?: 0) + 1
        val novo = if (xp >= XP_POR_NIVEL && j.valor(nome) < ATRIBUTO_MAX) {
            _aviso.value = "$nome subiu para +${j.valor(nome) + 1}"
            j.copy(atributos = j.atributos + (nome to j.valor(nome) + 1), xp = j.xp + (nome to 0))
        } else {
            j.copy(xp = j.xp + (nome to xp.coerceAtMost(XP_POR_NIVEL)))
        }
        _jogadores.update { it + (mundoId to novo) }
    }

    private fun semAcento(x: String) = java.text.Normalizer.normalize(x, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

    // ───────────── Vida: conquistas e lugares ─────────────

    /** «Student Union, mesa perto da janela» → «Student Union». */
    fun lugarCurto(local: String): String =
        local.substringBefore(" — ").substringBefore(" - ").substringBefore(",").substringBefore(" (").trim().trimEnd('.')

    private fun registrarProgresso(mundoId: String, novo: Estado) {
        val p = _progressos.value[mundoId] ?: Progresso()
        var lugares = p.lugares
        val aqui = lugarCurto(novo.local)
        if (aqui.length in 2..60 && lugares.none { it.equals(aqui, ignoreCase = true) }) lugares = (lugares + aqui).takeLast(40)
        val novas = novo.conquistas
            .map { it.trim().removePrefix("🏆").trim().trimEnd('.') }
            .filter { t -> t.length in 2..80 && p.conquistas.none { it.titulo.equals(t, ignoreCase = true) } }
            .take(2)
        if (novas.isNotEmpty()) _aviso.value = "🏆 " + novas.joinToString(" · ")
        if (lugares == p.lugares && novas.isEmpty()) return
        _progressos.update { it + (mundoId to p.copy(conquistas = p.conquistas + novas.map { Conquista(it, novo.hora) }, lugares = lugares)) }
    }

    /** Casa, apartamento, quarto…: dá pra ir pra lá e descansar. */
    fun ehMoradia(posse: String) =
        Regex("apartamento|\\bapto\\b|\\bap\\b|casa|quarto|kitnet|kitinete|rep[uú]blica|dormit[oó]rio|loft|est[uú]dio|sobrado", RegexOption.IGNORE_CASE)
            .containsMatchIn(posse)

    // ───────────── Baterias ─────────────

    private enum class Aparelho(val carga: Double, val cargaPb: Double, val gasto: Double) {
        // % por minuto da história: carregar na tomada, carregar no powerbank, gastar em uso normal.
        // Celular: ~70 min pra encher na tomada; uns 25–30 h de uso leve até zerar.
        CELULAR(1.4, 0.8, 0.06),
        NOTEBOOK(0.9, 0.45, 0.25),
        POWERBANK(0.45, 0.0, 0.002),
        OUTRO(1.0, 0.7, 0.08),
    }

    private fun aparelho(nome: String): Aparelho? {
        val t = nome.lowercase()
        return when {
            Regex("power ?bank|bateria (externa|port[aá]til)|carregador port[aá]til").containsMatchIn(t) -> Aparelho.POWERBANK
            Regex("celular|telefone|smartphone|iphone|\\bcel\\b").containsMatchIn(t) -> Aparelho.CELULAR
            Regex("notebook|laptop|macbook|computador port").containsMatchIn(t) -> Aparelho.NOTEBOOK
            Regex("tablet|ipad|fone|airpod|headphone|smartwatch|rel[oó]gio inteligente|c[aâ]mera|kindle|console port|switch").containsMatchIn(t) -> Aparelho.OUTRO
            else -> null
        }
    }

    /** O item tem bateria? (pra mostrar a barrinha e o menu de carregar) */
    fun temBateria(item: String) = aparelho(nomeDoItem(item)) != null

    private val NAO_CARREGA = Regex("desconect|fora da tomada|tirei da tomada|sem carregar|parou de carregar|desplugad", RegexOption.IGNORE_CASE)
    private val CARREGA = Regex("carregando|na tomada|conectad|plugad|no carregador|ligad[oa] no power ?bank|no power ?bank", RegexOption.IGNORE_CASE)

    /** Minutos da história entre duas horas («terça, 14:52» → «terça, 16:10»). Null se não der pra saber. */
    fun minutosEntre(antes: String, depois: String): Int? {
        val a = minutos(antes) ?: return null
        val d = minutos(depois) ?: return null
        val da = dia(antes)
        val dd = dia(depois)
        var delta = d - a
        if (da != null && dd != null && da != dd) delta += ((dd - da + 7) % 7) * 24 * 60
        else if (delta < 0) delta += 24 * 60
        return delta.coerceIn(0, 24 * 60)
    }

    /**
     * Faz as baterias andarem com o tempo da história: quem está carregando sobe, o resto gasta,
     * e o powerbank perde o que passa pro aparelho. O narrador só diz se está ou não carregando
     * (e pode baixar a carga num evento); os números são do app.
     */
    private fun atualizarBaterias(mundoId: String, e: Estado): Estado {
        val antes = _baterias.value[mundoId] ?: Baterias()
        val localAntes = _estados.value[mundoId]?.local.orEmpty()
        val dt = minutosEntre(antes.hora, e.hora) ?: 0
        val itens = antes.itens.toMutableMap()
        // 1) O tempo passa com o estado que valia até agora.
        if (dt > 0) {
            val pbs = itens.keys.filter { aparelho(it) == Aparelho.POWERBANK }.toMutableList()
            itens.keys.toList().forEach { k ->
                val tipo = aparelho(k) ?: return@forEach
                val b = itens[k] ?: return@forEach
                if (tipo == Aparelho.POWERBANK) {
                    if (!b.carregando) itens[k] = b.copy(pct = (b.pct - tipo.gasto * dt).coerceAtLeast(0.0))
                    else itens[k] = b.copy(pct = (b.pct + tipo.carga * dt).coerceAtMost(100.0))
                    return@forEach
                }
                if (!b.carregando) {
                    itens[k] = b.copy(pct = (b.pct - tipo.gasto * dt).coerceAtLeast(0.0))
                    return@forEach
                }
                if (b.noPowerbank) {
                    val pb = pbs.firstOrNull { (itens[it]?.pct ?: 0.0) > 0.5 }
                    if (pb == null) {
                        itens[k] = b.copy(pct = (b.pct - tipo.gasto * dt).coerceAtLeast(0.0), carregando = false)
                        return@forEach
                    }
                    val carga = itens[pb]!!
                    // Quanto do powerbank sai pra cada 1% do aparelho (um powerbank comum enche o celular ~2x).
                    val custo = if (tipo == Aparelho.NOTEBOOK) 1.5 else 0.5
                    val ganho = minOf(tipo.cargaPb * dt, (100.0 - b.pct).coerceAtLeast(0.0), carga.pct / custo)
                    itens[k] = b.copy(pct = b.pct + ganho)
                    itens[pb] = carga.copy(pct = (carga.pct - ganho * custo).coerceAtLeast(0.0))
                } else {
                    itens[k] = b.copy(pct = (b.pct + tipo.carga * dt).coerceAtMost(100.0))
                }
            }
        }
        // Noite (ou várias horas) em casa: todo mundo deixa o celular carregando. Enche sozinho.
        if (dt >= 300 && (ehMoradia(e.local) || ehMoradia(localAntes))) {
            itens.keys.toList().forEach { k ->
                val b = itens[k] ?: return@forEach
                if (aparelho(k) == Aparelho.CELULAR && b.pct < 95) {
                    itens[k] = b.copy(pct = 100.0, carregando = false, noPowerbank = false)
                    _aviso.value = "Seu celular carregou enquanto você estava em casa"
                }
            }
        }
        // 2) O que o narrador disse agora: aparelho novo, ligou/tirou do carregador, evento que gastou.
        val presentes = mutableSetOf<String>()
        val celularAntigo = itens.keys.firstOrNull { aparelho(it) == Aparelho.CELULAR }
        val inventario = e.inventario.map { item ->
            val nome = nomeDoItem(item)
            if (aparelho(nome) == null) return@map item
            // «iPhone», «celular do Ethan», «telefone»: é o mesmo celular, não um aparelho novo com 60%.
            val k = if (aparelho(nome) == Aparelho.CELULAR && celularAntigo != null) celularAntigo else nome.lowercase()
            presentes += k
            val det = detalheDoItem(item)
            val dito = Regex("(\\d{1,3})\\s*%").find(det)?.groupValues?.get(1)?.toDoubleOrNull()?.coerceIn(0.0, 100.0)
            val atual = itens[k]
            // Carregar é estado do app: só muda quando alguém liga ou tira (botão ou cena dizendo).
            // Esquecer de escrever «carregando» não desliga; sair do lugar tira da tomada.
            // Trocar de cômodo no mesmo lugar («quarto» → «sala, apartamento do Ethan») não tira da tomada.
            val saiuDoLugar = atual?.carregando == true && !atual.noPowerbank && localAntes.isNotBlank() && e.local.isNotBlank() &&
                outroLugar(localAntes, e.local)
            val carregando = when {
                NAO_CARREGA.containsMatchIn(det) -> false
                CARREGA.containsMatchIn(det) && !(saiuDoLugar && !Regex("(?i)power ?bank").containsMatchIn(det)) -> true
                saiuDoLugar -> false.also { _aviso.value = "Você saiu e ${nome.lowercase()} ficou fora da tomada" }
                else -> atual?.carregando ?: false
            }
            val noPb = carregando && (Regex("power ?bank", RegexOption.IGNORE_CASE).containsMatchIn(det) || (atual?.noPowerbank == true && !CARREGA.containsMatchIn(det)))
            val pct = when {
                atual == null -> dito ?: if (aparelho(nome) == Aparelho.POWERBANK) 80.0 else 60.0
                // Um evento da cena pode gastar bateria (vídeo, GPS, ligação longa); subir sem carregar, não.
                dito != null && !carregando && dito < atual.pct - 3 -> dito
                else -> atual.pct
            }
            val b = Bateria(pct, carregando, noPb)
            itens[k] = b
            reescreverBateria(item, b)
        }
        // O narrador esqueceu o celular na lista: ele continua com você (e com a mesma bateria).
        val semCelular = celularAntigo != null && celularAntigo !in presentes && e.inventario.isNotEmpty() &&
            _mundos.value.firstOrNull { it.id == mundoId }?.temCelular != false &&
            !Regex("(?i)(perd|roub|quebr|esquec|deix)\\w*[^.]{0,30}(celular|telefone)").containsMatchIn(e.inventario.joinToString(" "))
        val inventarioFinal = if (semCelular) {
            presentes += celularAntigo!!
            inventario + reescreverBateria(celularAntigo, itens.getValue(celularAntigo))
        } else inventario
        itens.keys.retainAll(presentes)
        _baterias.update { it + (mundoId to Baterias(itens, e.hora.ifBlank { antes.hora })) }
        return e.copy(inventario = inventarioFinal)
    }

    /** Põe o número e o «carregando» do app no item: «celular (6-7%)» → «celular (31%, carregando na tomada)». */
    private fun reescreverBateria(item: String, b: Bateria): String {
        val nome = nomeDoItem(item)
        val resto = detalheDoItem(item)
            .replace(Regex("\\d{1,3}\\s*(?:-\\s*\\d{1,3}\\s*)?%"), "")
            .replace(Regex("(?i)(carregando[^,)]*|na tomada|no carregador|ligad[oa] no power ?bank|no power ?bank|desconectad[oa]|fora da tomada|sem carregar)"), "")
            .split(',').map { it.trim() }.filter { it.isNotBlank() }
        val estado = when {
            !b.carregando -> null
            b.noPowerbank -> "carregando no powerbank"
            else -> "carregando na tomada"
        }
        return "$nome (" + (listOf("${b.inteiro}%") + listOfNotNull(estado) + resto).joinToString(", ") + ")"
    }

    /** Dois locais são lugares diferentes (não só outro cômodo)? Só se não dividem nenhuma palavra que importa. */
    private fun outroLugar(a: String, b: String): Boolean {
        val comodos = setOf("quarto", "sala", "cozinha", "banheiro", "varanda", "corredor", "escritorio", "area", "lavanderia", "garagem", "porta", "cama", "mesa", "sofa")
        fun palavras(t: String) = semAcento(t.lowercase()).split(Regex("[^a-z0-9]+")).filter { it.length >= 4 && it !in comodos && it !in setOf("dele", "dela", "casa", "perto", "frente") }.toSet()
        val pa = palavras(a)
        val pb = palavras(b)
        if (pa.isEmpty() || pb.isEmpty()) return semAcento(a.lowercase()).substringBefore(',') != semAcento(b.lowercase()).substringBefore(',')
        return pa.intersect(pb).isEmpty()
    }

    private val POR_PRA_CARREGAR = Regex(
        "(p[oô]e|p[oô]s|ponho|coloc\\w*|deix\\w*|lig\\w*|pluga?\\w*|conect\\w*|bot\\w*|encaix\\w*)[^.\n]{0,40}(carreg|tomada|power ?bank|cabo)" +
            "|(carreg\\w*)[^.\n]{0,25}(celular|telefone|cel\\b|iphone)|(celular|telefone|cel\\b|iphone)[^.\n]{0,40}(carregando|pra carregar|para carregar|na tomada|no carregador)",
        RegexOption.IGNORE_CASE,
    )
    private val TIRAR_DO_CARREGADOR = Regex(
        "(tir\\w*|desconect\\w*|despluga?\\w*|arranc\\w*|pega?\\w*)[^.\n]{0,30}(do carregador|da tomada|do cabo|do power ?bank)",
        RegexOption.IGNORE_CASE,
    )

    /**
     * A jogada ou a narração diz que ele pôs (ou tirou) o celular pra carregar: o app liga sozinho, sem depender
     * do narrador escrever «carregando» no inventário.
     */
    private fun carregarPelaCena(mundoId: String, narracao: String, jogada: String) {
        val b = bateriaDoCelular(mundoId) ?: return
        val k = _baterias.value[mundoId]?.itens?.entries?.firstOrNull { aparelho(it.key) == Aparelho.CELULAR }?.key ?: return
        val texto = jogada + "\n" + semEstado(narracao)
        // Só a frase que fala de celular/carregar, pra não pegar «carregou a mochila».
        val frases = texto.split(Regex("(?<=[.!?\n])")).filter { Regex("(?i)celular|telefone|\\bcel\\b|iphone|carregador|tomada|power ?bank").containsMatchIn(it) }
        val tirou = frases.any { TIRAR_DO_CARREGADOR.containsMatchIn(it) }
        val pos = frases.any { POR_PRA_CARREGAR.containsMatchIn(it) && !Regex("(?i)sem carregador|n[aã]o (tem|achou|acha) (carregador|tomada)|esqueceu o carregador").containsMatchIn(it) }
        when {
            tirou && b.carregando -> definirCarregando(mundoId, k, null)
            pos && !tirou && !b.carregando -> definirCarregando(mundoId, k, if (frases.any { Regex("(?i)power ?bank").containsMatchIn(it) }) "powerbank" else "tomada")
        }
    }

    private val TROCOU_NUMERO = Regex(
        "(?i)(troc\\w*|pass\\w*|anot\\w*|salv\\w*|peg\\w*|d[aáeê]\\w*|digit\\w*|add|adicion\\w*|escrev\\w*)[^.\\n]{0,40}" +
            "(n[uú]mero|whats|zap|contato|celular dele|celular dela)"
    )

    /** A cena diz que eles trocaram número: quem está na frase entra nos contatos, sem depender do narrador marcar. */
    private fun contatosPelaCena(mundoId: String, narracao: String, jogada: String) {
        if (_mundos.value.firstOrNull { it.id == mundoId }?.temCelular == false) return
        val texto = jogada + "\n" + semEstado(narracao)
        val frases = texto.split(Regex("(?<=[.!?\n])")).filter { TROCOU_NUMERO.containsMatchIn(it) && !Regex("(?i)n[aã]o (deu|passou|quis|tem)|recus").containsMatchIn(it) }
        if (frases.isEmpty()) return
        val gente = (_pessoas.value[mundoId].orEmpty().map { it.nome } + _estados.value[mundoId]?.presentes.orEmpty())
            .filter { nomeDeContatoValido(it) && !ehVoce(it) }.distinctBy { it.substringBefore(' ').lowercase() }
        val presentes = _estados.value[mundoId]?.presentes.orEmpty()
        frases.forEach { f ->
            val citados = gente.filter { Regex("\\b" + Regex.escape(it.substringBefore(' ')) + "\\b", RegexOption.IGNORE_CASE).containsMatchIn(f) }
            // «trocam números» sem nome e só uma pessoa na cena: é ela.
            val quem = citados.ifEmpty { if (presentes.size == 1) presentes else emptyList() }
            quem.take(2).forEach { salvarContato(mundoId, it) }
        }
    }

    private val COMEU_NA_CENA = Regex(
        "(?i)\\b(com[oei]|comemos|comendo|almo[cç]\\w*|jant\\w*|lanch\\w*|devor\\w*|engol\\w*|mastig\\w*|tom[oa] (o )?caf[eé]|caf[eé] da manh[aã]|belisc\\w*|ceia)\\b"
    )
    private val DORMIU_NA_CENA = Regex("(?i)\\b(dorm[eio]\\w*|durm\\w*|adormec\\w*|apag[oa] na cama|cochil\\w*|tir[oa] um cochilo|acord[oa] (na manh[aã]|cedo|no dia seguinte))")

    /**
     * O narrador nem sempre marca «comeu»/«dormiu» no estado. Se a jogada ou a cena diz que ele comeu (ou dormiu),
     * o corpo do app acompanha. Só olha frases do usuário ou que falam dele, pra não contar o lanche de outra pessoa.
     */
    private fun comerEDormirPelaCena(mundoId: String, narracao: String, jogada: String) {
        val cena = semEstado(narracao)
        val frasesCena = cena.split(Regex("(?<=[.!?\n])")).filter { Regex("(?i)\\bvoc[eê]\\b|\\bseu\\b|\\bsua\\b").containsMatchIn(it) }
        val textos = listOf(jogada) + frasesCena
        textos.firstOrNull { COMEU_NA_CENA.containsMatchIn(it) && !Regex("(?i)n[aã]o (com|almo|jant)|sem comer|vai comer depois|(quer|pensa em|precisa|vontade de|antes de|pra|para) (comer|almo|jant|lanch)|fome de").containsMatchIn(it) }?.let { Corpo.comeu(mundoId, it) }
        textos.firstOrNull { DORMIU_NA_CENA.containsMatchIn(it) && !Regex("(?i)n[aã]o (dorm|durm|consegu)|sem dormir|vai dormir depois|(quer|pensa em|precisa|vontade de|antes de|pra|para|tenta) dormir|sono").containsMatchIn(it) }?.let { Corpo.dormiu(mundoId, it) }
    }

    /** Liga ou tira do carregador pelo app, sem gastar uma narração. [modo]: «tomada», «powerbank» ou null (tirar). */
    fun definirCarregando(mundoId: String, item: String, modo: String?) {
        val e = _estados.value[mundoId] ?: return
        val k = nomeDoItem(item).lowercase()
        val bs = _baterias.value[mundoId] ?: return
        val b = bs.itens[k] ?: return
        if (modo == "powerbank" && bs.itens.none { (n, x) -> aparelho(n) == Aparelho.POWERBANK && x.pct > 0.5 }) {
            _aviso.value = "Você não tem powerbank com carga."
            return
        }
        val novo = b.copy(carregando = modo != null, noPowerbank = modo == "powerbank")
        _baterias.update { it + (mundoId to bs.copy(itens = bs.itens + (k to novo))) }
        _estados.update { m ->
            m + (mundoId to e.copy(inventario = e.inventario.map { if (nomeDoItem(it).lowercase() == k) reescreverBateria(it, novo) else it }))
        }
        _aviso.value = when (modo) {
            null -> "Tirou ${nomeDoItem(item).lowercase()} do carregador"
            else -> "${nomeDoItem(item).replaceFirstChar { it.uppercase() }} carregando" + (minutosParaEncher(mundoId, item)?.let { " · cheio em ~${textoMinutos(it)}" } ?: "")
        }
        gravar()
    }

    /** Quanto falta pra encher, em minutos da história (null se não está carregando). */
    fun minutosParaEncher(mundoId: String, item: String): Int? {
        val k = nomeDoItem(item).lowercase()
        val b = _baterias.value[mundoId]?.itens?.get(k) ?: return null
        if (!b.carregando) return null
        val tipo = aparelho(k) ?: return null
        val taxa = if (b.noPowerbank) tipo.cargaPb else tipo.carga
        if (taxa <= 0) return null
        return ((100.0 - b.pct) / taxa).toInt().coerceAtLeast(0)
    }

    fun textoMinutos(m: Int) = if (m >= 60) "${m / 60}h${if (m % 60 >= 5) "%02d".format(m % 60) else ""}" else "$m min"


    fun bateriaDe(mundoId: String, item: String): Bateria? = _baterias.value[mundoId]?.itens?.get(nomeDoItem(item).lowercase())

    /** Bateria do celular do personagem (pra tela do celular). */
    fun bateriaDoCelular(mundoId: String): Bateria? =
        _baterias.value[mundoId]?.itens?.entries?.firstOrNull { aparelho(it.key) == Aparelho.CELULAR }?.value

    // ───────────── Relógio ─────────────

    /**
     * Separador de dia das conversas: «Hoje», «Ontem», «Terça» (até 6 dias) ou a data do jogo.
     * [quando] é o minuto absoluto da mensagem; null se ela não tem registro.
     */
    fun rotuloDoDia(mundoId: String, quando: Long): String? {
        if (quando < 0) return null
        val agora = agoraAbsoluto(mundoId)
        val diaMsg = quando / 1440
        val diff = (agora / 1440 - diaMsg).toInt()
        if (diff <= 0) return "Hoje"
        if (diff == 1) return "Ontem"
        val semanaHoje = dia(_estados.value[mundoId]?.hora.orEmpty())
        if (diff < 7 && semanaHoje != null) {
            return DIAS[((semanaHoje - diff) % 7 + 7) % 7].replaceFirstChar { it.uppercase() }
        }
        MundoVivo.hoje(mundoId, diaMsg.toInt())?.let { return MundoVivo.dataPorExtenso(it).replaceFirstChar { c -> c.uppercase() } }
        return "Há $diff dias"
    }

    private val DIAS = listOf("domingo", "segunda", "terça", "quarta", "quinta", "sexta", "sábado")

    /** «terça, 23:50» + 20 → «quarta, 00:10». Sem dia na hora, só troca o horário. */
    fun somarMinutos(hora: String, n: Int): String? {
        val m = minutos(hora) ?: return null
        var total = m + n
        var d = dia(hora)
        while (total >= 24 * 60) {
            total -= 24 * 60
            d = d?.let { (it + 1) % 7 }
        }
        val hh = "%02d:%02d".format(total / 60, total % 60)
        return if (d != null) "${DIAS[d]}, $hh" else Regex("\\b\\d{1,2}\\s*(?::|h)\\s*(\\d{2})?").replaceFirst(hora, hh)
    }

    // ───────────── Relógio do mundo (o tempo anda sozinho enquanto você joga) ─────────────

    private val avisados = mutableSetOf<String>()
    private var semMensagemDesde = 0
    private var minutoFracao = 0.0
    private var gastoEnergia = 0

    /**
     * Roda enquanto a tela do mundo está aberta e o app em primeiro plano: a hora anda
     * (no ritmo escolhido), as baterias acompanham, a agenda avisa e as pessoas às vezes puxam assunto.
     */
    suspend fun rodarRelogio(mundoId: String) {
        while (true) {
            kotlinx.coroutines.delay(15_000)
            val ritmo = PrefsRepository.roleplayRitmo.value
            if (ritmo <= 0 || _gerando.value != null) continue
            if (_mundos.value.firstOrNull { it.id == mundoId }?.jogo != true) continue
            minutoFracao += ritmo * 0.25
            val n = minutoFracao.toInt()
            if (n <= 0) continue
            minutoFracao -= n
            avancarRelogio(mundoId, n)
        }
    }

    private fun avancarRelogio(mundoId: String, n: Int) {
        val e = _estados.value[mundoId] ?: return
        val nova = somarMinutos(e.hora, n) ?: return
        // Cansaço: 1 ponto de energia a cada 20 minutos acordado.
        gastoEnergia += n
        val energia = e.energia?.let { en -> (en - gastoEnergia / 20).coerceAtLeast(0).also { gastoEnergia %= 20 } }
        val e2 = atualizarBaterias(mundoId, e.copy(hora = nova, energia = energia ?: e.energia))
        _estados.update { it + (mundoId to e2) }
        passarDiasDaVida(mundoId, e.hora, nova, n)
        if (Vida.estaNoTrabalho(Vida.de(mundoId), e2.local, dia(nova), minutos(nova))) Vida.marcarTrabalho(mundoId, null)
        entregarCartas(mundoId)
        entregarPedidos(mundoId)
        Corpo.passar(mundoId, n, agoraAbsoluto(mundoId))?.let { _aviso.value = it }
        // Agenda: avisa uma vez quando falta pouco.
        val agora = minutos(nova)
        if (agora != null) {
            e2.compromissos.forEach { c ->
                val m = minutos(c) ?: return@forEach
                val d = dia(c)
                if (d != null && dia(nova) != null && d != dia(nova)) return@forEach
                val falta = m - agora
                val k = "$mundoId|$c"
                if (falta in 0..15 && k !in avisados) {
                    avisados += k
                    _aviso.value = if (falta == 0) "Agora: $c" else "Em $falta min: $c"
                }
                // Furou: passou 10 min e a pessoa do compromisso não está com você. Ela manda mensagem.
                val kf = "$mundoId|furou|$c"
                if (falta in -60..-10 && kf !in avisados) {
                    avisados += kf
                    val cel = celular(mundoId)
                    val quem = (cel.contatos + cel.conversas.keys).distinctBy { it.lowercase() }.firstOrNull { n ->
                        val primeiro = n.substringBefore(' ')
                        primeiro.length >= 3 && Regex("\\b" + Regex.escape(primeiro) + "\\b", RegexOption.IGNORE_CASE).containsMatchIn(c)
                    }
                    if (quem != null && !pertoDeVoce(mundoId, quem) && "$mundoId|$quem" !in _digitando.value) {
                        _aviso.value = "Atrasado: $c"
                        responderPeloCelular(mundoId, quem, iniciativa = true, furou = c)
                    }
                }
            }
        }
        bateriaDoCelular(mundoId)?.let { b ->
            val k = "$mundoId|bateria${b.inteiro / 5}"
            if (!b.carregando && b.inteiro in listOf(15, 5) && k !in avisados) {
                avisados += k
                _aviso.value = "Bateria do celular em ${b.inteiro}%"
            }
        }
        if ((bateriaDoCelular(mundoId)?.inteiro ?: 100) > 0) iniciativaDaRotina(mundoId, e2)
        // De vez em quando alguém puxa conversa.
        semMensagemDesde += n
        if (PrefsRepository.roleplayIniciativa.value && semMensagemDesde >= 90 && random.nextInt(100) < 20) {
            semMensagemDesde = 0
            val cel = celular(mundoId)
            val ocupados = _digitando.value
            val candidatos = cel.contatos.filter { c ->
                "$mundoId|$c" !in ocupados && cel.conversas[c].orEmpty().lastOrNull()?.deMim != false && !pertoDeVoce(mundoId, c) &&
                    (cel.conversas[c].orEmpty().isNotEmpty() || e2.relacoes.any { it.contains(c.substringBefore(' '), ignoreCase = true) })
            }
            val celularVivo = (bateriaDoCelular(mundoId)?.inteiro ?: 100) > 0
            if (candidatos.isNotEmpty() && celularVivo) responderPeloCelular(mundoId, candidatos[random.nextInt(candidatos.size)], iniciativa = true)
        }
        gravar()
    }

    // ───────────── Vida: salário, faltas e contas pelo relógio ─────────────

    private val SALARIO = Regex("sal[aá]rio|holerite|pagamento do (trabalho|m[eê]s)|quinzena|ordenado|soldo", RegexOption.IGNORE_CASE)

    /**
     * Quantas meias-noites passaram de [antes] pra [depois]. Usa o dia da semana quando os dois têm;
     * senão, hora que «voltou» = virou o dia. [minutosPassados] ajuda quando o relógio andou muito.
     */
    private fun viradasDeDia(antes: String, depois: String, minutosPassados: Int? = null): Int {
        if (antes.isBlank() || depois.isBlank()) return 0
        val ma = minutos(antes)
        val md = minutos(depois)
        val da = dia(antes)
        val dd = dia(depois)
        if (da != null && dd != null) {
            val d = (dd - da + 7) % 7
            if (d > 0) return d
            // Mesmo dia da semana: só virou se a hora voltou (passou uma semana inteira).
            return if (ma != null && md != null && md < ma) 7 else 0
        }
        if (ma == null || md == null) return 0
        val porRelogio = minutosPassados?.let { (ma + it) / 1440 }
        return porRelogio ?: if (md < ma) 1 else 0
    }

    private fun passarDiasDaVida(mundoId: String, horaAntes: String, horaDepois: String, minutosPassados: Int? = null) {
        val n = viradasDeDia(horaAntes, horaDepois, minutosPassados)
        if (n <= 0) return
        val (lancamentos, avisosVida) = Vida.virarDias(mundoId, n, dia(horaAntes))
        val atual = _mundos.value.firstOrNull { it.id == mundoId }?.epocaReal == Epoca.ATUAL
        val temCel = _mundos.value.firstOrNull { it.id == mundoId }?.temCelular != false
        val (rendas, avisosInv) = Investimentos.virarDias(mundoId, Vida.de(mundoId).dia, n, temCel)
        val avisos = MundoVivo.novoDia(mundoId, Vida.de(mundoId).dia, atual) + avisosVida + avisosInv
        if (lancamentos.isNotEmpty() || rendas.isNotEmpty()) lancarDaVida(mundoId, lancamentos + rendas, horaDepois)
        sincronizarTrabalho(mundoId)
        if (avisos.isNotEmpty()) _aviso.value = avisos.take(3).joinToString(" · ")
    }

    /** Salário e contas entram no banco como movimentos de verdade. */
    private fun lancarDaVida(mundoId: String, lancamentos: List<Pair<Long, String>>, hora: String) {
        val c = celular(mundoId)
        var contas = c.contas.ifEmpty { listOf(Conta(if (_mundos.value.firstOrNull { it.id == mundoId }?.temCelular != false) "Conta principal" else "Bolsa", 0)) }
        val alvo = contas.firstOrNull { it.nome != "Carteira" } ?: contas.first()
        val extrato = c.extrato.toMutableList()
        lancamentos.forEach { (v, desc) ->
            contas = contas.map { if (it.nome == alvo.nome) it.copy(centavos = it.centavos + v) else it }
            extrato += Movimento(novaId(), alvo.nome, v, desc, hora)
        }
        aplicarBanco(mundoId, contas, extrato)
    }

    /** O app mudou o emprego (promoção, demissão, contratação): o «trabalho» do estado passa a ser o texto do app. */
    private fun sincronizarTrabalho(mundoId: String) {
        val t = Vida.sincronizarTexto(mundoId, moeda(mundoId)).orEmpty()
        _estados.update { m -> m[mundoId]?.let { if (it.trabalho != t) m + (mundoId to it.copy(trabalho = t)) else m } ?: m }
    }

    private val MOV_DO_APP = Regex("^(Pix enviado|Pix recebido|Transferência|Aplicação|Resgate|Compra ·|Estorno ·)", RegexOption.IGNORE_CASE)

    /** Conta de onde sai e pra onde volta o dinheiro dos investimentos. */
    private fun contaPrincipal(c: Celular) = c.contas.firstOrNull { it.nome != "Carteira" && !ehLimite(it.nome) } ?: c.contas.firstOrNull { !ehLimite(it.nome) }

    /** Aplica pelo app do banco. Devolve o erro, se tiver. */
    fun aplicarInvestimento(mundoId: String, ativo: Investimentos.Ativo, valor: String): String? {
        val v = centavosDe(valor)?.takeIf { it > 0 } ?: return "Valor inválido."
        if (v < ativo.minimo) return "O mínimo é ${emReais(ativo.minimo, moeda(mundoId))}."
        val c = celular(mundoId)
        val conta = contaPrincipal(c) ?: return "Você ainda não tem conta. Defina o saldo em «Ajustar»."
        if (conta.centavos < v) return "Saldo insuficiente em ${conta.nome} (${emReais(conta.centavos, moeda(mundoId))})."
        val hora = _estados.value[mundoId]?.hora.orEmpty()
        aplicarBanco(
            mundoId,
            c.contas.map { if (it.nome == conta.nome) it.copy(centavos = it.centavos - v) else it },
            c.extrato + Movimento(novaId(), conta.nome, -v, "Aplicação · ${ativo.nome}", hora),
        )
        Investimentos.aplicar(mundoId, ativo, v)
        _aviso.value = "Aplicado: ${emReais(v, moeda(mundoId))} em ${ativo.nome}"
        return null
    }

    /** Resgata (valor vazio = tudo). Devolve o erro, se tiver. */
    fun resgatarInvestimento(mundoId: String, ativo: Investimentos.Ativo, valor: String): String? {
        val pedido = if (valor.isBlank()) Long.MAX_VALUE else centavosDe(valor)?.takeIf { it > 0 } ?: return "Valor inválido."
        val sai = Investimentos.resgatar(mundoId, ativo.id, pedido)
        if (sai <= 0) return "Nada aplicado aí."
        val c = celular(mundoId)
        val conta = contaPrincipal(c) ?: Conta(if (_mundos.value.firstOrNull { it.id == mundoId }?.temCelular != false) "Conta principal" else "Bolsa", 0)
        val contas = if (c.contas.any { it.nome == conta.nome }) c.contas else c.contas + conta
        val hora = _estados.value[mundoId]?.hora.orEmpty()
        aplicarBanco(
            mundoId,
            contas.map { if (it.nome == conta.nome) it.copy(centavos = it.centavos + sai) else it },
            c.extrato + Movimento(novaId(), conta.nome, sai, "Resgate · ${ativo.nome}", hora),
        )
        _aviso.value = "Resgatado: ${emReais(sai, moeda(mundoId))} de ${ativo.nome}"
        return null
    }

    /** Quem pode indicar ele pra uma vaga: alguém com relação 70+. */
    fun indicacao(mundoId: String): String? =
        _estados.value[mundoId]?.relacoes.orEmpty().firstNotNullOfOrNull { r ->
            val m = Regex("^(.+?)\\s+(\\d{1,3})\\b").find(r.trim()) ?: return@firstNotNullOfOrNull null
            if ((m.groupValues[2].toIntOrNull() ?: 0) >= 70) m.groupValues[1].trim() else null
        }

    fun vagas(mundoId: String): List<Carreira.Vaga> {
        val atual = _mundos.value.firstOrNull { it.id == mundoId }?.temCelular != false
        return Carreira.vagas(mundoId, Vida.de(mundoId), atual)
    }

    /** Candidatura pelo app: o app rola a chance; o narrador conta o resultado na próxima cena. */
    fun candidatar(mundoId: String, vaga: Carreira.Vaga) {
        val frase = Carreira.candidatar(mundoId, vaga, indicacao(mundoId))
        sincronizarTrabalho(mundoId)
        _aviso.value = frase
        gravar()
    }

    /** Minutos de jogo entre duas horas da história (contando viradas de dia). */
    private fun minutosEntreHoras(a: String, b: String): Int {
        val ma = minutos(a) ?: return 0
        val mb = minutos(b) ?: return 0
        val v = viradasDeDia(a, b)
        return (v * 1440 + mb - ma).coerceAtLeast(0)
    }

    /** Fome, sono, ferimentos e compras deste turno. */
    private fun atualizarCorpo(mundoId: String, novo: Estado, horaAntes: String?, horaDepois: String, antigo: Boolean) {
        val agora = agoraAbsoluto(mundoId)
        if (horaAntes != null) Corpo.passar(mundoId, minutosEntreHoras(horaAntes, horaDepois), agora)?.let { _aviso.value = it }
        if (novo.comeu.isNotBlank()) Corpo.comeu(mundoId, novo.comeu)
        if (novo.dormiu.isNotBlank()) Corpo.dormiu(mundoId, novo.dormiu)
        else if (horaAntes != null) {
            // Pulou 5 h ou mais atravessando a madrugada (ou em casa): ele dormiu, mesmo sem o narrador marcar.
            val pulo = minutosEntreHoras(horaAntes, horaDepois)
            val de = minutos(horaAntes) ?: -1
            val ate = minutos(horaDepois) ?: -1
            val noite = (de >= 20 * 60 || de in 0 until 5 * 60) && ate in 4 * 60..13 * 60
            if (pulo >= 5 * 60 && (noite || ehMoradia(novo.local.ifBlank { _estados.value[mundoId]?.local.orEmpty() }))) Corpo.dormiu(mundoId, "${pulo / 60}h")
        }
        if (novo.ferimentos.isNotEmpty()) Corpo.ferimentos(mundoId, novo.ferimentos, agora)
        if (novo.compras.isNotEmpty()) {
            val cobrancas = novo.compras.mapNotNull { item ->
                val (v, comida) = Corpo.preco(item, !antigo) ?: return@mapNotNull null
                if (comida && novo.comeu.isBlank()) Corpo.comeu(mundoId, item)
                -v to item.replaceFirstChar { it.uppercase() }
            }
            if (cobrancas.isNotEmpty() && saldoDefinido(celular(mundoId))) lancarDaVida(mundoId, cobrancas, horaDepois)
        }
    }

    /** Minutos absolutos do jogo (dia da Vida + hora), pro correio. */
    /** Minuto absoluto do jogo agora (dia da Vida × 1440 + hora). */
    fun agoraAbsoluto(mundoId: String): Long =
        Vida.de(mundoId).dia * 1440L + (minutos(_estados.value[mundoId]?.hora.orEmpty()) ?: 720)

    /** Cartas cujo tempo de viagem passou: a resposta chega agora. */
    private fun entregarCartas(mundoId: String) {
        val chegaram = MundoVivo.cartasQueChegaram(mundoId, agoraAbsoluto(mundoId))
        chegaram.forEach { c -> responderPeloCelular(mundoId, c, deNovoAgora = true) }
        if (chegaram.isNotEmpty()) _aviso.value = "Chegou carta de " + chegaram.joinToString(" e ")
    }

    /** Depois de cada <estado>: emprego, custos, expediente, presença no trabalho e viradas de dia. */
    private fun atualizarVida(mundoId: String, novo: Estado, junto: Estado, anterior: Estado?) {
        Vida.limparEventos(mundoId)
        val v = Vida.de(mundoId)
        val trabalho = novo.trabalho.ifBlank { if (v.emprego == null) junto.trabalho else "" }.takeIf { it.isNotBlank() }
        Vida.aoNovoEstado(mundoId, trabalho, novo.custos)
        MundoVivo.aoNovasRotinas(mundoId, novo.rotinas)
        MundoVivo.aoAniversarios(mundoId, novo.aniversarios)
        if (novo.data.isNotBlank()) MundoVivo.aoNovaData(mundoId, novo.data, v.dia)
        var horaFinal = junto.hora
        val mundo = _mundos.value.firstOrNull { it.id == mundoId }
        MundoVivo.lerDeslocamento(novo.deslocamento, mundo?.epocaReal == Epoca.ATUAL)?.let { (mins, custo, meio) ->
            if (custo > 0 && saldoDefinido(celular(mundoId))) lancarDaVida(mundoId, listOf(-custo to meio), junto.hora)
            // A viagem leva o tempo que leva: se o narrador adiantou menos, o app completa.
            val ma = anterior?.hora?.let { minutos(it) }
            val md = minutos(junto.hora)
            if (anterior != null && ma != null && md != null && viradasDeDia(anterior.hora, junto.hora) == 0 && md - ma < mins) {
                somarMinutos(anterior.hora, mins)?.let { h ->
                    horaFinal = h
                    _estados.update { m -> m[mundoId]?.let { m + (mundoId to it.copy(hora = h)) } ?: m }
                }
            }
        }
        if (anterior != null) passarDiasDaVida(mundoId, anterior.hora, horaFinal)
        entregarCartas(mundoId)
        atualizarCorpo(mundoId, novo, anterior?.hora, horaFinal, mundo?.epocaReal != Epoca.ATUAL && mundo?.epocaReal != Epoca.FUTURO)
        if (mundo?.temCelular != false) novo.grupos.forEach { entrarEmGrupo(mundoId, it) }
        val horas = Regex("(\\d+(?:[.,]\\d+)?)\\s*h").find(novo.expediente.lowercase())?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
        if (novo.expediente.isNotBlank()) Vida.marcarTrabalho(mundoId, horas)
        else if (Vida.estaNoTrabalho(Vida.de(mundoId), junto.local, dia(junto.hora), minutos(junto.hora))) Vida.marcarTrabalho(mundoId, null)
    }

    /** Minutos desde 00:00 de «14:52», «14h», «14h30» (null se não tiver hora). */
    fun minutos(texto: String): Int? {
        val m = Regex("\\b(\\d{1,2})\\s*(?::|h)\\s*(\\d{2})?").find(texto) ?: return null
        val h = m.groupValues[1].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
        return h * 60 + (m.groupValues[2].toIntOrNull() ?: 0)
    }

    private fun dia(texto: String): Int? {
        val t = semAcento(texto.lowercase())
        return DIAS.indexOfFirst { t.contains(semAcento(it)) }.takeIf { it >= 0 }
    }

    /** Compromissos atrasados e os que estão pra acontecer (até 45 min), pela hora da história. */
    fun situacaoAgenda(e: Estado): Pair<List<String>, List<String>> {
        val agora = minutos(e.hora) ?: return emptyList<String>() to emptyList()
        val hoje = dia(e.hora)
        val atrasados = mutableListOf<String>()
        val logo = mutableListOf<String>()
        e.compromissos.forEach { c ->
            val m = minutos(c) ?: return@forEach
            val d = dia(c)
            if (d != null && hoje != null && d != hoje) return@forEach
            when {
                m < agora -> atrasados += c
                m - agora <= 45 -> logo += c
            }
        }
        return atrasados to logo
    }

    /** O próximo compromisso, pra barra. */
    fun proximoCompromisso(e: Estado): String? = e.compromissos.firstOrNull()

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

    /** Deixa o tempo da história passar (sem fala do usuário): «1 hora», «até a noite», «dormir até amanhã». */
    fun passarTempo(mundoId: String, quanto: String) {
        if (_gerando.value != null) return
        narrar(
            mundoId,
            pedido = "[O usuário deixa o tempo passar: $quanto. Avance a hora exatamente isso a partir da hora atual. " +
                "Conte em poucas linhas o que acontece nesse intervalo, de forma concreta (mensagens que chegam, gente que " +
                "passa, fome, cansaço ou descanso, o lugar mudando com a hora). Se ele dormiu, energia volta. Se perdeu algum " +
                "compromisso no caminho, mostre. Termine no presente, num ponto em que ele possa agir.]",
        )
    }

    /**
     * Como o jogo estava logo antes de uma narração entrar: estado, banco, bateria, XP. Refazer ou
     * apagar essa narração volta tudo isso (mensagens do celular ficam: elas aconteceram).
     */
    private data class Instantaneo(
        val estado: Estado?,
        val contas: List<Conta>,
        val extrato: List<Movimento>,
        val baterias: Baterias?,
        val jogador: Jogador?,
        val progresso: Progresso?,
        val vida: Vida.EstadoVida?,
        val ficha: FichaDoTurno.Dados?,
        val vivo: MundoVivo.Dados?,
        val corpo: Corpo.Dados?,
        val investimentos: Investimentos.Dados?,
    )

    /** Por mundo: id da narração → como estava antes dela. Só as últimas, em memória. */
    private val instantaneos = mutableMapOf<String, LinkedHashMap<String, Instantaneo>>()

    private fun tirarInstantaneo(mundoId: String): Instantaneo {
        val c = celular(mundoId)
        return Instantaneo(
            _estados.value[mundoId], c.contas, c.extrato, _baterias.value[mundoId], _jogadores.value[mundoId], _progressos.value[mundoId],
            Vida.vidas.value[mundoId],
            FichaDoTurno.dados.value[mundoId],
            MundoVivo.dados.value[mundoId],
            Corpo.dados.value[mundoId],
            Investimentos.dados.value[mundoId],
        )
    }

    private fun guardarInstantaneo(mundoId: String, falaId: String, i: Instantaneo) {
        val m = instantaneos.getOrPut(mundoId) { LinkedHashMap() }
        m[falaId] = i
        while (m.size > 12) m.remove(m.keys.first())
    }

    /** Volta o jogo pra antes da narração [falaId], se ela for a última e a gente tiver como estava. */
    private fun desfazerEstadoDe(mundoId: String, falaId: String) {
        val falas = _sessoes.value[mundoId].orEmpty()
        val ultimaNarracao = falas.lastOrNull { ehNarracao(it) }?.id
        if (falaId != ultimaNarracao) return
        val i = instantaneos[mundoId]?.remove(falaId) ?: return
        _estados.update { m -> if (i.estado != null) m + (mundoId to i.estado) else m - mundoId }
        _celulares.update { m -> m + (mundoId to celular(mundoId).copy(contas = i.contas, extrato = i.extrato)) }
        _baterias.update { m -> if (i.baterias != null) m + (mundoId to i.baterias) else m - mundoId }
        _jogadores.update { m -> if (i.jogador != null) m + (mundoId to i.jogador) else m - mundoId }
        _progressos.update { m -> if (i.progresso != null) m + (mundoId to i.progresso) else m - mundoId }
        Vida.restaurar(mundoId, i.vida)
        FichaDoTurno.restaurar(mundoId, i.ficha)
        MundoVivo.restaurar(mundoId, i.vivo)
        Corpo.restaurar(mundoId, i.corpo)
        Investimentos.restaurar(mundoId, i.investimentos)
    }

    fun refazer(mundoId: String) {
        if (_gerando.value != null) return
        val falas = _sessoes.value[mundoId].orEmpty()
        val i = falas.indexOfLast { it.doUsuario || ehNarracao(it) }
        if (i < 0) return comecar(mundoId)
        val ultima = falas[i]
        if (!ultima.doUsuario) {
            // Sai a narração e os gestos que reagiam a ela. Mensagens de celular ficam: elas aconteceram.
            desfazerEstadoDe(mundoId, ultima.id)
            desfazerMemoriaDesde(mundoId, i)
            _sessoes.update { s ->
                s + (mundoId to s[mundoId].orEmpty().filterIndexed { k, f -> k < i || (k > i && f.falanteId != GESTO) })
            }
        }
        if (_sessoes.value[mundoId].orEmpty().none { it.doUsuario || ehNarracao(it) }) comecar(mundoId) else narrar(mundoId)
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
        // Dado do turno: o narrador usa se a ação do usuário tiver chance real de dar errado.
        val dado = if (mundo.jogo && falas.lastOrNull { it.doUsuario || ehNarracao(it) }?.doUsuario == true) 1 + random.nextInt(20) else null
        _gerando.value = Gerando(mundoId, "")
        job = scope.launch {
            // Memória com busca: com lembranças guardadas, vai menos história bruta e só o que importa.
            val usarBusca = Lembrancas.de(mundoId).size >= 8
            val orcamento = if (usarBusca) ORCAMENTO_COM_BUSCA else ORCAMENTO_HISTORICO
            val inicio = inicioDoHistorico(falas, orcamento)
            val recordacoes = if (usarBusca) {
                val consulta = falas.takeLast(2).joinToString("\n") { semEstado(it.texto).takeLast(800) } + "\n" + (pedido ?: "")
                val presentes = _estados.value[mundoId]?.presentes.orEmpty()
                val emCena = _pessoas.value[mundoId].orEmpty().map { it.nome }.filter { n ->
                    Conhecimento.cita(consulta, n) || presentes.any { mesmaPessoa(it, n) }
                }
                // «sabem» de lembrança de cena = quem estava lá de verdade (o modelo de memória às vezes punha quem foi só citado).
                val ouv = runCatching { testemunhas(mundoId, falas).second }.getOrDefault(emptyList())
                val achadas = runCatching { Lembrancas.buscar(mundoId, consulta, 10, antesDe = inicio, emCena = emCena) }.getOrDefault(emptyList())
                    .map { l ->
                        if (l.tipo != "cena" || l.ordem !in ouv.indices) l
                        else l.copy(quem = (ouv[l.ordem] + ouv.getOrNull(l.ordem - 1).orEmpty()).distinctBy { it.lowercase() })
                    }
                // Lembranças longas: capítulos antigos que voltaram à tona (os 6 últimos já vão inteiros).
                val recentes = _memorias.value[mundoId]?.capitulos.orEmpty().takeLast(6).toSet()
                val capitulos = runCatching {
                    Lembrancas.buscar(mundoId, consulta, 2, tipos = setOf("capitulo"), fora = recentes)
                }.getOrDefault(emptyList())
                buildString {
                    append(Lembrancas.texto(achadas))
                    val cenas = cenasOriginais(falas, achadas, inicio, 2)
                    if (cenas.isNotBlank()) append("\n\nComo foi de verdade (trechos originais das lembranças mais importantes):\n").append(cenas)
                    if (capitulos.isNotEmpty()) {
                        append("\n\nCapítulos antigos que têm a ver com agora (completos):\n")
                        append(capitulos.joinToString("\n\n") { it.texto })
                    }
                }
            } else ""
            val mensagens = montarPrompt(mundo, falas, pedido, dado, orcamento, recordacoes)
            val texto = StringBuilder()
            OpenRouterClient.streamComChave(
                chave,
                modelo,
                mensagens,
                temperatura = 0.72,
                extras = mapOf(
                    "repetition_penalty" to 1.02,
                    "frequency_penalty" to 0.05,
                    "presence_penalty" to 0.1,
                    "min_p" to 0.05,
                    "max_tokens" to 2200,
                    "reasoning" to RoleplayRepository.semRaciocinio(),
                    "usage" to JSONObject().put("include", true),
                ),
                onUso = { custo, tokens -> custoPendente[mundoId] = custo to tokens },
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

    /** Custo da narração que está chegando (vem no fim do stream, antes de ela entrar na história). */
    private val custoPendente = java.util.concurrent.ConcurrentHashMap<String, Pair<Double, Int>>()

    private val _custos = MutableStateFlow<Map<String, Pair<Double, Int>>>(emptyMap())
    /** Por narração (id da fala): quanto custou na sua chave (US$) e quantos tokens. Só desta abertura do app. */
    val custos: StateFlow<Map<String, Pair<Double, Int>>> = _custos.asStateFlow()

    /**
     * O narrador às vezes repete na cena a mesma mensagem de celular (duas, três vezes) ou reescreve uma que já
     * está no celular. Fica só a primeira vez, e o que já está na conversa não volta pra cena.
     */
    private fun semMensagensRepetidas(mundoId: String, texto: String): String {
        val cel = celular(mundoId)
        val vistas = mutableListOf<String>()
        val linhas = texto.lines().filter { l ->
            val m = MSG_NA_NARRACAO.matchEntire(l) ?: return@filter true
            val nome = m.groupValues[1].trim()
            val msg = m.groupValues[2].trim().trim('"', '“', '”', '«', '»').replace("**", "").trim()
            if (msg.isBlank()) return@filter true
            val chave = (cel.conversas.keys + cel.contatos).firstOrNull { it.substringBefore(' ').equals(nome.substringBefore(' '), ignoreCase = true) }
            val naConversa = chave?.let { c -> cel.conversas[c].orEmpty().takeLast(20).map { it.texto } }.orEmpty()
            val repetida = repetida(msg, vistas) || repetida(msg, naConversa)
            vistas += msg
            !repetida
        }
        // O narrador às vezes reescreve a sua fala como se fosse dele («**Ethan:** "Olá, minha sogra…"»). Sai.
        val suaFala = _sessoes.value[mundoId].orEmpty().lastOrNull { it.doUsuario || ehNarracao(it) }?.takeIf { it.doUsuario }?.texto.orEmpty()
            .replace(Regex("\\*[^*]*\\*"), " ")
        val semEco = if (suaFala.isBlank()) linhas else linhas.filterNot { l ->
            val m = FALA_COM_NOME.find(l) ?: return@filterNot false
            val dita = l.substring(m.range.last + 1).replace(Regex("\\*[^*]*\\*"), " ").trim()
            dita.length >= 12 && (m.groupValues[1].trim().lowercase() in setOf("você", "voce", "eu") || repetida(dita, listOf(suaFala)))
        }
        return semEco.joinToString("\n").replace(Regex("\n{3,}"), "\n\n")
    }

    private val FALA_COM_NOME = Regex("^\\s*\\*\\*([^*:\\n]{2,40}):\\*\\*")

    private fun anexar(mundoId: String, texto: String) {
        val t = semMensagensRepetidas(mundoId, RoleplayRepository.semOutrosAlfabetos(texto).trim()).trim()
        if (t.isEmpty()) { custoPendente.remove(mundoId); return }
        val antes = tirarInstantaneo(mundoId)
        val falaId = novaId()
        custoPendente.remove(mundoId)?.let { c -> _custos.update { it + (falaId to c) } }
        guardarInstantaneo(mundoId, falaId, antes)
        val novo = lerEstado(t)
        if (novo != null) aplicarEstado(mundoId, novo)
        else if (_mundos.value.firstOrNull { it.id == mundoId }?.jogo == true) completarEstado(mundoId, t)
        sincronizarMensagensDaNarracao(mundoId, t)
        val falaUsuario = _sessoes.value[mundoId].orEmpty().lastOrNull { it.doUsuario || ehNarracao(it) }?.takeIf { it.doUsuario }?.texto.orEmpty()
        val vazamentos = conferirNarracao(mundoId, t, falaUsuario, antes.estado)
        runCatching { carregarPelaCena(mundoId, t, falaUsuario) }
        runCatching { if (novo?.contatos.isNullOrEmpty()) contatosPelaCena(mundoId, t, falaUsuario) }
        runCatching { if (novo?.comeu.isNullOrBlank() && novo?.dormiu.isNullOrBlank()) comerEDormirPelaCena(mundoId, t, falaUsuario) }
        _sessoes.update { s -> s + (mundoId to s[mundoId].orEmpty() + Fala(falaId, false, t)) }
        corrigirVazamentos(mundoId, falaId, vazamentos)
        atualizarPessoas(mundoId, t, falaUsuario)
        espalharNoticias(mundoId)
        atualizarMural(mundoId)
        gravar()
        val total = _sessoes.value[mundoId].orEmpty().size
        val lembradas = _memorias.value[mundoId]?.lembradas ?: 0
        if (total - lembradas >= INTERVALO_MEMORIA) atualizarMemoria(mundoId)
    }

    /**
     * Narrador assistido: registra perguntas e confere a narração (anota os deslizes). Devolve os vazamentos:
     * alguém falou um valor que foi dito longe dela (o app corrige a fala logo depois).
     */
    private fun conferirNarracao(mundoId: String, narracao: String, falaUsuario: String, antes: Estado?): List<Conhecimento.Vazamento> {
        val vazamentos = runCatching {
            Conhecimento.vazamentos(semEstado(narracao), trechos(_sessoes.value[mundoId].orEmpty()), conhecidos(mundoId)) { extrasDe(mundoId, it) }
        }.getOrDefault(emptyList())
        runCatching {
            val depois = _estados.value[mundoId]
            val ultimaAntes = _sessoes.value[mundoId].orEmpty().lastOrNull { ehNarracao(it) }?.texto?.let { semEstado(it) }.orEmpty()
            val extras = mutableListOf<Pair<String, String>>()
            if (antes != null && depois != null) {
                val ma = minutos(antes.hora)
                val md = minutos(depois.hora)
                val mesmoDia = dia(antes.hora) == dia(depois.hora) || dia(antes.hora) == null || dia(depois.hora) == null
                if (ma != null && md != null && mesmoDia && md < ma && ma - md in 1..360) {
                    extras += "hora" to "A hora voltou: ${antes.hora} → ${depois.hora}"
                }
            }
            lerEstado(narracao)?.movimentos?.filter { it.trim().startsWith("+") }?.forEach { m ->
                val v = centavosDe(m) ?: return@forEach
                if (v >= 100_000_00L) extras += "dinheiro" to "Entrada grande: ${m.take(80)}"
            }
            FichaDoTurno.lacosDitos(falaUsuario, ultimaAntes, antes?.presentes, vinculos(mundoId)).forEach { (nome, laco) ->
                if (pessoa(mundoId, nome) != null) definirVinculo(mundoId, nome, laco)
            }
            RoleplayRepository.palavrasEmIngles(semEstado(narracao)).takeIf { it.isNotEmpty() }?.let {
                extras += "ingles" to "Palavras em inglês: " + it.joinToString(", ")
            }
            vazamentos.forEach { v ->
                extras += "vazamento" to "${v.quem} falou ${v.valor.texto} sem ter como saber (foi dito longe: ${v.origem.take(100)})"
            }
            FichaDoTurno.aposNarracao(
                mundoId, semEstado(narracao), falaUsuario, ultimaAntes, antes?.presentes, depois?.presentes, extras, vinculos(mundoId),
            )
        }
        return vazamentos
    }

    /**
     * Alguém falou na cena um valor que não tinha como saber (foi dito longe dela, ou só no celular com outra
     * pessoa). Um modelo reescreve SÓ essas falas, sem o número; o resto da narração fica igual. Se a reescrita
     * vier ruim (sem o formato, ou ainda com o valor), a fala fica como estava e o deslize segue anotado.
     */
    private fun corrigirVazamentos(mundoId: String, falaId: String, vazamentos: List<Conhecimento.Vazamento>) {
        if (vazamentos.isEmpty()) return
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModeloMemoria.value.ifBlank { PrefsRepository.roleplayModelo.value }
        if (chave.isBlank() || modelo.isBlank()) return
        val porLinha = vazamentos.groupBy { it.linha }
        val linhas = porLinha.keys.toList()
        val pedido = buildString {
            append("Numa cena de roleplay, estas falas citam um valor que o personagem NÃO tem como saber: o número foi dito ")
            append("longe dele (ou só no celular com outra pessoa). Reescreva cada linha sem o valor: a pessoa fala do assunto ")
            append("por alto, pergunta quanto é, ou simplesmente não cita número. Mantenha o formato «**Nome:** \"fala\" *gesto*», ")
            append("o mesmo jeito de falar e o resto do sentido. Não acrescente informação nova. Português do Brasil.\n")
            append("Devolva SÓ um JSON: {\"linhas\": [\"linha 1 reescrita\", \"linha 2 reescrita\"]}, na mesma ordem.\n")
            linhas.forEachIndexed { i, l ->
                val vs = porLinha[l].orEmpty()
                append("\n").append(i + 1).append(". ").append(l)
                append("\n   (").append(vs.first().quem).append(" não sabe: ").append(vs.joinToString(", ") { it.valor.texto }).append(")")
            }
        }
        scope.launch {
            val resposta = runCatching {
                kotlinx.coroutines.withTimeoutOrNull(45_000) {
                    OpenRouterClient.chatComChave(
                        chave, modelo, listOf(ChatMessage("user", pedido)), temperatura = 0.3,
                        extras = mapOf("max_tokens" to 900, "reasoning" to RoleplayRepository.semRaciocinio()),
                    )
                }
            }.getOrNull().orEmpty()
            val novas = JsonTolerante.objeto(resposta)?.optJSONArray("linhas")?.let { a -> (0 until a.length()).map { a.optString(it).trim() } }
                ?: return@launch
            val trocas = linhas.mapIndexedNotNull { i, velha ->
                val nova = RoleplayRepository.semOutrosAlfabetos(novas.getOrNull(i).orEmpty()).trim()
                val proibidos = porLinha[velha].orEmpty().map { it.valor.centavos }.toSet()
                val ok = nova.startsWith("**") && nova.length >= 8 && Conhecimento.valores(nova).none { it.centavos in proibidos }
                if (ok) velha to nova else null
            }
            if (trocas.isEmpty()) return@launch
            var mudou = false
            _sessoes.update { s ->
                val l = s[mundoId].orEmpty()
                s + (mundoId to l.map { f ->
                    if (f.id != falaId) f else {
                        var t = f.texto
                        trocas.forEach { (velha, nova) -> if (t.contains(velha)) { t = t.replaceFirst(velha, nova); mudou = true } }
                        f.copy(texto = t)
                    }
                })
            }
            if (!mudou) return@launch
            gravar()
            trocas.forEach { (velha, _) ->
                porLinha[velha].orEmpty().firstOrNull()?.let { v ->
                    FichaDoTurno.registrar(mundoId, "corrigido", "Fala de ${v.quem} corrigida: não sabia ${v.valor.texto}")
                }
            }
        }
    }

    /**
     * O narrador às vezes não escreve o bloco <estado> (narração longa, corte por tamanho). Sem ele, o
     * celular, o banco e a agenda não andam. Aí um modelo lê a narração e escreve só o bloco.
     */
    private fun completarEstado(mundoId: String, narracao: String, depois: () -> Unit = {}) {
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModeloMemoria.value.ifBlank { PrefsRepository.roleplayModelo.value }
        if (chave.isBlank() || modelo.isBlank()) { depois(); return }
        val antes = _estados.value[mundoId] ?: Estado()
        val cel = celular(mundoId)
        val narracoesAntes = _sessoes.value[mundoId].orEmpty().count { ehNarracao(it) }
        val pedido = buildString {
            append("Leia a narração de um jogo e escreva SÓ o bloco de estado atualizado, nada mais. Copie o que não ")
            append("mudou do estado anterior. Valores de dinheiro sempre exatos, com números.")
            append("\n\nEstado anterior:")
            append("\nlocal: ").append(antes.local).append("\nhora: ").append(antes.hora).append("\nclima: ").append(antes.clima)
            append("\ndinheiro: ").append(if (saldoDefinido(cel)) textoDinheiro(cel.contas, moeda(mundoId)) else antes.dinheiro)
            append("\nenergia: ").append(antes.energia?.toString().orEmpty()).append("\nhumor: ").append(antes.humor)
            append("\ninventario: ").append(antes.inventario.joinToString("; "))
            append("\nrelacoes: ").append(antes.relacoes.joinToString("; "))
            append("\nobjetivos: ").append(antes.objetivos.joinToString("; "))
            append("\nagenda: ").append(antes.compromissos.joinToString("; ").ifBlank { "-" })
            append("\n\nNarração:\n").append(semEstado(narracao).takeLast(6000))
            append("\n\nRegras: se o saldo ainda não tinha número e a narração mostra quanto ele tem, escreva em «dinheiro» ")
            append("os valores exatos por conta (ex.: R$ 10.134,00 (Conta principal)). Se o saldo já tinha número, copie e ")
            append("liste em «movimentos» só gastos/entradas que ACONTECERAM nesta narração (ex.: -38,00 Lanche). ")
            append("«mensagens» só se alguém mandou mensagem de celular nesta narração (Nome: texto). «contatos» só se ")
            append("trocaram número. Use - quando não houver.")
            append(" «hora» com dia da semana, nunca antes da anterior; «passou» = quanto tempo a cena levou. «presentes» = quem ")
            append("está fisicamente com ele no fim. «comeu»/«dormiu»/«compras» só se aconteceu nesta narração.")
            append("\n\nFormato:\n<estado>\nlocal:\nhora:\npassou:\nclima:\ndinheiro:\nmovimentos:\nfotos:\ncontatos:\nenergia:\nhumor:")
            append("\npresentes:\ninventario:\nrelacoes:\nobjetivos:\nagenda:\nmensagens:\ncomeu:\ndormiu:\ncompras:\n</estado>")
        }
        scope.launch {
            val resposta = runCatching {
                kotlinx.coroutines.withTimeoutOrNull(45_000) {
                    OpenRouterClient.chatComChave(
                        chave, modelo, listOf(ChatMessage("user", pedido)), temperatura = 0.2,
                        extras = mapOf("max_tokens" to 900, "reasoning" to RoleplayRepository.semRaciocinio()),
                    )
                }
            }.getOrNull().orEmpty()
            val bloco = if (resposta.contains("<estado", ignoreCase = true)) resposta else "<estado>\n$resposta\n</estado>"
            lerEstado(RoleplayRepository.semOutrosAlfabetos(bloco))?.let {
                // Se a história andou enquanto isto rodava, o estado completo ficou velho: só entra o que é deste turno.
                val andou = _sessoes.value[mundoId].orEmpty().count { f -> ehNarracao(f) } > narracoesAntes + 1
                aplicarEstado(
                    mundoId,
                    if (!andou) it else it.copy(
                        local = "", hora = "", passou = "", clima = "", dinheiro = "", energia = null, humor = "",
                        inventario = emptyList(), relacoes = emptyList(), objetivos = emptyList(), agenda = null, presentes = null,
                    ),
                )
                gravar()
            }
            depois()
        }
    }

    private val _buscandoSaldo = MutableStateFlow<Set<String>>(emptySet())
    /** Mundos em que o app está lendo a história pra descobrir o saldo. */
    val buscandoSaldo: StateFlow<Set<String>> = _buscandoSaldo.asStateFlow()

    /** Nome do jogador: o que ele pôs no celular; senão, o da ficha fixa («JOGADOR: Nome — …»). */
    fun nomeDoJogador(mundoId: String): String {
        celular(mundoId).aparencia.nomeDono.takeIf { it.isNotBlank() }?.let { return it }
        val linha = _fichas.value[mundoId]?.texto?.lines()?.firstOrNull { it.trim().startsWith("JOGADOR", ignoreCase = true) } ?: return ""
        val nome = linha.substringAfter(':').substringBefore(" — ").substringBefore(" - ").substringBefore(',').trim().trim('*', ' ')
        return nome.takeIf { it.length in 2..40 && it.first().isUpperCase() && !Regex("(?i)^(n[aã]o|desconhecido|sem nome|nome)").containsMatchIn(it) }.orEmpty()
    }

    /** O que a releitura da história achou de dinheiro, esperando o usuário confirmar. */
    data class OpcaoSaldo(val conta: Conta, val deOnde: String)
    data class PropostaBanco(val opcoes: List<OpcaoSaldo>)

    private val _propostasBanco = MutableStateFlow<Map<String, PropostaBanco>>(emptyMap())
    val propostasBanco: StateFlow<Map<String, PropostaBanco>> = _propostasBanco.asStateFlow()

    /** «Atualizar pela história» no banco: relê a história e a memória e propõe os saldos (o usuário confirma). */
    fun lerSaldoDaHistoria(mundoId: String) {
        if (mundoId in _buscandoSaldo.value) return
        if (modeloDoMural() == null) { _aviso.value = "Precisa da chave do OpenRouter pra reler a história"; return }
        _buscandoSaldo.update { it + mundoId }
        val mundo = _mundos.value.firstOrNull { it.id == mundoId }
        val falas = _sessoes.value[mundoId].orEmpty()
        val chave = Regex("(?i)\\d|bilh|milh|mil\\b|saldo|conta|dinheiro|banco|fortuna|herança|heranca|rico|pagou|paguei|pix|cart[aã]o|\\$|reais|d[oó]lar")
        val trechos = falas.flatMap { f ->
            val t = if (f.doUsuario) "Usuário: " + f.texto else semEstado(f.texto)
            t.lines().filter { chave.containsMatchIn(it) && Regex("(?i)bilh|milh|saldo|conta|dinheiro|banco|fortuna|heran|\\$|reais|d[oó]lar|pag|pix|rico").containsMatchIn(it) }
        }.distinct().joinToString("\n").takeLast(7000)
        val cel = celular(mundoId)
        val moeda = moeda(mundoId)
        val pedido = buildString {
            append("Você confere o banco do usuário num roleplay. Pela história abaixo, quanto dinheiro ele tem de verdade? ")
            append("ATENÇÃO: o app mostra o saldo dele ao narrador, então um saldo errado do app costuma ser repetido na história ")
            append("(«confere o celular: US$ X»). Valor igual ao saldo atual do app NÃO é prova. Dê mais peso ao que a premissa, ")
            append("a ficha e quem ele é dizem (fortuna, herança, família rica, «tem 10 bi») e ao que personagens afirmam, e desconte gastos grandes. ")
            append("Devolva até 3 OPÇÕES diferentes (valores distintos) que a história sustenta, da mais provável pra menos, cada uma com de onde veio. ")
            append("Não invente valor sem base. Cartão de crédito e limite não são saldo. ")
            append("Moeda: ").append(moeda).append(". valor = número de unidades inteiras, sem texto (10 bilhões = 10000000000).\n")
            append("Devolva SÓ um JSON: {\"opcoes\":[{\"nome\":\"Conta principal\",\"valor\":0,\"de_onde\":\"frase curta citando a origem\"}]}. ")
            append("Use o nome de uma conta atual quando for a mesma conta. Português do Brasil.\n\n")
            append("Contas atuais no app: ").append(cel.contas.joinToString("; ") { "${it.nome} = ${emReais(it.centavos, moeda)}" }.ifBlank { "nenhuma" }).append("\n")
            if (mundo != null) {
                append("\nPremissa: ").append(mundo.premissa.take(1500))
                append("\nQuem é o usuário: ").append(mundo.voce.take(1200))
            }
            _fichas.value[mundoId]?.texto?.let { append("\n\nFicha fixa:\n").append(it.take(1500)) }
            _memorias.value[mundoId]?.fatos.orEmpty().filter { chave.containsMatchIn(it) }.take(20).takeIf { it.isNotEmpty() }?.let { append("\n\nFatos da memória:\n").append(it.joinToString("\n")) }
            append("\n\nTrechos da história sobre dinheiro (do mais antigo ao mais novo):\n").append(trechos)
        }
        scope.launch {
            try {
                val r = perguntarAoMural(pedido, 700)
                val opcoes = (r?.optJSONArray("opcoes") ?: r?.optJSONArray("contas"))?.let { arr ->
                    (0 until arr.length()).mapNotNull { i ->
                        val o = arr.optJSONObject(i) ?: return@mapNotNull null
                        val nome = o.optString("nome").trim().take(40).ifBlank { "Conta principal" }
                        val v = o.optDouble("valor", Double.NaN).takeIf { !it.isNaN() && it >= 0 && it < 9e15 }
                            ?: centavosDe(o.optString("valor"))?.let { it / 100.0 } ?: return@mapNotNull null
                        if (ehLimite(nome)) null else OpcaoSaldo(Conta(nome, Math.round(v * 100)), o.optString("de_onde").trim().take(200))
                    }
                }.orEmpty().distinctBy { it.conta.nome.lowercase() + it.conta.centavos }.take(3)
                // Sempre dá pra escolher: mesmo sem opções, o diálogo abre com o campo pra digitar.
                _propostasBanco.update { it + (mundoId to PropostaBanco(opcoes)) }
            } finally {
                _buscandoSaldo.update { it - mundoId }
            }
        }
    }

    /** Aplica os saldos propostos: cada diferença vira um lançamento «Ajuste pela história» no extrato. */
    fun aplicarPropostaBanco(mundoId: String, escolhida: Conta) {
        _propostasBanco.update { it - mundoId }
        val c = celular(mundoId)
        var contas = c.contas
        val extrato = c.extrato.toMutableList()
        val hora = _estados.value[mundoId]?.hora.orEmpty()
        listOf(escolhida).forEach { nova ->
            val existente = contas.firstOrNull { mesmaConta(it.nome, nova.nome) }
                ?: contas.firstOrNull { it.nome != "Carteira" && !ehLimite(it.nome) }
            if (existente == null) {
                contas = contas + nova
                if (nova.centavos != 0L) extrato += Movimento(novaId(), nova.nome, nova.centavos, "Ajuste pela história", hora)
            } else if (existente.centavos != nova.centavos) {
                extrato += Movimento(novaId(), existente.nome, nova.centavos - existente.centavos, "Ajuste pela história", hora)
                contas = contas.map { if (it.nome == existente.nome) it.copy(centavos = nova.centavos) else it }
            }
        }
        aplicarBanco(mundoId, contas, extrato)
        _aviso.value = "Saldo atualizado pela história"
    }

    fun descartarPropostaBanco(mundoId: String) = _propostasBanco.update { it - mundoId }

    fun agoraNoJogo(mundoId: String): Long = agoraAbsoluto(mundoId)

    /** Banco vazio: lê a última narração pra achar quanto ele tem (e cai no estado, se nada). */
    fun atualizarBancoPelaHistoria(mundoId: String) {
        repararSaldosPequenos(mundoId)
        if (saldoDefinido(celular(mundoId)) || mundoId in _buscandoSaldo.value) return
        val ultima = _sessoes.value[mundoId].orEmpty().lastOrNull { ehNarracao(it) }?.texto
        if (ultima == null) {
            _estados.value[mundoId]?.let { e -> _estados.update { it + (mundoId to sincronizarDinheiro(mundoId, Estado(), e)) } }
            gravar()
            return
        }
        _buscandoSaldo.update { it + mundoId }
        completarEstado(mundoId, ultima) {
            _buscandoSaldo.update { it - mundoId }
            if (!saldoDefinido(celular(mundoId))) {
                _estados.value[mundoId]?.let { e -> _estados.update { it + (mundoId to sincronizarDinheiro(mundoId, Estado(), e)) } }
                gravar()
            }
        }
    }

    /** «📱 **Nome:** texto» dentro da narração. */
    private val MSG_NA_NARRACAO = Regex("^\\s*(?:📱|📲|💬)\\s*(?:\\*\\*)?([^*:\\n]{1,40}?)(?:\\*\\*)?\\s*:\\s*(?:\\*\\*)?\\s*(.+)$", RegexOption.MULTILINE)

    /**
     * O celular é a verdade das mensagens: o que a narração mostra como mensagem (📱) e ainda não está
     * no celular entra nele. Assim ninguém «recebe» na história uma mensagem que o celular não tem.
     */
    private fun sincronizarMensagensDaNarracao(mundoId: String, narracao: String) {
        val hora = _estados.value[mundoId]?.hora.orEmpty()
        // Mensagem «sua» na narração só vale se você pediu pra mandar. Senão é o narrador falando por você,
        // e ela fica só na cena: não vai pro celular como se você tivesse digitado.
        val suaJogada = _sessoes.value[mundoId].orEmpty().lastOrNull { it.doUsuario || ehNarracao(it) }?.takeIf { it.doUsuario }?.texto.orEmpty()
        val pediuMensagem = PEDIU_MENSAGEM.containsMatchIn(suaJogada)
        val esperandoResposta = mutableSetOf<String>()
        // Mensagem de grupo vai pro grupo, nunca vira conversa com «Grupo — Fulano».
        GRUPO_NA_NARRACAO.findAll(semEstado(narracao)).toList().take(12).forEach { m ->
            guardarMsgDeGrupo(mundoId, m.groupValues[1], m.groupValues[2], m.groupValues[3], hora, naoLida = true)
        }
        MSG_NA_NARRACAO.findAll(semEstado(narracao)).toList().take(8).forEach { m ->
            val nome = m.groupValues[1].trim()
            val texto = m.groupValues[2].trim().trim('"', '“', '”', '«', '»').replace("**", "").trim()
            if (texto.isBlank()) return@forEach
            if (nome.startsWith("[")) return@forEach
            msgDeGrupo(mundoId, nome, texto)?.let { (g, autor, tx) ->
                guardarMsgDeGrupo(mundoId, g, autor, tx, hora, naoLida = true)
                return@forEach
            }
            // «O grupo da turma não para: 📱 **Jin-Su:** …» — a pessoa é do grupo e a cena fala do grupo: é mensagem do grupo.
            run {
                val antes = narracao.substring(0, m.range.first).takeLast(260).lowercase()
                if (!Regex("grupo").containsMatchIn(antes)) return@run
                val g = Cidade.de(mundoId).grupos.filter { gg -> gg.membros.any { it.substringBefore(' ').equals(nome.substringBefore(' '), ignoreCase = true) } }
                    .maxByOrNull { gg -> if (antes.contains(gg.nome.lowercase().take(10))) Long.MAX_VALUE else gg.ultimaVez } ?: return@run
                guardarMsgDeGrupo(mundoId, g.nome, nome, texto, hora, naoLida = true)
                return@forEach
            }
            val minha = nome.lowercase() in setOf("você", "voce", "eu", "usuário", "usuario")
            if (minha && !pediuMensagem) return@forEach
            // Mensagem minha na narração: vai pra conversa com quem aparece por perto na mesma linha/cena.
            val contato = if (minha) {
                val anterior = narracao.substring(0, m.range.first)
                MSG_NA_NARRACAO.findAll(anterior).lastOrNull()?.groupValues?.get(1)?.trim()
                    ?.takeIf { it.lowercase() !in setOf("você", "voce", "eu") }
                    ?: celular(mundoId).let { c -> (c.conversas.keys + c.contatos).firstOrNull { k -> Regex("\\b" + Regex.escape(k.substringBefore(' ')) + "\\b", RegexOption.IGNORE_CASE).containsMatchIn(narracao) } }
                    ?: return@forEach
            } else nome
            val c = celular(mundoId)
            val chave = (c.conversas.keys + c.contatos).firstOrNull { it.substringBefore(' ').equals(contato.substringBefore(' '), ignoreCase = true) } ?: contato
            val conversa = c.conversas[chave].orEmpty()
            if (repetida(texto, conversa.takeLast(20).map { it.texto })) return@forEach
            registrarMsg(mundoId, chave, MsgCel(minha, texto, hora, vista = minha), naoLida = !minha, naLinha = false)
            if (minha) esperandoResposta += chave else esperandoResposta -= chave
        }
        // Você mandou pela narração e a pessoa ainda não respondeu nela: responde no celular.
        esperandoResposta.forEach { responderPeloCelular(mundoId, it) }
    }

    /** A jogada do usuário fala em mandar mensagem («mando msg pra ela», «respondo no zap»…). */
    private val PEDIU_MENSAGEM = Regex(
        "mensag|\\bmsg|\\bmand[oaei]|escrev|digit|\\btext|zap|whats|respond|\\bdm\\b|direct|\\bpix",
        RegexOption.IGNORE_CASE,
    )

    /** Em que narração o narrador mandou a última mensagem (por mundo). */
    private val ultimaMsgDoNarrador = mutableMapOf<String, Int>()

    /**
     * O narrador só faz mensagem chegar se fizer sentido: quem manda tem o número, não está ali do lado,
     * não está repetindo o que já foi trocado e não teve outra mensagem do narrador nas últimas cenas.
     */
    private fun aceitarMensagemDoNarrador(mundoId: String, nome: String, msg: String): Boolean {
        val cel = celular(mundoId)
        val primeiro = nome.substringBefore(' ')
        val conhecido = (cel.contatos + cel.conversas.keys).any { it.substringBefore(' ').equals(primeiro, ignoreCase = true) }
        // Gente de serviço (banco, loja, operadora) pode mandar sem estar nos contatos.
        val servico = Regex("(banco|loja|operadora|universidade|faculdade|app|entrega|delivery|sistema|aviso|n[uú]mero desconhecido)", RegexOption.IGNORE_CASE).containsMatchIn(nome)
        if (!conhecido && !servico) return false
        if (pertoDeVoce(mundoId, nome)) return false
        val conversa = cel.conversas.entries.firstOrNull { it.key.substringBefore(' ').equals(primeiro, ignoreCase = true) }?.value.orEmpty()
        if (repetida(msg, conversa.takeLast(15).map { it.texto })) return false
        // Já tem mensagem dela sem resposta? Não manda outra por cima.
        if (conversa.lastOrNull()?.deMim == false && conversa.takeLast(2).all { !it.deMim }) return false
        val n = _sessoes.value[mundoId].orEmpty().count { ehNarracao(it) }
        val ult = ultimaMsgDoNarrador[mundoId]
        if (ult != null && n - ult < 4) return false
        ultimaMsgDoNarrador[mundoId] = n
        return true
    }

    /** Nome do dia sem acento, pra achar «terca», «sabado» escritos de qualquer jeito. */
    private val DIA_NA_AGENDA = Regex("(?i)\\b(domingo|segunda|ter[cç]a|quarta|quinta|sexta|s[aá]bado)(-feira)?\\b,?\\s*")

    /**
     * O narrador às vezes escreve «amanhã» ou põe o dia de hoje num compromisso de amanhã. Aqui «hoje/amanhã/depois
     * de amanhã» viram o dia da semana certo, e um compromisso NOVO marcado pra hoje numa hora que já passou vai pra amanhã.
     */
    private fun arrumarAgenda(novo: Estado, anterior: Estado?): Estado {
        val lista = novo.agenda ?: return novo
        val hora = novo.hora.ifBlank { anterior?.hora.orEmpty() }
        val hoje = dia(hora) ?: return novo
        val agora = minutos(hora)
        val antigos = anterior?.compromissos.orEmpty()
        fun comDia(c: String, d: Int) = DIAS[d % 7] + " " + DIA_NA_AGENDA.replace(c, "").trim()
        val arrumada = lista.map { bruto ->
            var c = bruto.trim()
            val t = semAcento(c.lowercase())
            c = when {
                Regex("depois de amanha").containsMatchIn(t) -> comDia(c.replace(Regex("(?i)depois de amanh[ãa],?\\s*"), ""), hoje + 2)
                Regex("\\bamanha\\b").containsMatchIn(t) -> comDia(c.replace(Regex("(?i)\\bamanh[ãa]\\b,?\\s*"), ""), hoje + 1)
                Regex("\\b(hoje|hj)\\b").containsMatchIn(t) -> comDia(c.replace(Regex("(?i)\\b(hoje|hj)\\b,?\\s*"), ""), hoje)
                else -> c
            }
            val m = minutos(c)
            val d = dia(c)
            val novoMesmo = !repetida(c, antigos)
            if (novoMesmo && agora != null && m != null && (d == null || d == hoje) && m < agora - 30) comDia(c, hoje + 1) else c
        }
        return if (arrumada == lista) novo else novo.copy(agenda = arrumada)
    }

    /** «20 min», «1h30», «2 horas», «meia hora» → minutos. */
    private fun minutosDe(t: String): Int? {
        val x = semAcento(t.lowercase())
        if (Regex("meia hora").containsMatchIn(x)) return 30
        val h = Regex("(\\d+(?:[.,]\\d+)?)\\s*h").find(x)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
        val m = Regex("(\\d+)\\s*min").find(x)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("\\dh(\\d{2})").find(x)?.groupValues?.get(1)?.toIntOrNull()
        if (h == null && m == null) return null
        return (((h ?: 0.0) * 60).toInt() + (m ?: 0)).takeIf { it in 0..(3 * 24 * 60) }
    }

    /**
     * O relógio é do app. A hora do narrador vale quando anda pra frente; quando ele repete a hora antiga mas a cena
     * levou tempo («passou»), o app soma; quando a hora volta (até 6 h no mesmo dia), fica a do app; quando vem sem o
     * dia da semana, o app põe o dia certo (virando a meia-noite se for o caso).
     */
    private fun arrumarHora(novo: Estado, anterior: Estado?): Estado {
        val antes = anterior?.hora.orEmpty()
        val ma = minutos(antes)
        val passou = minutosDe(novo.passou)
        if (novo.hora.isBlank()) {
            return if (ma != null && passou != null && passou > 0) novo.copy(hora = somarMinutos(antes, passou) ?: antes) else novo
        }
        val mn = minutos(novo.hora) ?: return novo
        if (ma == null) return novo
        val da = dia(antes)
        var dn = dia(novo.hora)
        val virou = mn < ma - 6 * 60
        if (dn == null && da != null) dn = if (virou) (da + 1) % 7 else da
        val mesmoDia = dn == null || da == null || dn == da
        val hhmm = "%02d:%02d".format(mn / 60, mn % 60)
        val comDia = if (dn != null) "${DIAS[dn]}, $hhmm" else novo.hora
        return when {
            // Voltou no tempo (no mesmo dia): fica a do app, mais o que a cena levou.
            mesmoDia && mn < ma && ma - mn <= 6 * 60 -> novo.copy(hora = if (passou != null && passou > 0) somarMinutos(antes, passou) ?: antes else antes)
            // Repetiu a hora, mas a cena levou tempo.
            mesmoDia && mn == ma && passou != null && passou > 0 -> novo.copy(hora = somarMinutos(antes, passou) ?: comDia)
            else -> novo.copy(hora = comDia)
        }
    }

    private fun aplicarEstado(mundoId: String, novoBruto: Estado) {
        run {
            val anterior = _estados.value[mundoId]
            val novo = arrumarAgenda(arrumarHora(novoBruto, anterior), anterior)
            val junto = novo.sobre(anterior ?: Estado())
            _estados.update { it + (mundoId to sincronizarDinheiro(mundoId, novo, atualizarBaterias(mundoId, junto))) }
            atualizarVida(mundoId, novo, junto, anterior)
            novo.contatos.forEach { salvarContato(mundoId, it) }
            novo.fotos.forEach { d -> adicionarFoto(mundoId, Foto(novaId(), d, novo.hora.ifBlank { junto.hora }, lugarCurto(junto.local))) }
            // Mensagens que o narrador mandou chegar: com filtro, pra não virar enxurrada nem repetição.
            novo.mensagens.mapNotNull { lerMensagem(it) }.take(1).forEach { (nome, msg) ->
                if (aceitarMensagemDoNarrador(mundoId, nome, msg)) {
                    val c = celular(mundoId)
                    val chave = (c.conversas.keys + c.contatos).firstOrNull { it.substringBefore(' ').equals(nome.substringBefore(' '), ignoreCase = true) } ?: nome
                    registrarMsg(mundoId, chave, MsgCel(false, msg, novo.hora), naoLida = true, naLinha = false)
                }
            }
            if (novo.teste.isNotBlank()) ganharXp(mundoId, novo.teste)
            novo.emails.forEach { linha ->
                lerLinhaEmail(linha)?.let { (de, assunto, corpo) ->
                    val email = Email(
                        novaId(), false, de, assunto, corpo, novo.hora.ifBlank { _estados.value[mundoId]?.hora.orEmpty() }, lido = false,
                    )
                    _celulares.update { m -> m + (mundoId to celular(mundoId).let { it.copy(emails = it.emails + email) }) }
                }
            }
            registrarProgresso(mundoId, novo)
        }
    }

    // ───────────── Estado do jogo ─────────────

    private val blocoEstado = Regex("<estado>([\\s\\S]*?)(</estado>|$)", RegexOption.IGNORE_CASE)

    /** Texto pra mostrar/copiar: sem o bloco de estado (nem o pedaço que ainda está chegando). */
    fun semEstado(texto: String): String {
        val i = texto.indexOf("<estado", ignoreCase = true)
        val corte = if (i >= 0) texto.substring(0, i) else {
            // Durante o stream: «<est», «<e»… no finzinho ainda não formam a tag.
            val j = texto.lastIndexOf('<')
            if (j >= 0 && j >= texto.length - 8 && "<estado".startsWith(texto.substring(j).lowercase())) texto.substring(0, j) else texto
        }
        return corte.trimEnd()
    }

    /** Lê o bloco `<estado>` de uma narração (null se não tiver). */
    fun lerEstado(texto: String): Estado? {
        val bloco = blocoEstado.find(texto)?.groupValues?.get(1) ?: return null
        val p = RoleplayRepository.rotulos(
            bloco,
            mapOf(
                "local" to "local", "hora" to "hora", "clima" to "clima", "dinheiro" to "dinheiro",
                "energia" to "energia", "humor" to "humor", "invent[aá]rio" to "inventario",
                "rela[cç][oõ]es" to "relacoes", "objetivos" to "objetivos", "teste" to "teste",
                "a[cç][oõ]es" to "acoes", "agenda" to "agenda", "mensagens" to "mensagens",
                "trabalho" to "trabalho", "posses" to "posses", "conquistas?" to "conquistas",
                "e-?mails?" to "emails", "movimentos?" to "movimentos", "fotos?" to "fotos", "contatos?" to "contatos",
                "mana" to "mana", "habilidades|poderes" to "habilidades",
                "custos|contas fixas" to "custos", "expediente" to "expediente",
                "presentes|na cena" to "presentes", "rotinas?" to "rotinas", "data" to "data",
                "anivers[aá]rios?" to "aniversarios", "deslocamento|viagem" to "deslocamento",
                "comeu" to "comeu", "dormiu" to "dormiu", "ferimentos?" to "ferimentos", "compras?" to "compras",
                "grupos?" to "grupos", "passou|tempo passado|dura[cç][aã]o" to "passou",
            ),
        )
        if (p.isEmpty()) return null
        fun l(k: String) = p[k].orEmpty().split(';', '\n').map { it.trim().trimStart('-', '•', ' ') }.filter { it.isNotBlank() && it != "-" }
        fun v(k: String) = p[k].orEmpty().lineSequence().firstOrNull().orEmpty().trim().takeUnless { it == "-" }.orEmpty()
        return Estado(
            local = v("local"),
            hora = v("hora"),
            clima = v("clima"),
            dinheiro = v("dinheiro"),
            energia = Regex("\\d{1,3}").find(v("energia"))?.value?.toIntOrNull()?.coerceIn(0, 100),
            humor = v("humor"),
            inventario = l("inventario"),
            relacoes = l("relacoes"),
            objetivos = l("objetivos").take(5),
            teste = v("teste"),
            acoes = l("acoes").take(4),
            agenda = if ("agenda" in p) l("agenda") else null,
            trabalho = v("trabalho"),
            posses = if ("posses" in p) l("posses") else null,
            conquistas = l("conquistas").take(2),
            movimentos = p["movimentos"].orEmpty().split(';', '\n').map { it.trim().trimStart('•', ' ') }
                .filter { it.isNotBlank() && it != "-" && Regex("\\d").containsMatchIn(it) }.take(8),
            fotos = l("fotos").take(3),
            contatos = l("contatos").flatMap { separarNomesDeContato(it) }.take(4),
            emails = p["emails"].orEmpty().lines().flatMap { separarLinhasDeEmail(it) }.map { it.trim().trimStart('-', '•', ' ') }
                .filter { it.isNotBlank() && it != "-" && it.contains("—") }.take(4),
            mensagens = p["mensagens"].orEmpty().lines().map { it.trim() }
                .filter { it.isNotBlank() && it != "-" && it.contains(':') }.take(5),
            mana = Regex("\\d{1,3}").find(v("mana"))?.value?.toIntOrNull()?.coerceIn(0, 100),
            habilidades = if ("habilidades" in p) l("habilidades").take(8) else null,
            custos = if ("custos" in p) l("custos").take(10) else null,
            expediente = v("expediente"),
            presentes = if ("presentes" in p) l("presentes").map { it.substringBefore(" (").trim() }
                .filterNot { Regex("(?i)^(ningu[eé]m|sozinh|s[oó] voc[eê]|nenhum)").containsMatchIn(it) }.take(8) else null,
            rotinas = l("rotinas").take(8),
            data = v("data"),
            aniversarios = l("aniversarios").take(6),
            deslocamento = v("deslocamento"),
            comeu = v("comeu"),
            dormiu = v("dormiu"),
            ferimentos = l("ferimentos").take(4),
            compras = l("compras").take(10),
            grupos = l("grupos").take(3),
            passou = v("passou"),
        )
    }

    /**
     * O que mudou de um estado pro outro, em frases curtas: «+ chave», «− celular»,
     * «Dinheiro $40 → $28», «Isabella ↑5», «Energia ↓15».
     */
    fun mudancas(antes: Estado?, depois: Estado?): List<String> {
        if (antes == null || depois == null) return emptyList()
        val saida = mutableListOf<String>()
        fun norm(x: String) = x.lowercase().trim().trimEnd('.')
        if (antes.inventario.isNotEmpty() && depois.inventario.isNotEmpty()) {
            // Compara pelo nome do item: «celular (0%)» → «celular (7%)» é o mesmo celular, só mudou o estado.
            val a = antes.inventario.associateBy { norm(nomeDoItem(it)) }
            val d = depois.inventario.associateBy { norm(nomeDoItem(it)) }
            d.forEach { (k, item) ->
                val velho = a[k]
                when {
                    velho == null -> saida += "+ " + nomeDoItem(item)
                    !temBateria(item) && norm(detalheDoItem(velho)) != norm(detalheDoItem(item)) && detalheDoItem(item).isNotBlank() ->
                        saida += nomeDoItem(item) + ": " + detalheDoItem(item)
                }
            }
            a.forEach { (k, item) -> if (k !in d) saida += "− " + nomeDoItem(item) }
        }
        if (antes.posses != null && depois.posses != null) {
            fun chave(x: String) = norm(x.substringBefore(" — ").substringBefore(" ("))
            val a = antes.bens.map(::chave).toSet()
            val d = depois.bens.map(::chave).toSet()
            depois.bens.filter { chave(it) !in a }.forEach { saida += "+ " + it.substringBefore(" — ") }
            antes.bens.filter { chave(it) !in d }.forEach { saida += "− " + it.substringBefore(" — ") }
        }
        if (antes.trabalho.isBlank() && depois.trabalho.isNotBlank()) saida += "+ Trabalho: " + depois.trabalho.substringBefore(" — ")
        if (depois.movimentos.isNotEmpty()) {
            depois.movimentos.forEach { m ->
                val v = centavosDe(m) ?: return@forEach
                val t = m.trim()
                val entrada = t.startsWith("+")
                val desc = t.trimStart('+', '-', '−', ' ').replace(Regex("^R\\$\\s*"), "").replace(Regex("^[\\d.,]+\\s*"), "")
                    .trim().trimStart('—', '-', ':', ' ').substringBefore(" (")
                saida += (if (entrada) "+ " else "− ") + emReais(
                    v,
                    Regex("US\\$|R\\$|€|£").find(depois.dinheiro)?.value
                        ?: Regex("^\\s*([\\p{L} ]{2,20}?)\\s*\\d").find(depois.dinheiro)?.groupValues?.get(1)?.trim()
                        ?: "R$",
                ) + (if (desc.isNotBlank()) " · " + desc.take(28) else "")
            }
        } else {
            val da = antes.dinheiro.filter { it.isDigit() }
            val dd = depois.dinheiro.filter { it.isDigit() }
            if (da.isNotEmpty() && dd.isNotEmpty() && da != dd) saida += "Dinheiro ${antes.dinheiro.substringBefore(';')} → ${depois.dinheiro.substringBefore(';')}"
        }
        val ea = antes.energia
        val ed = depois.energia
        if (ea != null && ed != null && kotlin.math.abs(ed - ea) >= 5) saida += "Energia " + (if (ed > ea) "↑" else "↓") + kotlin.math.abs(ed - ea)
        val ma = antes.mana
        val md = depois.mana
        if (ma != null && md != null && kotlin.math.abs(md - ma) >= 5) saida += "Mana " + (if (md > ma) "↑" else "↓") + kotlin.math.abs(md - ma)
        if (antes.habilidades != null && depois.habilidades != null) {
            val ja = antes.habilidades.map { norm(it.substringBefore(" — ")) }.toSet()
            depois.habilidades.filter { norm(it.substringBefore(" — ")) !in ja }.forEach { saida += "✦ " + it.substringBefore(" — ") }
        }
        val ra = relacoesEmMapa(antes.relacoes)
        relacoesEmMapa(depois.relacoes).forEach { (nome, v) ->
            val antesV = ra[nome] ?: return@forEach
            if (v != antesV) saida += nome.replaceFirstChar { it.uppercase() } + " " + (if (v > antesV) "↑" else "↓") + kotlin.math.abs(v - antesV)
        }
        return saida.take(8)
    }

    /** «celular (6%, modo economia)» → «celular». */
    fun nomeDoItem(item: String): String =
        item.substringBefore(" (").substringBefore(" — ").substringBefore(" - ").trim().ifBlank { item.trim() }

    /** «celular (6%, modo economia)» → «6%, modo economia». */
    fun detalheDoItem(item: String): String {
        val dentro = Regex("\\(([^)]*)\\)").find(item)?.groupValues?.get(1)
        return (dentro ?: item.substringAfter(" — ", "")).trim()
    }

    private fun relacoesEmMapa(l: List<String>): Map<String, Int> = l.mapNotNull { r ->
        val m = Regex("^(.+?)\\s*[:—–-]?\\s*(\\d{1,3})\\b").find(r.trim()) ?: return@mapNotNull null
        m.groupValues[1].trim().trimEnd(':', '-', '—').lowercase() to (m.groupValues[2].toIntOrNull() ?: return@mapNotNull null)
    }.toMap()

    // ───────────── Exportar ─────────────

    /** A sessão inteira em Markdown (pra salvar num arquivo). */
    fun exportarMarkdown(mundoId: String): String {
        val m = _mundos.value.firstOrNull { it.id == mundoId } ?: return ""
        val e = _estados.value[mundoId]
        val mem = _memorias.value[mundoId]
        return buildString {
            append("# ").append(m.titulo.ifBlank { "Mundo" }).append("\n\n")
            if (m.premissa.isNotBlank()) append(m.premissa.lines().joinToString("\n") { "> $it" }).append("\n\n")
            if (m.voce.isNotBlank()) append("**Você:** ").append(m.voce.replace("\n", " ")).append("\n\n")
            append("---\n\n")
            _sessoes.value[mundoId].orEmpty().forEach { f ->
                if (f.doUsuario) {
                    append("> **Você:** ").append(f.texto.replace("\n", "\n> ")).append("\n\n")
                } else {
                    val est = lerEstado(f.texto)
                    if (!est?.teste.isNullOrBlank()) append("*🎲 ").append(est!!.teste).append("*\n\n")
                    append(semEstado(f.texto)).append("\n\n")
                }
            }
            if (e != null && !e.vazio) {
                append("---\n\n## Estado\n\n")
                listOf("Lugar" to e.local, "Hora" to e.hora, "Clima" to e.clima, "Dinheiro" to e.dinheiro, "Humor" to e.humor)
                    .filter { it.second.isNotBlank() }
                    .forEach { (k, v) -> append("- **").append(k).append(":** ").append(v).append('\n') }
                e.energia?.let { append("- **Energia:** ").append(it).append("/100\n") }
                if (e.inventario.isNotEmpty()) append("- **Inventário:** ").append(e.inventario.joinToString(", ")).append('\n')
                if (e.relacoes.isNotEmpty()) append("- **Relações:** ").append(e.relacoes.joinToString("; ")).append('\n')
                if (e.objetivos.isNotEmpty()) append("- **Objetivos:** ").append(e.objetivos.joinToString("; ")).append('\n')
            }
            if (mem != null && mem.resumo.isNotBlank()) append("\n## Resumo\n\n").append(mem.resumo).append('\n')
        }
    }

    // ───────────── Quem sabe o quê (testemunhas) ─────────────

    /** Tira da fala do usuário as linhas que são só pensamento (ninguém ouve). */
    private fun semPensamentos(texto: String): String =
        texto.lines().filter { FichaDoTurno.pensamentosDoUsuario(it).isEmpty() }.joinToString("\n")

    /** A história pronta pra saber quem viu e ouviu cada pedaço (presentes vêm do bloco de estado de cada narração). */
    private fun trechos(falas: List<Fala>): List<Conhecimento.Trecho> = falas.map { f ->
        when {
            f.doUsuario -> Conhecimento.Trecho(Conhecimento.Tipo.USUARIO, semPensamentos(f.texto))
            f.falanteId == CELULAR -> Conhecimento.Trecho(Conhecimento.Tipo.CELULAR, f.texto)
            f.falanteId == GESTO -> Conhecimento.Trecho(Conhecimento.Tipo.GESTO, f.texto)
            else -> Conhecimento.Trecho(Conhecimento.Tipo.NARRACAO, semEstado(f.texto), runCatching { lerEstado(f.texto)?.presentes }.getOrNull())
        }
    }

    private fun conhecidos(mundoId: String) = _pessoas.value[mundoId].orEmpty().map { it.nome }

    /** O que a pessoa viu fora das cenas: a conversa dela com o usuário, os grupos em que ela está e os e-mails com ela. */
    private fun extrasDe(mundoId: String, nome: String): List<String> {
        val cel = celular(mundoId)
        return buildList {
            cel.conversas.filterKeys { mesmaPessoa(it, nome) }.values.flatten().forEach { add(it.texto) }
            cel.emails.filter { mesmaPessoa(it.contato, nome) }.forEach { add(it.assunto + " " + it.corpo) }
            Cidade.de(mundoId).grupos.filter { g -> g.membros.any { mesmaPessoa(it, nome) } }
                .forEach { g -> g.msgs.forEach { add(it.texto) } }
            fatosDe(mundoId, nome).forEach { add(it) }
        }
    }

    /** Quem viu/ouviu cada fala da história (mesmo índice de [falas]). */
    private fun testemunhas(mundoId: String, falas: List<Fala>): Pair<List<Conhecimento.Trecho>, List<List<String>>> {
        val t = trechos(falas)
        return t to Conhecimento.ouvintes(t, conhecidos(mundoId))
    }

    /** A pessoa estava na fala [i] (ou na fala do usuário logo antes, quando [i] é a narração que respondeu)? */
    private fun estavaEm(ouvintes: List<List<String>>, i: Int, nome: String): Boolean =
        Conhecimento.presenciou(ouvintes.getOrNull(i).orEmpty(), nome) || Conhecimento.presenciou(ouvintes.getOrNull(i - 1).orEmpty(), nome)

    /**
     * A pessoa sabe dessa lembrança? Lembrança de cena: só quem estava lá (testemunhas da narração e da fala
     * do usuário antes dela), não quem foi citado nem quem o modelo de memória achou que sabia. Do celular:
     * os dois lados da conversa (ou os membros do grupo).
     */
    private fun sabeDaLembranca(l: Lembrancas.Lembranca, nome: String, ouvintes: List<List<String>>): Boolean =
        if (l.tipo == "cena" && l.ordem in ouvintes.indices) estavaEm(ouvintes, l.ordem, nome)
        else l.quem.any { mesmaPessoa(it, nome) }

    /** Tira do que se diz da pessoa os valores que ela não tem como saber (dossiê antigo pode ter guardado). */
    private fun semValoresQueNaoSabe(linhas: List<String>, sabe: Set<Long>): List<String> =
        linhas.filter { l -> Conhecimento.valoresGrandes(l).all { it.centavos in sabe } }

    // ───────────── Prompt do narrador ─────────────

    /**
     * O trecho original da cena de cada lembrança importante (4-5), centrado em quem estava lá.
     * É a lembrança «longa»: as falas e detalhes de verdade, não só o resumo.
     */
    private fun cenasOriginais(falas: List<Fala>, ls: List<Lembrancas.Lembranca>, antesDe: Int, quantas: Int, soDe: String? = null): String =
        ls.filter { it.tipo == "cena" && it.importancia >= 4 && it.ordem < antesDe }
            .sortedByDescending { it.importancia }
            .distinctBy { it.ordem }
            .take(quantas)
            .mapNotNull { l ->
                val f = falas.getOrNull(l.ordem)?.takeIf { ehNarracao(it) } ?: falas.getOrNull(l.ordem + 1)?.takeIf { ehNarracao(it) }
                    ?: return@mapNotNull null
                val t = semEstado(f.texto)
                val alvo = (listOfNotNull(soDe) + l.quem).map { it.substringBefore(' ') }.firstNotNullOfOrNull { n ->
                    Regex("\\b" + Regex.escape(n) + "\\b", RegexOption.IGNORE_CASE).find(t)?.range?.first
                } ?: 0
                val ini = (alvo - 300).coerceAtLeast(0)
                "«" + t.substring(ini, (ini + 1000).coerceAtMost(t.length)).trim() + "»"
            }
            .joinToString("\n…\n")

    /** Índice da primeira fala que vai inteira no histórico, dentro do [orcamento] de caracteres. */
    private fun inicioDoHistorico(falas: List<Fala>, orcamento: Int): Int {
        var total = 0
        var i = falas.size
        while (i > 0) {
            total += falas[i - 1].texto.length
            if (total > orcamento && i < falas.size) break
            i--
        }
        return i
    }

    private fun montarPrompt(
        mundo: Mundo,
        falas: List<Fala>,
        pedido: String?,
        dado: Int?,
        orcamento: Int = ORCAMENTO_HISTORICO,
        recordacoes: String = "",
    ): List<ChatMessage> {
        val estado = _estados.value[mundo.id] ?: Estado()
        val biblioteca = RoleplayRepository.personagens.value.associateBy { it.id }
        val elenco = mundo.elenco.mapNotNull { biblioteca[it] }
        val mem = _memorias.value[mundo.id] ?: Memoria()
        garantirFicha(mundo)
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
            append("\n- Mensagem de celular NUNCA é fala. Se a narração precisar mostrar o texto de uma mensagem, ponha numa ")
            append("linha própria começando com 📱, ex.: «📱 **Isabella:** tá me olhando por quê kkk». Sem aspas. Não reescreva ")
            append("as mensagens que já foram trocadas: elas estão no celular; a cena só reage a elas. Nunca escreva mensagem ")
            append("que o usuário mandaria: quem digita por ele é ele.")
            append(" Mensagem num GRUPO leva o nome do grupo entre colchetes: «📱 [Computação 2024/25] **Jin-Su:** alguém tem o slide?». ")
            append("Nunca «Grupo — Pessoa:» nem «O celular vibra no grupo:» como se fosse um contato.")
            append("\n- Seja conciso: de um a quatro parágrafos curtos. Detalhes concretos e sensoriais, nada de ")
            append("enrolação. Termine num ponto em que o usuário possa agir — sem listar opções e sem perguntar ")
            append("«o que você faz?» toda vez.")
            append("\n- Mantenha a continuidade: lugares, horários, distâncias, objetos, quem sabe o quê.")
            append("\n- Ninguém é onisciente. Cada personagem só sabe o que viu e OUVIU de onde estava, o que alguém ")
            append("contou pra ele ou o que recebeu no celular. Se o usuário foi conversar com alguém longe dos outros (no ")
            append("balcão, no corredor, baixinho), quem ficou na mesa no máximo VÊ de longe (que ele foi lá, um gesto, uma ")
            append("reação) e pode imaginar ou perguntar; não sabe o que foi dito, valores, nem detalhes. Só fica sabendo se ")
            append("o usuário ou a outra pessoa contar, ou se estava perto o bastante pra ouvir, e aí a narração mostra isso.")
            append("\n- O usuário está exatamente onde a última cena deixou. Só mude de lugar quando ele for pra ")
            append("outro lugar; não pule o tempo nem invente compromissos dele que contradigam quem ele é.")
            append("\n- Siga o gênero, a época e as regras da premissa. Se ela não disser, é o mundo real, atual e ")
            append("realista: nada de magia ou sobrenatural, nada de drama de novela, emoções na medida, ")
            append("imprevistos do dia a dia.")
            append(regraEpoca(mundo))
            append("\n- Nunca saia da narração para comentar como IA nem explicar regras.")
            if (mundo.adulto) append(REGRA_ADULTO)
            append("\n- Língua: TUDO em português do Brasil, inclusive as falas de quem é de outro país (a cena ")
            append("está «traduzida»). Nada de palavras soltas em inglês e nunca caracteres de outros alfabetos ")
            append("(chinês, japonês, coreano…). Nomes próprios de lugares podem ficar como são.")
            append("\n- Nomes: cada pessoa tem o próprio nome e sobrenome; nunca troque nem empreste o sobrenome ")
            append("de um personagem pra outro (o usuário não é «Sr. Callum» só porque o Derek é Callum). Se não ")
            append("souber o sobrenome de alguém, use o primeiro nome.")
            append("\n- Números ditos ficam ditos: preço, saldo, horário, porcentagem de bateria. Se o caixa disse ")
            append("R$38, a conta é R$38 até alguém mudar isso por um motivo.")
            append("\n- Tempo: a hora e o dia são os que a cena já estabeleceu; avance devagar e de forma coerente ")
            append("com o que acontece (uma conversa leva minutos, não horas).")
            append("\n- O USUÁRIO É DONO DO PERSONAGEM DELE: nunca escreva falas, mensagens, e-mails, pensamentos, ")
            append("sentimentos ou reações do corpo dele (pulso, coração, rubor). Se ele disser que escreve ou manda algo ")
            append("sem dizer o texto, narre só que ele começou; o texto é dele. Faça TODAS as ações que ele declarou, na ")
            append("ordem, antes de avançar a cena (se ele disse «converso com a Lívia e depois vou pra aula», a conversa ")
            append("acontece). Não atribua a ele o que ele não fez nem diga que alguém fez por ele o que ele fez.")
            append("\n- CONHECIMENTO: cada personagem sabe só o que viu e ouviu estando presente, o que contaram pra ela na cena ")
            append("(na frente dela; ser citada numa conversa da qual ela não participou não conta) ")
            append("ou por mensagem com ela. O histórico inteiro, a memória e os dossiês são a visão do narrador, não dos ")
            append("personagens. Valores (doação, salário, preço, saldo, dívida) só sabe quem OUVIU o número; quem só soube do ")
            append("assunto não sabe quanto. Na dúvida, ela NÃO sabe: pergunta, estranha ou fica de fora. Notificação ou tela do celular do ")
            append("usuário: quem está perto vê no máximo que vibrou ou um nome; não lê o conteúdo nem sabe do que se trata.")
            append("\n- CLAREZA: escreva frases que se entendem na primeira leitura. Nada de metáfora confusa, palavra inventada, ")
            append("frase pela metade ou fala que não faz sentido pra quem diz. Confira quem fala de quem (filha, mãe, namorado) ")
            append("e a concordância. Gírias só as que existem de verdade.")
            append("\n- QUEM É QUEM: os laços com o usuário (namorada, sogra, chefe, colega) são fixos e têm direção. Se o usuário ")
            append("chama a mãe da namorada de «sogra», ELA é a sogra DELE e ele é o genro dela: ela nunca chama ele de sogra, e a ")
            append("filha chama a própria mãe de «minha mãe». Antes de cada fala, confira quem está falando com quem: «tu/você» ")
            append("é quem está ouvindo, e «meu/minha» é de quem fala.")
            append("\n- PENSAMENTO NÃO É FALA: o que o usuário escreve como pensamento («Ação: penso…», «> …», «acho que é ")
            append("melhor não contar…») fica só na cabeça dele. Ninguém ouve, ninguém comenta, ninguém sabe.")
            append("\n- FOCO: em cada turno, no máximo uma ou duas pessoas falam de verdade (quem tem a ver com o que o usuário ")
            append("fez). Os outros presentes, se fizer sentido, só reagem com um gesto curto. Nada de cada um soltar uma frase ")
            append("de efeito por turno.")
            append("\n- A CONVERSA ANDA: quando o usuário responde, a pessoa entende a resposta (do jeito literal que ele disse) ")
            append("e segue a partir dela. Não insista na mesma pergunta, não diga que ele não respondeu quando respondeu e ")
            append("nunca distorça o que ele falou.")
            append("\n- FALAS DIRETAS: personagem fala como gente fala, claro e no assunto. Metáfora ou frase de efeito só de vez ")
            append("em quando, e nunca no lugar da resposta.")
            append("\n- Português do Brasil: use «você»; se um personagem usar «tu», conjugue como no Brasil (tu tem, tu vai), ")
            append("nunca «tu tens». Sem palavras em inglês no meio das frases.")
            append("\n- Não repita a mesma imagem ou detalhe (um anel girando, uma luz piscando, um barulho) em turnos ")
            append("seguidos. Ganchos misteriosos só se forem pra usar depois; não espalhe mistério à toa.")
            append("\n- Cada personagem está onde faz sentido pra quem ele é (curso, rotina, horário). Não ponha alguém numa ")
            append("aula, lugar ou conversa que não combina com a ficha dele sem um motivo dito na cena.")
            append("\n- Quem troca mensagem com o usuário pelo celular é a MESMA pessoa da cena: mesmo jeito de falar, ")
            append("mesmo humor, lembra do que escreveu e do que leu. Se combinaram algo por mensagem, na cena ela age ")
            append("de acordo (ex.: se pediu um cold brew por mensagem, sabe que pediu).")
            append("\n- FATOS PRIMEIRO: antes de narrar, confira o que já está registrado (estado atual, saldo do banco, ")
            append("celular, contatos, mensagens, e-mails, agenda, inventário, posses, memória da história e o que foi ")
            append("combinado com cada pessoa). Isso é a verdade do mundo: nunca contradiga. Se o usuário conferir algo ")
            append("que está registrado (saldo, hora, bateria, quem está nos contatos, o que ele tem), mostre exatamente ")
            append("o registrado. Só invente o que ainda não foi definido; o que você inventar passa a ser fato e precisa ")
            append("continuar igual depois (registre no bloco de estado quando couber).")
            if (mundo.jogo) {
                append("\n\nSistema de jogo (o usuário vê isso num painel, não na narração):")
                append("\n- Ao FINAL de cada narração, escreva o bloco de estado abaixo, completo e atualizado. Só ")
                append("mude o que mudou de verdade na cena (gastou dinheiro, pegou ou perdeu algo, a hora andou, ")
                append("alguém passou a gostar mais ou menos do usuário, um objetivo surgiu ou foi cumprido).")
                append("\n- Dinheiro: o APP controla os saldos, exatos, em centavos. Você NÃO faz conta de saldo: copie ")
                append("«dinheiro» do estado atual e liste em «movimentos» cada entrada ou saída deste turno, com valor ")
                append("exato e o que foi (ex.: -38,00 Spaghetti e Coca no Student Union; +1.200,00 Salário do café; ")
                append("-12,50 Ônibus (Carteira)). Preços realistas e exatos (R$ 12,90, nunca «uns 13»). Pagamento em ")
                append("dinheiro vivo leva «(Carteira)». Transferência entre contas dele = dois movimentos (sai de uma, ")
                append("entra na outra, com o nome de cada conta). Se ele não tiver saldo, a compra falha na cena.")
                append("\n- Contatos: só tem o número de alguém quem trocou número com o usuário na história. Quando ")
                append("isso acontecer (ele pediu e a pessoa passou, ou ela salvou o dele), escreva o nome em «contatos». ")
                append("Ninguém manda mensagem pra ele sem ter o número dele.")
                append("\n- Fotos: quando o usuário tirar uma foto (ou receber uma), escreva em «fotos» o que aparece nela.")
                append("\n- Inventário: mantenha o MESMO nome do item de um turno pro outro; o estado dele vai entre ")
                append("parênteses e pode mudar (ex.: celular (7%, carregando)). Nunca liste o mesmo item duas vezes.")
                append("\n- Baterias: celular, notebook, powerbank e afins têm a carga entre parênteses (ex.: celular (42%, ")
                append("carregando na tomada) ou notebook (30%) ou celular (12%, carregando no powerbank)). O APP calcula os ")
                append("números com o tempo da história: copie os do estado atual, sem inventar. Você só muda se está ")
                append("carregando ou não quando algo NA CENA tira o cabo; o usuário liga e tira pelo app, e o app mantém o «carregando» ")
                append("de um turno pro outro (copie como está no estado). Aparelho com 0% ")
                append("não liga até carregar um pouco.")
                append("\n- Energia cai com esforço, sono e fome e sobe com descanso e comida. Relações vão de 0 a 100.")
                if (mundo.temPoderesNoJogo) {
                    append("\n- PODERES: o usuário só usa os poderes de «habilidades» (aprende novos treinando, estudando ou num ")
                    append("momento marcante da história, raro). Cada uso gasta mana conforme o tamanho (pequeno 5-10, médio 15-25, ")
                    append("grande 30+); sem mana suficiente não sai, ou sai fraco e cobra energia. Mana volta devagar com descanso e ")
                    append("meditação. Uso arriscado pede «teste». Outros personagens com poderes seguem as mesmas regras.")
                }
                append("\n- Em «acoes», sugira de 2 a 4 próximos passos curtos e concretos que fazem sentido agora ")
                append("(em primeira pessoa do usuário, ex.: «Perguntar pra Isabella sobre a aula»). Varie; inclua ")
                append("às vezes algo ousado ou inesperado.")
                append("\n- «teste» só quando o usuário tentou algo com chance real de dar errado; senão, «-». Escreva ")
                append("assim: Atributo — dado+modificador=total — resultado (ex.: Carisma — 12+2=14 — dá certo com um custo). ")
                append("Os atributos são Carisma, Físico, Foco e Esperteza; use o que a ação pede.")
                append("\n- Relógio e agenda: quando um compromisso com hora for marcado (aula, encontro, trabalho, ")
                dia(estado.hora)?.let { d -> append("[hoje é ").append(DIAS[d]).append(", amanhã é ").append(DIAS[(d + 1) % 7]).append("] ") }
                append("festa), ponha em «agenda» com o DIA DA SEMANA em que vai acontecer (nunca «amanhã») e a hora. Tire quando for cumprido, cancelado ou perdido. Se ")
                append("a hora de um compromisso passar sem o usuário ir, isso tem consequência: alguém cobra, manda ")
                append("mensagem, fica chateado, ele perde algo. O tempo anda de verdade.")
                append("\n- Vida (slice of life): o usuário pode trabalhar, estudar, ganhar e gastar dinheiro, ")
                append("alugar ou comprar um lugar, arrumar a casa, juntar coisas, crescer. Dinheiro vem de algum ")
                append("lugar (salário, bico, freela, mesada, venda) e a vida custa: aluguel, comida, transporte, ")
                append("contas. Um turno de trabalho leva horas, cansa (energia cai) e paga no combinado.")
                append("\n- «trabalho»: o emprego ou fonte de renda atual, com quanto paga e quando (ou -).")
                append("\n- «posses»: casa/apartamento/quarto, veículo e coisas grandes, cada uma com um detalhe curto ")
                append("depois de « — » (ex.: Apartamento 2B no Ridgeway — quarto, cozinha pequena, aquecedor que range). ")
                append("Quando o usuário estiver num lugar dele, descreva o que ele tem ali e deixe ele mexer, ")
                append("arrumar, decorar, receber gente.")
                append("\n- «conquistas»: só quando algo marcante e merecido acontece (primeiro salário, nota alta, ")
                append("amizade firmada, casa nova). Título curto e com graça. Raro: a maioria dos turnos não tem (use -).")
                if (mundo.justo) {
                    append("\n- MODO JUSTO: o usuário só tem o que está no estado e na premissa. Se ele disser que tem ")
                    append("dinheiro, coisas, acessos ou habilidades que não existem ali, o mundo não confirma: o app ")
                    append("do banco mostra o saldo real, a porta não abre, ninguém o reconhece. Ele consegue as coisas ")
                    append("jogando — trabalhando, comprando, pedindo, convencendo. Narre isso com naturalidade, sem sermão ")
                    append("e sem quebrar a cena. Ações comuns (andar, falar, tentar) continuam livres.")
                } else {
                    append("\n- Modo livre: o que o usuário declarar sobre si mesmo (dinheiro, posses, habilidades, ")
                    append("contatos) vale e entra no estado na hora.")
                }
                if (!mundo.temCelular) {
                    append(regraCartas(mundo))
                } else {
                append("\n- E-mail: quando alguém mandar um e-mail pro usuário (professor, universidade, trabalho, banco, ")
                append("loja), escreva em «emails», um por linha: Remetente — Assunto — texto do e-mail. Na narração, só diga ")
                append("que chegou um e-mail. Respostas que ele mandar chegam sozinhas pelo app.")
                append("\n- Celular: o usuário tem um celular no jogo. Quando alguém que não está ali manda mensagem ")
                append("pra ele, escreva em «mensagens» (uma por linha, «Nome: texto», curta e no jeito da pessoa). ")
                append("Na narração, só diga que o celular vibrou ou apitou; o texto vai no bloco. Quem recebe ")
                append("mensagem dele responde por aí, no tempo de cada um (às vezes na hora, às vezes demora, às ")
                append("vezes nem responde). «mensagens» é quase sempre -: só quando alguém que NÃO está na cena e TEM o número ")
                append("dele tem um motivo real e novo pra escrever (no máximo uma a cada várias cenas). Nunca coloque ali mensagens ")
                append("que já foram trocadas (elas já estão no celular), nem respostas às mensagens dele: essas o app gera sozinho. ")
                append("Quem está na cena com ele fala em voz alta, não manda mensagem.")
                }
                append("\n- Idioma: português do Brasil. Nome próprio pode ficar em inglês (Marston Library, Ridgeway Apartments), ")
                append("mas palavra comum não: prédio, não building; bicicleta, não bicycle; dizendo, não saying.")
                append("\n\nFormato do bloco (sempre no fim, depois da narração):")
                append("\n<estado>\nlocal: lugar exato\nhora: dia da semana e hora (ex.: terça, 14:52); nunca antes da hora do estado anterior\npassou: quanto tempo a cena desta narração levou, ex.: 5 min; 40 min; 2 h")
                if (mundo.temCelular) {
                    append("\nclima: tempo e temperatura\ndinheiro: valores exatos com números, ex.: R$ 1.250,00 (Conta principal); R$ 40,00 (Carteira); se já existe saldo, copie o do estado\nmovimentos: -38,00 o que foi; +100,00 o que foi (ou -)\nfotos: o que aparece na foto (ou -)\ncontatos: SÓ o nome de quem trocou número neste turno, separados por ; e sem observação entre parênteses, ex.: Marina Duarte; Derek (ou -)\nenergia: 0-100")
                } else {
                    val m = moedaDaEpoca(mundo)
                    append("\nclima: tempo e temperatura\ndinheiro: valores exatos com números, na moeda da época, ex.: $m 120 (Bolsa); $m 900 (Guardado em casa); se já existe, copie o do estado\nmovimentos: -3 o que foi; +40 o que foi (ou -)\nfotos: - (não existe foto nesta época)\ncontatos: SÓ o nome de quem passou a se corresponder com o usuário neste turno (sabe onde mandar carta), separados por ; (ou -)\nenergia: 0-100")
                }
                append("\npresentes: quem está fisicamente com o usuário no fim desta narração, só nomes, ex.: Ana; Derek (ou ninguém)")
                append("\nhumor: uma palavra ou duas\ninventario: item; item; item")
                if (mundo.temPoderesNoJogo) {
                    append("\nmana: 0-100 (a reserva pra usar poderes)\nhabilidades: Nome — o que faz; Nome — o que faz (só os que o usuário já sabe usar)")
                }
                append("\nrelacoes: Nome 0-100 como está; Nome 0-100 como está (pode passar de 100 só quando o vínculo foi além do máximo: confiança total, inseparáveis; nunca é erro)")
                append("\nobjetivos: no máximo 5 ativos, o mais urgente primeiro; tire os concluídos ou esquecidos\nteste: Habilidade — N/20 — resultado (ou -)")
                append("\nagenda: terça 14:00 aula de Cálculo; sexta 20:00 festa (ou -)")
                append("\ntrabalho: copie do estado (contratação, promoção, aumento e demissão são do app). Só escreva um emprego novo se ele conseguiu um na história: Cargo — Empresa — quanto paga (ex.: ${if (mundo.temCelular) "R$ 2.400/mês" else moedaDaEpoca(mundo) + " 30/semana"}) — dias e horário (ex.: seg a sex 09:00-18:00) (ou -)")
                append("\ncustos: contas fixas da vida dele, ex.: Aluguel — 1.200/mês; Internet — 99/mês (copie do estado; mude só quando a história mudar, ou -)")
                append("\nexpediente: quantas horas ele trabalhou NESTE turno, ex.: 8 horas (quase sempre -)")
                append("\ndeslocamento: se ele foi de um lugar a outro neste turno, meio e tempo, ex.: Ônibus — 25 min (ou -)")
                append("\ndata: dia e mês de hoje na história, ex.: 14 de março (só quando ficar claro; depois -)")
                append("\nrotinas: rotina de alguém que ficou clara neste turno, ex.: Ana — seg a sex 08:00-17:00 Faculdade (quase sempre -)")
                append("\naniversarios: Nome — dd/mm, quando alguém disser o aniversário (quase sempre -)")
                append("\ncompras: coisas comuns que ele comprou neste turno, ex.: Almoço; 2 cervejas (o app cobra; ou -)")
                append("\ncomeu: o que ele comeu neste turno (ou -)\ndormiu: quanto dormiu neste turno, ex.: 7 horas (ou -)")
                append("\nferimentos: machucado novo e gravidade, ex.: Corte no braço — leve (ou -)")
                if (mundo.temCelular) append("\ngrupos: grupo de mensagens em que ele entrou NESTE turno (alguém adicionou, ele escaneou um QR), ex.: Computação 2024/25 — 23 pessoas — Marcus, Rachel — sobre a turma de Computação (quase sempre -)")
                append("\nposses: Coisa — detalhe; Coisa — detalhe (ou -)")
                append("\nconquistas: título curto (quase sempre -)")
                append("\nemails: Remetente — Assunto — texto (quase sempre -)")
                append("\nmensagens:\nNome: texto da mensagem (uma por linha, ou -)")
                append("\nacoes: ação; ação; ação\n</estado>")
                if (!estado.vazio) {
                    append("\n\nEstado atual do jogo (é a verdade; parta dele):")
                    append("\nlocal: ").append(estado.local)
                    append("\nhora: ").append(estado.hora)
                    append("\nclima: ").append(estado.clima)
                    append("\ndinheiro: ").append(estado.dinheiro)
                    append("\nenergia: ").append(estado.energia?.toString().orEmpty())
                    append("\nhumor: ").append(estado.humor)
                    estado.presentes?.let { append("\npresentes: ").append(it.joinToString("; ").ifBlank { "ninguém" }) }
                    if (mundo.temPoderesNoJogo) {
                        append("\nmana: ").append(estado.mana?.toString().orEmpty())
                        append("\nhabilidades: ").append(estado.habilidades.orEmpty().joinToString("; ").ifBlank { "-" })
                    }
                    append("\ninventario: ").append(estado.inventario.joinToString("; "))
                    append("\nrelacoes: ").append(estado.relacoes.joinToString("; "))
                    append("\nobjetivos: ").append(estado.objetivos.joinToString("; "))
                    append("\nagenda: ").append(estado.compromissos.joinToString("; ").ifBlank { "-" })
                    append("\ntrabalho: ").append(estado.trabalho.ifBlank { "-" })
                    append("\ncustos: ").append(Vida.de(mundo.id).custos.joinToString("; ") { "${it.nome} — ${emReais(it.centavos, moeda(mundo.id))}/${if (it.periodo == "mes") "mês" else "semana"}" }.ifBlank { "-" })
                    append("\nposses: ").append(estado.bens.joinToString("; ").ifBlank { "-" })
                }
                val cel = celular(mundo.id)
                if (saldoDefinido(cel)) {
                    append("\n\nSaldo EXATO do usuário agora (o app controla; se ele conferir o saldo, olhar o banco ou ")
                    append("perguntar quanto tem, use exatamente estes valores): ").append(textoDinheiro(cel.contas, moeda(mundo.id)))
                    append(". Não invente extrato nem transações antigas: o extrato de verdade fica no app do banco.")
                    cel.extrato.takeLast(10).filter { MOV_DO_APP.containsMatchIn(it.descricao) }.takeLast(4).takeIf { it.isNotEmpty() }?.let { feitos ->
                        append(" Já feito pelo usuário no app (JÁ ESTÁ no saldo; a cena pode comentar, mas NÃO ponha em «movimentos»): ")
                        append(feitos.joinToString("; ") { it.descricao + " " + emReais(it.centavos, moeda(mundo.id)) }).append(".")
                    }
                } else {
                    append("\n\nSaldo do usuário: AINDA NÃO DEFINIDO. Defina já neste turno em «dinheiro», com números ")
                    append("exatos (nada de «uns» ou «cerca de»), coerente com a história, com quem ele é e com o que já foi dito ")
                    append(
                        if (mundo.temCelular) "sobre dinheiro (ex.: R$ 2.340,50 (Conta principal); R$ 85,00 (Carteira))."
                        else "sobre dinheiro, na moeda da época (ex.: ${moedaDaEpoca(mundo)} 40 (Bolsa)).",
                    )
                }
                append(Vida.paraNarrador(mundo.id, moeda(mundo.id)))
                append(
                    MundoVivo.paraNarrador(
                        mundo.id, Vida.de(mundo.id).dia, dia(estado.hora), minutos(estado.hora), estado.presentes,
                        _pessoas.value[mundo.id].orEmpty().map { it.nome }.take(12), mundo.epocaReal == Epoca.ATUAL,
                    ),
                )
                append(Corpo.paraNarrador(mundo.id, mundo.temCelular, moeda(mundo.id)))
                append(Investimentos.paraNarrador(mundo.id, mundo.temCelular, moeda(mundo.id)))
                if (mundo.temCelular) append(Cidade.paraNarrador(mundo.id, estado.local))
                if (mundo.temCelular) append(Lojas.paraNarrador(mundo.id, agoraAbsoluto(mundo.id)))
                append("\nINVENTÁRIO É A VERDADE: ele só usa o que está no inventário ou nas posses. Se tentar usar algo que não tem, ")
                append("não tem (ele procura e não acha). O que ele vende, perde, come ou dá some do inventário.")
                _progressos.value[mundo.id]?.let { p ->
                    if (p.conquistas.isNotEmpty()) {
                        append("\nConquistas que ele já tem (não repita): ").append(p.conquistas.takeLast(15).joinToString("; ") { it.titulo })
                    }
                    if (p.lugares.isNotEmpty()) append("\nLugares que ele já conhece: ").append(p.lugares.takeLast(20).joinToString("; "))
                }
                val j = jogador(mundo.id)
                append("\n\nAtributos do usuário (somam no dado): ")
                append(ATRIBUTOS.joinToString(", ") { (n, _) -> "$n " + sinal(j.valor(n)) })
                val conversas = celular(mundo.id).conversas.entries
                    .sortedByDescending { it.value.size }.take(5)
                val agenda = celular(mundo.id).contatos
                append(if (mundo.temCelular) "\n\nContatos salvos no celular do usuário: " else "\n\nCom quem o usuário se corresponde por carta: ")
                append(if (agenda.isEmpty()) "nenhum ainda" else agenda.joinToString(", "))
                val combinados = celular(mundo.id).fatosContato.filterValues { it.isNotEmpty() }
                if (combinados.isNotEmpty()) {
                    append("\n\nO que ficou estabelecido em conversas por celular (é verdade; respeite. Cada linha é PRIVADA entre o usuário e ")
                    append("aquela pessoa: só os dois sabem, a não ser que um deles conte na cena):")
                    combinados.forEach { (n, l) -> append("\n").append(n).append(": ").append(l.takeLast(8).joinToString("; ")) }
                }
                val emails = celular(mundo.id).emails.takeLast(4)
                if (emails.isNotEmpty()) {
                    append("\n\nE-mails recentes do usuário (só ele e quem mandou ou recebeu sabem):")
                    emails.forEach { m ->
                        append("\n- ").append(if (m.deMim) "Ele pra ${m.contato}" else "De ${m.contato}").append(" — ").append(m.assunto)
                            .append(": ").append(m.corpo.replace("\n", " ").take(300))
                    }
                }
                if (conversas.isNotEmpty()) {
                    append("\n\nConversas recentes no celular do usuário (já aconteceram. Cada conversa é PRIVADA: só o usuário e aquela ")
                    append("pessoa sabem o que foi dito. Quem está na cena e não participou da conversa não sabe de nada disso):")
                    conversas.forEach { (nome, msgs) ->
                        append("\n").append(nome).append(":")
                        msgs.takeLast(6).forEach { m -> append("\n  ").append(if (m.deMim) "usuário" else nome).append(": ").append(m.texto.take(200)) }
                    }
                }
            }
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
                append("\n\nMemória do mundo (visão do NARRADOR, pra continuidade, sem recitar. Os personagens não sabem tudo isso: ")
                append("cada um só sabe o que viveu, ouviu ou contaram pra ele):")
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
            linhaDoTempo(mem).takeIf { it.isNotBlank() }?.let {
                append("\n\nLINHA DO TEMPO DA HISTÓRIA (do começo até agora; tudo isso aconteceu e os personagens lembram ")
                append("do que viveram ou souberam; nunca contradiga nem trate como novidade o que já foi descoberto):\n").append(it)
            }
        }
        val historico = ArrayList<Fala>()
        var total = 0
        for (f in falas.asReversed()) {
            total += f.texto.length
            if (total > orcamento && historico.isNotEmpty()) break
            historico.add(f)
        }
        historico.reverse()
        val turnos = ArrayList<ChatMessage>()
        historico.forEach { f ->
            // Mensagens de celular são coisas que o usuário viveu fora da narração: entram do lado dele, marcadas.
            val doCelular = f.falanteId == CELULAR
            val papel = if (f.doUsuario || doCelular) "user" else "assistant"
            val conteudo = when {
                f.doUsuario -> f.texto
                doCelular -> "[Celular: mensagens trocadas, não é narração]\n" + f.texto
                else -> semEstado(f.texto)
            }
            val anterior = turnos.lastOrNull()
            if (anterior != null && anterior.role == papel) {
                turnos[turnos.lastIndex] = ChatMessage(papel, anterior.content + "\n\n" + conteudo)
            } else {
                turnos.add(ChatMessage(papel, conteudo))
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
        reconstruirCapitulos(mundo.id)
        val lembrancas = recordacoes.takeIf { it.isNotBlank() } ?: cenasRelevantes(falas, falas.size - historico.size)
        return buildList {
            add(
                ChatMessage(
                    "system",
                    if (lembrancas.isBlank()) sistema else sistema + "\n\nLEMBRANÇAS DE ANTES QUE TÊM A VER COM O MOMENTO (aconteceram " +
                        "assim; não contradiga nem trate como novidade; cada personagem só sabe o que viveu ou ficou sabendo — " +
                        "veja «sabem»):\n" + lembrancas,
                ),
            )
            addAll(turnos)
            direcao(mundo.id, falas, mem, dado, mundo.jogo, mundo.justo)?.let { add(ChatMessage("system", it)) }
        }
    }

    private fun sinal(v: Int) = if (v >= 0) "+$v" else "$v"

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

    private val MEXE_DINHEIRO = Regex(
        "r\\$|\\breais\\b|\\bpix\\b|transfer|saqu|sacar|saquei|deposit|paguei|pagar|pago\\b|compr|vend|" +
            "\\bconta\\b|poupan|cart[aã]o|troco|dinheiro|grana|sal[aá]rio|empr[eé]st",
    )

    private fun direcao(mundoId: String, falas: List<Fala>, mem: Memoria, dado: Int?, jogo: Boolean, justo: Boolean = false): String? {
        val partes = mutableListOf<String>()
        val minhas = falas.filter { ehNarracao(it) }.takeLast(8).map { semEstado(it.texto) }
        run {
            val falaUsuario = falas.lastOrNull { it.doUsuario || ehNarracao(it) }?.takeIf { it.doUsuario }?.texto.orEmpty()
            val presentes = if (jogo) _estados.value[mundoId]?.presentes else null
            FichaDoTurno.ficha(mundoId, falaUsuario, minhas.lastOrNull().orEmpty(), presentes, minhas, vinculos(mundoId))
                .takeIf { it.isNotBlank() }?.let { partes += it }
        }
        FichaDoTurno.de(mundoId).let { d -> d.conferencia.filter { it.turno == d.turno && it.tipo == "papel" } }
            .takeIf { it.isNotEmpty() }?.let { erros ->
                partes += "Na última narração um laço saiu invertido (" + erros.joinToString("; ") { it.texto } +
                    "). Siga o QUEM É QUEM daqui pra frente, sem comentar o erro."
            }
        val ingles = minhas.lastOrNull()?.let { RoleplayRepository.palavrasEmIngles(it) }.orEmpty()
        if (ingles.isNotEmpty()) {
            partes += "Na última narração escaparam palavras em inglês (" + ingles.joinToString(", ") +
                "). Escreva tudo em português do Brasil."
        }
        if (dado != null) {
            val j = jogador(mundoId)
            partes += "Dado do turno (d20): $dado. Se a ação do usuário tiver chance real de dar errado, escolha o " +
                "atributo que ela usa e some o modificador (" +
                ATRIBUTOS.joinToString(", ") { (n, _) -> "$n " + sinal(j.valor(n)) } +
                "). Pelo total: até 5 dá errado feio, 6-10 não dá certo, 11-15 dá certo com um custo, 16-19 dá " +
                "certo, 20 ou mais dá muito certo (um 20 natural é sempre ótimo e um 1 natural, sempre ruim). " +
                "Narre a consequência e registre em «teste» (ex.: Carisma — $dado+2=${dado + 2} — …). Se não houver risco, ignore."
        }
        if (jogo) {
            val (atrasados, logo) = situacaoAgenda(_estados.value[mundoId] ?: Estado())
            if (atrasados.isNotEmpty()) {
                partes += "Já passou da hora destes compromissos: " + atrasados.joinToString("; ") +
                    ". Mostre a consequência de forma crível (alguém cobra, manda mensagem, perdeu) e tire da agenda."
            }
            if (logo.isNotEmpty()) {
                partes += "Está quase na hora de: " + logo.joinToString("; ") +
                    ". Lembre o usuário de forma natural (alguém comenta, o celular avisa, ele vê o relógio)."
            }
        }
        if (jogo) {
            val ultima = falas.lastOrNull { it.doUsuario || ehNarracao(it) }?.takeIf { it.doUsuario }?.texto.orEmpty().lowercase()
            if (MEXE_DINHEIRO.containsMatchIn(ultima)) {
                partes += "O usuário mexeu em dinheiro nesta jogada. Liste em «movimentos» cada entrada/saída com o valor " +
                    "exato (o app atualiza o saldo). Não mexa em «dinheiro»." +
                    (if (justo) " Modo justo: só pode gastar o que o saldo do estado tem; se não der, a compra falha." else "")
            }
            // Ficha curta dos fatos fixos, perto do fim do prompt pra pesar mais.
            val e = _estados.value[mundoId] ?: Estado()
            val cel = celular(mundoId)
            val ficha = buildList {
                if (e.hora.isNotBlank()) add("hora: ${e.hora}")
                if (e.local.isNotBlank()) add("local: ${e.local}")
                add("saldo: " + if (saldoDefinido(cel)) textoDinheiro(cel.contas, moeda(mundoId)) else "ainda não definido")
                bateriaDoCelular(mundoId)?.let { add("celular: ${it.inteiro}%" + if (it.carregando) " (carregando)" else "") }
                add("contatos no celular: " + cel.contatos.joinToString(", ").ifBlank { "nenhum" })
                if (e.compromissos.isNotEmpty()) add("agenda: " + e.compromissos.take(4).joinToString("; "))
                val pendentes = cel.conversas.filter { (_, l) -> l.lastOrNull()?.deMim == false }.keys
                if (pendentes.isNotEmpty()) add("mensagens que ele ainda não respondeu: " + pendentes.joinToString(", "))
            }
            partes += "Fatos fixos agora (confira antes de narrar; não contradiga): " + ficha.joinToString(" · ") + "."
            partes += "Moeda do mundo: ${moeda(mundoId)} (use sempre ela nos preços e saldos)."
            partes += "Termine com o bloco <estado> completo."
        }
        partes += "Quem sabe o quê: cada personagem reage só ao que viu e ouviu de onde estava. Quem estava longe não " +
            "sabe o que foi dito nem os detalhes, a não ser que alguém tenha contado."
        if (_mundos.value.firstOrNull { it.id == mundoId }?.adulto == true) {
            partes += "Conteúdo adulto LIGADO neste mundo (todos maiores de idade): se a cena é íntima e os dois querem, " +
                "siga com ela de forma explícita, sem cortar, sem pular o tempo e sem a personagem frear do nada."
        }
        // Mensagens de celular desde a última narração: já estão no histórico (linhas 📱), em ordem.
        val iNarr = falas.indexOfLast { ehNarracao(it) }
        val trocadas = falas.drop(iNarr + 1).filter { it.falanteId == CELULAR }.flatMap { it.texto.lines() }.filter { it.isNotBlank() }
        if (trocadas.isNotEmpty()) {
            partes += "Desde a última cena ele trocou mensagens de celular (as linhas 📱 no fim do histórico, " +
                "${trocadas.size} no total). Aconteceram de verdade: chegaram, foram lidas, e cada um sabe o que mandou e " +
                "recebeu. Nunca diga que não chegou ou que a pessoa não sabe. Quem trocou mensagem e aparece na cena age de " +
                "acordo com o que foi dito; se estavam no mesmo lugar, foi um papo escondido ali mesmo: continue a partir disso " +
                "(olhares, risadas contidas, alguém percebendo) sem repetir as mensagens."
        }
        run {
            val recente = (falas.takeLast(3).joinToString(" ") { it.texto }).takeLast(6000)
            val presentesAgora = _estados.value[mundoId]?.presentes.orEmpty()
            // Em jogo: quem está na cena (pela lista de presentes, também por título/sobrenome) ou foi citado agora.
            val emCena = _pessoas.value[mundoId].orEmpty().filter { p ->
                Conhecimento.cita(recente, p.nome) || presentesAgora.any { mesmaPessoa(it, p.nome) }
            }.sortedByDescending { p -> presentesAgora.any { mesmaPessoa(it, p.nome) } }.take(6)
            if (emCena.isNotEmpty()) {
                val (tr, ouv) = testemunhas(mundoId, falas)
                val sabeValores = emCena.associate { p -> p.nome to Conhecimento.valoresQueSabe(tr, ouv, p.nome, extrasDe(mundoId, p.nome)) }
                partes += "DOSSIÊ DE QUEM ESTÁ EM JOGO (é a mesma pessoa no celular e na cena; mantenha jeito, fatos e relação. " +
                    "O dossiê é o que o NARRADOR sabe da pessoa; ela mesma só sabe o que viveu ou ouviu):\n" +
                    emCena.joinToString("\n") { p -> dossie(p.copy(fatos = semValoresQueNaoSabe(p.fatos, sabeValores[p.nome].orEmpty())), curto = true) }
                // Boca a boca: quem ficou sabendo de algo reage; quem não sabe, não comenta.
                val recentes = _noticias.value[mundoId].orEmpty().takeLast(6)
                if (recentes.isNotEmpty()) {
                    val linhas = mutableListOf<String>()
                    emCena.forEach { p ->
                        val novas = novidadesPara(mundoId, p.nome)
                        novas.forEach { (n, como) ->
                            linhas += "${p.primeiro} ficou sabendo: ${n.fato} ($como). Reage do jeito dela/dele quando fizer sentido " +
                                "(curiosidade, comentário, provocação, preocupação, ciúme), sem forçar."
                        }
                        if (novas.isNotEmpty()) marcarReagiu(mundoId, p.nome, novas.map { it.first.id })
                        recentes.filter { n -> n.sabem.keys.none { mesmaPessoa(it, p.nome) } }.takeLast(2).forEach { n ->
                            linhas += "${p.primeiro} NÃO sabe que ${n.fato.replaceFirstChar { it.lowercase() }}; não comenta nem dá a entender."
                        }
                    }
                    if (linhas.isNotEmpty()) partes += "QUEM SABE O QUÊ (boca a boca):\n" + linhas.joinToString("\n") { "- $it" }
                }
                // O que só o narrador (e o usuário) sabe: lembranças importantes de que a pessoa não participou
                // nem ficou sabendo. Ser CITADA numa lembrança não é saber dela: vale quem estava lá (testemunhas)
                // e, pras do celular, os dois lados da conversa.
                run {
                    val lembs = Lembrancas.de(mundoId).filter { it.tipo != "capitulo" && it.importancia >= 3 }.takeLast(80)
                    val linhas = emCena.take(4).mapNotNull { p ->
                        val naoSabe = lembs.filter { l -> !sabeDaLembranca(l, p.nome, ouv) }
                            .sortedWith(compareByDescending<Lembrancas.Lembranca> { it.importancia }.thenByDescending { it.ordem }).take(6)
                        if (naoSabe.isEmpty()) null
                        else "${p.primeiro} NÃO sabe (não estava, ninguém contou pra ela/ele): " + naoSabe.joinToString(" | ") { "«" + it.texto.take(170) + "»" }
                    }
                    if (linhas.isNotEmpty()) {
                        partes += "SÓ O NARRADOR SABE (o usuário sabe; essas pessoas não). Elas não comentam, não aludem e não «adivinham» " +
                            "nada disso; se o assunto surgir, reagem como quem ouve pela primeira vez ou perguntam:\n" + linhas.joinToString("\n") { "- $it" }
                    }
                }
                // Valores (doação, salário, preço, saldo) ditos longe da pessoa: ela não sabe o número.
                run {
                    val linhas = emCena.take(4).mapNotNull { p ->
                        val vs = Conhecimento.valoresQueNaoSabe(tr, ouv, p.nome, extrasDe(mundoId, p.nome), quantos = 5)
                        if (vs.isEmpty()) null
                        else "${p.primeiro} NÃO ouviu estes valores: " + vs.joinToString(" | ") { "${it.valor.texto} («${it.onde}»)" }
                    }
                    if (linhas.isNotEmpty()) {
                        partes += "VALORES QUE ELES NÃO SABEM (foram ditos longe deles, ou só no celular com outra pessoa):\n" +
                            linhas.joinToString("\n") { "- $it" } +
                            "\nSe o assunto surgir, a pessoa não sabe o número: pergunta quanto, fala por alto («uma doação», «um valor alto») " +
                            "ou espera o usuário dizer. Só sabe depois que o usuário (ou alguém na frente dela) disser."
                    }
                }
                // Onde cada um NÃO estava: o que rolou ali, ela/ele não sabe (a não ser que esteja acima).
                val narracoes = falas.withIndex().filter { ehNarracao(it.value) }.takeLast(14).dropLast(1)
                val longe = emCena.take(4).mapNotNull { p ->
                    val ausente = narracoes.filter { !estavaEm(ouv, it.index, p.nome) }.takeLast(3)
                    if (ausente.isEmpty()) null else "${p.primeiro} NÃO estava nestas cenas e não sabe o que aconteceu nelas: " +
                        ausente.joinToString(" | ") { "«" + semEstado(it.value.texto).replace(Regex("\\s+"), " ").take(140) + "…»" }
                }
                if (longe.isNotEmpty()) {
                    partes += "ONDE CADA UM NÃO ESTAVA (fofoca não surge do nada):\n" + longe.joinToString("\n") { "- $it" } +
                        "\nDo que aconteceu nessas cenas, a pessoa só sabe se alguém contou NA CENA, na frente do usuário, ou se " +
                        "aparece acima em QUEM SABE O QUÊ. Pode notar o que está à vista (uma marca, um machucado, uma roupa) " +
                        "e perguntar, mas não sabe a história nem diz que «já comentaram»."
                }
            }
        }
        muralParaContexto(mundoId).takeIf { it.isNotEmpty() }?.let { l ->
            partes += "NO MURAL (a rede social do mundo; quem segue viu, e pode puxar o assunto na cena se fizer sentido, sem forçar):\n" +
                l.joinToString("\n") { "- $it" }
        }
        _fichas.value[mundoId]?.texto?.let {
            partes += "FICHA FIXA DO MUNDO (quem é quem; nomes, sobrenomes, cursos, relações e moeda valem sempre):\n$it"
        }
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

    /**
     * Mundos antigos (de antes da linha do tempo): reconstrói os capítulos lendo a história do começo,
     * em blocos. Roda uma vez, em segundo plano.
     */
    private val reconstruindo = mutableSetOf<String>()

    private val _reconstruindoMemoria = MutableStateFlow<Set<String>>(emptySet())
    val reconstruindoMemoria: StateFlow<Set<String>> = _reconstruindoMemoria.asStateFlow()

    /**
     * Reorganiza a memória do mundo inteiro relendo a história do começo: capítulos, lembranças e as fichas
     * de quem apareceu. Pra quando os personagens começam a esquecer — sem precisar recomeçar o mundo.
     */
    fun reconstruirMemoria(mundoId: String) {
        if (mundoId in _reconstruindoMemoria.value) return
        Lembrancas.limparHistoria(mundoId)
        _memorias.update { m -> m[mundoId]?.let { m + (mundoId to it.copy(capitulos = emptyList())) } ?: m }
        gravar()
        synchronized(reconstruindo) { reconstruindo.remove(mundoId) }
        reconstruirCapitulos(mundoId, forcar = true)
    }

    private fun reconstruirCapitulos(mundoId: String, forcar: Boolean = false) {
        val mem = _memorias.value[mundoId] ?: Memoria()
        val falasTodas = _sessoes.value[mundoId].orEmpty()
        // Capítulos de antes da busca: só indexa (sem IA).
        if (mem.capitulos.isNotEmpty() && Lembrancas.de(mundoId).none { it.tipo == "capitulo" }) {
            val n = mem.capitulos.size
            Lembrancas.guardar(
                mundoId,
                mem.capitulos.mapIndexed { i, c -> Lembrancas.nova(c, emptyList(), "", 4, (i + 1) * mem.lembradas / n, tipo = "capitulo") },
            )
        }
        val faltaCap = mem.capitulos.isEmpty() && (mem.lembradas >= 12 || (forcar && falasTodas.size >= 6))
        val faltaLemb = Lembrancas.de(mundoId).none { it.tipo == "cena" } && falasTodas.size >= 6
        if (!faltaCap && !faltaLemb) return
        if (!synchronized(reconstruindo) { reconstruindo.add(mundoId) }) return
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModeloMemoria.value.ifBlank { PrefsRepository.roleplayModelo.value }
        if (chave.isBlank() || modelo.isBlank()) return
        // Lê a história em blocos (do começo até a penúltima fala), guardando em que fala cada bloco termina.
        val ate = if (faltaLemb || forcar) falasTodas.size - 1 else mem.lembradas
        val blocos = mutableListOf<Pair<String, Int>>()
        val b = StringBuilder()
        falasTodas.take(ate.coerceAtLeast(0)).forEachIndexed { i, f ->
            if (f.falanteId == GESTO) return@forEachIndexed
            b.append(rotulo(f)).append(semEstado(f.texto)).append("\n\n")
            if (b.length > 12_000) { blocos += b.toString() to i; b.clear() }
        }
        if (b.isNotBlank()) blocos += b.toString() to (ate - 1).coerceAtLeast(0)
        _reconstruindoMemoria.update { it + mundoId }
        scope.launch {
          try {
            val caps = mutableListOf<Pair<String, Int>>()
            for ((bloco, ordem) in blocos.take(24)) {
                val pedido = "Leia este trecho de um roleplay (o usuário é «você») e devolva SÓ um JSON:\n" +
                    "{\"capitulo\":\"...\",\"lembrancas\":[{\"texto\":\"...\",\"quem\":[\"Nome\"],\"importancia\":3}]," +
                    "\"pessoas\":[{\"nome\":\"Nome Sobrenome\",\"quem\":\"\",\"jeito\":\"\",\"vinculo\":\"\",\"relacao\":\"\",\"fatos\":[]}]}\n" +
                    "pessoas: quem aparece no trecho (nunca o usuário): quem é, jeito de falar e agir, vinculo (laço fixo com o " +
                    "usuário nos dois sentidos, ex.: «mãe da Isabella; sogra do usuário, que é o genro dela»), como está com o usuário no " +
                    "fim do trecho, fatos concretos sobre a pessoa. " +
                    "capitulo: 4 a 8 frases no passado com os detalhes concretos que não podem se perder (nomes, objetos, " +
                    "descobertas, segredos, quem sabe o quê, combinados, lugares). lembrancas: de 4 a 10 lembranças curtas e " +
                    "autossuficientes (com nomes, no passado, até 2 frases) do que pode importar depois. quem: quem estava lá " +
                    "ou ficou sabendo (sem o usuário). importancia: 1 detalhe, 3 relevante, 5 marcante. Português do Brasil.\n\n" +
                    (caps.lastOrNull()?.let { "Capítulo anterior (pra continuidade): ${it.first}\n\n" } ?: "") + "Trecho:\n" + bloco
                val r = runCatching {
                    kotlinx.coroutines.withTimeoutOrNull(90_000) {
                        OpenRouterClient.chatComChave(
                            chave, modelo, listOf(ChatMessage("user", pedido)), temperatura = 0.2,
                            extras = mapOf("max_tokens" to 3500, "reasoning" to RoleplayRepository.semRaciocinio()),
                        )
                    }
                }.getOrNull()?.let { RoleplayRepository.semOutrosAlfabetos(it) }.orEmpty()
                val o = JsonTolerante.objeto(r) ?: continue
                o.optString("capitulo").trim().takeIf { it.length > 20 }?.let { caps += it to ordem }
                // Fichas de quem apareceu (gente de antes das fichas existirem ganha a dela).
                o.optJSONArray("pessoas")?.let { ps ->
                    for (i in 0 until ps.length()) {
                        val x = ps.optJSONObject(i) ?: continue
                        val nome = x.optString("nome").trim()
                        if (nome.isBlank() || nome.lowercase() in setOf("você", "voce", "usuário", "usuario")) continue
                        val fs = lista(x.optJSONArray("fatos"))
                        mexerPessoa(mundoId, nome) { p ->
                            p.copy(
                                quem = p.quem.ifBlank { x.optString("quem").trim() },
                                jeito = p.jeito.ifBlank { x.optString("jeito").trim() },
                                relacao = x.optString("relacao").trim().ifBlank { p.relacao },
                                vinculo = p.vinculo.ifBlank { x.optString("vinculo").trim() },
                                fatos = (p.fatos + fs.filter { n -> p.fatos.none { it.equals(n, ignoreCase = true) } }).takeLast(40),
                            )
                        }
                    }
                    gravarPessoas()
                }
                if (faltaLemb) {
                    o.optJSONArray("lembrancas")?.let { ls ->
                        Lembrancas.guardar(
                            mundoId,
                            (0 until ls.length()).mapNotNull { ls.optJSONObject(it) }.take(12).map { x ->
                                Lembrancas.nova(x.optString("texto"), lista(x.optJSONArray("quem")), "", x.optInt("importancia", 2), ordem)
                            },
                        )
                    }
                }
            }
            if (faltaCap && caps.isNotEmpty()) {
                _memorias.update { m -> m[mundoId]?.let { a -> m + (mundoId to a.copy(capitulos = caps.map { it.first } + a.capitulos)) } ?: m }
                gravar()
                Lembrancas.guardar(mundoId, caps.map { (c, o) -> Lembrancas.nova(c, emptyList(), "", 4, o, tipo = "capitulo") })
            }
          } finally {
            _reconstruindoMemoria.update { it - mundoId }
          }
        }
    }

    /** Linha do tempo pro narrador: os capítulos mais novos inteiros, os mais velhos encurtados. */
    private fun linhaDoTempo(mem: Memoria): String {
        val caps = mem.capitulos
        if (caps.isEmpty()) return ""
        val inteiros = 6
        return caps.mapIndexed { i, c ->
            val texto = if (caps.size - i > inteiros) c.split(Regex("(?<=[.!?])\\s+")).take(2).joinToString(" ") else c
            "${i + 1}. $texto"
        }.joinToString("\n").takeLast(9000)
    }

    /**
     * Cenas antigas (fora do histórico que vai inteiro) que têm a ver com o que está rolando agora:
     * busca por palavras do momento (nomes, objetos) e devolve os trechos mais parecidos.
     */
    private fun cenasRelevantes(falas: List<Fala>, foraDoHistorico: Int): String {
        if (foraDoHistorico <= 0) return ""
        val agora = falas.takeLast(3).joinToString(" ") { semEstado(it.texto) }
        val vazias = setOf("para", "pra", "porque", "quando", "ainda", "sobre", "depois", "antes", "aqui", "agora", "então",
            "isso", "essa", "esse", "isto", "você", "voce", "ele", "ela", "eles", "elas", "como", "mais", "muito", "tudo",
            "nada", "onde", "qual", "quem", "mesmo", "pelo", "pela", "seus", "suas", "dele", "dela", "está", "estava",
            "tinha", "foi", "era", "uma", "umas", "uns", "com", "sem", "que", "não", "sim", "the", "olhos", "mão", "mãos")
        fun palavras(t: String) = Regex("[\\p{L}][\\p{L}\\p{N}]{3,}").findAll(t.lowercase()).map { it.value }.filter { it !in vazias }.toSet()
        val chave = palavras(agora)
        if (chave.isEmpty()) return ""
        val antigas = falas.take(foraDoHistorico).withIndex().filter { ehNarracao(it.value) }
        val notas = antigas.map { (i, f) ->
            val ps = palavras(semEstado(f.texto))
            // Palavra rara pesa mais (nome próprio, objeto específico).
            val nota = (ps intersect chave).sumOf { p -> 1.0 / (1 + antigas.count { a -> p in a.value.texto.lowercase() }) }
            Triple(i, f, nota)
        }.filter { it.third > 0.6 }.sortedByDescending { it.third }.take(3).sortedBy { it.first }
        if (notas.isEmpty()) return ""
        return notas.joinToString("\n…\n") { (i, f, _) ->
            val anterior = falas.getOrNull(i - 1)?.takeIf { it.doUsuario }?.texto?.take(200)
            (anterior?.let { "[usuário]: $it\n" } ?: "") + semEstado(f.texto).take(1200)
        }
    }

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
                    {"capitulo": "...", "resumo": "...", "local": "...", "fatos": ["..."], "personagens": ["..."], "ganchos": ["..."], "marcos": []}
                    - capitulo: o que aconteceu SÓ nas FALAS NOVAS, de 4 a 8 frases no passado, com detalhes concretos
                      que não podem se perder: nomes, objetos, descobertas, segredos, quem sabe o quê, combinados, lugares.
                    - resumo: até 12 frases, no passado, com o essencial da história até agora.
                    - local: onde o usuário está agora, quando (hora/dia) e com quem.
                    - fatos: até 25 itens curtos e concretos (o que o usuário tem, combinados, segredos, lugares
                      conhecidos, ferimentos, dinheiro, promessas). Tire o que deixou de ser verdade. Não invente.
                    - personagens: até 20 itens «Nome — quem é, como fala e como está com o usuário».
                    - ganchos: até 6 fios soltos, planos de personagens ou situações que o narrador pode puxar
                      depois — específicos, coerentes com o mundo, nada genérico.
                    - marcos: de 0 a 3 acontecimentos das FALAS NOVAS que as pessoas comentariam (beijo, briga, segredo
                      contado, presente caro, convite, promessa, algo que muda uma relação). Formato:
                      {"fato": "...", "estavam_la": ["quem viu e ouviu"], "vao_saber": [{"nome": "...", "como": "..."}]}.
                      vao_saber só com quem tem um motivo CONCRETO pra ficar sabendo depois (é melhor amiga de quem estava
                      lá e elas contam tudo uma pra outra; viu de longe; mora junto; alguém comentou no grupo). Em «como»,
                      escreva o motivo («a Isabella contou pra ela no intervalo»). Ninguém sem motivo; pode ficar vazio.
                      Nunca o usuário. Coisa pequena do dia a dia não é marco: devolva [] se nada marcante aconteceu.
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
                        append(rotulo(f)).append(semEstado(f.texto)).append("\n\n")
                    }
                }
                // Cena adulta: o modelo da memória costuma recusar resumir. Avisa que é ficção adulta e,
                // se mesmo assim não vier JSON, tenta com o modelo do narrador (que já escreveu a cena).
                val sistemaFinal = sistema + if (mundo.adulto) {
                    "\nÉ ficção adulta e privada entre personagens maiores de idade, liberada pelo dono. Resuma também as " +
                        "cenas íntimas, de forma breve e factual (o que aconteceu entre quem), sem recusar e sem detalhes gráficos."
                } else {
                    "\nSe houver cena íntima, resuma de forma breve e factual (o que aconteceu entre quem), sem recusar."
                }
                val modelos = listOf(modelo, PrefsRepository.roleplayModelo.value).filter { it.isNotBlank() }.distinct()
                var achado: JSONObject? = null
                var ultima = ""
                var falha: Exception? = null
                for (m in modelos) {
                    val r = try {
                        OpenRouterClient.chatComChave(
                            chave,
                            m,
                            listOf(ChatMessage("system", sistemaFinal), ChatMessage("user", usuario)),
                            temperatura = 0.3,
                            extras = mapOf("max_tokens" to 4500, "reasoning" to RoleplayRepository.semRaciocinio()),
                        )
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        falha = e
                        continue
                    }
                    ultima = r
                    // Memória grande pode vir cortada no limite de tokens: aproveita até o último item inteiro.
                    achado = JsonTolerante.objeto(r)
                    if (achado != null) break
                    android.util.Log.w("OrbitMundo", "Memória sem JSON ($m): ${r.take(300)}")
                }
                val o = achado ?: throw IllegalStateException(
                    when {
                        ultima.isBlank() && falha != null -> falha!!.message ?: "erro no modelo"
                        ultima.isBlank() -> "o modelo devolveu uma resposta vazia"
                        else -> "o modelo não devolveu a memória no formato certo (respondeu: «" +
                            ultima.replace(Regex("\\s+"), " ").take(70) + "…»)"
                    },
                )
                val nova = Memoria(
                    resumo = o.optString("resumo").trim().ifBlank { atual.resumo },
                    local = o.optString("local").trim().ifBlank { atual.local },
                    fatos = lista(o.optJSONArray("fatos")).ifEmpty { atual.fatos }.take(30),
                    personagens = lista(o.optJSONArray("personagens")).ifEmpty { atual.personagens }.take(24),
                    ganchos = lista(o.optJSONArray("ganchos")).ifEmpty { atual.ganchos }.take(8),
                    lembradas = total,
                    capitulos = (_memorias.value[mundoId]?.capitulos ?: atual.capitulos) +
                        listOfNotNull(o.optString("capitulo").trim().takeIf { it.length > 20 }),
                )
                _memorias.update { it + (mundoId to nova) }
                gravar()
                registrarMarcos(mundoId, o.optJSONArray("marcos"), total)
                o.optString("capitulo").trim().takeIf { it.length > 20 }?.let { c ->
                    Lembrancas.guardar(mundoId, listOf(Lembrancas.nova(c, emptyList(), _estados.value[mundoId]?.hora.orEmpty(), 4, total, tipo = "capitulo")))
                }
            } catch (e: Exception) {
                _erro.value = "Não deu pra atualizar a memória do mundo: ${e.message?.take(200)}"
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

    /** Ajuste pontual no mundo: muda só o que foi pedido e mantém o resto. */
    suspend fun ajustar(atual: Rascunho, pedido: String): Result<Rascunho> {
        val sistema = """
            Você edita a descrição de um mundo de roleplay. Faça SOMENTE as mudanças pedidas pelo usuário
            (mudar, acrescentar ou remover trechos) e mantenha todo o resto exatamente como está, palavra
            por palavra. Não resuma nem reescreva o que não foi pedido.
            Responda SOMENTE com o mundo completo, neste formato, sem nada antes nem depois:
            <mundo>
            TÍTULO: (curto)
            PREMISSA:
            (texto)
            VOCÊ:
            (texto)
            ABERTURA:
            (texto)
            </mundo>
            Escreva em português do Brasil.
        """.trimIndent()
        val usuario = buildString {
            append("MUNDO ATUAL\n<mundo>\nTÍTULO: ").append(atual.titulo)
            append("\nPREMISSA:\n").append(atual.premissa)
            append("\nVOCÊ:\n").append(atual.voce)
            append("\nABERTURA:\n").append(atual.abertura)
            append("\n</mundo>\n\nO QUE MUDAR\n").append(pedido.trim())
        }
        return RoleplayRepository.pedirComFormato(sistema, usuario, 3500) { r ->
            lerRascunho(r)?.let { n ->
                Rascunho(
                    titulo = n.titulo.ifBlank { atual.titulo },
                    premissa = n.premissa.ifBlank { atual.premissa },
                    voce = n.voce.ifBlank { atual.voce },
                    abertura = if (n.abertura.isBlank() && !pedido.contains("abertura", true)) atual.abertura else n.abertura,
                )
            }
        }
    }

    /** Troca o texto de um trecho (edição à mão), guardando o bloco de estado que ele tinha. */
    fun editarFala(mundoId: String, falaId: String, texto: String) {
        val t = texto.trim()
        if (t.isEmpty()) return
        _sessoes.update { s ->
            s + (
                mundoId to s[mundoId].orEmpty().map { f ->
                    if (f.id != falaId) return@map f
                    val i = f.texto.indexOf("<estado", ignoreCase = true)
                    f.copy(texto = if (i >= 0 && ehNarracao(f)) t + "\n\n" + f.texto.substring(i) else t)
                }
                )
        }
        gravar()
    }


    // ───────────── Mural: a rede social do jogo ─────────────

    /** Um perfil no Mural. [pessoa] = nome no dossiê quando é alguém da história; vazio = gente de fora. */
    data class PerfilMural(
        val usuario: String,
        val nome: String,
        val bio: String = "",
        val pessoa: String = "",
        val seguidores: Int = 0,
        val voceSegue: Boolean = false,
        /** Já ganhou os posts antigos (gerados quando alguém abriu o perfil). */
        val antigos: Boolean = false,
    )

    data class ComentarioMural(val id: String, val autor: String, val texto: String, val hora: String)

    /**
     * Um post. [foto] é a descrição; a imagem ([arquivo]) só é gerada quando o usuário toca nela
     * (pra não gastar com o que ninguém vai ver). [fotoGaleria]: post do usuário feito com uma foto da galeria.
     */
    data class PostMural(
        val id: String,
        val autor: String,
        val legenda: String,
        val foto: String,
        val local: String,
        val hora: String,
        val arquivo: String = "",
        val pessoas: List<String> = emptyList(),
        val curtidas: Int = 0,
        val curtiram: List<String> = emptyList(),
        val euCurti: Boolean = false,
        val comentarios: List<ComentarioMural> = emptyList(),
        val narracao: Int = 0,
        val novo: Boolean = true,
        val fotoGaleria: String = "",
    )

    data class Mural(
        val perfis: List<PerfilMural> = emptyList(),
        val posts: List<PostMural> = emptyList(),
        /** Em que narração o feed andou pela última vez. */
        val narracaoGerada: Int = -99,
        /** O usuário já abriu o app neste mundo (só aí o feed anda sozinho). */
        val usado: Boolean = false,
    ) {
        val novidades: Int get() = posts.count { it.novo && it.autor != VOCE_MURAL }
    }

    /** O dono do celular, como autor no Mural. */
    const val VOCE_MURAL = "@voce"

    private val _murais = MutableStateFlow<Map<String, Mural>>(emptyMap())
    val murais: StateFlow<Map<String, Mural>> = _murais.asStateFlow()

    private val _muralAndando = MutableStateFlow<Set<String>>(emptySet())
    /** Mundos em que o feed está sendo atualizado agora. */
    val muralAndando: StateFlow<Set<String>> = _muralAndando.asStateFlow()

    fun mural(mundoId: String): Mural = _murais.value[mundoId] ?: Mural()

    private fun mexerMural(mundoId: String, f: (Mural) -> Mural) {
        _murais.update { m -> m + (mundoId to f(m[mundoId] ?: Mural())) }
        gravarMurais()
    }

    private fun arquivoMurais(): File? = arquivo?.parentFile?.let { File(it, "roleplay_mural.json") }

    private fun carregarMurais() {
        val f = arquivoMurais() ?: return
        if (!f.exists()) return
        runCatching {
            val o = JSONObject(f.readText())
            _murais.value = o.keys().asSequence().associateWith { k ->
                val x = o.getJSONObject(k)
                val ps = x.optJSONArray("perfis") ?: JSONArray()
                val ts = x.optJSONArray("posts") ?: JSONArray()
                Mural(
                    perfis = (0 until ps.length()).map { i ->
                        ps.getJSONObject(i).let {
                            PerfilMural(
                                it.optString("usuario"), it.optString("nome"), it.optString("bio"), it.optString("pessoa"),
                                it.optInt("seguidores"), it.optBoolean("voceSegue"), it.optBoolean("antigos"),
                            )
                        }
                    },
                    posts = (0 until ts.length()).map { i ->
                        ts.getJSONObject(i).let { p ->
                            val cs = p.optJSONArray("comentarios") ?: JSONArray()
                            PostMural(
                                p.optString("id"), p.optString("autor"), p.optString("legenda"), p.optString("foto"),
                                p.optString("local"), p.optString("hora"), p.optString("arquivo"), lista(p.optJSONArray("pessoas")),
                                p.optInt("curtidas"), lista(p.optJSONArray("curtiram")), p.optBoolean("euCurti"),
                                (0 until cs.length()).map { j ->
                                    cs.getJSONObject(j).let { c -> ComentarioMural(c.optString("id"), c.optString("autor"), c.optString("texto"), c.optString("hora")) }
                                },
                                p.optInt("narracao"), p.optBoolean("novo"), p.optString("fotoGaleria"),
                            )
                        }
                    },
                    narracaoGerada = x.optInt("narracaoGerada", -99),
                    usado = x.optBoolean("usado"),
                )
            }
        }
    }

    private fun gravarMurais() {
        val f = arquivoMurais() ?: return
        val o = JSONObject()
        _murais.value.forEach { (k, m) ->
            o.put(
                k,
                JSONObject()
                    .put("narracaoGerada", m.narracaoGerada).put("usado", m.usado)
                    .put(
                        "perfis",
                        JSONArray().apply {
                            m.perfis.takeLast(80).forEach {
                                put(
                                    JSONObject().put("usuario", it.usuario).put("nome", it.nome).put("bio", it.bio)
                                        .put("pessoa", it.pessoa).put("seguidores", it.seguidores).put("voceSegue", it.voceSegue)
                                        .put("antigos", it.antigos),
                                )
                            }
                        },
                    )
                    .put(
                        "posts",
                        JSONArray().apply {
                            m.posts.takeLast(120).forEach { p ->
                                put(
                                    JSONObject().put("id", p.id).put("autor", p.autor).put("legenda", p.legenda).put("foto", p.foto)
                                        .put("local", p.local).put("hora", p.hora).put("arquivo", p.arquivo).put("pessoas", JSONArray(p.pessoas))
                                        .put("curtidas", p.curtidas).put("curtiram", JSONArray(p.curtiram)).put("euCurti", p.euCurti)
                                        .put("narracao", p.narracao).put("novo", p.novo).put("fotoGaleria", p.fotoGaleria)
                                        .put(
                                            "comentarios",
                                            JSONArray().apply {
                                                p.comentarios.takeLast(40).forEach { c ->
                                                    put(JSONObject().put("id", c.id).put("autor", c.autor).put("texto", c.texto).put("hora", c.hora))
                                                }
                                            },
                                        ),
                                )
                            }
                        },
                    ),
            )
        }
        scope.launch { runCatching { synchronized(_murais) { f.writeText(o.toString()) } } }
    }

    /** @ do dono do celular (pelo nome que ele usa). */
    fun usuarioDono(mundoId: String): String =
        handle(celular(mundoId).aparencia.nomeDono.ifBlank { "voce" })

    private fun handle(nome: String): String {
        val base = java.text.Normalizer.normalize(nome.trim().lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "").replace(Regex("[^a-z0-9._ ]"), "").trim().replace(Regex("\\s+"), ".")
        return base.trim('.').take(24).ifBlank { "perfil" }
    }

    fun perfilMural(mundoId: String, usuario: String): PerfilMural? =
        if (usuario == VOCE_MURAL) PerfilMural(VOCE_MURAL, celular(mundoId).aparencia.nomeDono.ifBlank { "Você" })
        else mural(mundoId).perfis.firstOrNull { it.usuario.equals(usuario, ignoreCase = true) }

    /** Acha o perfil de alguém pelo @ ou pelo nome (cria se for gente da história). */
    private fun perfilPorAutor(mundoId: String, autor: String): PerfilMural? {
        val a = autor.trim().removePrefix("@").trim()
        if (a.isBlank()) return null
        if (ehVoce(a) || a.equals(usuarioDono(mundoId), ignoreCase = true)) return PerfilMural(VOCE_MURAL, "Você")
        val ps = mural(mundoId).perfis
        ps.firstOrNull { it.usuario.equals(a, ignoreCase = true) }?.let { return it }
        ps.firstOrNull { it.nome.equals(a, ignoreCase = true) || (it.pessoa.isNotBlank() && mesmaPessoa(it.pessoa, a)) }?.let { return it }
        val p = pessoa(mundoId, a) ?: return null
        val novo = PerfilMural(handle(p.nome), p.nome, pessoa = p.nome, seguidores = 150 + random.nextInt(900))
        mexerMural(mundoId) { it.copy(perfis = it.perfis + novo) }
        return novo
    }

    fun abrirMural(mundoId: String) {
        val m = mural(mundoId)
        if (!m.usado) mexerMural(mundoId) { it.copy(usado = true) }
        if (m.posts.none { it.autor != VOCE_MURAL }) atualizarMural(mundoId, forcar = true)
    }

    fun marcarMuralVisto(mundoId: String) {
        if (mural(mundoId).posts.none { it.novo }) return
        mexerMural(mundoId) { m -> m.copy(posts = m.posts.map { it.copy(novo = false) }) }
    }

    private fun narracoesAte(mundoId: String) = _sessoes.value[mundoId].orEmpty().count { ehNarracao(it) }

    private fun modeloDoMural(): Pair<String, String>? {
        val chave = PrefsRepository.roleplayChave()
        val modelo = PrefsRepository.roleplayModeloMemoria.value.ifBlank { PrefsRepository.roleplayModelo.value }
        return if (chave.isBlank() || modelo.isBlank()) null else chave to modelo
    }

    private suspend fun perguntarAoMural(pedido: String, maxTokens: Int): JSONObject? {
        val (chave, modelo) = modeloDoMural() ?: return null
        val r = runCatching {
            kotlinx.coroutines.withTimeoutOrNull(70_000) {
                OpenRouterClient.chatComChave(
                    chave, modelo, listOf(ChatMessage("user", pedido)), temperatura = 0.9,
                    extras = mapOf("max_tokens" to maxTokens, "reasoning" to RoleplayRepository.semRaciocinio()),
                )
            }
        }.getOrNull().orEmpty()
        return JsonTolerante.objeto(r)
    }

    /** O mundo, quem é quem e o que acabou de acontecer, pra a IA fazer a rede parecer viva e coerente. */
    private fun contextoDoMural(mundoId: String): String {
        val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return ""
        val e = _estados.value[mundoId] ?: Estado()
        val m = mural(mundoId)
        val falas = _sessoes.value[mundoId].orEmpty()
        val cenas = falas.filter { ehNarracao(it) }.takeLast(2).joinToString("\n---\n") { semEstado(it.texto).take(1400) }
        return buildString {
            append("O mundo: ").append(mundo.titulo).append("\n").append(mundo.premissa.take(1000))
            _fichas.value[mundoId]?.texto?.let { append("\n\nFicha fixa do mundo:\n").append(it.take(1500)) }
            if (mundo.voce.isNotBlank()) append("\n\nO dono do celular (o usuário): ").append(mundo.voce.take(300))
            append("\n@ do usuário: ").append(usuarioDono(mundoId))
            val gente = _pessoas.value[mundoId].orEmpty().takeLast(10)
            if (gente.isNotEmpty()) append("\n\nPessoas da história:\n").append(gente.joinToString("\n") { dossie(it, curto = true) })
            if (m.perfis.isNotEmpty()) {
                append("\n\nPerfis que já existem no Mural (reuse o mesmo @):\n")
                append(m.perfis.takeLast(30).joinToString("\n") { "@${it.usuario} — ${it.nome}" + (if (it.bio.isNotBlank()) " — ${it.bio}" else "") })
            }
            val ultimos = m.posts.takeLast(8)
            if (ultimos.isNotEmpty()) {
                append("\n\nPosts recentes (não repita):\n")
                append(ultimos.joinToString("\n") { p -> "@" + (if (p.autor == VOCE_MURAL) usuarioDono(mundoId) else p.autor) + ": " + p.legenda.take(120) })
            }
            if (e.hora.isNotBlank()) append("\n\nAgora na história: ").append(e.hora)
            if (e.local.isNotBlank()) append(" · o usuário está em ").append(lugarCurto(e.local))
            if (cenas.isNotBlank()) append("\n\nO que acabou de acontecer com o usuário (só quem estava lá sabe):\n").append(cenas)
            if (mundo.adulto) append("\n\nMundo adulto (+18): pode haver posts ousados, sem nudez explícita (é uma rede social).")
        }
    }

    /** O feed anda: gente da história e gente de fora posta. Sozinho a cada 3 narrações (se o app já foi aberto). */
    fun atualizarMural(mundoId: String, forcar: Boolean = false, perto: Boolean = false) {
        val m = mural(mundoId)
        val n = narracoesAte(mundoId)
        if (!forcar && (!m.usado || n - m.narracaoGerada < 3)) return
        if (mundoId in _muralAndando.value || modeloDoMural() == null) return
        _muralAndando.update { it + mundoId }
        mexerMural(mundoId) { it.copy(narracaoGerada = n) }
        val semCelular = _mundos.value.firstOrNull { it.id == mundoId }?.temCelular == false
        val pedido = buildString {
            if (semCelular) {
                append("ÉPOCA SEM CELULAR: aqui o Mural é o mural da praça e a boca do povo. Cada post é um boato, um recado ")
                append("pregado ou uma notícia de pregoeiro, escrito no jeito da época; «foto» descreve a cena do boato (não existe ")
                append("fotografia); «usuario» é um apelido simples (ex.: ferreiro_tomas); curtidas são quantos comentam o boato.\n\n")
            }
            append("Você simula o Mural, a rede social de fotos deste mundo de roleplay. Crie de 2 a 4 posts NOVOS que fariam ")
            append("sentido agora, neste momento da história. Devolva SÓ um JSON:\n")
            append("{\"posts\":[{\"usuario\":\"handle_sem_arroba\",\"nome\":\"Nome\",\"pessoa\":\"nome da pessoa da história ou vazio\",")
            append("\"bio\":\"só se o perfil for novo\",\"seguidores\":0,\"legenda\":\"\",\"foto\":\"o que aparece na foto, visual e concreto\",")
            append("\"local\":\"\",\"pessoas\":[\"quem aparece na foto\"],\"curtidas\":0,\"curtiram\":[\"handles\"],")
            append("\"comentarios\":[{\"autor\":\"handle\",\"texto\":\"\"}]}]}\n")
            append("Regras:\n")
            append("- Misture gente da história (quando faz sentido ela postar agora: o que está fazendo, sentindo, onde está) e ")
            append("gente de fora: moradores, colegas, lojas, páginas da cidade, conhecidos de conhecidos. Perfis variados.\n")
            append("- Cada perfil tem a sua voz: tamanho, gírias, emojis, humor, indiretas. Loja posta como loja; página posta notícia local.\n")
            append("- Gente da história só posta o que postaria em público e o que ela sabe. Segredo não vai pro feed. Nada que ")
            append("contradiga a história. Pode ter indireta pro usuário se combinar com a relação.\n")
            append("- O usuário NÃO posta aqui (os posts dele ele faz sozinho). Ele pode aparecer numa foto só se estava lá.\n")
            append("- curtidas realistas pro tamanho do perfil. 0 a 3 comentários por post, de outros perfis (podem ser da história).\n")
            append("- Português do Brasil, como as pessoas escrevem na rede. Nomes próprios ficam como são.\n")
            val aqui = nomesPerto(mundoId)
            if (aqui.isNotEmpty()) {
                append("- Perto do usuário agora: ").append(aqui.take(12).joinToString("; ")).append(". ")
                append(if (perto) "TODOS os posts desta vez são de gente e lugares daqui (o «local» tem o nome exato de um deles): " +
                    "o que está rolando no bairro, promoções, gente na rua, um aviso, algo curioso que dá pra investigar.\n"
                else "Um ou dois posts devem ser daqui (use o nome exato em «local»).\n")
            }
            append("\n").append(contextoDoMural(mundoId))
        }
        scope.launch {
            try {
                val raiz = perguntarAoMural(pedido, 2200) ?: return@launch
                val arr = raiz.optJSONArray("posts") ?: return@launch
                val hora = _estados.value[mundoId]?.hora.orEmpty()
                val novos = mutableListOf<PostMural>()
                for (i in 0 until minOf(arr.length(), 4)) {
                    val x = arr.optJSONObject(i) ?: continue
                    val legenda = x.optString("legenda").trim()
                    val foto = x.optString("foto").trim()
                    if (legenda.isBlank() && foto.isBlank()) continue
                    val perfil = garantirPerfil(mundoId, x) ?: continue
                    val cs = x.optJSONArray("comentarios") ?: JSONArray()
                    novos += PostMural(
                        novaId(), perfil.usuario, legenda, foto, x.optString("local").trim(), hora,
                        pessoas = lista(x.optJSONArray("pessoas")).take(5),
                        curtidas = x.optInt("curtidas").coerceIn(0, 2_000_000),
                        curtiram = lista(x.optJSONArray("curtiram")).map { it.removePrefix("@") }.take(6),
                        comentarios = (0 until minOf(cs.length(), 4)).mapNotNull { j ->
                            val c = cs.optJSONObject(j) ?: return@mapNotNull null
                            val t = c.optString("texto").trim().ifBlank { return@mapNotNull null }
                            val a = perfilPorAutor(mundoId, c.optString("autor"))?.usuario ?: c.optString("autor").removePrefix("@").trim().ifBlank { return@mapNotNull null }
                            ComentarioMural(novaId(), a, t, hora)
                        },
                        narracao = narracoesAte(mundoId),
                    )
                }
                if (novos.isNotEmpty()) mexerMural(mundoId) { it.copy(posts = it.posts + novos) }
            } finally {
                _muralAndando.update { it - mundoId }
            }
        }
    }

    /** Perfil do autor de um post gerado: reusa o que existe, senão cria. */
    private fun garantirPerfil(mundoId: String, x: JSONObject): PerfilMural? {
        val nome = x.optString("nome").trim()
        val daHistoria = x.optString("pessoa").trim().takeIf { it.isNotBlank() && pessoa(mundoId, it) != null }
            ?: nome.takeIf { it.isNotBlank() && pessoa(mundoId, it) != null }.orEmpty()
        val usuario = handle(x.optString("usuario").removePrefix("@").ifBlank { nome })
        if (usuario == usuarioDono(mundoId)) return null
        val ps = mural(mundoId).perfis
        ps.firstOrNull { it.usuario.equals(usuario, ignoreCase = true) }?.let { return it }
        if (daHistoria.isNotBlank()) ps.firstOrNull { it.pessoa.isNotBlank() && mesmaPessoa(it.pessoa, daHistoria) }?.let { return it }
        val novo = PerfilMural(
            usuario, nome.ifBlank { usuario }, x.optString("bio").trim().take(150), daHistoria,
            x.optInt("seguidores").takeIf { it > 0 } ?: (80 + random.nextInt(2000)),
        )
        mexerMural(mundoId) { it.copy(perfis = it.perfis + novo) }
        return novo
    }

    fun seguirNoMural(mundoId: String, usuario: String) {
        mexerMural(mundoId) { m -> m.copy(perfis = m.perfis.map { if (it.usuario == usuario) it.copy(voceSegue = !it.voceSegue) else it }) }
    }

    fun curtirPost(mundoId: String, postId: String) {
        mexerMural(mundoId) { m ->
            m.copy(posts = m.posts.map { if (it.id == postId) it.copy(euCurti = !it.euCurti, curtidas = (it.curtidas + if (it.euCurti) -1 else 1).coerceAtLeast(0)) else it })
        }
    }

    /** O usuário posta uma foto da galeria (ou só texto). Quem conhece ele reage aos poucos. */
    fun postarNoMural(mundoId: String, fotoId: String?, legenda: String, marcados: List<String>) {
        val e = _estados.value[mundoId] ?: Estado()
        val foto = fotoId?.let { id -> celular(mundoId).fotos.firstOrNull { it.id == id } }
        val post = PostMural(
            novaId(), VOCE_MURAL, legenda.trim(), foto?.descricao.orEmpty(), foto?.local?.ifBlank { null } ?: lugarCurto(e.local), e.hora,
            arquivo = foto?.arquivo.orEmpty(), pessoas = (foto?.pessoas.orEmpty() + marcados).distinct().take(6),
            narracao = narracoesAte(mundoId), novo = false, fotoGaleria = foto?.id.orEmpty(),
        )
        mexerMural(mundoId) { it.copy(posts = it.posts + post, usado = true) }
        reacoesAoPost(mundoId, post)
    }

    private fun reacoesAoPost(mundoId: String, post: PostMural) {
        if (modeloDoMural() == null) return
        val pedido = buildString {
            append("O usuário (@").append(usuarioDono(mundoId)).append(") acabou de postar no Mural, a rede social deste mundo.\n")
            append("Post: «").append(post.legenda).append("»")
            if (post.foto.isNotBlank()) append(" · foto: ").append(post.foto)
            if (post.pessoas.isNotEmpty()) append(" · marcou: ").append(post.pessoas.joinToString(", "))
            append("\nDecida quem reage, de acordo com a relação de cada um com ele e com o que está acontecendo na história. ")
            append("Quem gosta dele curte e comenta; quem está brigado pode ignorar ou mandar indireta; gente de fora também curte. ")
            append("Devolva SÓ um JSON: {\"curtidas\":0,\"curtiram\":[\"handle ou Nome\"],\"comentarios\":[{\"autor\":\"handle ou Nome da história\",\"texto\":\"\"}]}\n")
            append("curtidas: total realista (um perfil comum). comentarios: de 0 a 4, cada um na voz de quem escreve. ")
            append("Português do Brasil.\n\n")
            append(contextoDoMural(mundoId))
        }
        scope.launch {
            val raiz = perguntarAoMural(pedido, 900) ?: return@launch
            val total = raiz.optInt("curtidas").coerceIn(0, 100_000)
            val quem = lista(raiz.optJSONArray("curtiram")).take(8).mapNotNull { perfilPorAutor(mundoId, it)?.usuario ?: it.removePrefix("@") }
            val cs = raiz.optJSONArray("comentarios") ?: JSONArray()
            val comentarios = (0 until minOf(cs.length(), 4)).mapNotNull { j ->
                val c = cs.optJSONObject(j) ?: return@mapNotNull null
                val t = c.optString("texto").trim().ifBlank { return@mapNotNull null }
                val a = perfilPorAutor(mundoId, c.optString("autor"))?.usuario ?: return@mapNotNull null
                a to t
            }
            // Chega aos poucos, como numa rede de verdade.
            val passos = 4
            for (i in 1..passos) {
                kotlinx.coroutines.delay(6_000L + random.nextInt(14_000))
                val hora = _estados.value[mundoId]?.hora.orEmpty()
                mexerMural(mundoId) { m ->
                    m.copy(
                        posts = m.posts.map { p ->
                            if (p.id != post.id) return@map p
                            val novos = comentarios.filterIndexed { k, _ -> k % passos == i - 1 }.map { (a, t) -> ComentarioMural(novaId(), a, t, hora) }
                            p.copy(
                                curtidas = total * i / passos + (if (p.euCurti) 1 else 0),
                                curtiram = quem.take(quem.size * i / passos),
                                comentarios = p.comentarios + novos,
                            )
                        },
                    )
                }
            }
        }
    }

    /** O usuário comenta. Às vezes o dono do post (ou quem foi citado) responde. */
    fun comentarNoMural(mundoId: String, postId: String, texto: String) {
        val t = texto.trim().ifBlank { return }
        val hora = _estados.value[mundoId]?.hora.orEmpty()
        mexerMural(mundoId) { m ->
            m.copy(posts = m.posts.map { if (it.id == postId) it.copy(comentarios = it.comentarios + ComentarioMural(novaId(), VOCE_MURAL, t, hora)) else it })
        }
        val post = mural(mundoId).posts.firstOrNull { it.id == postId } ?: return
        val responde = if (post.autor != VOCE_MURAL) post.autor
        else post.comentarios.lastOrNull { it.autor != VOCE_MURAL }?.autor ?: return
        if (random.nextInt(100) >= 75) return
        val perfil = perfilMural(mundoId, responde) ?: return
        val pedido = buildString {
            append("Você é @").append(perfil.usuario).append(" (").append(perfil.nome).append(") no Mural, a rede social deste mundo.")
            if (perfil.bio.isNotBlank()) append(" Bio: ").append(perfil.bio)
            perfil.pessoa.takeIf { it.isNotBlank() }?.let { p -> pessoa(mundoId, p)?.let { append("\nVocê na história:\n").append(dossie(it, curto = true)) } }
            append("\n\nPost de @").append(if (post.autor == VOCE_MURAL) usuarioDono(mundoId) else post.autor).append(": «").append(post.legenda).append("»")
            append("\nComentários:\n")
            (post.comentarios.takeLast(6)).forEach { c -> append("@").append(if (c.autor == VOCE_MURAL) usuarioDono(mundoId) else c.autor).append(": ").append(c.texto).append("\n") }
            append("\nResponda ao último comentário do usuário (@").append(usuarioDono(mundoId)).append(") como você responderia num ")
            append("comentário: curto, no seu jeito, coerente com a relação de vocês. Devolva SÓ um JSON: {\"texto\":\"\"} ")
            append("(texto vazio = você só curtiu e não respondeu). Português do Brasil.\n\n")
            append(contextoDoMural(mundoId))
        }
        scope.launch {
            kotlinx.coroutines.delay(5_000L + random.nextInt(15_000))
            val r = perguntarAoMural(pedido, 300)?.optString("texto")?.trim().orEmpty()
            if (r.isBlank()) return@launch
            val h = _estados.value[mundoId]?.hora.orEmpty()
            mexerMural(mundoId) { m ->
                m.copy(posts = m.posts.map { if (it.id == postId) it.copy(comentarios = it.comentarios + ComentarioMural(novaId(), perfil.usuario, r, h)) else it })
            }
        }
    }

    /** A imagem de um post só é gerada quando o usuário toca nela. */
    fun gerarFotoDoPost(mundoId: String, postId: String) {
        if (!podeGerarImagem()) return
        val mundo = _mundos.value.firstOrNull { it.id == mundoId } ?: return
        val post = mural(mundoId).posts.firstOrNull { it.id == postId } ?: return
        if (post.arquivo.isNotBlank() && File(post.arquivo).exists()) return
        val k = "mural|$postId"
        if (k in _gerandoFotos.value) return
        val autor = perfilMural(mundoId, post.autor)
        val refs = mutableListOf<String>()
        val prompt = buildString {
            append("Foto realista postada numa rede social, tirada com celular: enquadramento de post, luz natural, ")
            append("sem texto, legenda, interface ou marca d'água. ")
            append("O que aparece: ").append(post.foto.ifBlank { post.legenda }).append(". ")
            if (post.local.isNotBlank()) append("Lugar: ").append(post.local).append(". ")
            if (post.hora.isNotBlank()) append("Momento: ").append(post.hora).append(". ")
            if (autor != null && autor.pessoa.isBlank() && autor.usuario != VOCE_MURAL && autor.bio.isNotBlank()) {
                append("Quem postou: ").append(autor.nome).append(" (").append(autor.bio).append("). ")
            }
            val quem = post.pessoas.ifEmpty { listOfNotNull(autor?.pessoa?.takeIf { it.isNotBlank() }) }
            if (quem.isNotEmpty()) {
                append("\nQuem aparece na foto:")
                quem.take(4).forEach { n ->
                    val voce = ehVoce(n) || n == VOCE_NA_FOTO
                    val nome = if (voce) celular(mundoId).aparencia.nomeDono.ifBlank { "o dono do celular" } else n
                    append("\n- ").append(nome).append(": ")
                    val estranho = if (voce) null else naoHumano(mundo, n)
                    if (estranho != null) { append(estranho); return@forEach }
                    val ap = if (voce) aparenciaDoUsuario(mundo) else aparenciaDe(mundo, n)
                    if (ap.isNotBlank()) append(ap.take(300)).append(" ")
                    val ref = retratoDe(mundoId, if (voce) celular(mundoId).aparencia.nomeDono.ifBlank { n } else n)
                        ?.takeIf { refs.size < 4 }?.let { dataUrl(it) }
                    if (ref != null) {
                        refs += ref
                        append("O rosto é o da imagem de referência ${refs.size}: mantenha o mesmo rosto, cabelo e tom de pele.")
                    }
                }
            }
        }
        _gerandoFotos.update { it + k }
        scope.launch {
            val caminho = gerarESalvar(prompt, "4:5", refs, "mural_$postId")
            _gerandoFotos.update { it - k }
            if (caminho != null) mexerMural(mundoId) { m -> m.copy(posts = m.posts.map { if (it.id == postId) it.copy(arquivo = caminho) else it }) }
        }
    }

    /** O que rolou no Mural e o narrador/a pessoa deve saber (pode comentar na cena). [quem] = só o que envolve essa pessoa. */
    private fun muralParaContexto(mundoId: String, quem: String? = null): List<String> {
        val m = mural(mundoId)
        if (m.posts.isEmpty()) return emptyList()
        val n = narracoesAte(mundoId)
        val dono = usuarioDono(mundoId)
        fun nomeDe(u: String) = if (u == VOCE_MURAL) "o usuário (@$dono)" else perfilMural(mundoId, u)?.let { p -> p.pessoa.ifBlank { "@" + p.usuario } } ?: "@$u"
        fun envolve(p: PostMural): Boolean {
            if (quem == null) return true
            val perfil = m.perfis.firstOrNull { it.pessoa.isNotBlank() && mesmaPessoa(it.pessoa, quem) }?.usuario
            return p.autor == VOCE_MURAL || (perfil != null && (p.autor == perfil || p.comentarios.any { it.autor == perfil }))
        }
        return m.posts.filter { n - it.narracao <= 6 && envolve(it) }.filter { p ->
            p.autor == VOCE_MURAL || p.comentarios.any { it.autor == VOCE_MURAL } || p.euCurti ||
                m.perfis.firstOrNull { it.usuario == p.autor }?.pessoa?.isNotBlank() == true
        }.takeLast(5).map { p ->
            buildString {
                append(nomeDe(p.autor)).append(" postou")
                if (p.hora.isNotBlank()) append(" (").append(p.hora).append(")")
                append(": «").append(p.legenda.take(160)).append("»")
                if (p.foto.isNotBlank()) append(" [foto: ").append(p.foto.take(120)).append("]")
                if (p.euCurti && p.autor != VOCE_MURAL) append("; o usuário curtiu")
                val cs = p.comentarios.takeLast(4)
                if (cs.isNotEmpty()) append("; comentários: ").append(cs.joinToString(" / ") { nomeDe(it.autor) + ": «" + it.texto.take(100) + "»" })
            }
        }
    }

    // ───────────── Cidade no celular: Por perto, busca, pistas, grupos ─────────────

    private val _cidadeAndando = MutableStateFlow<Set<String>>(emptySet())
    /** «mundoId|o quê» em geração agora (bairro, busca, perfil, grupo). */
    val cidadeAndando: StateFlow<Set<String>> = _cidadeAndando.asStateFlow()

    private fun marcarAndando(k: String, sim: Boolean) = _cidadeAndando.update { if (sim) it + k else it - k }

    /** Gera os lugares do bairro onde o usuário está (uma vez; depois ficam fixos). */
    fun explorarRegiao(mundoId: String) {
        val e = _estados.value[mundoId] ?: return
        if (e.local.isBlank() || Cidade.bairroDe(mundoId, e.local) != null) return
        val k = "$mundoId|bairro"
        if (k in _cidadeAndando.value || modeloDoMural() == null) return
        marcarAndando(k, true)
        val conhecidos = _progressos.value[mundoId]?.lugares.orEmpty().takeLast(20)
        val pedido = buildString {
            append("Você monta o app «Por perto» do celular num roleplay: os estabelecimentos e lugares em volta de onde o ")
            append("usuário está agora. Devolva SÓ um JSON:\n")
            append("{\"bairro\":\"nome do bairro ou região\",\"lugares\":[{\"nome\":\"\",\"tipo\":\"café, farmácia, bar, loja, praça…\",")
            append("\"descricao\":\"uma frase concreta\",\"endereco\":\"rua e número\",\"abre\":\"07:00\",\"fecha\":\"22:00\",")
            append("\"preco\":2,\"nota\":4.3,\"minutos\":5}]}\n")
            append("Regras: de 8 a 10 lugares variados (comer, comprar, serviços, lazer, um ou dois curiosos). Coerentes com a cidade, ")
            append("a época e o clima da premissa; nomes próprios que soem reais pro lugar. Se a história já citou lugares desta região, ")
            append("inclua com o mesmo nome. preco de 0 (grátis) a 4. abre igual a fecha = 24 horas. minutos = a pé de onde ele está (1 a 20). ")
            append("Nada de mistério forçado; um ou outro lugar pode ter um detalhe que renda história. Português do Brasil.")
            if (conhecidos.isNotEmpty()) append("\n\nLugares que a história já citou: ").append(conhecidos.joinToString("; "))
            append("\n\nO usuário está em: ").append(e.local)
            append("\n\n").append(contextoDoMural(mundoId))
        }
        scope.launch {
            try {
                val raiz = perguntarAoMural(pedido, 1800) ?: return@launch
                val arr = raiz.optJSONArray("lugares") ?: return@launch
                val lugares = (0 until minOf(arr.length(), 12)).mapNotNull { i ->
                    val x = arr.optJSONObject(i) ?: return@mapNotNull null
                    val nome = x.optString("nome").trim().take(60).ifBlank { return@mapNotNull null }
                    Cidade.Lugar(
                        Cidade.novaId(), nome, x.optString("tipo").trim().take(30), x.optString("descricao").trim().take(200),
                        x.optString("endereco").trim().take(80),
                        Cidade.lerHora(x.optString("abre")) ?: 8 * 60, Cidade.lerHora(x.optString("fecha")) ?: 22 * 60,
                        x.optInt("preco", 2).coerceIn(0, 4), x.optDouble("nota", 4.2).coerceIn(1.0, 5.0), x.optInt("minutos", 5).coerceIn(1, 40),
                    )
                }
                val bairro = raiz.optString("bairro").trim().take(50).ifBlank { lugarCurto(e.local) }
                Cidade.salvarBairro(mundoId, bairro, e.local, lugares)
            } finally {
                marcarAndando(k, false)
            }
        }
    }

    /** Nomes que contam como «perto de você» no Mural: o bairro, os lugares dele e onde você está. */
    fun nomesPerto(mundoId: String): List<String> {
        val local = _estados.value[mundoId]?.local.orEmpty()
        val b = Cidade.bairroDe(mundoId, local)
        return (listOfNotNull(lugarCurto(local).takeIf { it.isNotBlank() }, b?.nome) + b?.lugares.orEmpty().map { it.nome }).distinct()
    }

    fun postPerto(mundoId: String, p: PostMural): Boolean {
        val l = semAcento(p.local.lowercase()).trim()
        if (l.length < 3) return false
        return nomesPerto(mundoId).any { n -> val x = semAcento(n.lowercase()); x.length >= 3 && (l.contains(x) || x.contains(l)) }
    }

    /** Busca no celular: os resultados são gerados uma vez e ficam (pesquisar de novo dá o mesmo). */
    fun buscar(mundoId: String, termo: String) {
        val t = termo.trim().take(80).ifBlank { return }
        if (Cidade.buscaFeita(mundoId, t) != null) return
        val k = "$mundoId|busca"
        if (k in _cidadeAndando.value || modeloDoMural() == null) return
        marcarAndando(k, true)
        val e = _estados.value[mundoId] ?: Estado()
        val perfis = mural(mundoId).perfis.takeLast(30).joinToString("; ") { "@${it.usuario} (${it.nome})" }
        val lugares = Cidade.de(mundoId).bairros.flatMap { b -> b.lugares.map { "${it.nome} (${b.nome})" } }.take(30)
        val pedido = buildString {
            append("Você é o buscador da internet dentro de um roleplay. O usuário pesquisou: «").append(t).append("». Devolva SÓ um JSON:\n")
            append("{\"resultados\":[{\"titulo\":\"\",\"fonte\":\"site, jornal, perfil ou página\",\"trecho\":\"duas frases do que aparece\",")
            append("\"perfil\":\"handle do Mural sem @ se o resultado for um perfil que já existe, senão vazio\"}]}\n")
            append("Regras: de 3 a 6 resultados, do jeito que a internet mostraria: matérias, avaliações, perfis, páginas de ")
            append("empresa, fóruns. Só informação PÚBLICA: segredo da história não aparece na internet. Tudo coerente com a ficha, ")
            append("as pessoas, os lugares e o Mural (mesmos nomes e @). Se for uma pessoa da história, mostre a pegada pública dela ")
            append("(perfil, matéria, trabalho), sem inventar escândalo. Se não houver nada sobre o termo, poucos resultados genéricos. ")
            append("Um resultado pode trazer um detalhe útil que o usuário pode investigar. Português do Brasil.")
            if (perfis.isNotBlank()) append("\n\nPerfis do Mural: ").append(perfis)
            if (lugares.isNotEmpty()) append("\nLugares conhecidos: ").append(lugares.joinToString("; "))
            if (e.local.isNotBlank()) append("\nO usuário está em: ").append(e.local)
            append("\n\n").append(contextoDoMural(mundoId))
        }
        scope.launch {
            try {
                val raiz = perguntarAoMural(pedido, 1400) ?: return@launch
                val arr = raiz.optJSONArray("resultados") ?: return@launch
                val rs = (0 until minOf(arr.length(), 6)).mapNotNull { i ->
                    val x = arr.optJSONObject(i) ?: return@mapNotNull null
                    val titulo = x.optString("titulo").trim().take(120).ifBlank { return@mapNotNull null }
                    val perfil = x.optString("perfil").removePrefix("@").trim().takeIf { u -> mural(mundoId).perfis.any { it.usuario.equals(u, ignoreCase = true) } }.orEmpty()
                    Cidade.Resultado(titulo, x.optString("fonte").trim().take(60), x.optString("trecho").trim().take(300), perfil)
                }
                if (rs.isNotEmpty()) Cidade.guardarBusca(mundoId, Cidade.Busca(t, rs, e.hora))
            } finally {
                marcarAndando(k, false)
            }
        }
    }

    fun guardarPista(mundoId: String, texto: String, origem: String) {
        Cidade.guardarPista(mundoId, texto, origem, _estados.value[mundoId]?.hora.orEmpty())
        _aviso.value = "Guardado em Pistas"
    }

    /** Quem abre um perfil vê o passado dele: uns posts antigos, coerentes com a ficha (gerados uma vez). */
    fun historicoDoPerfil(mundoId: String, usuario: String) {
        if (usuario == VOCE_MURAL) return
        val m = mural(mundoId)
        val perfil = m.perfis.firstOrNull { it.usuario == usuario } ?: return
        if (perfil.antigos || m.posts.count { it.autor == usuario } >= 6) return
        val k = "$mundoId|perfil|$usuario"
        if (k in _cidadeAndando.value || modeloDoMural() == null) return
        marcarAndando(k, true)
        mexerMural(mundoId) { mm -> mm.copy(perfis = mm.perfis.map { if (it.usuario == usuario) it.copy(antigos = true) else it }) }
        val pedido = buildString {
            append("Você é @").append(perfil.usuario).append(" (").append(perfil.nome).append(") no Mural, a rede social deste mundo.")
            if (perfil.bio.isNotBlank()) append(" Bio: ").append(perfil.bio)
            perfil.pessoa.takeIf { it.isNotBlank() }?.let { p -> pessoa(mundoId, p)?.let { append("\nVocê na história:\n").append(dossie(it, curto = true)) } }
            append("\n\nCrie de 3 a 5 posts ANTIGOS seus (de semanas ou meses atrás, antes da história de agora), coerentes com quem ")
            append("você é: rotina, lugares que frequenta, gente com quem anda, gostos. Só o que você postaria em público. Um deles ")
            append("pode ter um detalhe que alguém atento repararia (um lugar, uma pessoa, uma data), sem segredo escancarado. ")
            append("Nada que contradiga a ficha. Devolva SÓ um JSON:\n")
            append("{\"posts\":[{\"quando\":\"há 3 semanas\",\"legenda\":\"\",\"foto\":\"o que aparece\",\"local\":\"\",\"pessoas\":[],\"curtidas\":0,")
            append("\"comentarios\":[{\"autor\":\"handle\",\"texto\":\"\"}]}]}\nDo mais antigo pro mais recente. Português do Brasil.\n\n")
            append(contextoDoMural(mundoId))
        }
        scope.launch {
            try {
                val raiz = perguntarAoMural(pedido, 1600) ?: return@launch
                val arr = raiz.optJSONArray("posts") ?: return@launch
                val velhos = (0 until minOf(arr.length(), 5)).mapNotNull { i ->
                    val x = arr.optJSONObject(i) ?: return@mapNotNull null
                    val legenda = x.optString("legenda").trim()
                    if (legenda.isBlank() && x.optString("foto").isBlank()) return@mapNotNull null
                    val cs = x.optJSONArray("comentarios") ?: JSONArray()
                    val quando = x.optString("quando").trim().ifBlank { "há um tempo" }
                    PostMural(
                        novaId(), usuario, legenda, x.optString("foto").trim(), x.optString("local").trim(), quando,
                        pessoas = lista(x.optJSONArray("pessoas")).take(5),
                        curtidas = x.optInt("curtidas").coerceIn(0, 2_000_000),
                        comentarios = (0 until minOf(cs.length(), 3)).mapNotNull { j ->
                            val c = cs.optJSONObject(j) ?: return@mapNotNull null
                            val tx = c.optString("texto").trim().ifBlank { return@mapNotNull null }
                            val a = perfilPorAutor(mundoId, c.optString("autor"))?.usuario ?: c.optString("autor").removePrefix("@").trim().ifBlank { return@mapNotNull null }
                            ComentarioMural(novaId(), a, tx, quando)
                        },
                        narracao = narracoesAte(mundoId) - 100,
                        novo = false,
                    )
                }
                // Antigos vão pro começo da lista (o feed mostra do mais novo pro mais velho).
                if (velhos.isNotEmpty()) mexerMural(mundoId) { mm -> mm.copy(posts = velhos + mm.posts) }
            } finally {
                marcarAndando(k, false)
            }
        }
    }

    /** Mostra um post: quem está do lado vê na cena; quem está longe recebe por mensagem. */
    fun mostrarPost(mundoId: String, postId: String, pessoa: String) {
        val p = mural(mundoId).posts.firstOrNull { it.id == postId } ?: return
        val autor = if (p.autor == VOCE_MURAL) "você" else "@" + p.autor
        val resumo = "post de $autor no Mural: «${p.legenda.take(200)}»" + (if (p.foto.isNotBlank()) " [foto: ${p.foto.take(160)}]" else "")
        if (pertoDeVoce(mundoId, pessoa)) {
            enviar(mundoId, "*Mostro no celular pra ${pessoa.substringBefore(' ')} o $resumo*")
        } else {
            conversarPeloCelular(mundoId, pessoa, "↪ Olha esse $resumo")
            _aviso.value = "Post enviado pra ${pessoa.substringBefore(' ')}"
        }
    }

    // Grupos

    fun criarGrupo(mundoId: String, nome: String, membros: List<String>): String = Cidade.criarGrupo(mundoId, nome, membros)

    /** O usuário escreve no grupo; quem tem a ver responde (de 0 a 3, cada um no seu jeito). */
    fun falarNoGrupo(mundoId: String, grupoId: String, texto: String) {
        val t = texto.trim().ifBlank { return }
        Cidade.adicionarMsg(mundoId, grupoId, "", t, _estados.value[mundoId]?.hora.orEmpty(), naoLida = false, quando = agoraAbsoluto(mundoId))
        respostasDoGrupo(mundoId, grupoId, iniciativa = false)
    }

    /**
     * O grupo conversa. [modo]: «resposta» (o usuário escreveu), «andou» (o que rolou enquanto ele não olhava,
     * vários assuntos da rotina) ou «chegada» (ele acabou de entrar).
     */
    private fun respostasDoGrupo(mundoId: String, grupoId: String, iniciativa: Boolean, modo: String = if (iniciativa) "andou" else "resposta") {
        val g = Cidade.grupo(mundoId, grupoId) ?: return
        if (modeloDoMural() == null) return
        val k = "$mundoId|grupo|$grupoId"
        if (k in _cidadeAndando.value) return
        marcarAndando(k, true)
        val hora = _estados.value[mundoId]?.hora.orEmpty()
        val conhecidos = g.membros.mapNotNull { n -> pessoa(mundoId, n) }
        val anteriores = g.msgs.lastOrNull()?.hora.orEmpty()
        val pedido = buildString {
            append("Você simula o grupo de mensagens «").append(g.nome).append("» num roleplay (um app de mensagens como os de hoje).")
            if (g.sobre.isNotBlank()) append(" O grupo é: ").append(g.sobre).append(".")
            append(" Tem ").append(maxOf(g.total, g.membros.size + 1)).append(" participantes.")
            if (conhecidos.isNotEmpty()) {
                append("\nGente da história que está no grupo (cada um escreve do seu jeito):\n")
                conhecidos.forEach { append(dossie(it, curto = true)).append("\n") }
            }
            val outros = g.membros.filter { n -> conhecidos.none { mesmaPessoa(it.nome, n) } }
            if (outros.isNotEmpty()) append("Outros que já apareceram: ").append(outros.joinToString(", ")).append("\n")
            append("\nÚltimas mensagens do grupo:\n")
            if (g.msgs.isEmpty()) append("(nenhuma ainda)\n")
            g.msgs.takeLast(16).forEach { m ->
                append(m.autor.ifBlank { "Usuário" }).append(": ").append(m.texto)
                if (m.anexoNome.isNotBlank()) append(" [").append(m.anexoTipo).append(": ").append(m.anexoNome).append("]")
                append("\n")
            }
            append("\nAgora é ").append(hora).append(".\n")
            when (modo) {
                "chegada" -> append("O usuário acabou de entrar no grupo. Mostre o grupo vivo: de 2 a 4 mensagens (alguém nota que ele entrou ou não, e o assunto do grupo segue).\n")
                "andou" -> append(
                    "O usuário não olhou o grupo por um tempo" + (if (anteriores.isNotBlank()) " (a última mensagem foi às $anteriores)" else "") +
                        ". Escreva o que o pessoal mandou nesse intervalo, de 3 a 7 mensagens, com a hora de cada uma (entre a última e agora). " +
                        "Assuntos da rotina do grupo: aula, prova, trabalho, horário, dúvida, meme, combinado, fofoca leve. Se não faz sentido ter conversa agora " +
                        "(madrugada, todo mundo ocupado), poucas ou nenhuma.\n",
                )
                else -> append("Responda à última mensagem do usuário como o grupo responderia: só quem tem a ver (de 0 a 3 pessoas, podem conversar entre si).\n")
            }
            append("Regras: cada um escreve curto, como no celular, no próprio jeito. Às vezes alguém manda um anexo: PDF ou documento ")
            append("(lista de exercícios, slide, edital, planilha), link (site, vídeo, notícia) ou foto/print; aí ponha em \"anexo\" com tipo e ")
            append("nome do arquivo realista (ex.: {\"tipo\":\"pdf\",\"nome\":\"Lista 3 - Estruturas de Dados.pdf\"}). Gente nova do grupo pode aparecer ")
            append("(nome e sobrenome comuns pro lugar). Cada um só sabe o que viveu ou soube; segredo não vai pro grupo. Se marcarem algo com dia e ")
            append("hora que envolva o usuário, ponha em \"combinado\". Devolva SÓ um JSON: ")
            append("{\"mensagens\":[{\"autor\":\"Nome Sobrenome\",\"hora\":\"14:05\",\"texto\":\"\",\"anexo\":{\"tipo\":\"\",\"nome\":\"\"}}],\"combinado\":\"\"}\n")
            append("Português do Brasil.\n\n")
            append(contextoDoMural(mundoId))
        }
        scope.launch {
            try {
                if (modo == "resposta") kotlinx.coroutines.delay(1500L + random.nextInt(2500))
                val raiz = perguntarAoMural(pedido, 1400) ?: return@launch
                val arr = raiz.optJSONArray("mensagens") ?: JSONArray()
                val ditas = mutableListOf<String>()
                val dia = hora.substringBefore(',').takeIf { hora.contains(',') }
                val podeNovos = g.total > g.membros.size + 1
                for (i in 0 until minOf(arr.length(), 8)) {
                    val x = arr.optJSONObject(i) ?: continue
                    val bruto = x.optString("autor").trim()
                    if (bruto.isBlank() || ehVoce(bruto)) continue
                    val autor = g.membros.firstOrNull { mesmaPessoa(it, bruto) }
                        ?: if (podeNovos && bruto.length <= 40) bruto else continue
                    val tx = RoleplayRepository.semOutrosAlfabetos(x.optString("texto")).trim()
                    val an = x.optJSONObject("anexo")
                    val anNome = an?.optString("nome")?.trim().orEmpty().take(80)
                    val anTipo = an?.optString("tipo")?.trim()?.lowercase().orEmpty().take(10).takeIf { anNome.isNotBlank() }.orEmpty()
                    if (tx.isBlank() && anNome.isBlank()) continue
                    val h = x.optString("hora").trim().takeIf { modo == "andou" && Regex("^\\d{1,2}:\\d{2}$").matches(it) }
                        ?.let { if (dia != null) "$dia, $it" else it } ?: _estados.value[mundoId]?.hora.orEmpty()
                    if (modo == "resposta" && i > 0) kotlinx.coroutines.delay((900L + tx.length * 30L).coerceAtMost(4000))
                    Cidade.adicionarMsg(mundoId, grupoId, autor, limparTextoDeMensagem(tx), h, naoLida = true, anexoTipo = anTipo, anexoNome = anNome, quando = agoraAbsoluto(mundoId))
                    ditas += "$autor: $tx" + if (anNome.isNotBlank()) " [$anNome]" else ""
                }
                raiz.optString("combinado").trim().takeIf { it.length > 4 }?.let { adicionarCompromisso(mundoId, it) }
                if (ditas.isNotEmpty()) {
                    if (modo != "resposta") _aviso.value = "${ditas.size} mensagens novas em ${g.nome}"
                    Lembrancas.guardar(
                        mundoId,
                        listOf(Lembrancas.nova("No grupo «${g.nome}»: " + ditas.joinToString(" / ").take(500), g.membros.take(8), hora, 1, _sessoes.value[mundoId].orEmpty().size, tipo = "celular")),
                    )
                }
                Cidade.mexerGrupo(mundoId, grupoId) { it.copy(ultimaVez = agoraAbsoluto(mundoId)) }
            } finally {
                marcarAndando(k, false)
            }
        }
    }

    /** A história pôs o usuário num grupo («grupos» no bloco de estado): o grupo aparece no celular, já com conversa. */
    private fun entrarEmGrupo(mundoId: String, linha: String) {
        val partes = linha.split(" — ", " - ").map { it.trim() }.filter { it.isNotBlank() }
        val nome = partes.firstOrNull()?.trim('"', '«', '»')?.take(40) ?: return
        if (nome.length < 2) return
        val total = Regex("(\\d{1,4})\\s*(pessoas|participantes|membros)", RegexOption.IGNORE_CASE).find(linha)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val membros = partes.drop(1).filterNot { Regex("\\d+\\s*(pessoas|participantes|membros)", RegexOption.IGNORE_CASE).containsMatchIn(it) }
            .flatMap { it.split(',', ';') }.map { it.trim() }.filter { it.isNotBlank() && it.length <= 40 && !ehVoce(it) && it.first().isUpperCase() }
        val sobre = partes.drop(1).firstOrNull { it.lowercase().startsWith("sobre") }?.substringAfter(' ').orEmpty()
        val (id, novo) = Cidade.garantirGrupo(mundoId, nome, total, membros, sobre)
        if (novo) {
            _aviso.value = "Você entrou no grupo $nome"
            respostasDoGrupo(mundoId, id, iniciativa = true, modo = "chegada")
        }
    }

    // ───────────── Lojas virtuais ─────────────

    private fun lojasDoJson(o: JSONObject?, dia: Long, manterId: String? = null): Lojas.Loja? {
        if (o == null) return null
        val nome = o.optString("nome").trim().take(40)
        if (nome.length < 2) return null
        val produtos = o.optJSONArray("produtos")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val p = arr.optJSONObject(i) ?: return@mapNotNull null
                val n = p.optString("nome").trim().take(60)
                val v = centavosDe(p.optString("preco"))?.takeIf { it > 0 } ?: return@mapNotNull null
                if (n.isBlank()) return@mapNotNull null
                val promo = p.optInt("desconto").coerceIn(0, 70)
                Lojas.Produto(
                    Lojas.novaId(), n, p.optString("descricao").trim().take(220),
                    if (promo > 0) v * (100 - promo) / 100 else v, if (promo > 0) v else 0,
                    p.optInt("estoque", 8).coerceIn(0, 99), p.optString("emoji").trim().take(4), p.optString("categoria").trim().take(24),
                )
            }
        }.orEmpty()
        if (produtos.isEmpty()) return null
        return Lojas.Loja(
            manterId ?: Lojas.novaId(), nome, o.optString("tipo").trim().take(30), o.optString("sobre").trim().take(160),
            o.optString("emoji").trim().take(4), o.optDouble("nota", 4.5).coerceIn(2.5, 5.0),
            o.optInt("entrega_min", 60).coerceIn(15, 60 * 24 * 5), centavosDe(o.optString("frete"))?.coerceAtLeast(0) ?: 0L,
            produtos, dia,
        )
    }

    private fun pedidoDeLojas(mundoId: String, extra: String): String = buildString {
        val mundo = _mundos.value.firstOrNull { it.id == mundoId }
        append("Você cria lojas virtuais (apps e sites de compra) que existem no mundo de um roleplay. ")
        append("Tudo coerente com o lugar, a época e a economia do mundo; preços realistas na moeda ").append(moeda(mundoId)).append(". ")
        append("Misture lojas grandes e pequenas, nomes próprios inventados (nunca marcas reais). Produtos concretos e úteis pra história ")
        append("(roupa, comida, eletrônico, ferramenta, presente, remédio, livro…), com descrição curta e viva. Algumas promoções. ")
        append("entrega_min = minutos até chegar (delivery de comida 30–60; loja comum 120–1440; importado 2–5 dias). ")
        append(extra)
        append("\nDevolva SÓ um JSON: {\"lojas\":[{\"nome\":\"\",\"tipo\":\"\",\"sobre\":\"\",\"emoji\":\"\",\"nota\":4.6,\"entrega_min\":60,\"frete\":\"7,90\",")
        append("\"produtos\":[{\"nome\":\"\",\"descricao\":\"\",\"preco\":\"49,90\",\"desconto\":0,\"estoque\":8,\"emoji\":\"\",\"categoria\":\"\"}]}]}. Português do Brasil.\n\n")
        if (mundo != null) append(contextoDoMural(mundoId).take(3500))
    }

    /** Abriu o app Lojas: na primeira vez a IA monta as lojas do mundo. */
    fun abrirLojas(mundoId: String) {
        if (Lojas.de(mundoId).lojas.isNotEmpty()) return
        procurarLojas(mundoId, "")
    }

    /** Novas lojas: vazio = as lojas do mundo; com termo = lojas que vendem aquilo. */
    fun procurarLojas(mundoId: String, termo: String) {
        val k = "$mundoId|lojas"
        if (k in _cidadeAndando.value || modeloDoMural() == null) {
            if (modeloDoMural() == null) _aviso.value = "As lojas precisam da chave do OpenRouter"
            return
        }
        marcarAndando(k, true)
        val ja = Lojas.de(mundoId).lojas.map { it.nome }
        val extra = if (termo.isBlank()) "Crie 5 lojas variadas, cada uma com 6 a 8 produtos."
        else "O usuário procurou «${termo.take(60)}». Crie 2 lojas que vendem isso (6 a 8 produtos cada, a maioria ligada à busca)." +
            (if (ja.isNotEmpty()) " Já existem: ${ja.joinToString(", ")} (não repita)." else "")
        scope.launch {
            try {
                val dia = agoraAbsoluto(mundoId) / 1440
                val r = perguntarAoMural(pedidoDeLojas(mundoId, extra), 3200)
                val novas = r?.optJSONArray("lojas")?.let { arr -> (0 until arr.length()).mapNotNull { lojasDoJson(arr.optJSONObject(it), dia) } }.orEmpty()
                    .filter { n -> ja.none { it.equals(n.nome, ignoreCase = true) } }
                novas.forEach { Lojas.guardarLoja(mundoId, it) }
                if (novas.isEmpty()) _aviso.value = "Não deu pra carregar as lojas agora. Tente de novo."
            } finally {
                marcarAndando(k, false)
            }
        }
    }

    /** Abriu uma loja: se faz 3 dias (no jogo) que o catálogo não muda, ele se renova (produtos novos, promoções, estoque). */
    fun abrirLoja(mundoId: String, lojaId: String) {
        val l = Lojas.loja(mundoId, lojaId) ?: return
        val dia = agoraAbsoluto(mundoId) / 1440
        if (dia - l.dia < 3) return
        val k = "$mundoId|loja|$lojaId"
        if (k in _cidadeAndando.value || modeloDoMural() == null) return
        marcarAndando(k, true)
        val extra = "Renove o catálogo da loja «${l.nome}» (${l.tipo}; ${l.sobre}). Mantenha nome, tipo, emoji e jeito da loja; " +
            "fique com uns 3 produtos de antes (preço pode mudar um pouco) e traga 4 novos; promoções novas. Produtos de antes: " +
            l.produtos.joinToString("; ") { it.nome + " " + emReais(it.centavos, moeda(mundoId)) } + ". Devolva uma loja só na lista."
        scope.launch {
            try {
                val r = perguntarAoMural(pedidoDeLojas(mundoId, extra), 1800)
                val nova = lojasDoJson(r?.optJSONArray("lojas")?.optJSONObject(0), dia, manterId = l.id)
                if (nova != null) {
                    Lojas.guardarLoja(mundoId, nova.copy(nome = l.nome, emoji = l.emoji.ifBlank { nova.emoji }, nota = l.nota, entrega = l.entrega, frete = l.frete))
                    if (Lojas.de(mundoId).carrinhoLoja == l.id) Lojas.limparCarrinho(mundoId)
                } else {
                    Lojas.guardarLoja(mundoId, l.copy(dia = dia))
                }
            } finally {
                marcarAndando(k, false)
            }
        }
    }

    /** Paga o carrinho pelo banco e faz o pedido. Devolve o erro, se tiver. */
    fun pagarCarrinho(mundoId: String): String? {
        val d = Lojas.de(mundoId)
        val l = Lojas.loja(mundoId, d.carrinhoLoja) ?: return "Carrinho vazio."
        val total = Lojas.subtotal(mundoId) + l.frete
        if (total <= 0) return "Carrinho vazio."
        val c = celular(mundoId)
        val conta = contaPrincipal(c) ?: return "Você ainda não tem conta. Defina o saldo no Banco, em «Ajustar»."
        if (conta.centavos < total) return "Saldo insuficiente em ${conta.nome} (${emReais(conta.centavos, moeda(mundoId))})."
        val hora = _estados.value[mundoId]?.hora.orEmpty()
        val p = Lojas.fecharPedido(mundoId, agoraAbsoluto(mundoId), hora) ?: return "Carrinho vazio."
        aplicarBanco(
            mundoId,
            c.contas.map { if (it.nome == conta.nome) it.copy(centavos = it.centavos - total) else it },
            c.extrato + Movimento(novaId(), conta.nome, -total, "Compra · ${l.nome}", hora),
        )
        val chega = somarMinutos(hora, l.entrega)
        _aviso.value = "Pedido feito na ${l.nome}" + (chega?.let { " · chega por volta de ${it.takeLast(5)}" } ?: "")
        Lembrancas.guardar(
            mundoId,
            listOf(Lembrancas.nova("Comprou pelo celular na ${l.nome}: ${p.itens.joinToString(", ")} (${emReais(total, moeda(mundoId))})", emptyList(), hora, 1, _sessoes.value[mundoId].orEmpty().size, tipo = "celular")),
        )
        gravar()
        return null
    }

    /** Cancelar antes de chegar: o dinheiro volta. */
    fun cancelarPedido(mundoId: String, pedidoId: String) {
        val p = Lojas.cancelar(mundoId, pedidoId) ?: return
        val c = celular(mundoId)
        val conta = contaPrincipal(c) ?: return
        val hora = _estados.value[mundoId]?.hora.orEmpty()
        aplicarBanco(
            mundoId,
            c.contas.map { if (it.nome == conta.nome) it.copy(centavos = it.centavos + p.centavos) else it },
            c.extrato + Movimento(novaId(), conta.nome, p.centavos, "Estorno · ${p.lojaNome}", hora),
        )
        _aviso.value = "Pedido cancelado · ${emReais(p.centavos, moeda(mundoId))} de volta"
        gravar()
    }

    /** No relógio: o que chegou vai pro inventário e aparece o aviso. */
    private fun entregarPedidos(mundoId: String) {
        val chegaram = Lojas.chegaram(mundoId, agoraAbsoluto(mundoId))
        if (chegaram.isEmpty()) return
        val e = _estados.value[mundoId] ?: return
        val novos = chegaram.flatMap { it.itens }
        _estados.update { it + (mundoId to e.copy(inventario = (e.inventario + novos).distinct())) }
        _aviso.value = "Chegou sua entrega: " + chegaram.joinToString(" · ") { it.lojaNome }
        gravar()
    }

    // ───────────── Mensagens de grupo na narração ─────────────

    /** «📱 [Computação 2024/25] **Jin-Su:** texto» — o jeito certo de o narrador mostrar mensagem de grupo. */
    private val GRUPO_NA_NARRACAO = Regex("^\\s*(?:📱|📲|💬)\\s*\\[([^\\]\\n]{2,50})\\]\\s*(?:\\*\\*)?([^*:\\n]{1,40}?)(?:\\*\\*)?\\s*:\\s*(?:\\*\\*)?\\s*(.+)$", RegexOption.MULTILINE)

    /** Cara de nome de grupo: tem número/barra, emoji ou palavra de grupo («turma», «galera», «família»…). */
    private fun pareceNomeDeGrupo(n: String): Boolean =
        n.any { it.isDigit() } || '/' in n || n.any { Character.isSurrogate(it) } ||
            Regex("(?i)\\b(grupo|turma|galera|fam[ií]lia|equipe|time|amigos|condom[ií]nio|trabalho|sala|turno|plant[aã]o|rep[uú]blica|class|squad|crew|fofoca|vizinhos|pais|m[aã]es|igreja|clube)\\b").containsMatchIn(n)

    /**
     * A linha de mensagem da narração é de grupo? Devolve (grupo, autor, texto). Autor vazio = não deu pra saber quem
     * mandou (a linha é descartada, mas também não vira conversa solta). Entende «[Grupo] Autor», «Grupo — Autor»,
     * o nome de um grupo que já existe e frases como «O celular vibra no grupo: 📱 Grupo — Autor: …».
     */
    private fun msgDeGrupo(mundoId: String, nome: String, texto: String, fundo: Int = 0): Triple<String, String, String>? {
        val n = nome.trim().trim('*').trim()
        Regex("^\\[([^\\]]{2,50})\\]\\s*(.*)$").find(n)?.let { m ->
            return Triple(m.groupValues[1].trim(), m.groupValues[2].trim().trim('*', ' '), texto)
        }
        Regex("^(.{2,50}?)\\s+(?:—|–|›|»|>|\\||-)\\s+(.{2,40})$").find(n)?.let { m ->
            val g = m.groupValues[1].trim()
            val a = m.groupValues[2].trim().trim('*', ' ')
            if (Cidade.grupoPorNome(mundoId, g) != null || pareceNomeDeGrupo(g)) return Triple(g, a, texto)
        }
        val autorNoTexto = Regex("^\\**([^*:\\n]{2,40}?)\\**\\s*:\\s*\\**\\s*(.+)$").find(texto.trim())
        Cidade.grupoPorNome(mundoId, n)?.let { g ->
            return if (autorNoTexto != null) Triple(g.nome, autorNoTexto.groupValues[1].trim(), autorNoTexto.groupValues[2].trim()) else Triple(g.nome, "", texto)
        }
        val frase = !nomeDeContatoValido(n) || Regex("(?i)\\bgrupo\\b").containsMatchIn(n)
        if (!frase) return null
        // A «mensagem» é outra linha de mensagem dentro de uma frase.
        if (fundo == 0) {
            val dentro = MSG_NA_NARRACAO.matchEntire("📱 " + texto.replace(Regex("^\\s*(?:📱|📲|💬)\\s*"), ""))
            if (dentro != null && texto.contains(':')) {
                msgDeGrupo(mundoId, dentro.groupValues[1], dentro.groupValues[2], 1)?.let { return it }
            }
        }
        if (Regex("(?i)\\bgrupo\\b").containsMatchIn(n)) {
            val ultimo = Cidade.de(mundoId).grupos.maxByOrNull { it.ultimaVez }
            val nomeG = Regex("(?i)grupo\\s+(?:d[aoe]s?\\s+)?[«\"“]?([^«»\"“”]{2,40})[»\"”]?").find(n)?.groupValues?.get(1)?.trim()
                ?.takeIf { it.first().isUpperCase() } ?: ultimo?.nome
            if (nomeG != null && autorNoTexto != null) return Triple(nomeG, autorNoTexto.groupValues[1].trim(), autorNoTexto.groupValues[2].trim())
            return Triple(nomeG ?: n, "", texto)
        }
        return null
    }

    /** Põe a mensagem no grupo (cria o grupo se a história ainda não tinha criado). Devolve se entrou. */
    private fun guardarMsgDeGrupo(mundoId: String, grupo: String, autor: String, texto: String, hora: String, naoLida: Boolean): Boolean {
        val a = autor.trim().trim('*', '"', ' ')
        val t = texto.trim().trim('"', '“', '”', '«', '»').replace("**", "").trim()
        if (a.isBlank() || ehVoce(a) || t.isBlank() || !nomeDeContatoValido(a)) return false
        val nomeG = grupo.trim().trim('"', '«', '»', '[', ']').take(40)
        if (nomeG.length < 2) return false
        val (id, novo) = Cidade.garantirGrupo(mundoId, nomeG, 0, listOf(a), "")
        val g = Cidade.grupo(mundoId, id) ?: return false
        if (repetida(t, g.msgs.map { it.texto })) return false
        Cidade.adicionarMsg(mundoId, id, a, t, hora, naoLida, quando = agoraAbsoluto(mundoId))
        if (novo) _aviso.value = "Você está no grupo $nomeG"
        Cidade.mexerGrupo(mundoId, id) { it.copy(ultimaVez = maxOf(it.ultimaVez, agoraAbsoluto(mundoId))) }
        return true
    }

    /**
     * Versões antigas guardavam mensagem de grupo como conversa com «Computação 2024/25 — Jin-Su» ou com a frase
     * «O celular vibra no grupo». Aqui essas conversas viram mensagens do grupo certo e somem da lista. Devolve quantas mudou.
     */
    private fun migrarConversasDeGrupo(mundoId: String): Int {
        val c = celular(mundoId)
        val falsas = c.conversas.keys.filter { k ->
            val r = msgDeGrupo(mundoId, k, "x")
            r != null || !nomeDeContatoValido(k)
        }
        if (falsas.isEmpty() && c.contatos.all { nomeDeContatoValido(it) }) return 0
        falsas.forEach { k ->
            c.conversas[k].orEmpty().filter { !it.deMim }.forEach { m ->
                val r = msgDeGrupo(mundoId, k, m.texto)
                if (r != null) guardarMsgDeGrupo(mundoId, r.first, r.second, r.third, m.hora, naoLida = false)
            }
        }
        val agora = celular(mundoId)
        _celulares.update {
            it + (mundoId to agora.copy(
                conversas = agora.conversas - falsas.toSet(),
                naoLidas = agora.naoLidas - falsas.toSet(),
                contatos = agora.contatos.filter { n -> nomeDeContatoValido(n) && falsas.none { f -> f.equals(n, ignoreCase = true) } },
            ))
        }
        gravar()
        return falsas.size
    }

    /**
     * «Atualizar pela história»: relê as narrações e a memória e refaz o celular — grupos (nome, quem está, sobre o
     * que é, mensagens que apareceram na história), contatos que o usuário tem de fato, e tira o que não é gente.
     */
    fun atualizarCelularPelaHistoria(mundoId: String) {
        val k = "$mundoId|atualizar"
        if (k in _cidadeAndando.value) return
        marcarAndando(k, true)
        val mudou = migrarConversasDeGrupo(mundoId)
        // Mensagens de grupo que já estavam na história e não chegaram no celular.
        var doTexto = 0
        _sessoes.value[mundoId].orEmpty().filter { ehNarracao(it) }.forEach { f ->
            val t = semEstado(f.texto)
            GRUPO_NA_NARRACAO.findAll(t).forEach { m ->
                if (guardarMsgDeGrupo(mundoId, m.groupValues[1], m.groupValues[2], m.groupValues[3], "", false)) doTexto++
            }
            MSG_NA_NARRACAO.findAll(t).forEach { m ->
                val r = msgDeGrupo(mundoId, m.groupValues[1], m.groupValues[2]) ?: return@forEach
                if (guardarMsgDeGrupo(mundoId, r.first, r.second, r.third, "", false)) doTexto++
            }
        }
        if (modeloDoMural() == null) {
            marcarAndando(k, false)
            _aviso.value = if (mudou + doTexto > 0) "Celular arrumado: $mudou conversas viraram grupo, $doTexto mensagens recuperadas"
            else "Nada pra arrumar sem a IA (falta a chave do OpenRouter)"
            return
        }
        val cel = celular(mundoId)
        val falas = _sessoes.value[mundoId].orEmpty()
        val chave = Regex("(?i)grupo|📱|n[uú]mero|contato|whats|zap|mensag|adicion|qr|celular|telefone|insta|@")
        val trechos = buildList {
            falas.forEachIndexed { i, f ->
                val t = if (f.doUsuario) "Usuário: " + f.texto else semEstado(f.texto)
                val linhas = t.lines()
                linhas.forEachIndexed { j, l -> if (chave.containsMatchIn(l)) add((if (j > 0) linhas[j - 1] + "\n" else "") + l) }
            }
        }.distinct().joinToString("\n").takeLast(9000)
        val mem = _memorias.value[mundoId]
        val pedido = buildString {
            append("Você arruma o celular do usuário num roleplay, relendo a história. Devolva SÓ um JSON:\n")
            append("{\"grupos\":[{\"nome\":\"\",\"sobre\":\"\",\"total\":0,\"membros\":[\"Nome\"],\"mensagens\":[{\"autor\":\"\",\"texto\":\"\"}]}],")
            append("\"contatos\":[\"Nome\"],\"remover\":[\"nome da lista atual\"],\"renomear\":[{\"de\":\"\",\"para\":\"\"}]}\n")
            append("Regras: grupos = grupos de mensagem em que a história diz que o usuário ENTROU ou foi adicionado (nome exato, ")
            append("quem está nele pelo nome, total de pessoas se a história disser, sobre o que é em poucas palavras, e as mensagens ")
            append("de grupo que apareceram na história, na ordem, com o autor certo; nada inventado). contatos = pessoas cujo número ")
            append("o usuário tem de verdade (trocou número, já mandou ou recebeu mensagem direta). remover = itens da lista atual de ")
            append("conversas/contatos que NÃO são uma pessoa (nome de grupo, pedaço de frase, «O celular vibra…»). renomear = ")
            append("contato com nome cortado ou errado («Jin» → «Jin-Su Park»). Não remova gente de verdade. Português do Brasil.\n\n")
            append("Lista atual de conversas e contatos: ").append((cel.conversas.keys + cel.contatos).distinct().joinToString(" | ")).append("\n")
            val gs = Cidade.de(mundoId).grupos
            if (gs.isNotEmpty()) append("Grupos que o celular já tem: ").append(gs.joinToString(" | ") { it.nome + " (" + it.membros.joinToString(", ") + ")" }).append("\n")
            mem?.personagens.orEmpty().takeIf { it.isNotEmpty() }?.let { append("\nGente da história:\n").append(it.take(25).joinToString("\n").take(2500)).append("\n") }
            mem?.fatos.orEmpty().filter { chave.containsMatchIn(it) }.takeIf { it.isNotEmpty() }?.let { append("\nFatos da memória:\n").append(it.take(20).joinToString("\n")).append("\n") }
            append("\nTrechos da história que falam de celular, grupo e contato:\n").append(trechos)
        }
        scope.launch {
            try {
                val r = perguntarAoMural(pedido, 2200)
                if (r == null) {
                    _aviso.value = "Não deu pra reler a história agora. Tente de novo."
                    return@launch
                }
                var nGrupos = 0
                var nMsgs = doTexto
                r.optJSONArray("grupos")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val nome = o.optString("nome").trim().take(40)
                        if (nome.length < 2) continue
                        val membros = lista(o.optJSONArray("membros")).filter { nomeDeContatoValido(it) && !ehVoce(it) }
                        val (id, novo) = Cidade.garantirGrupo(mundoId, nome, o.optInt("total"), membros, o.optString("sobre").trim())
                        if (novo) nGrupos++
                        val msgs = o.optJSONArray("mensagens")
                        if (msgs != null) for (j in 0 until msgs.length()) {
                            val mo = msgs.optJSONObject(j) ?: continue
                            if (guardarMsgDeGrupo(mundoId, nome, mo.optString("autor"), mo.optString("texto"), "", false)) nMsgs++
                        }
                        Cidade.mexerGrupo(mundoId, id) { if (it.ultimaVez < 0) it.copy(ultimaVez = agoraAbsoluto(mundoId)) else it }
                    }
                }
                val existentes = (celular(mundoId).conversas.keys + celular(mundoId).contatos).toList()
                r.optJSONArray("renomear")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val de = existentes.firstOrNull { it.equals(o.optString("de").trim(), ignoreCase = true) } ?: continue
                        val para = o.optString("para").trim()
                        if (nomeDeContatoValido(para)) renomearContato(mundoId, de, para)
                    }
                }
                val remover = lista(r.optJSONArray("remover")).mapNotNull { n -> existentes.firstOrNull { it.equals(n, ignoreCase = true) } }
                    .filterNot { n -> _pessoas.value[mundoId].orEmpty().any { p -> p.nome.equals(n, ignoreCase = true) } }
                if (remover.isNotEmpty()) {
                    val c = celular(mundoId)
                    _celulares.update {
                        it + (mundoId to c.copy(
                            conversas = c.conversas.filterKeys { k2 -> remover.none { n -> n.equals(k2, ignoreCase = true) } },
                            naoLidas = c.naoLidas.filterKeys { k2 -> remover.none { n -> n.equals(k2, ignoreCase = true) } },
                            contatos = c.contatos.filter { k2 -> remover.none { n -> n.equals(k2, ignoreCase = true) } },
                        ))
                    }
                }
                var nContatos = 0
                lista(r.optJSONArray("contatos")).filter { nomeDeContatoValido(it) && !ehVoce(it) }.forEach { n ->
                    val antes = celular(mundoId).contatos.size
                    salvarContato(mundoId, n)
                    if (celular(mundoId).contatos.size > antes) nContatos++
                }
                gravar()
                _aviso.value = buildList {
                    if (nGrupos > 0) add("$nGrupos grupo(s)")
                    if (nMsgs > 0) add("$nMsgs mensagem(ns) de grupo")
                    if (nContatos > 0) add("$nContatos contato(s)")
                    if (remover.size + mudou > 0) add("${remover.size + mudou} conversa(s) errada(s) arrumada(s)")
                }.let { if (it.isEmpty()) "Seu celular já estava em dia com a história" else "Celular atualizado: " + it.joinToString(", ") }
            } finally {
                marcarAndando(k, false)
            }
        }
    }

    /** Abriu o grupo: se faz tempo (no relógio do jogo) que ninguém falava, aparece o que rolou nesse meio-tempo. */
    fun abrirGrupo(mundoId: String, grupoId: String) {
        val g = Cidade.grupo(mundoId, grupoId) ?: return
        val agora = agoraAbsoluto(mundoId)
        val passou = if (g.ultimaVez < 0) Long.MAX_VALUE else agora - g.ultimaVez
        if (passou >= 75 && (g.msgs.isEmpty() || g.msgs.last().autor.isNotBlank() || passou >= 180)) {
            respostasDoGrupo(mundoId, grupoId, iniciativa = true, modo = if (g.msgs.isEmpty()) "chegada" else "andou")
        }
    }

    /** O que tem dentro de um anexo do grupo (gerado na primeira vez que alguém abre). */
    fun abrirAnexo(mundoId: String, grupoId: String, msgId: String) {
        val g = Cidade.grupo(mundoId, grupoId) ?: return
        val m = g.msgs.firstOrNull { it.id == msgId } ?: return
        if (m.anexoConteudo.isNotBlank() || m.anexoNome.isBlank()) return
        val k = "$mundoId|anexo|$msgId"
        if (k in _cidadeAndando.value || modeloDoMural() == null) return
        marcarAndando(k, true)
        val pedido = buildString {
            append("Num roleplay, ").append(m.autor).append(" mandou no grupo «").append(g.nome).append("» um anexo: ")
            append(m.anexoTipo.ifBlank { "arquivo" }).append(" «").append(m.anexoNome).append("»")
            if (m.texto.isNotBlank()) append(", com a mensagem «").append(m.texto).append("»")
            append(". Escreva o que aparece quando o usuário abre, como o conteúdo real do arquivo ou da página: título, e o texto ")
            append("principal (uma lista tem as questões; um edital tem datas e regras; um slide tem tópicos; um link mostra a página; ")
            append("uma foto/print, o que se vê). Até 180 palavras, concreto, coerente com o mundo e com o que o grupo conversava. ")
            append("Pode ter um detalhe útil (uma data, um nome, um prazo). Sem comentar como IA. Devolva SÓ um JSON: {\"conteudo\":\"\"}. ")
            append("Português do Brasil.\n\nConversa do grupo:\n")
            g.msgs.takeLast(10).forEach { append(it.autor.ifBlank { "Usuário" }).append(": ").append(it.texto).append("\n") }
            append("\n").append(contextoDoMural(mundoId))
        }
        scope.launch {
            try {
                val c = perguntarAoMural(pedido, 700)?.optString("conteudo")?.trim().orEmpty()
                if (c.isNotBlank()) Cidade.mexerGrupo(mundoId, grupoId) { gg -> gg.copy(msgs = gg.msgs.map { if (it.id == msgId) it.copy(anexoConteudo = c) else it }) }
            } finally {
                marcarAndando(k, false)
            }
        }
    }

    /** Encontro combinado por mensagem vai pra agenda (sem repetir). */
    fun adicionarCompromisso(mundoId: String, texto: String) {
        val t = texto.trim().trim('.', ' ').take(120).ifBlank { return }
        val e = _estados.value[mundoId] ?: return
        if (repetida(t, e.compromissos)) return
        _estados.update { it + (mundoId to e.copy(agenda = e.compromissos + t)) }
        _aviso.value = "Na agenda: $t"
        gravar()
    }

    /** Onde cada contato estava no último minuto do relógio (pra saber quando acabou a aula, o turno…). */
    private val ondeEstava = mutableMapOf<String, String?>()

    /** Mensagens no ritmo da rotina: quem acabou de sair de um compromisso às vezes escreve. */
    private fun iniciativaDaRotina(mundoId: String, e: Estado) {
        if (!PrefsRepository.roleplayIniciativa.value) return
        val cel = celular(mundoId)
        val d = dia(e.hora)
        val m = minutos(e.hora) ?: return
        for (c in cel.contatos) {
            val k = "$mundoId|$c"
            val agora = MundoVivo.ondeEsta(mundoId, c, d, m)
            val antes = ondeEstava[k]
            ondeEstava[k] = agora
            if (antes == null || agora == antes || !antes.startsWith("em ")) continue
            if (k in _digitando.value || pertoDeVoce(mundoId, c) || cel.conversas[c].orEmpty().isEmpty()) continue
            if (random.nextInt(100) >= 35) continue
            val lugar = antes.removePrefix("em ").substringBefore(" até ")
            responderPeloCelular(mundoId, c, iniciativa = true, momento = "você acabou de sair de $lugar")
            return
        }
        // Grupo parado há um tempo: às vezes alguém puxa assunto.
        // Grupo parado há um tempo (no relógio do jogo): às vezes o pessoal conversa sozinho.
        val agoraAbs = agoraAbsoluto(mundoId)
        val grupos = Cidade.de(mundoId).grupos.filter { it.ultimaVez >= 0 && agoraAbs - it.ultimaVez >= 120 }
        if (grupos.isNotEmpty() && m in 7 * 60..23 * 60 && random.nextInt(100) < 6) {
            respostasDoGrupo(mundoId, grupos[random.nextInt(grupos.size)].id, iniciativa = true)
        }
    }

    // ───────────── Épocas ─────────────

    /** Moeda padrão da época, se a ficha do mundo não disser outra. */
    fun moedaDaEpoca(mundo: Mundo): String {
        val daFicha = _fichas.value[mundo.id]?.moeda?.ifBlank { null }
        if (daFicha != null && daFicha != "R$") return daFicha
        val t = (mundo.premissa + " " + mundo.titulo).lowercase()
        return when (mundo.epocaReal) {
            Epoca.ATUAL -> daFicha ?: "R$"
            Epoca.FUTURO -> if ("créditos" in t || "creditos" in t) "créditos" else daFicha ?: "créditos"
            Epoca.HISTORICO -> when {
                "roma" in t || "romano" in t || "romana" in t -> "denários"
                "grécia" in t || "grecia" in t || "atenas" in t || "esparta" in t -> "dracmas"
                "egito" in t || "faraó" in t -> "debens"
                "brasil" in t -> "réis"
                "vitorian" in t || "londres" in t || "inglaterra" in t -> "xelins"
                "oeste" in t || "faroeste" in t -> "dólares"
                else -> "moedas"
            }
            Epoca.FANTASIA -> "moedas de prata"
        }
    }

    /** Regras de época no narrador: nada fora do tempo; dinheiro, hora e tecnologia como eram. */
    private fun regraEpoca(mundo: Mundo): String = when (mundo.epocaReal) {
        Epoca.ATUAL -> ""
        Epoca.FUTURO -> "\n- ÉPOCA: futuro. A tecnologia é a da premissa (comunicador, implantes, IA, naves, o que ela disser); " +
            "o «celular» do usuário é o comunicador dessa época. Não traga coisas de hoje que já sumiram nesse futuro sem motivo."
        Epoca.HISTORICO, Epoca.FANTASIA -> buildString {
            append("\n- ÉPOCA: ")
            append(if (mundo.epocaReal == Epoca.HISTORICO) "histórica. Respeite o período da premissa" else "medieval/fantasia. Respeite o mundo da premissa")
            append(". NADA de anacronismo: não existe celular, internet, e-mail, foto, carro, eletricidade, banco com app ")
            append("nem nada que não exista nesse tempo. Recado é de boca, por bilhete, carta, mensageiro ou escravo/servo ")
            append("enviado, e leva o tempo da distância (horas, dias). Dinheiro é em ")
            append(moedaDaEpoca(mundo))
            append(" (moedas na bolsa, coisa guardada, dívida, escambo), nunca em reais. Hora se fala como na época ")
            append("(ao amanhecer, na terceira hora, ao entardecer, na primeira vigília), mas no bloco <estado> a hora continua ")
            append("com dia e hora em números (o app precisa). Costumes, comida, roupas, leis, religião e jeito de falar são os ")
            append("da época, com detalhes concretos; o português é de hoje (claro), sem gírias modernas.")
            if (mundo.poderes || Epoca.temPoderes(mundo.premissa)) {
                append(" A magia/os poderes seguem as regras da premissa e cobram um preço (cansaço, mana, risco).")
            }
        }
    }

    /** No lugar do celular: cartas e mensageiros. Usa os mesmos campos do bloco (mensagens/contatos). */
    private fun regraCartas(mundo: Mundo): String = buildString {
        append("\n- Cartas e recados (não existe celular): quando alguém que NÃO está na cena manda carta, bilhete ou recado ")
        append("pro usuário, escreva em «mensagens» (uma por linha, «Nome: texto», no jeito da pessoa e da época). Na narração, ")
        append("mostre como chegou (um mensageiro na porta, um menino com um bilhete, um selo de cera). Carta não chega na hora: ")
        append("conte a distância. «mensagens» é quase sempre -. Cartas que ele mandar são respondidas pelo app, no tempo certo. ")
        append("«emails» é sempre -. Quem está na cena com ele fala em voz alta.")
    }

    // ───────────── Recentes (pra lista abrir no mundo de onde você parou) ─────────────

    private val _recentes = MutableStateFlow<List<String>>(emptyList())
    val recentes: StateFlow<List<String>> = _recentes.asStateFlow()

    private fun arquivoRecentes(): File? = arquivo?.let { File(it.parentFile, "roleplay_recentes.txt") }

    private fun carregarRecentes() {
        _recentes.value = runCatching { arquivoRecentes()?.takeIf { it.exists() }?.readLines()?.filter { it.isNotBlank() } }
            .getOrNull().orEmpty()
    }

    /** Marca o mundo como o último aberto. */
    fun marcarAberto(mundoId: String) {
        val nova = listOf(mundoId) + _recentes.value.filter { it != mundoId }
        if (nova == _recentes.value) return
        _recentes.value = nova
        val f = arquivoRecentes() ?: return
        scope.launch { runCatching { f.writeText(nova.take(30).joinToString("\n")) } }
    }

    private fun novaId(): String = UUID.randomUUID().toString()
}
