package com.promptforge.repository;

import com.promptforge.entity.Document;
import com.promptforge.entity.DocumentChunk;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, UUID> {
    List<DocumentChunk> findByDocumentOrderByChunkIndex(Document document);
    long countByDocument(Document document);
}
