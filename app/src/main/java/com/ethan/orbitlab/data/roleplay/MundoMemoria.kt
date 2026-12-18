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
import com.ethan.orbitlab.data.roleplay.MundoRepository.Memoria


// Memória do mundo
// Parte do MundoRepository, como extensões: o estado continua no objeto.

/**
 * Reorganiza a memória do mundo inteiro relendo a história do começo: capítulos, lembranças e as fichas
 * de quem apareceu. Pra quando os personagens começam a esquecer — sem precisar recomeçar o mundo.
 */
fun MundoRepository.reconstruirMemoria(mundoId: String) {
    if (mundoId in _reconstruindoMemoria.value) return
    Lembrancas.limparHistoria(mundoId)
    _memorias.update { m -> m[mundoId]?.let { m + (mundoId to it.copy(capitulos = emptyList())) } ?: m }
    gravar()
    synchronized(reconstruindo) { reconstruindo.remove(mundoId) }
    reconstruirCapitulos(mundoId, forcar = true)
}

internal fun MundoRepository.reconstruirCapitulos(mundoId: String, forcar: Boolean = false) {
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
internal fun MundoRepository.linhaDoTempo(mem: Memoria): String {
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
internal fun MundoRepository.cenasRelevantes(falas: List<Fala>, foraDoHistorico: Int): String {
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

fun MundoRepository.atualizarMemoria(mundoId: String) {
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
