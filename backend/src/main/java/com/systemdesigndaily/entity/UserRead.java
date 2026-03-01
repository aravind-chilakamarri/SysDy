package com.systemdesigndaily.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "user_reads")
@IdClass(UserReadId.class)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserRead {

    @Id
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Id
    @Column(name = "article_id", nullable = false)
    private UUID articleId;

    @Column(nullable = false, length = 50)
    @Builder.Default
    private String status = "READ";

    @Column(name = "read_at", nullable = false)
    @Builder.Default
    private LocalDateTime readAt = LocalDateTime.now();
}
