package com.promptforge.repository;

import com.promptforge.entity.EvaluationRun;
import com.promptforge.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface EvaluationRunRepository extends JpaRepository<EvaluationRun, UUID> {
    Page<EvaluationRun> findByOwner(User owner, Pageable pageable);
}
