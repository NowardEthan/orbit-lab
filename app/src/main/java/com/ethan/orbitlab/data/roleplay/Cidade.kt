package com.ethan.orbitlab.data.roleplay

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
 * O chão da cidade no celular: os lugares de cada bairro (fixos depois de gerados), as pistas que o
 * usuário guardou, o que ele já pesquisou e os grupos de mensagem. A IA só cria uma vez; daí em diante
 * é tudo do app e o narrador recebe como verdade.
 */
object Cidade {

    data class Lugar(
        val id: String,
        val nome: String,
        val tipo: String,
        val descricao: String = "",
        val endereco: String = "",
        /** Minuto do dia em que abre e fecha. abre == fecha = 24 horas. fecha < abre = vira a noite. */
        val abre: Int = 8 * 60,
        val fecha: Int = 22 * 60,
        /** 1 a 4 ($ a $$$$); 0 = de graça. */
        val preco: Int = 2,
        val nota: Double = 4.2,
        /** A pé, a partir de onde o usuário estava quando o bairro foi explorado. */
        val minutos: Int = 5,
    )

    data class Bairro(
        val chave: String,
        val nome: String,
        val lugares: List<Lugar>,
        /** Lugares da história (o «local» do estado) que ficam neste bairro. */
        val locais: List<String> = emptyList(),
    )

    data class Pista(val id: String, val texto: String, val origem: String, val hora: String, val quando: Long = System.currentTimeMillis())

    data class Resultado(val titulo: String, val fonte: String, val trecho: String, val perfil: String = "")

    data class Busca(val termo: String, val resultados: List<Resultado>, val hora: String)

    /**
     * [autor] vazio = o usuário. Anexo: [anexoTipo] pdf, doc, link, foto ou audio; [anexoNome] o que aparece;
     * [anexoConteudo] o que tem dentro (gerado só quando alguém abre).
     */
    data class MsgGrupo(
        val id: String,
        val autor: String,
        val texto: String,
        val hora: String,
        val anexoTipo: String = "",
        val anexoNome: String = "",
        val anexoConteudo: String = "",
        /** Minuto absoluto do jogo (-1 = mensagem antiga). */
        val quando: Long = -1,
    )

    data class Grupo(
        val id: String,
        val nome: String,
        val membros: List<String>,
        val msgs: List<MsgGrupo> = emptyList(),
        val naoLidas: Int = 0,
        /** Quantos participantes o grupo tem (contando gente que ainda não apareceu). */
        val total: Int = 0,
        /** Minuto absoluto do jogo em que o grupo andou sozinho pela última vez. */
        val ultimaVez: Long = -1,
        /** Do que é o grupo (turma, trabalho, família…). */
        val sobre: String = "",
    )

