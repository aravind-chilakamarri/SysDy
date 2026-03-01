package com.systemdesigndaily.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "learning_packs", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"article_id", "version"})
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LearningPack {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "article_id", nullable = false)
    private Article article;

    @Column(name = "pack_json", nullable = false, columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String packJson;

    @Column(length = 100)
    private String model;

    @Column(name = "generated_at", nullable = false)
    @Builder.Default
    private LocalDateTime generatedAt = LocalDateTime.now();

    @Column(nullable = false)
    @Builder.Default
    private Integer version = 1;
}
