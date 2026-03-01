package com.systemdesigndaily.repository;

import com.systemdesigndaily.entity.ValidationReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ValidationReportRepository extends JpaRepository<ValidationReport, UUID> {

    List<ValidationReport> findByArticleId(UUID articleId);

    Optional<ValidationReport> findTopByArticleIdOrderByGeneratedAtDesc(UUID articleId);
}