    data class Dados(
        val bairros: List<Bairro> = emptyList(),
        val pistas: List<Pista> = emptyList(),
        val buscas: List<Busca> = emptyList(),
        val grupos: List<Grupo> = emptyList(),
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var arquivo: File? = null
    private val _dados = MutableStateFlow<Map<String, Dados>>(emptyMap())
    val dados: StateFlow<Map<String, Dados>> = _dados.asStateFlow()

    fun de(mundoId: String) = _dados.value[mundoId] ?: Dados()

    fun iniciar(pasta: File) {
        if (arquivo != null) return
        val f = File(pasta, "roleplay_cidade.json")
        arquivo = f
        if (!f.exists()) return
        runCatching {
            val raiz = JSONObject(f.readText())
            _dados.value = raiz.keys().asSequence().associateWith { id -> ler(raiz.getJSONObject(id)) }
        }
    }

    fun apagar(mundoId: String) {
        _dados.update { it - mundoId }
        gravar()
    }

    private fun mexer(mundoId: String, f: (Dados) -> Dados) {
        _dados.update { it + (mundoId to f(it[mundoId] ?: Dados())) }
        gravar()
    }

    fun novaId(): String = UUID.randomUUID().toString()

    // ───────────── Bairros e lugares ─────────────

    private fun norm(t: String) = java.text.Normalizer.normalize(t.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

    private fun parecido(a: String, b: String): Boolean {
        val x = norm(a)
        val y = norm(b)
        if (x.length < 3 || y.length < 3) return false
        return x == y || x.contains(y) || y.contains(x)
    }

    /** O bairro do lugar onde o usuário está (por nome de lugar, lugar já visitado ou nome do bairro). */
    fun bairroDe(mundoId: String, local: String): Bairro? {
        if (local.isBlank()) return null
        val curto = local.substringBefore(',').substringBefore(" — ").trim()
        val bs = de(mundoId).bairros
        return bs.firstOrNull { b -> b.locais.any { parecido(it, curto) } }
            ?: bs.firstOrNull { b -> b.lugares.any { parecido(it.nome, curto) } }
            ?: bs.firstOrNull { b -> parecido(b.nome, local) || norm(local).contains(norm(b.nome)) }
    }

    fun salvarBairro(mundoId: String, nome: String, local: String, lugares: List<Lugar>) {
        if (lugares.isEmpty()) return
        val curto = local.substringBefore(',').substringBefore(" — ").trim()
        mexer(mundoId) { d ->
            val i = d.bairros.indexOfFirst { parecido(it.nome, nome) }
            val bairros = if (i >= 0) {
                val velho = d.bairros[i]
                val novos = lugares.filter { l -> velho.lugares.none { parecido(it.nome, l.nome) } }
                d.bairros.toMutableList().also { it[i] = velho.copy(lugares = (velho.lugares + novos).take(16), locais = (velho.locais + curto).distinct().takeLast(12)) }
            } else {
                d.bairros + Bairro(novaId(), nome, lugares.take(12), listOf(curto))
            }
            d.copy(bairros = bairros.takeLast(20))
        }
    }

    /** Aberto agora? null quando não dá pra saber a hora. */
    fun aberto(l: Lugar, minuto: Int?): Boolean? {
        val m = minuto ?: return null
        if (l.abre == l.fecha) return true
        return if (l.fecha > l.abre) m in l.abre until l.fecha else m >= l.abre || m < l.fecha
    }

    fun hm(m: Int): String = "%02d:%02d".format((m / 60) % 24, m % 60)

    fun horario(l: Lugar): String = if (l.abre == l.fecha) "24 horas" else "${hm(l.abre)}–${hm(l.fecha)}"

    fun cifroes(n: Int): String = if (n <= 0) "grátis" else "$".repeat(n.coerceAtMost(4))

    /** «07:30» → 450; «22h» → 1320; «24h» → 1440. */
    fun lerHora(t: String): Int? {
        val m = Regex("(\\d{1,2})\\s*[:h]?\\s*(\\d{2})?").find(t.trim()) ?: return null
        val h = m.groupValues[1].toInt()
        val mi = m.groupValues[2].toIntOrNull() ?: 0
        if (h > 24 || mi > 59) return null
        return (h * 60 + mi).coerceAtMost(24 * 60) % (24 * 60)
    }

    // ───────────── Pistas ─────────────

    fun guardarPista(mundoId: String, texto: String, origem: String, hora: String) {
        val t = texto.trim().take(400).ifBlank { return }
        mexer(mundoId) { d ->
            if (d.pistas.any { norm(it.texto) == norm(t) }) d
            else d.copy(pistas = (d.pistas + Pista(novaId(), t, origem.take(80), hora)).takeLast(40))
        }
    }

    fun apagarPista(mundoId: String, id: String) = mexer(mundoId) { d -> d.copy(pistas = d.pistas.filterNot { it.id == id }) }

    // ───────────── Busca ─────────────

    fun buscaFeita(mundoId: String, termo: String): Busca? = de(mundoId).buscas.firstOrNull { norm(it.termo) == norm(termo) }

    fun guardarBusca(mundoId: String, b: Busca) = mexer(mundoId) { d ->
        d.copy(buscas = (d.buscas.filterNot { norm(it.termo) == norm(b.termo) } + b).takeLast(30))
    }

    // ───────────── Grupos ─────────────

    fun criarGrupo(mundoId: String, nome: String, membros: List<String>): String {
        val id = novaId()
        mexer(mundoId) { d -> d.copy(grupos = d.grupos + Grupo(id, nome.trim().take(40).ifBlank { "Grupo" }, membros.distinct().take(8))) }
        return id
    }

    /** Grupo que a história criou ou em que o usuário entrou: junta com o que já existe (mesmo nome). */
    fun garantirGrupo(mundoId: String, nome: String, total: Int, membros: List<String>, sobre: String): Pair<String, Boolean> {
        val existente = de(mundoId).grupos.firstOrNull { parecido(it.nome, nome) }
        if (existente != null) {
            mexer(mundoId) { d ->
                d.copy(grupos = d.grupos.map { g ->
                    if (g.id != existente.id) g
                    else g.copy(
                        membros = (g.membros + membros).distinctBy { it.substringBefore(' ').lowercase() }.take(40),
                        total = maxOf(g.total, total),
                        sobre = g.sobre.ifBlank { sobre },
                    )
                })
            }
            return existente.id to false
        }
        val id = novaId()
        mexer(mundoId) { d ->
            d.copy(grupos = d.grupos + Grupo(id, nome.trim().take(40), membros.distinctBy { it.lowercase() }.take(40), total = total, sobre = sobre.take(200)))
        }
        return id to true
    }

    fun mexerGrupo(mundoId: String, id: String, f: (Grupo) -> Grupo) =
        mexer(mundoId) { d -> d.copy(grupos = d.grupos.map { if (it.id == id) f(it) else it }) }

    fun apagarGrupo(mundoId: String, id: String) = mexer(mundoId) { d -> d.copy(grupos = d.grupos.filterNot { it.id == id }) }

    fun grupo(mundoId: String, id: String): Grupo? = de(mundoId).grupos.firstOrNull { it.id == id }

    /** Grupo com esse nome (igual, ou um contém o outro quando o nome é comprido o bastante pra não confundir com gente). */
    fun grupoPorNome(mundoId: String, nome: String): Grupo? {
        val y = norm(nome)
        if (y.length < 3) return null
        return de(mundoId).grupos.firstOrNull { norm(it.nome) == y } ?: de(mundoId).grupos.firstOrNull { g ->
            val x = norm(g.nome)
            val curto = if (x.length < y.length) x else y
            curto.length >= 8 && (curto.any { it.isDigit() } || ' ' in curto) && (x.contains(y) || y.contains(x))
        }
    }

    fun adicionarMsg(
        mundoId: String,
        grupoId: String,
        autor: String,
        texto: String,
        hora: String,
        naoLida: Boolean,
        anexoTipo: String = "",
        anexoNome: String = "",
        quando: Long = -1,
    ) {
        mexer(mundoId) { d ->
            d.copy(
                grupos = d.grupos.map { g ->
                    if (g.id != grupoId) g
                    else g.copy(
                        msgs = (g.msgs + MsgGrupo(novaId(), autor, texto, hora, anexoTipo, anexoNome, quando = quando)).takeLast(300),
                        naoLidas = g.naoLidas + if (naoLida) 1 else 0,
                        membros = if (autor.isNotBlank() && g.membros.none { it.substringBefore(' ').equals(autor.substringBefore(' '), true) }) (g.membros + autor).take(40) else g.membros,
                    )
                },
            )
        }
    }

    fun marcarLido(mundoId: String, grupoId: String) {
        if (grupo(mundoId, grupoId)?.naoLidas == 0) return
        mexer(mundoId) { d -> d.copy(grupos = d.grupos.map { if (it.id == grupoId) it.copy(naoLidas = 0) else it }) }
    }

    // ───────────── Pro narrador ─────────────

    fun paraNarrador(mundoId: String, local: String): String = buildString {
        val d = de(mundoId)
        bairroDe(mundoId, local)?.let { b ->
            append("\nLUGARES DO BAIRRO ").append(b.nome.uppercase())
            append(" (o usuário vê no app Por perto; são fixos: mesmo nome, endereço, horário e preço. Fechado é fechado):")
            b.lugares.take(10).forEach { l ->
                append("\n- ").append(l.nome).append(" (").append(l.tipo).append(")")
                if (l.endereco.isNotBlank()) append(", ").append(l.endereco)
                append("; ").append(horario(l)).append("; ").append(cifroes(l.preco))
            }
        }
        if (d.pistas.isNotEmpty()) {
            append("\nPISTAS QUE O USUÁRIO GUARDOU (ele viu isso no celular e sabe; os outros não sabem que ele sabe, a não ser que ele conte):")
            d.pistas.takeLast(6).forEach { append("\n- ").append(it.texto.take(220)).append(" (").append(it.origem).append(")") }
        }
        val ativos = d.grupos.filter { it.msgs.isNotEmpty() }.sortedByDescending { it.msgs.size }.take(2)
        if (ativos.isNotEmpty()) {
            append("\nGRUPOS NO CELULAR (só quem está no grupo leu):")
            ativos.forEach { g ->
                append("\n- «").append(g.nome).append("» (").append(g.membros.joinToString(", ")).append("): ")
                append(g.msgs.takeLast(4).joinToString(" / ") { m ->
                    (m.autor.ifBlank { "usuário" }) + ": " + m.texto.take(100) + if (m.anexoNome.isNotBlank()) " [${m.anexoTipo}: ${m.anexoNome}]" else ""
                })
            }
        }
    }

    // ───────────── JSON ─────────────

    private val gravador by lazy { GravadorEmFila(scope) { escreverTudo() } }

    /** Pede pra gravar: a fila junta pedidos seguidos e grava um de cada vez, sempre o estado de agora. */
    private fun gravar() {
        if (arquivo == null) return
        gravador.pedir()
    }

    private fun escreverTudo() {
        val f = arquivo ?: return
        val copia = _dados.value
        run {
            runCatching {
                val raiz = JSONObject()
                copia.forEach { (id, d) -> raiz.put(id, escrever(d)) }
                f.writeText(raiz.toString())
            }
        }
    }

    private fun escrever(d: Dados): JSONObject = JSONObject()
        .put("bairros", JSONArray(d.bairros.map { b ->
            JSONObject().put("chave", b.chave).put("nome", b.nome).put("locais", JSONArray(b.locais))
                .put("lugares", JSONArray(b.lugares.map { l ->
                    JSONObject().put("id", l.id).put("nome", l.nome).put("tipo", l.tipo).put("descricao", l.descricao)
                        .put("endereco", l.endereco).put("abre", l.abre).put("fecha", l.fecha).put("preco", l.preco)
                        .put("nota", l.nota).put("minutos", l.minutos)
                }))
        }))
        .put("pistas", JSONArray(d.pistas.map { JSONObject().put("id", it.id).put("texto", it.texto).put("origem", it.origem).put("hora", it.hora).put("quando", it.quando) }))
        .put("buscas", JSONArray(d.buscas.map { b ->
            JSONObject().put("termo", b.termo).put("hora", b.hora).put("resultados", JSONArray(b.resultados.map {
                JSONObject().put("titulo", it.titulo).put("fonte", it.fonte).put("trecho", it.trecho).put("perfil", it.perfil)
            }))
        }))
        .put("grupos", JSONArray(d.grupos.map { g ->
            JSONObject().put("id", g.id).put("nome", g.nome).put("membros", JSONArray(g.membros)).put("naoLidas", g.naoLidas)
                .put("total", g.total).put("ultimaVez", g.ultimaVez).put("sobre", g.sobre)
                .put("msgs", JSONArray(g.msgs.map {
                    JSONObject().put("id", it.id).put("autor", it.autor).put("texto", it.texto).put("hora", it.hora).put("q", it.quando)
                        .put("at", it.anexoTipo).put("an", it.anexoNome).put("ac", it.anexoConteudo)
                }))
        }))

    private fun objs(a: JSONArray?) = a?.let { arr -> (0 until arr.length()).mapNotNull { arr.optJSONObject(it) } }.orEmpty()

    private fun strs(a: JSONArray?) = a?.let { arr -> (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() } }.orEmpty()

    private fun ler(o: JSONObject): Dados = Dados(
        bairros = objs(o.optJSONArray("bairros")).map { b ->
            Bairro(
                b.optString("chave"), b.optString("nome"),
                objs(b.optJSONArray("lugares")).map { l ->
                    Lugar(
                        l.optString("id"), l.optString("nome"), l.optString("tipo"), l.optString("descricao"), l.optString("endereco"),
                        l.optInt("abre", 480), l.optInt("fecha", 1320), l.optInt("preco", 2), l.optDouble("nota", 4.2), l.optInt("minutos", 5),
                    )
                },
                strs(b.optJSONArray("locais")),
            )
        },
        pistas = objs(o.optJSONArray("pistas")).map { Pista(it.optString("id"), it.optString("texto"), it.optString("origem"), it.optString("hora"), it.optLong("quando")) },
        buscas = objs(o.optJSONArray("buscas")).map { b ->
            Busca(
                b.optString("termo"),
                objs(b.optJSONArray("resultados")).map { Resultado(it.optString("titulo"), it.optString("fonte"), it.optString("trecho"), it.optString("perfil")) },
                b.optString("hora"),
            )
        },
        grupos = objs(o.optJSONArray("grupos")).map { g ->
            Grupo(
                g.optString("id"), g.optString("nome"), strs(g.optJSONArray("membros")),
                objs(g.optJSONArray("msgs")).map {
                    MsgGrupo(it.optString("id"), it.optString("autor"), it.optString("texto"), it.optString("hora"), it.optString("at"), it.optString("an"), it.optString("ac"), it.optLong("q", -1))
                },
                g.optInt("naoLidas"), g.optInt("total"), g.optLong("ultimaVez", -1), g.optString("sobre"),
            )
        },
    )
}
