package com.promptforge.repository;

import com.promptforge.entity.EvaluationCase;
import com.promptforge.entity.EvaluationDataset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EvaluationCaseRepository extends JpaRepository<EvaluationCase, UUID> {
    List<EvaluationCase> findByDataset(EvaluationDataset dataset);
    long countByDataset(EvaluationDataset dataset);
}
