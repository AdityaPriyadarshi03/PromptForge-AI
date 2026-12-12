package com.promptforge.repository;

import com.promptforge.entity.EvaluationRun;
import com.promptforge.entity.EvaluationScore;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface EvaluationScoreRepository extends JpaRepository<EvaluationScore, UUID> {
    List<EvaluationScore> findByRun(EvaluationRun run);

    @Query("select s.metric, avg(s.score) from EvaluationScore s where s.run.id = :runId group by s.metric")
    List<Object[]> averageByMetric(@Param("runId") UUID runId);

    @Query("select s.createdAt, avg(s.score) from EvaluationScore s " +
           "where s.metric = :metric group by s.createdAt order by s.createdAt")
    List<Object[]> trendByMetric(@Param("metric") String metric);
}
