package com.systemdesigndaily.repository;

import com.systemdesigndaily.entity.Flashcard;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface FlashcardRepository extends JpaRepository<Flashcard, UUID> {

    List<Flashcard> findByUserIdAndDueAtBefore(UUID userId, LocalDateTime date);

    List<Flashcard> findByUserIdAndArticleId(UUID userId, UUID articleId);

    List<Flashcard> findByUserId(UUID userId);
}
