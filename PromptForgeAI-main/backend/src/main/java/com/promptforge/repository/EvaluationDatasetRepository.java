package com.promptforge.repository;

import com.promptforge.entity.EvaluationDataset;
import com.promptforge.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface EvaluationDatasetRepository extends JpaRepository<EvaluationDataset, UUID> {
    Page<EvaluationDataset> findByOwner(User owner, Pageable pageable);
}
