package com.ethan.orbitlab.data.roleplay

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Lojas de verdade: quando o mundo se passa numa cidade real, as lojas vêm do mapa (OpenStreetMap:
 * Nominatim acha a cidade, Overpass lista as lojas em volta). Os produtos vêm da busca na web do
 * OpenRouter, com preço, link e foto da página. Tudo grátis aqui; só a busca na web custa (na chave
 * do usuário).
 */
object LojasReais {

    data class LojaDoMapa(
        val nome: String,
        /** Valor do OSM (shop=… ou amenity=…), ex.: «bakery». */
        val chave: String,
        val tipo: String,
        val emoji: String,
        val endereco: String,
        val site: String,
        val marca: String,
    )

    private const val AGENTE = "OrbitLab/1.0 (app Android de roleplay)"

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /** Tipos do OSM em português, com emoji. O que não está aqui fica fora (oficina, banco, imobiliária…). */
    val TIPOS: Map<String, Pair<String, String>> = mapOf(
        "supermarket" to ("Supermercado" to "🛒"),
        "convenience" to ("Conveniência" to "🏪"),
        "bakery" to ("Padaria" to "🥖"),
        "butcher" to ("Açougue" to "🥩"),
        "greengrocer" to ("Hortifrúti" to "🥦"),
        "deli" to ("Empório" to "🧀"),
        "confectionery" to ("Doceria" to "🍬"),
        "pastry" to ("Confeitaria" to "🍰"),
        "coffee" to ("Café" to "☕"),
        "tea" to ("Chás" to "🍵"),
        "alcohol" to ("Bebidas" to "🍷"),
        "beverages" to ("Bebidas" to "🥤"),
        "wine" to ("Vinhos" to "🍷"),
        "clothes" to ("Roupas" to "👕"),
        "boutique" to ("Boutique" to "👗"),
        "fashion" to ("Moda" to "👗"),
        "shoes" to ("Calçados" to "👟"),
        "bag" to ("Bolsas" to "👜"),
        "jewelry" to ("Joalheria" to "💍"),
        "watches" to ("Relógios" to "⌚"),
        "optician" to ("Ótica" to "👓"),
        "electronics" to ("Eletrônicos" to "💻"),
        "computer" to ("Informática" to "💻"),
        "mobile_phone" to ("Celulares" to "📱"),
        "video_games" to ("Games" to "🎮"),
        "games" to ("Jogos" to "🎲"),
        "books" to ("Livraria" to "📚"),
        "stationery" to ("Papelaria" to "✏️"),
        "gift" to ("Presentes" to "🎁"),
        "toys" to ("Brinquedos" to "🧸"),
        "sports" to ("Esportes" to "⚽"),
        "outdoor" to ("Aventura" to "🏕️"),
        "bicycle" to ("Bicicletas" to "🚲"),
        "music" to ("Música" to "🎵"),
        "musical_instrument" to ("Instrumentos" to "🎸"),
        "hardware" to ("Ferragens" to "🔨"),
        "doityourself" to ("Material de construção" to "🧱"),
        "houseware" to ("Utilidades" to "🍳"),
        "furniture" to ("Móveis" to "🛋️"),
        "interior_decoration" to ("Decoração" to "🖼️"),
        "florist" to ("Floricultura" to "💐"),
        "garden_centre" to ("Jardinagem" to "🌱"),
        "pet" to ("Pet shop" to "🐾"),
        "cosmetics" to ("Cosméticos" to "💄"),
        "beauty" to ("Beleza" to "💅"),
        "perfumery" to ("Perfumaria" to "🌸"),
        "chemist" to ("Drogaria" to "🧴"),
        "pharmacy" to ("Farmácia" to "💊"),
        "department_store" to ("Loja de departamentos" to "🏬"),
        "variety_store" to ("Variedades" to "🏷️"),
        "mall" to ("Shopping" to "🏬"),
        "kiosk" to ("Banca" to "📰"),
        "tobacco" to ("Tabacaria" to "🚬"),
        "car_parts" to ("Autopeças" to "🔧"),
        "fast_food" to ("Lanchonete" to "🍔"),
        "restaurant" to ("Restaurante" to "🍽️"),
        "cafe" to ("Cafeteria" to "☕"),
        "ice_cream" to ("Sorveteria" to "🍨"),
    )

