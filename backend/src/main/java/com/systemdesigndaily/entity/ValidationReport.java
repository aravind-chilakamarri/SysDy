package com.systemdesigndaily.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "validation_reports")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ValidationReport {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "article_id", nullable = false)
    private Article article;

    @Column(nullable = false, length = 50)
    @Builder.Default
    private String status = "PENDING";

    @Column(name = "score_faithfulness")
    private Double scoreFaithfulness;

    @Column(name = "score_coverage")
    private Double scoreCoverage;

    @Column(name = "score_clarity")
    private Double scoreClarity;

    @Column(name = "issues_json", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String issuesJson;

    @Column(name = "generated_at", nullable = false)
    @Builder.Default
    private LocalDateTime generatedAt = LocalDateTime.now();
}
