package com.donations.donations.repository;

import com.donations.donations.model.Campaign;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Repository
public interface CampaignRepository extends JpaRepository<Campaign, UUID> {
    @Modifying
    @Query("""
            UPDATE Campaign c
            SET c.raisedAmount = COALESCE(c.raisedAmount, 0) + :amount,
                c.status = CASE
                    WHEN (COALESCE(c.raisedAmount, 0) + :amount) >= c.goalAmount
                    THEN com.donations.donations.model.enums.CampaignStatus.COMPLETED
                    ELSE c.status
                END
            WHERE c.id = :id
            """)
    int addRaisedAmountAtomic(@Param("id") UUID id, @Param("amount") BigDecimal amount);

    List<Campaign> findByCreatorId(UUID creatorId);
    List<Campaign> findByCreatorIdAndStatus(UUID creatorId, com.donations.donations.model.enums.CampaignStatus status);
    Page<Campaign> findByCreatorIdOrderByCreatedAtDesc(UUID creatorId, Pageable pageable);
}
