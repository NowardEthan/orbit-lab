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
import com.ethan.orbitlab.data.roleplay.MundoRepository.Aparelho
import com.ethan.orbitlab.data.roleplay.MundoRepository.Bateria
import com.ethan.orbitlab.data.roleplay.MundoRepository.Baterias
import com.ethan.orbitlab.data.roleplay.MundoRepository.Estado


// Baterias
// Parte do MundoRepository, como extensões: o estado continua no objeto.

internal fun MundoRepository.aparelho(nome: String): Aparelho? {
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
fun MundoRepository.temBateria(item: String) = aparelho(nomeDoItem(item)) != null

/** Minutos da história entre duas horas («terça, 14:52» → «terça, 16:10»). Null se não der pra saber. */
fun MundoRepository.minutosEntre(antes: String, depois: String): Int? {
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
internal fun MundoRepository.atualizarBaterias(mundoId: String, e: Estado): Estado {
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
internal fun MundoRepository.reescreverBateria(item: String, b: Bateria): String {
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
internal fun MundoRepository.outroLugar(a: String, b: String): Boolean {
    val comodos = setOf("quarto", "sala", "cozinha", "banheiro", "varanda", "corredor", "escritorio", "area", "lavanderia", "garagem", "porta", "cama", "mesa", "sofa")
    fun palavras(t: String) = semAcento(t.lowercase()).split(Regex("[^a-z0-9]+")).filter { it.length >= 4 && it !in comodos && it !in setOf("dele", "dela", "casa", "perto", "frente") }.toSet()
    val pa = palavras(a)
    val pb = palavras(b)
    if (pa.isEmpty() || pb.isEmpty()) return semAcento(a.lowercase()).substringBefore(',') != semAcento(b.lowercase()).substringBefore(',')
    return pa.intersect(pb).isEmpty()
}

/**
 * A jogada ou a narração diz que ele pôs (ou tirou) o celular pra carregar: o app liga sozinho, sem depender
 * do narrador escrever «carregando» no inventário.
 */
internal fun MundoRepository.carregarPelaCena(mundoId: String, narracao: String, jogada: String) {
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

/** A cena diz que eles trocaram número: quem está na frase entra nos contatos, sem depender do narrador marcar. */
internal fun MundoRepository.contatosPelaCena(mundoId: String, narracao: String, jogada: String) {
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

/**
 * O narrador nem sempre marca «comeu»/«dormiu» no estado. Se a jogada ou a cena diz que ele comeu (ou dormiu),
 * o corpo do app acompanha. Só olha frases do usuário ou que falam dele, pra não contar o lanche de outra pessoa.
 */
internal fun MundoRepository.comerEDormirPelaCena(mundoId: String, narracao: String, jogada: String) {
    val cena = semEstado(narracao)
    val frasesCena = cena.split(Regex("(?<=[.!?\n])")).filter { Regex("(?i)\\bvoc[eê]\\b|\\bseu\\b|\\bsua\\b").containsMatchIn(it) }
    val textos = listOf(jogada) + frasesCena
    textos.firstOrNull { COMEU_NA_CENA.containsMatchIn(it) && !Regex("(?i)n[aã]o (com|almo|jant)|sem comer|vai comer depois|(quer|pensa em|precisa|vontade de|antes de|pra|para) (comer|almo|jant|lanch)|fome de").containsMatchIn(it) }?.let { Corpo.comeu(mundoId, it) }
    textos.firstOrNull { DORMIU_NA_CENA.containsMatchIn(it) && !Regex("(?i)n[aã]o (dorm|durm|consegu)|sem dormir|vai dormir depois|(quer|pensa em|precisa|vontade de|antes de|pra|para|tenta) dormir|sono").containsMatchIn(it) }?.let { Corpo.dormiu(mundoId, it) }
}

/** Liga ou tira do carregador pelo app, sem gastar uma narração. [modo]: «tomada», «powerbank» ou null (tirar). */
fun MundoRepository.definirCarregando(mundoId: String, item: String, modo: String?) {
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
fun MundoRepository.minutosParaEncher(mundoId: String, item: String): Int? {
    val k = nomeDoItem(item).lowercase()
    val b = _baterias.value[mundoId]?.itens?.get(k) ?: return null
    if (!b.carregando) return null
    val tipo = aparelho(k) ?: return null
    val taxa = if (b.noPowerbank) tipo.cargaPb else tipo.carga
    if (taxa <= 0) return null
    return ((100.0 - b.pct) / taxa).toInt().coerceAtLeast(0)
}

fun MundoRepository.textoMinutos(m: Int) = if (m >= 60) "${m / 60}h${if (m % 60 >= 5) "%02d".format(m % 60) else ""}" else "$m min"


fun MundoRepository.bateriaDe(mundoId: String, item: String): Bateria? = _baterias.value[mundoId]?.itens?.get(nomeDoItem(item).lowercase())

/** Bateria do celular do personagem (pra tela do celular). */
fun MundoRepository.bateriaDoCelular(mundoId: String): Bateria? =
    _baterias.value[mundoId]?.itens?.entries?.firstOrNull { aparelho(it.key) == Aparelho.CELULAR }?.value
