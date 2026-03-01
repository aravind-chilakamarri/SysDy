package com.systemdesigndaily.repository;

import com.systemdesigndaily.entity.TermMention;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface TermMentionRepository extends JpaRepository<TermMention, UUID> {

    List<TermMention> findByArticleId(UUID articleId);
}
