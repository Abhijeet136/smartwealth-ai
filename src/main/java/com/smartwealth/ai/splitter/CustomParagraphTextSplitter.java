package com.smartwealth.ai.splitter;

import org.springframework.ai.transformer.splitter.TextSplitter;
import java.util.ArrayList;
import java.util.List;

public class CustomParagraphTextSplitter extends TextSplitter {

    private final int maxChunkSize;
    private final int chunkOverlap;

    public CustomParagraphTextSplitter(int maxChunkSize, int chunkOverlap) {
        this.maxChunkSize = maxChunkSize;
        this.chunkOverlap = chunkOverlap;
    }

    @Override
    protected List<String> splitText(String text) {
        List<String> chunks = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) {
            return chunks;
        }

        // 1. Split text into paragraphs by double newlines
        String[] paragraphs = text.split("\n\n");
        StringBuilder currentChunk = new StringBuilder();

        for (String paragraph : paragraphs) {
            paragraph = paragraph.trim();
            if (paragraph.isEmpty()) continue;

            // If the paragraph itself exceeds the max chunk size, we split it by sentences
            if (paragraph.length() > maxChunkSize) {
                // If we have text in the current chunk, flush it first
                if (currentChunk.length() > 0) {
                    chunks.add(currentChunk.toString().trim());
                    currentChunk = new StringBuilder();
                }
                
                // Split the large paragraph into sentences
                List<String> sentences = splitIntoSentences(paragraph);
                for (String sentence : sentences) {
                    if (currentChunk.length() + sentence.length() + 1 > maxChunkSize) {
                        if (currentChunk.length() > 0) {
                            chunks.add(currentChunk.toString().trim());
                            
                            // Apply overlap (carry over the last chunkOverlap characters)
                            int overlapStart = Math.max(0, currentChunk.length() - chunkOverlap);
                            String overlapText = currentChunk.substring(overlapStart);
                            currentChunk = new StringBuilder(overlapText);
                        }
                    }
                    if (currentChunk.length() > 0) {
                        currentChunk.append(" ");
                    }
                    currentChunk.append(sentence);
                }
            } else {
                // Normal paragraph that fits in a chunk.
                // Check if adding this paragraph would exceed the max size
                if (currentChunk.length() + paragraph.length() + 2 > maxChunkSize) {
                    if (currentChunk.length() > 0) {
                        chunks.add(currentChunk.toString().trim());
                        
                        // Apply overlap
                        int overlapStart = Math.max(0, currentChunk.length() - chunkOverlap);
                        String overlapText = currentChunk.substring(overlapStart);
                        currentChunk = new StringBuilder(overlapText);
                    }
                }
                if (currentChunk.length() > 0) {
                    currentChunk.append("\n\n");
                }
                currentChunk.append(paragraph);
            }
        }

        // Flush any remaining text
        if (currentChunk.length() > 0) {
            chunks.add(currentChunk.toString().trim());
        }

        return chunks;
    }

    private List<String> splitIntoSentences(String text) {
        List<String> sentences = new ArrayList<>();
        // Split by periods, question marks, or exclamation marks followed by a space
        String[] split = text.split("(?<=[.!?])\\s+");
        for (String s : split) {
            s = s.trim();
            if (!s.isEmpty()) {
                sentences.add(s);
            }
        }
        return sentences;
    }
}
