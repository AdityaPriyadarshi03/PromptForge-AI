package com.promptforge.rag;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VectorStoreTest {

    @Test
    void cosineIdenticalVectors() {
        float[] a = {1f, 0f, 0f};
        float[] b = {1f, 0f, 0f};
        assertEquals(1.0, VectorStore.cosine(a, b), 0.0001);
    }

    @Test
    void cosineOrthogonal() {
        float[] a = {1f, 0f};
        float[] b = {0f, 1f};
        assertEquals(0.0, VectorStore.cosine(a, b), 0.0001);
    }

    @Test
    void cosineOpposite() {
        float[] a = {1f, 0f};
        float[] b = {-1f, 0f};
        assertEquals(-1.0, VectorStore.cosine(a, b), 0.0001);
    }

    @Test
    void cosineMismatchedLengths() {
        assertEquals(0.0, VectorStore.cosine(new float[]{1}, new float[]{1, 2}));
        assertEquals(0.0, VectorStore.cosine(null, new float[]{1}));
    }

    @Test
    void parseEmbeddingRoundTrip() {
        float[] vec = {0.1f, 0.2f, 0.3f};
        String json = "[0.1,0.2,0.3]";
        float[] parsed = VectorStore.parseEmbedding(json);
        assertNotNull(parsed);
        assertArrayEquals(vec, parsed, 0.001f);
        assertNull(VectorStore.parseEmbedding("not json"));
        assertNull(VectorStore.parseEmbedding(null));
    }

    @Test
    void vectorLiteralFormat() {
        assertEquals("[0.1,0.2]", VectorStore.toVectorLiteral(new float[]{0.1f, 0.2f}));
    }
}
