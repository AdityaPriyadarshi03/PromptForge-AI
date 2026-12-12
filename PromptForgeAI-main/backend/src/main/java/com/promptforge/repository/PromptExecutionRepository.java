package com.promptforge.repository;

import com.promptforge.entity.PromptExecution;
import com.promptforge.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface PromptExecutionRepository extends JpaRepository<PromptExecution, UUID>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<PromptExecution> {
    Page<PromptExecution> findByUser(User user, Pageable pageable);

    @Query("select coalesce(sum(e.promptTokens),0), coalesce(sum(e.completionTokens),0), count(e), " +
           "coalesce(avg(e.latencyMs),0) from PromptExecution e where e.createdAt >= :since")
    Object[] aggregateSince(@Param("since") Instant since);

    @Query("select e.model, count(e) from PromptExecution e where e.createdAt >= :since group by e.model")
    List<Object[]> countByModelSince(@Param("since") Instant since);

    @Query("select e.status, count(e) from PromptExecution e group by e.status")
    List<Object[]> countByStatus();
}
