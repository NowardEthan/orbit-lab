package com.ethan.orbitlab.data.roleplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LojasReaisTest {

    private val overpass = """
        {"elements":[
          {"type":"node","tags":{"shop":"bakery","name":"Padaria Holandesa","addr:street":"Rua Bispo Dom José","addr:housenumber":"2180","addr:suburb":"Batel"}},
          {"type":"way","tags":{"shop":"clothes","name":"Renner","brand":"Renner","website":"https://www.lojasrenner.com.br"}},
          {"type":"node","tags":{"shop":"car_repair","name":"Oficina do Zé"}},
          {"type":"node","tags":{"amenity":"pharmacy","name":"Drogasil"}},
          {"type":"node","tags":{"shop":"bakery","name":"padaria holandesa"}},
          {"type":"node","tags":{"shop":"books"}}
        ]}
    """.trimIndent()

    @Test
    fun `le lojas do mapa sem repetir e sem tipo desconhecido`() {
        val l = LojasReais.lerOverpass(overpass)
        assertEquals(listOf("Padaria Holandesa", "Renner", "Drogasil"), l.map { it.nome })
        assertEquals("Rua Bispo Dom José, 2180 · Batel", l[0].endereco)
        assertEquals("Padaria", l[0].tipo)
        assertEquals("https://www.lojasrenner.com.br", l[1].site)
        assertEquals("Farmácia", l[2].tipo)
    }

    @Test
    fun `json quebrado vira lista vazia`() {
        assertTrue(LojasReais.lerOverpass("<html>erro</html>").isEmpty())
    }

    @Test
    fun `variadas pega um de cada tipo antes de repetir e pula as que ja tem`() {
        val l = LojasReais.lerOverpass(overpass) + LojasReais.lerOverpass(
            """{"elements":[{"tags":{"shop":"bakery","name":"Pão Quente"}},{"tags":{"shop":"bakery","name":"Pão de Ló"}}]}""",
        )
        val v = LojasReais.variadas(l, 3, 7, jaTem = listOf("renner"))
        assertEquals(3, v.size)
        assertTrue(v.none { it.nome == "Renner" })
        assertEquals(2, v.map { it.tipo }.distinct().size)
        assertEquals(v, LojasReais.variadas(l, 3, 7, jaTem = listOf("renner")))
    }

    @Test
    fun `foto da pagina vem do og image`() {
        val html = """<head><meta property="og:title" content="x"><meta property="og:image" content="https://http2.mlstatic.com/D_NQ_NP_123-O.jpg?a=1&amp;b=2"></head>"""
        assertEquals("https://http2.mlstatic.com/D_NQ_NP_123-O.jpg?a=1&b=2", LojasReais.imagemDaPagina(html, "https://produto.mercadolivre.com.br/MLB-1"))
        val invertida = """<meta content="/img/foto.png" name="twitter:image">"""
        assertEquals("https://loja.com.br/img/foto.png", LojasReais.imagemDaPagina(invertida, "https://loja.com.br/p/1"))
        assertNull(LojasReais.imagemDaPagina("<head></head>", "https://loja.com.br"))
    }

    @Test
    fun `url boa so aceita https de verdade`() {
        assertEquals("https://a.com.br/x", LojasReais.urlBoa(" http://a.com.br/x "))
        assertEquals("", LojasReais.urlBoa("www.a.com.br/x"))
        assertEquals("", LojasReais.urlBoa("https://a.com/ x"))
    }
}
