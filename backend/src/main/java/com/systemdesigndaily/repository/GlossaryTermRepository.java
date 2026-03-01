package com.systemdesigndaily.repository;

import com.systemdesigndaily.entity.GlossaryTerm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GlossaryTermRepository extends JpaRepository<GlossaryTerm, UUID> {

    Optional<GlossaryTerm> findByTerm(String term);

    Optional<GlossaryTerm> findByTermIgnoreCase(String term);

    @Query(value = """
            SELECT * FROM glossary_terms
            WHERE LOWER(term) LIKE LOWER(CONCAT('%', :search, '%'))
               OR aliases_json::text ILIKE CONCAT('%', :search, '%')
            """, nativeQuery = true)
    List<GlossaryTerm> searchByTermOrAliases(@Param("search") String search);
}
