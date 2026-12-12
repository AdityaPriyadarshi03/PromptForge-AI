package com.promptforge.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "models")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Model {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 50)
    @Builder.Default
    private String provider = "openai";

    @Column(name = "model_name", nullable = false, unique = true, length = 100)
    private String modelName;

    @Column(name = "display_name", nullable = false, length = 150)
    private String displayName;

    @Column(name = "input_cost_per_1m")
    private Double inputCostPer1m;

    @Column(name = "output_cost_per_1m")
    private Double outputCostPer1m;

    @Column(name = "max_output_tokens")
    private Integer maxOutputTokens;

    @Column(name = "supports_json", nullable = false)
    @Builder.Default
    private boolean supportsJson = false;

    @Column(nullable = false)
    @Builder.Default
    private boolean enabled = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }
}
