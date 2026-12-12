package com.promptforge.rag;

import java.util.List;

/** Splits text into overlapping chunks of roughly chunkSize characters. */
public final class TextChunker {

    private TextChunker() {}

    public record Chunk(int index, String content) {}

    public static List<Chunk> chunk(String text, int chunkSize, int overlap) {
        if (text == null || text.isBlank()) return List.of();
        if (chunkSize <= 0) chunkSize = 1000;
        if (overlap < 0 || overlap >= chunkSize) overlap = chunkSize / 5;

        // Prefer splitting on paragraph/line boundaries near the target size.
        List<Chunk> chunks = new java.util.ArrayList<>();
        int start = 0;
        int idx = 0;
        while (start < text.length()) {
            int end = Math.min(start + chunkSize, text.length());
            if (end < text.length()) {
                int boundary = text.lastIndexOf("\n\n", end);
                if (boundary <= start) boundary = text.lastIndexOf('\n', end);
                if (boundary <= start) boundary = text.lastIndexOf(". ", end);
                if (boundary > start + chunkSize / 2) end = boundary;
            }
            String piece = text.substring(start, end).strip();
            if (!piece.isEmpty()) {
                chunks.add(new Chunk(idx++, piece));
            }
            if (end >= text.length()) break;
            start = Math.max(end - overlap, start + 1);
        }
        return chunks;
    }

    public static int estimateTokens(String text) {
        return text == null ? 0 : Math.max(1, text.length() / 4);
    }
}
