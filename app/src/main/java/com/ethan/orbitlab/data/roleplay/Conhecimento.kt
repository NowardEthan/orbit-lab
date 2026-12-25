package com.ethan.orbitlab.data.roleplay

/**
 * Quem sabe o quê, pelo que aconteceu de verdade, não pelo que o modelo acha.
 *
 * O narrador vê a história inteira; os personagens, não. O jeito antigo de adivinhar quem sabe era
 * «o nome aparece no texto», e isso confunde quem estava lá com quem só foi CITADO: se o usuário
 * contou pro Derek quanto vai doar pro laboratório da professora Lang, a Lang aparecia como quem sabia.
 *
 * Aqui a base é o registro de testemunhas: cada narração termina com «presentes» no bloco de estado,
 * e quem fala numa linha «**Nome:**» também estava lá. A fala do usuário é ouvida por quem estava com
 * ele naquele momento; mensagem de celular, só pelos dois lados da conversa. Pensamento ninguém ouve.
 *
 * Tudo puro (sem Android), pra dar pra testar.
 */
object Conhecimento {

    // ───────────── Nomes ─────────────

    private val TITULOS = setOf(
        "professor", "professora", "prof", "profa", "profª", "dr", "dra", "doutor", "doutora", "sr", "sra", "srta",
        "senhor", "senhora", "dona", "seu", "mr", "mrs", "ms", "miss", "sir", "lady", "lord", "dom", "detetive",
        "agente", "capitão", "capitao", "tenente", "sargento", "padre", "pastor", "reitor", "reitora", "diretor",
        "diretora", "coach", "treinador", "treinadora", "doctor", "madame", "monsieur", "don", "doña", "tia", "tio",
    )

    /** As partes do nome que identificam a pessoa, sem título («Professora Eleanor Lang» → Eleanor, Lang). */
    fun partes(nome: String): List<String> =
        nome.trim().trim('*', '"', '«', '»').split(Regex("[\\s]+"))
            .map { it.trim('.', ',', ':', ';', '(', ')', '"', '*') }
            .filter { it.length >= 2 && Regex("\\p{L}").containsMatchIn(it) && it.lowercase().trimEnd('.') !in TITULOS }

    private fun temTitulo(nome: String) =
        nome.trim().split(Regex("\\s+")).firstOrNull()?.lowercase()?.trim('.', ',')?.let { it in TITULOS } == true

    /**
     * É a mesma pessoa? Primeiro nome igual, ou um dos dois é chamado só pelo sobrenome
     * («Lang», «Professora Lang», «Sr. Callum») e ele bate com o sobrenome do outro.
     */
    fun mesma(a: String, b: String): Boolean {
        val pa = partes(a)
        val pb = partes(b)
        if (pa.isEmpty() || pb.isEmpty()) return false
        if (pa.first().equals(pb.first(), ignoreCase = true)) return true
        fun soSobrenome(curto: List<String>, nomeCurto: String, longo: List<String>) =
            longo.size >= 2 && (curto.size == 1 || temTitulo(nomeCurto)) &&
                curto.last().length >= 3 && curto.last().equals(longo.last(), ignoreCase = true)
        return soSobrenome(pa, a, pb) || soSobrenome(pb, b, pa)
    }

    /** Os jeitos de chamar a pessoa no texto: primeiro nome e, se tiver, o sobrenome. */
    fun apelidos(nome: String): List<String> {
        val p = partes(nome)
        if (p.isEmpty()) return emptyList()
        return listOfNotNull(p.first(), p.last().takeIf { p.size >= 2 && it.length >= 3 }).distinct()
    }

    /** O texto fala dessa pessoa (pelo primeiro nome ou pelo sobrenome)? */
    fun cita(texto: String, nome: String): Boolean = apelidos(nome).any { ap ->
        Regex("(?i)(?<![\\p{L}])" + Regex.escape(ap) + "(?![\\p{L}])").containsMatchIn(texto)
    }

