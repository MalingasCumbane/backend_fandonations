package com.donations.donations.repository;

import com.donations.donations.model.Creator;
import com.donations.donations.model.CreatorStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CreatorRepository extends JpaRepository<Creator, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Creator c WHERE c.id = :id")
    Optional<Creator> findByIdForUpdate(@Param("id") UUID id);

    Optional<Creator> findByUserId(UUID userId);
    Optional<Creator> findByUsername(String username);
    Page<Creator> findAllByOrderByCreatedAtDesc(Pageable pageable);

    /**
     * Query Parametrizada (Item 13) para pesquisa paginada de criadores verificados.
     */
    @Query("""
            SELECT c FROM Creator c
            LEFT JOIN c.category cat
            LEFT JOIN c.country cnt
            WHERE c.status = :status
              AND (:categoryPattern IS NULL OR LOWER(cat.name) LIKE :categoryPattern)
              AND (:queryPattern IS NULL
                   OR LOWER(c.fullName) LIKE :queryPattern
                   OR LOWER(c.username) LIKE :queryPattern
                   OR LOWER(c.bio) LIKE :queryPattern)
            ORDER BY c.createdAt DESC
            """)
    Page<Creator> searchVerifiedCreators(
            @Param("status") CreatorStatus status,
            @Param("categoryPattern") String categoryPattern,
            @Param("queryPattern") String queryPattern,
            Pageable pageable
    );
}
