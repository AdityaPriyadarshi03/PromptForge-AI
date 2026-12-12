package com.promptforge.repository;

import com.promptforge.entity.Experiment;
import com.promptforge.entity.ExperimentResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ExperimentResultRepository extends JpaRepository<ExperimentResult, UUID> {
    List<ExperimentResult> findByExperimentOrderByCreatedAt(Experiment experiment);
}