    fun contem(lista: Collection<String>, nome: String) = lista.any { mesma(it, nome) }

    // ───────────── Quem viu e ouviu cada pedaço da história ─────────────

    enum class Tipo { USUARIO, NARRACAO, CELULAR, GESTO }

    /**
     * Um pedaço da história já pronto pra conta: [texto] sem o bloco de estado (e, na fala do usuário,
     * sem o que é só pensamento). [presentes] é a lista do bloco de estado no fim da narração, se tinha.
     */
    data class Trecho(val tipo: Tipo, val texto: String, val presentes: List<String>? = null)

    private val FALANTE = Regex("(?m)^\\s*\\*\\*([^*:\\n]{2,40}):\\*\\*")

    /** Quem fala na narração (linhas «**Nome:**», fora as de celular). */
    fun falantes(narracao: String): List<String> =
        narracao.lines().filterNot { it.trimStart().startsWith("📱") }.joinToString("\n")
            .let { t -> FALANTE.findAll(t).map { it.groupValues[1].trim() }.filterNot { Sistema.ehRotulo(it) }.toList() }
            .distinctBy { it.lowercase() }

    private val LINHA_CELULAR = Regex("^📱\\s*(?:\\[[^\\]]*\\]\\s*)?(.+?)\\s*→\\s*(.+?):\\s*(.*)$")
    private val MSG_NA_NARRACAO = Regex("^📱\\s*(?:\\[([^\\]]+)\\]\\s*)?\\*\\*([^*:\\n]{2,40}):\\*\\*")

    /** Com quem foi cada linha de celular («📱 Você → Isabella: …», «📱 Isabella → você: …»). */
    fun contatosDoCelular(texto: String): List<String> =
        texto.lines().mapNotNull { l ->
            val m = LINHA_CELULAR.find(l.trim()) ?: return@mapNotNull null
            val de = m.groupValues[1].trim()
            if (de.equals("Você", ignoreCase = true)) m.groupValues[2].trim() else de
        }.distinctBy { it.lowercase() }

    private fun nomeEhCitado(texto: String, conhecidos: List<String>) = conhecidos.filter { cita(texto, it) }

    /**
     * Para cada trecho, quem viu ou ouviu. Narração: os presentes do fim dela, quem falou e, se a narração
     * não marcou presentes (mundo sem modo jogo), quem é citado nela (o melhor que dá sem a lista).
     * Fala do usuário: quem estava com ele naquela hora (os presentes da narração anterior).
     * Celular: só o outro lado da conversa. Gesto: quem estava na cena.
     */
    fun ouvintes(trechos: List<Trecho>, conhecidos: List<String> = emptyList()): List<List<String>> {
        val daNarracao = trechos.map { t ->
            if (t.tipo != Tipo.NARRACAO) null
            else ((t.presentes ?: nomeEhCitado(semCelular(t.texto), conhecidos)) + falantes(t.texto)).distinctBy { it.lowercase() }
        }
        // Quem fica com o usuário no fim da narração (a fala dele depois é ouvida por essa gente).
        val noFim = trechos.mapIndexed { i, t -> if (t.tipo != Tipo.NARRACAO) null else t.presentes ?: daNarracao[i] }
        return trechos.mapIndexed { i, t ->
            when (t.tipo) {
                Tipo.NARRACAO -> daNarracao[i].orEmpty()
                Tipo.CELULAR -> contatosDoCelular(t.texto)
                Tipo.USUARIO, Tipo.GESTO -> {
                    val antes = (i - 1 downTo 0).firstOrNull { trechos[it].tipo == Tipo.NARRACAO }
                    when {
                        antes != null -> noFim[antes].orEmpty()
                        else -> (i + 1 until trechos.size).firstOrNull { trechos[it].tipo == Tipo.NARRACAO }?.let { daNarracao[it] }.orEmpty()
                    }
                }
            }
        }
    }

    private fun semCelular(texto: String) = texto.lines().filterNot { it.trimStart().startsWith("📱") }.joinToString("\n")

