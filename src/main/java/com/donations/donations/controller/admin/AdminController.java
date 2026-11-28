package com.donations.donations.controller.admin;

import com.donations.donations.dto.PageResponse;
import com.donations.donations.dto.admin.*;
import com.donations.donations.dto.creator.WalletTransactionResponseDto;
import com.donations.donations.model.*;
import com.donations.donations.security.InputSanitizer;
import com.donations.donations.service.admin.*;
import com.donations.donations.service.wallet.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'FINANCE', 'COMPLIANCE', 'SUPPORT')")
public class AdminController {

    private final GetAdminStatsUseCase getAdminStatsUseCase;
    private final GetCreatorsUseCase getCreatorsUseCase;
    private final ReviewCreatorUseCase reviewCreatorUseCase;
    private final ApproveFullNameUseCase approveFullNameUseCase;
    private final RejectFullNameUseCase rejectFullNameUseCase;
    private final GetVerificationsUseCase getVerificationsUseCase;
    private final GetDonationsUseCase getDonationsUseCase;
    private final GetPayoutsUseCase getPayoutsUseCase;
    private final ReviewPayoutUseCase reviewPayoutUseCase;
    private final GetReportsUseCase getReportsUseCase;
    private final ReviewReportUseCase reviewReportUseCase;
    private final GetPlatformSettingsUseCase getPlatformSettingsUseCase;
    private final UpdatePlatformSettingsUseCase updatePlatformSettingsUseCase;
    private final WalletService walletService;

    private int safeSize(int size) {
        return Math.min(Math.max(1, size), 100);
    }

    @GetMapping("/stats")
    public ResponseEntity<AdminStatsResponseDto> getStats() {
        return ResponseEntity.ok(getAdminStatsUseCase.execute());
    }

    @GetMapping("/creators")
    public ResponseEntity<PageResponse<Map<String, Object>>> getCreators(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(getCreatorsUseCase.executePaged(Math.max(0, page), safeSize(size)));
    }

    @PostMapping("/creators/{id}/review")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPLIANCE')")
    public ResponseEntity<Creator> reviewCreator(@PathVariable UUID id, @Valid @RequestBody ReviewCreatorRequestDto dto) {
        String cleanNote = dto.getAdminNote() != null ? InputSanitizer.sanitizeText(dto.getAdminNote(), 1000) : null;
        return ResponseEntity.ok(reviewCreatorUseCase.execute(id, dto.getStatus(), cleanNote));
    }

    @PostMapping("/creators/{id}/approve-full-name")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPLIANCE')")
    public ResponseEntity<Creator> approveFullName(@PathVariable UUID id) {
        return ResponseEntity.ok(approveFullNameUseCase.execute(id));
    }

    @PostMapping("/creators/{id}/reject-full-name")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPLIANCE')")
    public ResponseEntity<Creator> rejectFullName(@PathVariable UUID id, @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? InputSanitizer.sanitizeText(body.get("reason"), 500) : null;
        return ResponseEntity.ok(rejectFullNameUseCase.execute(id, reason));
    }

    @GetMapping("/verifications")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPLIANCE', 'SUPPORT')")
    public ResponseEntity<PageResponse<VerificationRequest>> getVerifications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(getVerificationsUseCase.executePaged(Math.max(0, page), safeSize(size)));
    }

    @GetMapping("/donations")
    public ResponseEntity<PageResponse<Donation>> getDonations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(getDonationsUseCase.executePaged(Math.max(0, page), safeSize(size)));
    }

    @GetMapping("/payouts")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'FINANCE', 'SUPPORT')")
    public ResponseEntity<PageResponse<Payout>> getPayouts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(getPayoutsUseCase.executePaged(Math.max(0, page), safeSize(size)));
    }

    @PostMapping("/payouts/{id}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'FINANCE')")
    public ResponseEntity<Payout> reviewPayout(@PathVariable UUID id, @Valid @RequestBody ReviewPayoutRequestDto dto) {
        String cleanNote = dto.getAdminNote() != null ? InputSanitizer.sanitizeText(dto.getAdminNote(), 1000) : null;
        String cleanRef = dto.getTransactionReference() != null ? InputSanitizer.sanitizeText(dto.getTransactionReference(), 120) : null;
        return ResponseEntity.ok(reviewPayoutUseCase.execute(id, dto.getStatus(), cleanNote, cleanRef));
    }

    @GetMapping("/reports")
    public ResponseEntity<PageResponse<Report>> getReports(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(getReportsUseCase.executePaged(Math.max(0, page), safeSize(size)));
    }

    @PostMapping("/reports/{id}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPLIANCE', 'SUPPORT')")
    public ResponseEntity<Report> reviewReport(@PathVariable UUID id, @Valid @RequestBody ReviewReportRequestDto dto) {
        return ResponseEntity.ok(reviewReportUseCase.execute(id, dto.getStatus()));
    }

    @GetMapping("/settings")
    public ResponseEntity<PlatformSettings> getSettings() {
        return ResponseEntity.ok(getPlatformSettingsUseCase.execute());
    }

    @PutMapping("/settings")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<PlatformSettings> updateSettings(@Valid @RequestBody SettingsDto dto) {
        return ResponseEntity.ok(updatePlatformSettingsUseCase.execute(dto));
    }

    @GetMapping("/wallet/transactions")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'FINANCE')")
    public ResponseEntity<PageResponse<WalletTransactionResponseDto>> getWalletTransactions(
            @RequestParam(required = false) UUID creatorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String period
    ) {
        return ResponseEntity.ok(walletService.getAllTransactionsPaged(
                creatorId,
                Math.max(0, page),
                safeSize(size),
                type,
                category,
                search,
                period
        ));
    }
}
