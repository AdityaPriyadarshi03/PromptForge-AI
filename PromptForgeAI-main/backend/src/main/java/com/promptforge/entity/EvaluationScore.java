package com.promptforge.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "evaluation_scores")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EvaluationScore {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id", nullable = false)
    private EvaluationRun run;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "case_id")
    private EvaluationCase evalCase;

    @Column(nullable = false, length = 100)
    private String metric;

    @Column(nullable = false)
    private Double score;

    @Column(columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "is_ground_truth", nullable = false)
    @Builder.Default
    private boolean groundTruth = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }
}
