package com.promptforge.repository;

import com.promptforge.entity.AgentExecution;
import com.promptforge.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AgentExecutionRepository extends JpaRepository<AgentExecution, UUID> {
    Page<AgentExecution> findByOwner(User owner, Pageable pageable);
    Page<AgentExecution> findByOwnerAndStatus(User owner, AgentExecution.Status status, Pageable pageable);

    @org.springframework.data.jpa.repository.Query("select a.status, count(a) from AgentExecution a group by a.status")
    java.util.List<Object[]> countByStatus();
}
