package org.bytefred.pocoview.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Reading and writing `?example=<name>&number=<k>` in the page address. */
class ExampleUrlTest {
    @Test
    fun parse() {
        assertEquals(ExampleUrlRequest("otypes05", "3", mapOf("example" to "otypes05", "number" to "3")), parseExampleQuery("?example=otypes05&number=3"))
        assertEquals(ExampleUrlRequest("a-b", null, mapOf("x" to "1", "example" to "a-b")), parseExampleQuery("?x=1&example=a-b"))
        assertEquals("x", parseExampleQuery("number=x&example=a-b")?.member)
        assertEquals("16", parseExampleQuery("?example=horton&n=16&n=3")?.params?.get("n"))
        // decoded like URLSearchParams
        assertEquals("a b/ä", parseExampleQuery("?example=a+b%2F%C3%A4")?.name)
        assertNull(parseExampleQuery(""))
        assertNull(parseExampleQuery("?"))
        assertNull(parseExampleQuery("?example="))
        assertNull(parseExampleQuery("?examples=a&number=2"))
    }

    @Test
    fun format() {
        assertEquals("?example=n13-c1-x", withExampleQuery("", ExampleUrl("n13-c1-x", null)))
        assertEquals("?example=otypes05&number=3", withExampleQuery("?example=old&number=7", ExampleUrl("otypes05", 3)))
        // other parameters stay, in their order; a single set drops number
        assertEquals("?lang=de&x&example=a", withExampleQuery("?lang=de&number=4&x&example=b", ExampleUrl("a", null)))
        assertEquals("?lang=de", withExampleQuery("?example=a&lang=de&number=2", null))
        assertEquals("", withExampleQuery("?example=a&number=2", null))
        assertEquals("", withExampleQuery("", null))
        // a family: its parameter; switching to a set drops it
        assertEquals("?x=1&example=horton&n=9", withExampleQuery("?x=1&example=convex&n=4", ExampleUrl("horton", params = listOf("n" to "9"))))
        assertEquals("?example=a", withExampleQuery("?example=horton&n=9", ExampleUrl("a")))
        assertEquals("?example=a%20b%2F%C3%A4", withExampleQuery("", ExampleUrl("a b/ä", null)))
    }

    @Test
    fun roundTrip() {
        val q = withExampleQuery("?k=v", ExampleUrl("projective-classes-n7", 11))
        assertEquals("11", parseExampleQuery(q)?.member)
        assertEquals("projective-classes-n7", parseExampleQuery(q)?.name)
    }
}
