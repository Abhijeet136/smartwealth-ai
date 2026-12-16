package com.smartwealth.ai.service;

import com.smartwealth.ai.config.AIConfig;
import org.apache.tika.Tika;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;

@Service
public class DocumentService {

    private static final Logger logger = LoggerFactory.getLogger(DocumentService.class);

    private final VectorStore vectorStore;
    private final Tika tika;

    public DocumentService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
        this.tika = new Tika();
    }

    public void ingestDocument(MultipartFile file) throws IOException {
        String filename = file.getOriginalFilename();
        if (filename == null) {
            filename = "unknown_document";
        }
        logger.info("Starting ingestion for file: {}", filename);

        // 1. Extract text using Tika (works for PDF, DOCX, TXT, MD, etc.)
        String content;
        try {
            content = tika.parseToString(file.getInputStream());
        } catch (Exception e) {
            logger.error("Failed to parse file content using Apache Tika", e);
            throw new IOException("Failed to parse file: " + filename, e);
        }

        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("Document is empty or text could not be extracted.");
        }

        logger.info("Extracted {} characters from {}", content.length(), filename);

        // 2. Create base Document with metadata
        Document rawDocument = new Document(content, Map.of(
                "source", filename,
                "timestamp", System.currentTimeMillis()
        ));

        // 3. Split the document into chunks using CustomParagraphTextSplitter (max 1000 chars, 150 chars overlap)
        com.smartwealth.ai.splitter.CustomParagraphTextSplitter splitter = 
                new com.smartwealth.ai.splitter.CustomParagraphTextSplitter(1000, 150);
        List<Document> chunks = splitter.apply(List.of(rawDocument));
        logger.info("Split document into {} chunks", chunks.size());

        // 4. Generate embeddings and save to Vector Store
        vectorStore.accept(chunks);
        logger.info("Successfully added chunks to vector store.");

        // 5. Persist the Vector Store to disk if it's a SimpleVectorStore
        if (vectorStore instanceof SimpleVectorStore) {
            try {
                ((SimpleVectorStore) vectorStore).save(new File(AIConfig.VECTOR_STORE_FILE));
                logger.info("Saved vector store state to file: {}", AIConfig.VECTOR_STORE_FILE);
            } catch (Exception e) {
                logger.error("Failed to persist vector store to disk", e);
            }
        }
    }
}
