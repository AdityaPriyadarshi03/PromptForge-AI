package com.promptforge.repository;

import com.promptforge.entity.GuardrailEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface GuardrailEventRepository extends JpaRepository<GuardrailEvent, UUID> {
    Page<GuardrailEvent> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