    /**
     * O que [pessoa] viu de um trecho que ela presenciou. Nas narrações, as linhas 📱 (mensagem que alguém
     * mandou pro usuário) são só de quem mandou: quem está do lado não lê o celular dele.
     */
    fun vistoPor(t: Trecho, pessoa: String): String = when (t.tipo) {
        Tipo.NARRACAO -> t.texto.lines().filter { l ->
            val m = MSG_NA_NARRACAO.find(l.trim())
            m == null || mesma(m.groupValues[2], pessoa)
        }.joinToString("\n")
        Tipo.CELULAR -> t.texto.lines().filter { l -> contatosDoCelular(l).any { mesma(it, pessoa) } }.joinToString("\n")
        else -> t.texto
    }

    /** A pessoa estava lá nesse trecho? */
    fun presenciou(ouvintes: List<String>, pessoa: String) = contem(ouvintes, pessoa)

    // ───────────── Valores (dinheiro e números grandes) ─────────────

    /** Um valor dito: em centavos, e como apareceu no texto. */
    data class Valor(val centavos: Long, val texto: String)

    /** A partir daqui conta como «valor que importa» (doação, salário, preço de carro, saldo). */
    const val MINIMO = 1_000_00L

    private const val MULT = "(mil|milh(?:[õo]es|[ãa]o)|mi|bilh(?:[õo]es|[ãa]o)|bi|bn|trilh(?:[õo]es|[ãa]o)|tri|k|M|B|thousand|millions?|billions?)"
    private const val MOEDA = "(R\\$|US\\$|U\\$|A\\$|C\\$|€|£|¥|\\$)"
    private const val NUM = "(\\d[\\d.,]*\\d|\\d)"
    private const val DEPOIS = "(?![\\p{L}\\d])"

    private val COM_MOEDA = Regex("$MOEDA\\s?$NUM(?:\\s?$MULT$DEPOIS)?")
    private val COM_MULT = Regex("(?<![\\p{L}\\d$])$NUM\\s?$MULT$DEPOIS(?:\\s+de)?(?:\\s+(reais|d[óo]lares|euros|libras))?")
    private val COM_NOME_DA_MOEDA = Regex("(?<![\\p{L}\\d$])$NUM\\s+(reais|d[óo]lares|euros|libras)$DEPOIS")
    private val POR_EXTENSO = Regex(
        "(?i)(?<![\\p{L}])(um|uma|dois|duas|tr[êe]s|quatro|cinco|seis|sete|oito|nove|dez|vinte|trinta|quarenta|cinquenta|" +
            "cem|duzentos|trezentos|quatrocentos|quinhentos|meio)\\s+(mil|milh(?:[õo]es|[ãa]o)|bilh(?:[õo]es|[ãa]o))$DEPOIS",
    )

    private val EXTENSO = mapOf(
        "um" to 1L, "uma" to 1L, "dois" to 2L, "duas" to 2L, "três" to 3L, "tres" to 3L, "quatro" to 4L, "cinco" to 5L,
        "seis" to 6L, "sete" to 7L, "oito" to 8L, "nove" to 9L, "dez" to 10L, "vinte" to 20L, "trinta" to 30L,
        "quarenta" to 40L, "cinquenta" to 50L, "cem" to 100L, "duzentos" to 200L, "trezentos" to 300L,
        "quatrocentos" to 400L, "quinhentos" to 500L,
    )

    private fun multiplicador(m: String?): Long {
        val d = m?.lowercase() ?: return 1L
        return when {
            d.startsWith("trilh") || d == "tri" -> 1_000_000_000_000L
            d.startsWith("bilh") || d.startsWith("billion") || d == "bi" || d == "bn" || m == "B" || d == "b" -> 1_000_000_000L
            d.startsWith("milh") || d.startsWith("million") || d == "mi" || m == "M" -> 1_000_000L
            d == "mil" || d == "k" || d == "thousand" -> 1_000L
            else -> 1L
        }
    }

