package com.systemdesigndaily.repository;

import com.systemdesigndaily.entity.QuizAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, UUID> {

    List<QuizAttempt> findByUserIdAndQuizId(UUID userId, UUID quizId);

    List<QuizAttempt> findByUserId(UUID userId);
}
