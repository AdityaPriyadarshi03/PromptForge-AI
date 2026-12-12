package com.promptforge.repository;

import com.promptforge.entity.UsageRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface UsageRecordRepository extends JpaRepository<UsageRecord, UUID> {
    Page<UsageRecord> findByUserOrderByCreatedAtDesc(com.promptforge.entity.User user, Pageable pageable);

    @Query("select count(u), coalesce(sum(u.totalTokens),0), coalesce(sum(u.costUsd),0), " +
           "coalesce(avg(u.latencyMs),0) from UsageRecord u where u.status='SUCCESS' and u.createdAt >= :since")
    List<Object[]> aggregateSince(@Param("since") Instant since);

    @Query("select u.model, count(u), coalesce(sum(u.costUsd),0) from UsageRecord u " +
           "where u.createdAt >= :since and u.model is not null group by u.model order by count(u) desc")
    List<Object[]> usageByModelSince(@Param("since") Instant since);

    @Query("select u.source, count(u) from UsageRecord u where u.createdAt >= :since group by u.source")
    List<Object[]> usageBySourceSince(@Param("since") Instant since);

    @Query("select u.createdAt, count(u), coalesce(sum(u.totalTokens),0), " +
           "coalesce(sum(u.costUsd),0) from UsageRecord u where u.createdAt >= :since " +
           "group by u.createdAt order by u.createdAt")
    List<Object[]> dailyUsageSince(@Param("since") Instant since);

    List<UsageRecord> findTop20ByStatusOrderByCreatedAtDesc(String status);

    long countByStatusAndCreatedAtAfter(String status, java.time.Instant since);
}