    /** Tipo de comida pronta: entrega rápida, como nos apps de delivery. */
    fun ehComida(chave: String) = chave in setOf("fast_food", "restaurant", "cafe", "ice_cream", "bakery", "pastry", "confectionery")

    // ───────────── Mapa ─────────────

    /** Lê a resposta do Overpass. Fica só com lojas de nome e tipo conhecidos, sem repetir nome. */
    fun lerOverpass(json: String): List<LojaDoMapa> {
        val arr = runCatching { JSONObject(json).optJSONArray("elements") }.getOrNull() ?: return emptyList()
        val vistos = HashSet<String>()
        return (0 until arr.length()).mapNotNull { i ->
            val t = arr.optJSONObject(i)?.optJSONObject("tags") ?: return@mapNotNull null
            val nome = t.optString("name").trim()
            if (nome.length < 2 || nome.length > 50) return@mapNotNull null
            val chave = t.optString("shop").ifBlank { t.optString("amenity") }.trim()
            val (tipo, emoji) = TIPOS[chave] ?: return@mapNotNull null
            if (!vistos.add(nome.lowercase())) return@mapNotNull null
            val rua = t.optString("addr:street").trim()
            val numero = t.optString("addr:housenumber").trim()
            val bairro = t.optString("addr:suburb").trim()
            val endereco = listOf(listOf(rua, numero).filter { it.isNotBlank() }.joinToString(", "), bairro)
                .filter { it.isNotBlank() }.joinToString(" · ")
            val site = t.optString("website").ifBlank { t.optString("contact:website") }.trim()
                .takeIf { it.startsWith("http://") || it.startsWith("https://") }.orEmpty()
            LojaDoMapa(nome, chave, tipo, emoji, endereco, site, t.optString("brand").trim())
        }
    }

    /**
     * Escolhe [n] lojas variadas: uma de cada tipo antes de repetir tipo, preferindo as que têm
     * endereço, site ou marca (são as que a busca na web acha melhor). [semente] deixa a escolha estável.
     */
    fun variadas(lista: List<LojaDoMapa>, n: Int, semente: Int, jaTem: Collection<String> = emptyList()): List<LojaDoMapa> {
        val ja = jaTem.map { it.lowercase() }.toSet()
        val rnd = java.util.Random(semente.toLong())
        val porTipo = lista.filter { it.nome.lowercase() !in ja }
            .groupBy { it.tipo }
            .mapValues { (_, v) ->
                v.shuffled(rnd).sortedByDescending { (if (it.site.isNotBlank()) 2 else 0) + (if (it.marca.isNotBlank()) 1 else 0) + (if (it.endereco.isNotBlank()) 1 else 0) }
                    .toMutableList()
            }
        val tipos = porTipo.keys.shuffled(rnd)
        val saida = mutableListOf<LojaDoMapa>()
        while (saida.size < n && porTipo.values.any { it.isNotEmpty() }) {
            for (t in tipos) {
                if (saida.size >= n) break
                porTipo[t]?.removeFirstOrNull()?.let { saida += it }
            }
        }
        return saida
    }

