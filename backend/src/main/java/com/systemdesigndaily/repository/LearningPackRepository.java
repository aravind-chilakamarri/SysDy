package com.systemdesigndaily.repository;

import com.systemdesigndaily.entity.LearningPack;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LearningPackRepository extends JpaRepository<LearningPack, UUID> {

    List<LearningPack> findByArticleId(UUID articleId);

    Optional<LearningPack> findTopByArticleIdOrderByVersionDesc(UUID articleId);
}
