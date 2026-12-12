package com.promptforge.repository;

import com.promptforge.entity.Model;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ModelRepository extends JpaRepository<Model, UUID> {
    Optional<Model> findByModelName(String modelName);
    List<Model> findByEnabledTrueOrderByDisplayName();
}
