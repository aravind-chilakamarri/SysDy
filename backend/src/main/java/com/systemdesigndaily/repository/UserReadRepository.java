package com.systemdesigndaily.repository;

import com.systemdesigndaily.entity.UserRead;
import com.systemdesigndaily.entity.UserReadId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserReadRepository extends JpaRepository<UserRead, UserReadId> {

    List<UserRead> findByUserId(UUID userId);

    Optional<UserRead> findByUserIdAndArticleId(UUID userId, UUID articleId);

    boolean existsByUserIdAndArticleId(UUID userId, UUID articleId);
}
