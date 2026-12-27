package com.swapkart.repository;

import com.swapkart.entity.Report;
import com.swapkart.enums.ReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportRepository extends JpaRepository<Report, Long> {

    long countByStatus(ReportStatus status);

    @Query("""
            SELECT r FROM Report r
            WHERE (:status IS NULL OR r.status = :status)
            ORDER BY r.createdAt DESC
            """)
    Page<Report> findByOptionalStatus(@Param("status") ReportStatus status, Pageable pageable);
}
