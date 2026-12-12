package com.promptforge.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TextChunkerTest {

    @Test
    void chunksLongText() {
        String text = "word ".repeat(2000); // ~10k chars
        List<TextChunker.Chunk> chunks = TextChunker.chunk(text, 1000, 200);
        assertTrue(chunks.size() > 3);
        for (TextChunker.Chunk c : chunks) {
            assertFalse(c.content().isBlank());
            assertTrue(c.content().length() <= 1200);
        }
    }

    @Test
    void shortTextSingleChunk() {
        List<TextChunker.Chunk> chunks = TextChunker.chunk("hello world", 1000, 200);
        assertEquals(1, chunks.size());
        assertEquals("hello world", chunks.get(0).content());
    }

    @Test
    void blankTextNoChunks() {
        assertTrue(TextChunker.chunk("   ", 1000, 200).isEmpty());
        assertTrue(TextChunker.chunk(null, 1000, 200).isEmpty());
    }
}
