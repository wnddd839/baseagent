package com.baseagent.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "system_manifest")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemManifestEntity {

    @Id
    @Column(name = "id", length = 128, nullable = false)
    private String id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "keywords_json", columnDefinition = "TEXT")
    private String keywordsJson;

    @Column(name = "mode", nullable = false)
    private String mode;

    @Column(name = "endpoint", length = 1024)
    private String endpoint;

    @Column(name = "input_schema_json", columnDefinition = "TEXT")
    private String inputSchemaJson;

    @Column(name = "output_schema_json", columnDefinition = "TEXT")
    private String outputSchemaJson;

    @Column(name = "risk_level", nullable = false)
    private String riskLevel;

    @Column(name = "output_review_required", nullable = false)
    private boolean outputReviewRequired;

    @Column(name = "startup_command", columnDefinition = "TEXT")
    private String startupCommand;

    @Column(name = "shutdown_command", columnDefinition = "TEXT")
    private String shutdownCommand;

    @Column(name = "timeout_seconds")
    private Integer timeoutSeconds;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
