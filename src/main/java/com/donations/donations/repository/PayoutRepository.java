package com.donations.donations.repository;

import com.donations.donations.model.Payout;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PayoutRepository extends JpaRepository<Payout, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payout p WHERE p.id = :id")
    Optional<Payout> findByIdForUpdate(@Param("id") UUID id);

    List<Payout> findByCreatorId(UUID creatorId);
    Page<Payout> findByCreatorIdOrderByCreatedAtDesc(UUID creatorId, Pageable pageable);
    Page<Payout> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
