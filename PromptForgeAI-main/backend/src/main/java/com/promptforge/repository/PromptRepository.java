package com.promptforge.repository;

import com.promptforge.entity.Prompt;
import com.promptforge.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PromptRepository extends JpaRepository<Prompt, UUID> {
    Page<Prompt> findByOwner(User owner, Pageable pageable);
    Page<Prompt> findByOwnerAndCategory(User owner, String category, Pageable pageable);
    Page<Prompt> findByNameContainingIgnoreCaseAndOwner(String name, User owner, Pageable pageable);
    long countByOwner(User owner);
}
