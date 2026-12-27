package com.swapkart.service;

import com.swapkart.dto.PageResponse;
import com.swapkart.dto.report.ReportDtos;
import com.swapkart.entity.Report;
import com.swapkart.entity.User;
import com.swapkart.enums.ReportStatus;
import com.swapkart.enums.ReportTargetType;
import com.swapkart.exception.ResourceNotFoundException;
import com.swapkart.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final ReportRepository reportRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final ExchangeRequestRepository exchangeRepository;

    @Transactional
    public ReportDtos.ReportDto createReport(Long reporterId, ReportDtos.CreateReportRequest req) {
        User reporter = userRepository.findById(reporterId)
                .orElseThrow(() -> new ResourceNotFoundException("Reporter not found."));
        validateTargetExists(req.getTargetType(), req.getTargetId());

        Report report = Report.builder()
                .reporter(reporter)
                .targetType(req.getTargetType())
                .targetId(req.getTargetId())
                .reason(req.getReason().trim())
                .description(req.getDescription() != null ? req.getDescription().trim() : null)
                .status(ReportStatus.OPEN)
                .build();
        report = reportRepository.save(report);
        return toDto(report);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReportDtos.ReportDto> getReports(ReportStatus status, int page, int size) {
        Page<ReportDtos.ReportDto> result = reportRepository
                .findByOptionalStatus(status, PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size))))
                .map(this::toDto);
        return PageResponse.from(result);
    }

    @Transactional
    public ReportDtos.ReportDto resolveReport(Long reportId, Long adminId, ReportDtos.ResolveReportRequest req) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found."));
        User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found."));
        report.setStatus(req.getStatus());
        report.setAdminNotes(req.getAdminNotes() != null ? req.getAdminNotes().trim() : null);
        report.setResolvedBy(admin);
        if (req.getStatus() == ReportStatus.RESOLVED || req.getStatus() == ReportStatus.DISMISSED) {
            report.setResolvedAt(Instant.now());
        }
        return toDto(reportRepository.save(report));
    }

    private void validateTargetExists(ReportTargetType type, Long targetId) {
        boolean exists = switch (type) {
            case PRODUCT -> productRepository.existsById(targetId);
            case USER -> userRepository.existsById(targetId);
            case EXCHANGE -> exchangeRepository.existsById(targetId);
        };
        if (!exists) {
            throw new ResourceNotFoundException("Reported " + type.name().toLowerCase() + " not found.");
        }
    }

    private ReportDtos.ReportDto toDto(Report r) {
        String targetSummary = switch (r.getTargetType()) {
            case PRODUCT -> productRepository.findById(r.getTargetId()).map(p -> p.getName() + " (#" + p.getId() + ")").orElse("Product #" + r.getTargetId());
            case USER -> userRepository.findById(r.getTargetId()).map(u -> u.getFullName() + " (#" + u.getId() + ")").orElse("User #" + r.getTargetId());
            case EXCHANGE -> exchangeRepository.findById(r.getTargetId()).map(e -> e.getReferenceCode() + " (#" + e.getId() + ")").orElse("Exchange #" + r.getTargetId());
        };
        return ReportDtos.ReportDto.builder()
                .id(r.getId())
                .reporterId(r.getReporter().getId())
                .reporterName(r.getReporter().getFullName())
                .targetType(r.getTargetType())
                .targetId(r.getTargetId())
                .targetSummary(targetSummary)
                .reason(r.getReason())
                .description(r.getDescription())
                .status(r.getStatus())
                .adminNotes(r.getAdminNotes())
                .resolvedByName(r.getResolvedBy() != null ? r.getResolvedBy().getFullName() : null)
                .resolvedAt(r.getResolvedAt())
                .createdAt(r.getCreatedAt())
                .build();
    }
}
