package com.donations.donations.controller;

import com.donations.donations.dto.PageResponse;
import com.donations.donations.dto.creator.CampaignRequestDto;
import com.donations.donations.dto.creator.PayoutRequestDto;
import com.donations.donations.dto.creator.WalletTransactionResponseDto;
import com.donations.donations.model.Campaign;
import com.donations.donations.model.Donation;
import com.donations.donations.model.Payout;
import com.donations.donations.model.User;
import com.donations.donations.repository.CreatorRepository;
import com.donations.donations.repository.EmailRepository;
import com.donations.donations.repository.UserRepository;
import com.donations.donations.security.InputSanitizer;
import com.donations.donations.security.UserDetailsImpl;
import com.donations.donations.security.rls.RowLevelSecurityService;
import com.donations.donations.service.creator.*;
import com.donations.donations.service.security.SecurityOtpService;
import com.donations.donations.service.wallet.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CreatorApiController {

    private final CreatorRepository creatorRepository;
    private final RowLevelSecurityService rlsService;
    private final GetCreatorCampaignsUseCase getCreatorCampaignsUseCase;
    private final CreateCampaignUseCase createCampaignUseCase;
    private final UpdateCampaignUseCase updateCampaignUseCase;
    private final DeleteCampaignUseCase deleteCampaignUseCase;
    private final GetCreatorDonationsUseCase getCreatorDonationsUseCase;
    private final GetCreatorStatsUseCase getCreatorStatsUseCase;
    private final GetCreatorPayoutsUseCase getCreatorPayoutsUseCase;
    private final RequestPayoutUseCase requestPayoutUseCase;
    private final WalletService walletService;
    private final SecurityOtpService securityOtpService;
    private final EmailRepository emailRepository;
    private final UserRepository userRepository;

    private UUID getCreatorId(UUID userId) {
        rlsService.assertUserRowAccess(userId);
        return creatorRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("Criador não encontrado"))
                .getId();
    }

    @GetMapping("/campaigns/me")
    public ResponseEntity<PageResponse<Campaign>> getCampaigns(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserDetailsImpl userDetails
    ) {
        int safeSize = Math.min(Math.max(1, size), 50);
        return ResponseEntity.ok(getCreatorCampaignsUseCase.executePaged(getCreatorId(userDetails.getId()), Math.max(0, page), safeSize));
    }

    @PostMapping("/campaigns/me")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<Campaign> createCampaign(
            @Valid @RequestBody CampaignRequestDto dto,
            @AuthenticationPrincipal UserDetailsImpl userDetails
    ) {
        UUID creatorId = getCreatorId(userDetails.getId());
        // Previne Mass Assignment (Item 8): mapeia apenas os campos permitidos e inicia raisedAmount = 0
        Campaign campaign = Campaign.builder()
                .creatorId(creatorId)
                .title(InputSanitizer.sanitizeText(dto.getTitle(), 140))
                .description(InputSanitizer.sanitizeText(dto.getDescription(), 2000))
                .imageUrl(dto.getImageUrl() != null ? InputSanitizer.sanitizeUrl(dto.getImageUrl()) : null)
                .goalAmount(dto.getGoalAmount())
                .raisedAmount(BigDecimal.ZERO)
                .startDate(dto.getStartDate())
                .endDate(dto.getEndDate())
                .status(dto.getStatus())
                .build();
        return ResponseEntity.ok(createCampaignUseCase.execute(campaign));
    }

    @PutMapping("/campaigns/me/{id}")
    public ResponseEntity<Campaign> updateCampaign(
            @PathVariable UUID id,
            @Valid @RequestBody CampaignRequestDto dto,
            @AuthenticationPrincipal UserDetailsImpl userDetails
    ) {
        UUID creatorId = getCreatorId(userDetails.getId());
        Campaign updates = Campaign.builder()
                .title(dto.getTitle() != null ? InputSanitizer.sanitizeText(dto.getTitle(), 140) : null)
                .description(dto.getDescription() != null ? InputSanitizer.sanitizeText(dto.getDescription(), 2000) : null)
                .imageUrl(dto.getImageUrl() != null ? InputSanitizer.sanitizeUrl(dto.getImageUrl()) : null)
                .goalAmount(dto.getGoalAmount())
                .startDate(dto.getStartDate())
                .endDate(dto.getEndDate())
                .status(dto.getStatus())
                .build();
        return ResponseEntity.ok(updateCampaignUseCase.execute(id, updates, creatorId));
    }

    @DeleteMapping("/campaigns/me/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCampaign(@PathVariable UUID id, @AuthenticationPrincipal UserDetailsImpl userDetails) {
        deleteCampaignUseCase.execute(id, getCreatorId(userDetails.getId()));
    }

    @GetMapping("/donations/me")
    public ResponseEntity<PageResponse<Donation>> getDonations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserDetailsImpl userDetails
    ) {
        int safeSize = Math.min(Math.max(1, size), 50);
        PageResponse<Donation> rawPage = getCreatorDonationsUseCase.executePaged(getCreatorId(userDetails.getId()), Math.max(0, page), safeSize);

        // Trim / Redact respostas da API (Item 15 e Item 17):
        // Ocultar dados pessoais do apoiador caso a doação seja anónima e mascarar sempre o telemóvel privado do fã.
        List<Donation> trimmedContent = rawPage.getContent().stream()
                .map(d -> {
                    Donation copy = Donation.builder()
                            .id(d.getId())
                            .creatorId(d.getCreatorId())
                            .campaignId(d.getCampaignId())
                            .reference(d.getReference())
                            .supporterName(d.isAnonymous() ? "Apoiador Anónimo" : d.getSupporterName())
                            .supporterEmail(d.isAnonymous() ? null : d.getSupporterEmail())
                            .supporterPhone(d.isAnonymous() ? null : InputSanitizer.maskPhone(d.getSupporterPhone()))
                            .message(d.getMessage())
                            .anonymous(d.isAnonymous())
                            .amount(d.getAmount())
                            .feeAmount(d.getFeeAmount())
                            .netAmount(d.getNetAmount())
                            .method(d.getMethod())
                            .status(d.getStatus())
                            .failureReason(d.getFailureReason())
                            .build();
                    copy.setCreatedAt(d.getCreatedAt());
                    copy.setUpdatedAt(d.getUpdatedAt());
                    return copy;
                })
                .collect(Collectors.toList());

        return ResponseEntity.ok(PageResponse.<Donation>builder()
                .content(trimmedContent)
                .page(rawPage.getPage())
                .size(rawPage.getSize())
                .totalElements(rawPage.getTotalElements())
                .totalPages(rawPage.getTotalPages())
                .first(rawPage.isFirst())
                .last(rawPage.isLast())
                .build());
    }

    @GetMapping("/stats/me")
    public ResponseEntity<Map<String, Object>> getStats(@AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(getCreatorStatsUseCase.execute(getCreatorId(userDetails.getId())));
    }

    @GetMapping("/payouts/me")
    public ResponseEntity<PageResponse<Payout>> getPayouts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserDetailsImpl userDetails
    ) {
        int safeSize = Math.min(Math.max(1, size), 50);
        return ResponseEntity.ok(getCreatorPayoutsUseCase.executePaged(getCreatorId(userDetails.getId()), Math.max(0, page), safeSize));
    }

    @PostMapping("/payouts/me/send-otp")
    public ResponseEntity<?> sendPayoutOtp(
            @Valid @RequestBody PayoutRequestDto request,
            @AuthenticationPrincipal UserDetailsImpl userDetails
    ) {
        UUID creatorId = getCreatorId(userDetails.getId());
        var validation = requestPayoutUseCase.validatePayoutRequest(creatorId, request.getAmount(), request.getMethod(), request.getPhone());

        String targetInfo = "method=" + request.getMethod().name() + ";phone=" + validation.digits() + ";amount=" + request.getAmount();
        String otp = securityOtpService.generateAndSaveOtp(userDetails.getId(), "PAYOUT_REQUEST", targetInfo);

        User user = userRepository.findById(userDetails.getId())
                .orElseThrow(() -> new IllegalArgumentException("Utilizador não encontrado."));

        String amountFormatted = String.format("%,.2f", request.getAmount());
        emailRepository.sendPayoutOtpEmail(user.getEmail(), otp, amountFormatted, request.getMethod().name(), validation.digits());

        return ResponseEntity.ok(Map.of(
                "message", "Código de autorização enviado para o seu email.",
                "expiresInMinutes", 10
        ));
    }

    @PostMapping("/payouts/me")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<Payout> requestPayout(
            @Valid @RequestBody PayoutRequestDto request,
            @AuthenticationPrincipal UserDetailsImpl userDetails
    ) {
        UUID creatorId = getCreatorId(userDetails.getId());
        if (request.getOtp() == null || request.getOtp().isBlank()) {
            throw new IllegalArgumentException("O código OTP é obrigatório para confirmar o levantamento.");
        }
        securityOtpService.verifyAndConsumeOtp(userDetails.getId(), "PAYOUT_REQUEST", request.getOtp());

        Payout saved = requestPayoutUseCase.execute(creatorId, request.getAmount(), request.getMethod(), request.getPhone());
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping("/wallet/transactions/me")
    public ResponseEntity<PageResponse<WalletTransactionResponseDto>> getMyWalletTransactions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String period,
            @AuthenticationPrincipal UserDetailsImpl userDetails
    ) {
        UUID creatorId = getCreatorId(userDetails.getId());
        int safeSize = Math.min(Math.max(1, size), 50);
        return ResponseEntity.ok(walletService.getTransactionsForCreatorPaged(creatorId, Math.max(0, page), safeSize, type, category, search, period));
    }
}
