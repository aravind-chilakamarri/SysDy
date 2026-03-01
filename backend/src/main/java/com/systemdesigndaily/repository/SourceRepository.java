package com.systemdesigndaily.repository;

import com.systemdesigndaily.entity.Source;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SourceRepository extends JpaRepository<Source, UUID> {

    List<Source> findByIsEnabledTrue();

    Optional<Source> findByName(String name);
}
