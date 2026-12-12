package com.promptforge.repository;

import com.promptforge.entity.Experiment;
import com.promptforge.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ExperimentRepository extends JpaRepository<Experiment, UUID> {
    Page<Experiment> findByOwner(User owner, Pageable pageable);
}