    /** Coordenadas de um lugar pelo Nominatim (OpenStreetMap). */
    suspend fun coordenadas(busca: String): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://nominatim.openstreetmap.org/search".toHttpUrl().newBuilder()
                .addQueryParameter("q", busca).addQueryParameter("format", "json").addQueryParameter("limit", "1")
                .addQueryParameter("accept-language", "pt-BR").build()
            http.newCall(Request.Builder().url(url).header("User-Agent", AGENTE).build()).execute().use { r ->
                if (!r.isSuccessful) return@use null
                val o = org.json.JSONArray(r.body?.string().orEmpty()).optJSONObject(0) ?: return@use null
                val lat = o.optString("lat").toDoubleOrNull() ?: return@use null
                val lon = o.optString("lon").toDoubleOrNull() ?: return@use null
                lat to lon
            }
        }.getOrNull()
    }

    fun consultaOverpass(lat: Double, lon: Double, raio: Int): String {
        val perto = "(around:$raio,$lat,$lon)"
        return "[out:json][timeout:25];(" +
            "nwr[\"shop\"][\"name\"]$perto;" +
            "nwr[\"amenity\"~\"^(pharmacy|fast_food|restaurant|cafe|ice_cream)$\"][\"name\"]$perto;" +
            ");out center tags 400;"
    }

    /** Lojas de verdade em volta do ponto. Abre o raio se achar pouca coisa. */
    suspend fun lojasPerto(lat: Double, lon: Double, raio: Int = 1500): List<LojaDoMapa> = withContext(Dispatchers.IO) {
        var r = raio
        var achadas = emptyList<LojaDoMapa>()
        repeat(2) {
            val corpo = runCatching {
                val form = FormBody.Builder().add("data", consultaOverpass(lat, lon, r)).build()
                http.newCall(
                    Request.Builder().url("https://overpass-api.de/api/interpreter").header("User-Agent", AGENTE).post(form).build(),
                ).execute().use { if (it.isSuccessful) it.body?.string() else null }
            }.getOrNull()
            achadas = corpo?.let { lerOverpass(it) }.orEmpty()
            if (achadas.size >= 8) return@withContext achadas
            r *= 3
        }
        achadas
    }

    // ───────────── Fotos ─────────────

    private val META_IMAGEM = listOf(
        Regex("""<meta[^>]+(?:property|name)\s*=\s*["'](?:og:image(?::secure_url)?|twitter:image)["'][^>]*content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]*(?:property|name)\s*=\s*["'](?:og:image(?::secure_url)?|twitter:image)["']""", RegexOption.IGNORE_CASE),
    )

    /** A foto que a própria página diz ser a dela (og:image / twitter:image). */
    fun imagemDaPagina(html: String, base: String): String? {
        val achada = META_IMAGEM.firstNotNullOfOrNull { it.find(html)?.groupValues?.get(1) }?.trim()?.replace("&amp;", "&") ?: return null
        val url = when {
            achada.startsWith("https://") -> achada
            achada.startsWith("http://") -> "https://" + achada.removePrefix("http://")
            achada.startsWith("//") -> "https:$achada"
            achada.startsWith("/") -> runCatching { base.toHttpUrl().resolve(achada)?.toString() }.getOrNull()
            else -> null
        }
        return url?.takeIf { it.length < 600 }
    }

    /** Abre a página do produto e pega a foto dela. Nulo se a página não abrir em poucos segundos. */
    suspend fun fotoDoLink(link: String): String? = withContext(Dispatchers.IO) {
        if (!link.startsWith("http")) return@withContext null
        withTimeoutOrNull(9_000) {
            runCatching {
                http.newCall(
                    Request.Builder().url(link)
                        .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36")
                        .header("Accept-Language", "pt-BR,pt;q=0.9")
                        .build(),
                ).execute().use { r ->
                    if (!r.isSuccessful) return@use null
                    // A meta da foto fica no <head>: basta o começo da página.
                    val html = r.body?.source()?.let { s -> s.request(400_000); s.buffer.clone().readUtf8() }.orEmpty()
                    imagemDaPagina(html, r.request.url.toString())
                }
            }.getOrNull()
        }
    }

    /** URL de página/foto aceitável (https de verdade, sem espaços, tamanho razoável). */
    fun urlBoa(u: String): String {
        val s = u.trim()
        if (s.length !in 12..600 || s.any { it.isWhitespace() }) return ""
        return when {
            s.startsWith("https://") -> s
            s.startsWith("http://") -> "https://" + s.removePrefix("http://")
            else -> ""
        }
    }
}
