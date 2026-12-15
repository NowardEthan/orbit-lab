package com.ethan.orbitlab.data.roleplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class JsonToleranteTest {
    @Test fun inteiroComCercaDeCodigo() {
        val o = JsonTolerante.objeto("```json\n{\"resumo\": \"a\", \"fatos\": [\"x\"]}\n```")
        assertEquals("a", o!!.optString("resumo"))
    }

    @Test fun cortadoNoMeioDeUmTexto() {
        val o = JsonTolerante.objeto("{\"capitulo\": \"c\", \"fatos\": [\"um\", \"dois pela met")
        assertNotNull(o)
        assertEquals("c", o!!.optString("capitulo"))
        assertEquals("um", o.optJSONArray("fatos")!!.getString(0))
    }

    @Test fun cortadoNoMeioDeUmaChave() {
        val o = JsonTolerante.objeto("{\"capitulo\": \"c\", \"resumo\": \"r\", \"fat")
        assertEquals("r", o!!.optString("resumo"))
    }

    @Test fun semJson() {
        assertNull(JsonTolerante.objeto("desculpe, não consigo"))
    }
}
