package com.swapkart.repository;

import com.swapkart.entity.ExchangeRequest;
import com.swapkart.enums.ExchangeStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ExchangeRequestRepository extends JpaRepository<ExchangeRequest, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM ExchangeRequest e WHERE e.id = :id")
    Optional<ExchangeRequest> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT e FROM ExchangeRequest e
            WHERE (e.requester.id = :userId OR e.receiver.id = :userId)
            AND (:status IS NULL OR e.status = :status)
            ORDER BY e.updatedAt DESC, e.createdAt DESC
            """)
    Page<ExchangeRequest> findByParticipant(
            @Param("userId") Long userId,
            @Param("status") ExchangeStatus status,
            Pageable pageable);

    @Query("""
            SELECT e FROM ExchangeRequest e
            WHERE e.requester.id = :userId
            ORDER BY e.updatedAt DESC, e.createdAt DESC
            """)
    List<ExchangeRequest> findSentByUser(@Param("userId") Long userId);

    @Query("""
            SELECT e FROM ExchangeRequest e
            WHERE e.receiver.id = :userId
            ORDER BY e.updatedAt DESC, e.createdAt DESC
            """)
    List<ExchangeRequest> findReceivedByUser(@Param("userId") Long userId);

    @Query("""
            SELECT e FROM ExchangeRequest e
            WHERE (:status IS NULL OR e.status = :status)
            AND (:q IS NULL OR :q = ''
                OR LOWER(e.referenceCode) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(e.requester.fullName) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(e.receiver.fullName) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY e.createdAt DESC
            """)
    Page<ExchangeRequest> adminSearch(
            @Param("q") String q,
            @Param("status") ExchangeStatus status,
            Pageable pageable);

    @Query("""
            SELECT DISTINCT e FROM ExchangeRequest e
            LEFT JOIN e.offeredItems oi
            LEFT JOIN e.requestedItems ri
            WHERE e.status IN :statuses
            AND (oi.product.id IN :productIds OR ri.product.id IN :productIds)
            AND (:excludeExchangeId IS NULL OR e.id <> :excludeExchangeId)
            """)
    List<ExchangeRequest> findConflictingExchanges(
            @Param("productIds") Collection<Long> productIds,
            @Param("statuses") Collection<ExchangeStatus> statuses,
            @Param("excludeExchangeId") Long excludeExchangeId);

    @Query("SELECT COUNT(e) FROM ExchangeRequest e WHERE (e.requester.id = :userId OR e.receiver.id = :userId) AND e.status IN :statuses")
    long countByParticipantAndStatusIn(@Param("userId") Long userId, @Param("statuses") Collection<ExchangeStatus> statuses);

    long countByStatus(ExchangeStatus status);

    long countByStatusIn(Collection<ExchangeStatus> statuses);

    @Query("SELECT e.status, COUNT(e) FROM ExchangeRequest e GROUP BY e.status")
    List<Object[]> countExchangesByStatus();
}
