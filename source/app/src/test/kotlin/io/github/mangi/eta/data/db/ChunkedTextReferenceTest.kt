package io.github.mangi.eta.data.db

import org.junit.Assert.assertEquals
import org.junit.Test

class ChunkedTextReferenceTest {
    @Test
    fun plainTextLengthUsesUtf16Units() {
        assertEquals(1 to 3, ChunkedTextReference.parse("😀a"))
        assertEquals(3, ChunkedTextReference.charCount("😀a"))
    }

    @Test
    fun chunkReferenceParsesWithoutReadingChunks() {
        assertEquals(2 to 20_000, ChunkedTextReference.parse("@eta:chunks:v1:2:20000"))
        assertEquals(20_000, ChunkedTextReference.charCount("@eta:chunks:v1:2:20000"))
    }

    @Test
    fun malformedChunkReferencesAreRejected() {
        assertEquals(null, ChunkedTextReference.parse("@eta:chunks:v1:0:42"))
        assertEquals(null, ChunkedTextReference.parse("@eta:chunks:v1:2:not-a-number"))
        assertEquals(0, ChunkedTextReference.charCount("@eta:chunks:v1:bad"))
    }
}
