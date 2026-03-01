package com.systemdesigndaily.repository;

import com.systemdesigndaily.entity.ChatThread;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ChatThreadRepository extends JpaRepository<ChatThread, UUID> {

    List<ChatThread> findByUserIdAndArticleId(UUID userId, UUID articleId);

    List<ChatThread> findByUserId(UUID userId);
}