    /** «1.250,50» → 125050; «2.000.000» → 200000000; «1,5» → 150; «38» → 3800 (sempre em centavos). */
    internal fun centavos(numero: String): Long? {
        val v = numero.trim().trimEnd('.', ',')
        if (v.isEmpty()) return null
        val ultimoPonto = v.lastIndexOf('.')
        val ultimaVirgula = v.lastIndexOf(',')
        val decimal = when {
            ultimoPonto >= 0 && ultimaVirgula >= 0 -> if (ultimoPonto > ultimaVirgula) '.' else ','
            ultimaVirgula >= 0 && v.length - ultimaVirgula - 1 in 1..2 -> ','
            ultimoPonto >= 0 && v.length - ultimoPonto - 1 in 1..2 && v.count { it == '.' } == 1 -> '.'
            else -> null
        }
        val (inteiro, frac) = if (decimal == null) v.filter { it.isDigit() } to "" else {
            v.substringBeforeLast(decimal).filter { it.isDigit() } to v.substringAfterLast(decimal)
        }
        val i = inteiro.ifEmpty { "0" }.toLongOrNull() ?: return null
        return i * 100 + ((frac + "00").take(2).toLongOrNull() ?: 0)
    }

    /** Os valores de dinheiro (ou números grandes com «mil», «milhões»…) que aparecem no texto, sem repetir trecho. */
    fun valores(texto: String): List<Valor> {
        val usados = mutableListOf<IntRange>()
        val achados = mutableListOf<Pair<Int, Valor>>()
        fun livre(r: IntRange) = usados.none { it.first <= r.last && r.first <= it.last }
        fun guardar(r: IntRange, c: Long?) {
            if (c == null || c <= 0 || !livre(r)) return
            usados += r
            achados += r.first to Valor(c, texto.substring(r).trim())
        }
        COM_MOEDA.findAll(texto).forEach { m ->
            guardar(m.range, centavos(m.groupValues[2])?.let { it * multiplicador(m.groupValues[3].ifEmpty { null }) })
        }
        POR_EXTENSO.findAll(texto).forEach { m ->
            val base = if (m.groupValues[1].equals("meio", true)) 50L else (EXTENSO[m.groupValues[1].lowercase()] ?: return@forEach) * 100
            guardar(m.range, base * multiplicador(m.groupValues[2]))
        }
        COM_MULT.findAll(texto).forEach { m ->
            // «3 mil» sozinho pode ser qualquer coisa; com «M»/«B» maiúsculo só se for número de dinheiro mesmo.
            guardar(m.range, centavos(m.groupValues[1])?.let { it * multiplicador(m.groupValues[2]) })
        }
        COM_NOME_DA_MOEDA.findAll(texto).forEach { m -> guardar(m.range, centavos(m.groupValues[1])) }
        return achados.sortedBy { it.first }.map { it.second }
    }

    /** Valores que importam (≥ [MINIMO]). */
    fun valoresGrandes(texto: String) = valores(texto).filter { it.centavos >= MINIMO }

    /** Um valor dito na história, com um pedacinho de onde apareceu. */
    data class ValorDito(val valor: Valor, val onde: String, val indice: Int)

    private fun trechoEmVolta(texto: String, alvo: String): String {
        val i = texto.indexOf(alvo).takeIf { it >= 0 } ?: return alvo
        val ini = (i - 70).coerceAtLeast(0)
        val fim = (i + alvo.length + 50).coerceAtMost(texto.length)
        return (if (ini > 0) "…" else "") + texto.substring(ini, fim).replace(Regex("\\s+"), " ").trim() + (if (fim < texto.length) "…" else "")
    }

    /** Os valores que [pessoa] tem como saber: os que ela viu/ouviu na história e os de [extras] (celular, grupos, e-mail com ela). */
    fun valoresQueSabe(trechos: List<Trecho>, ouvintes: List<List<String>>, pessoa: String, extras: List<String> = emptyList()): Set<Long> {
        val s = HashSet<Long>()
        trechos.forEachIndexed { i, t ->
            if (presenciou(ouvintes.getOrNull(i).orEmpty(), pessoa)) valores(vistoPor(t, pessoa)).forEach { s += it.centavos }
        }
        extras.forEach { e -> valores(e).forEach { s += it.centavos } }
        return s
    }

