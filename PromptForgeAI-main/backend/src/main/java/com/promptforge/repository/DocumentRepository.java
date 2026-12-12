package com.promptforge.repository;

import com.promptforge.entity.Document;
import com.promptforge.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface DocumentRepository extends JpaRepository<Document, UUID> {
    Page<Document> findByOwner(User owner, Pageable pageable);
}
