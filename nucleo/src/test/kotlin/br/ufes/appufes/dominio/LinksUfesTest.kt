package br.ufes.appufes.dominio

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class LinksUfesTest {
    @Test fun linksSaoHttpsDaUfesSemRepetir() {
        val urls = LinksUfes.todos.map { it.url }
        assertTrue(urls.toString(), urls.all { java.net.URI(it).let { u -> u.scheme == "https" && (u.host == "ufes.br" || u.host.endsWith(".ufes.br")) } })
        assertEquals(urls.size, urls.toSet().size)
    }
}