    /**
     * Valores importantes ditos na história longe de [pessoa] (o mais recente primeiro): o narrador sabe,
     * ela não. Se o assunto surgir, ela não sabe de quanto é.
     */
    fun valoresQueNaoSabe(
        trechos: List<Trecho>,
        ouvintes: List<List<String>>,
        pessoa: String,
        extras: List<String> = emptyList(),
        quantos: Int = 6,
    ): List<ValorDito> {
        val sabe = valoresQueSabe(trechos, ouvintes, pessoa, extras)
        val vistos = HashSet<Long>()
        val saida = mutableListOf<ValorDito>()
        for (i in trechos.indices.reversed()) {
            val t = trechos[i]
            for (v in valoresGrandes(t.texto).asReversed()) {
                if (v.centavos in sabe || !vistos.add(v.centavos)) continue
                saida += ValorDito(v, trechoEmVolta(t.texto, v.texto), i)
                if (saida.size >= quantos) return saida
            }
        }
        return saida
    }

    // ───────────── Conferência: alguém falou o que não tinha como saber ─────────────

    /** [quem] falou [valor] na linha [linha] da narração sem ter como saber; [origem] é onde o valor tinha sido dito. */
    data class Vazamento(val quem: String, val valor: Valor, val linha: String, val origem: String)

    /**
     * Confere uma narração nova: cada «**Nome:** fala» com um valor importante que já tinha sido dito na
     * história, mas longe dessa pessoa (nem na cena, nem no celular com ela). Valor novo, inventado agora,
     * não conta; valor dito na própria narração antes da fala dela (na frente dela) também não.
     *
     * @param trechos a história ANTES desta narração (inclui a fala do usuário que ela responde).
     * @param extrasDe o que a pessoa viu por outros meios (conversa no celular, grupos, e-mails).
     */
    fun vazamentos(
        narracao: String,
        trechos: List<Trecho>,
        conhecidos: List<String> = emptyList(),
        extrasDe: (String) -> List<String> = { emptyList() },
    ): List<Vazamento> {
        val ouv = ouvintes(trechos, conhecidos)
        val saida = mutableListOf<Vazamento>()
        val cache = HashMap<String, Set<Long>>()
        val linhas = narracao.lines()
        linhas.forEachIndexed { k, l ->
            if (l.trimStart().startsWith("📱")) return@forEachIndexed
            val m = FALANTE.find(l) ?: return@forEachIndexed
            val quem = m.groupValues[1].trim()
            if (Sistema.ehRotulo(quem)) return@forEachIndexed
            val fala = l.substring(m.range.last + 1)
            val grandes = valoresGrandes(fala)
            if (grandes.isEmpty()) return@forEachIndexed
            val sabe = cache.getOrPut(quem.lowercase()) { valoresQueSabe(trechos, ouv, quem, extrasDe(quem)) }
            // O que já tinha aparecido nesta narração antes da fala dela, fora do celular, ela viu acontecer.
            val antesNaCena = valores(linhas.take(k).filterNot { it.trimStart().startsWith("📱") }.joinToString("\n")).map { it.centavos }.toSet()
            grandes.forEach { v ->
                if (v.centavos in sabe || v.centavos in antesNaCena) return@forEach
                val origem = trechos.indices.reversed().firstOrNull { i -> valores(trechos[i].texto).any { it.centavos == v.centavos } }
                    ?: return@forEach // valor novo: inventado agora, não é vazamento
                saida += Vazamento(quem, v, l.trim(), trechoEmVolta(trechos[origem].texto, valores(trechos[origem].texto).first { it.centavos == v.centavos }.texto))
            }
        }
        return saida.distinctBy { it.quem.lowercase() + "|" + it.valor.centavos }
    }
}
