package com.donations.donations.controller;

import com.donations.donations.dto.PageResponse;
import com.donations.donations.dto.publics.*;
import com.donations.donations.model.*;
import com.donations.donations.model.enums.DonationStatus;
import com.donations.donations.model.enums.PaymentMethod;
import com.donations.donations.model.enums.ReportStatus;
import com.donations.donations.repository.*;
import com.donations.donations.security.InputSanitizer;
import com.donations.donations.service.publics.CreateReportUseCase;
import com.donations.donations.service.publics.ProcessDonationUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicDataController {

    private final CountryRepository countryRepository;
    private final CategoryRepository categoryRepository;
    private final CreatorRepository creatorJpaRepository;
    private final ProcessDonationUseCase processDonationUseCase;
    private final CreateReportUseCase createReportUseCase;
    private final CampaignRepository campaignRepository;
    private final PlatformSettingsRepository platformSettingsRepository;
    private final DonationRepository donationRepository;

    @GetMapping("/creators")
    public PageResponse<PublicCreator> getCreators(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);

        String queryPattern = (q != null && !q.isBlank())
                ? "%" + InputSanitizer.sanitizeText(q, 80).toLowerCase() + "%"
                : null;
        String catPattern = (category != null && !category.isBlank() && !category.equalsIgnoreCase("Todos"))
                ? "%" + InputSanitizer.sanitizeText(category, 60).toLowerCase() + "%"
                : null;

        Page<Creator> pageResult = creatorJpaRepository.searchVerifiedCreators(
                CreatorStatus.VERIFIED,
                catPattern,
                queryPattern,
                PageRequest.of(safePage, safeSize)
        );

        return PageResponse.of(pageResult, this::toPublicCreator);
    }

    @GetMapping("/creators/{username}")
    public PublicCreatorProfile getCreator(@PathVariable String username) {
        String cleanUsername = InputSanitizer.sanitizeText(username, 50);
        return creatorJpaRepository.findByUsername(cleanUsername)
                .map(c -> {
                    if (c.getStatus() != CreatorStatus.VERIFIED) {
                        throw new NoSuchElementException("Criador não encontrado.");
                    }

                    PublicCreator publicCreator = toPublicCreator(c);

                    List<Campaign> campaigns = campaignRepository.findByCreatorId(c.getId()).stream()
                            .filter(camp -> camp.getStatus() != null && camp.getStatus().name().equals("ACTIVE"))
                            .collect(Collectors.toList());

                    List<Donation> creatorDonations = donationRepository.findByCreatorId(c.getId());
                    long donationCount = creatorDonations.stream()
                            .filter(d -> d.getStatus() == DonationStatus.SUCCESS)
                            .count();
                    long supporterCount = creatorDonations.stream()
                            .filter(d -> d.getStatus() == DonationStatus.SUCCESS)
                            .map(d -> (d.getSupporterEmail() != null && !d.getSupporterEmail().isBlank())
                                    ? d.getSupporterEmail().trim().toLowerCase()
                                    : ((d.getSupporterName() != null && !d.getSupporterName().isBlank())
                                    ? d.getSupporterName().trim().toLowerCase()
                                    : d.getId().toString()))
                            .distinct()
                            .count();

                    return PublicCreatorProfile.builder()
                            .creator(publicCreator)
                            .campaigns(campaigns)
                            .stats(Map.of("supporterCount", (int) supporterCount, "donationCount", (int) donationCount))
                            .build();
                })
                .orElseThrow(() -> new NoSuchElementException("Criador não encontrado."));
    }

    private PublicCreator toPublicCreator(Creator c) {
        return PublicCreator.builder()
                .id(c.getId())
                .username(c.getUsername())
                .fullName(c.getFullName())
                .category(c.getCategory() != null ? c.getCategory().getName() : null)
                .bio(c.getBio())
                .country(c.getCountry() != null ? c.getCountry().getName() : null)
                .city(c.getCity())
                .avatarUrl(c.getAvatarUrl())
                .status(c.getStatus())
                .createdAt(c.getCreatedAt())
                .socials(PublicCreator.Socials.builder()
                        .facebook(c.getFacebookUrl())
                        .twitter(c.getTwitterUrl())
                        .instagram(c.getInstagramUrl())
                        .youtube(c.getYoutubeUrl())
                        .tiktok(c.getTiktokUrl())
                        .build())
                .build();
    }

    @GetMapping("/stats")
    public Map<String, Object> getStats() {
        long verifiedCreators = creatorJpaRepository.findAll().stream()
                .filter(c -> c.getStatus() == CreatorStatus.VERIFIED)
                .count();
        long totalCreators = creatorJpaRepository.count();

        List<Donation> allDonations = donationRepository.findAll();
        long confirmedDonations = allDonations.stream()
                .filter(d -> d.getStatus() == DonationStatus.SUCCESS)
                .count();

        long activeCampaigns = campaignRepository.findAll().stream()
                .filter(c -> c.getStatus() != null && c.getStatus().name().equals("ACTIVE"))
                .count();

        long uniqueSupporters = allDonations.stream()
                .filter(d -> d.getStatus() == DonationStatus.SUCCESS)
                .map(d -> (d.getSupporterEmail() != null && !d.getSupporterEmail().isBlank())
                        ? d.getSupporterEmail().trim().toLowerCase()
                        : ((d.getSupporterName() != null && !d.getSupporterName().isBlank())
                        ? d.getSupporterName().trim().toLowerCase()
                        : d.getId().toString()))
                .distinct()
                .count();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("creators", verifiedCreators > 0 ? verifiedCreators : totalCreators);
        stats.put("totalCreators", totalCreators);
        stats.put("verified", verifiedCreators);
        stats.put("donations", confirmedDonations);
        stats.put("campaigns", activeCampaigns);
        stats.put("activeCampaigns", activeCampaigns);
        stats.put("supporters", uniqueSupporters);

        return stats;
    }

    @GetMapping("/settings")
    public Map<String, Object> getSettings() {
        return platformSettingsRepository.getSettings()
                .map(s -> Map.<String, Object>of(
                        "platformFeePercentage", s.getPlatformFeePercentage() != null ? s.getPlatformFeePercentage() : 10,
                        "minPayoutAmount", s.getMinPayoutAmount() != null ? s.getMinPayoutAmount() : 500,
                        "registrationsOpen", s.isRegistrationsOpen(),
                        "payoutsEnabled", s.isPayoutsEnabled()
                ))
                .orElseGet(() -> Map.of(
                        "platformFeePercentage", 10,
                        "minPayoutAmount", 500,
                        "registrationsOpen", true,
                        "payoutsEnabled", true
                ));
    }

    @GetMapping("/countries")
    public List<Country> getCountries() {
        return countryRepository.findAll();
    }

    @GetMapping("/categories")
    public List<Category> getCategories() {
        return categoryRepository.findAll();
    }

    @PostMapping("/donations")
    @ResponseStatus(HttpStatus.CREATED)
    public PublicDonationStatus createDonation(@Valid @RequestBody DonationRequestDto request) {
        // Proteção Anti-Bot Honeypot (Item 12)
        if (request.getWebsite() != null && !request.getWebsite().isBlank()) {
            throw new IllegalArgumentException("Submissão inválida detetada.");
        }

        ProcessDonationUseCase.DonationCommand command = ProcessDonationUseCase.DonationCommand.builder()
                .creatorId(request.getCreatorId())
                .campaignId(request.getCampaignId())
                .amount(request.getAmount())
                .method(request.getMethod())
                .phone(request.getPhone())
                .message(request.getMessage())
                .anonymous(request.isAnonymous())
                .supporterName(request.getSupporterName())
                .supporterEmail(request.getSupporterEmail())
                .build();

        ProcessDonationUseCase.DonationResult result = processDonationUseCase.process(command);

        return PublicDonationStatus.builder()
                .reference(result.getReference())
                .status(DonationStatus.valueOf(result.getStatus()))
                .amount(result.getAmount())
                .method(PaymentMethod.valueOf(result.getMethod()))
                .failureReason(result.getFailureReason())
                .creatorUsername(result.getCreatorUsername())
                .build();
    }

    @GetMapping("/donations/{reference}")
    public PublicDonationStatus getDonation(@PathVariable String reference) {
        String cleanRef = InputSanitizer.sanitizeText(reference, 40);
        Donation donation = donationRepository.findByReference(cleanRef)
                .orElseThrow(() -> new NoSuchElementException("Doação não encontrada."));

        String creatorUsername = creatorJpaRepository.findById(donation.getCreatorId())
                .map(Creator::getUsername)
                .orElse(null);

        return PublicDonationStatus.builder()
                .reference(donation.getReference())
                .status(donation.getStatus())
                .amount(donation.getAmount())
                .method(donation.getMethod())
                .failureReason(donation.getFailureReason())
                .creatorUsername(creatorUsername)
                .build();
    }

    @GetMapping(value = "/donations/{reference}/pdf", produces = "application/pdf")
    public org.springframework.http.ResponseEntity<byte[]> downloadDonationPdf(@PathVariable String reference) {
        String cleanRef = InputSanitizer.sanitizeText(reference, 40).replaceAll("[^A-Za-z0-9_-]", "");
        Donation donation = donationRepository.findByReference(cleanRef)
                .orElseThrow(() -> new NoSuchElementException("Doação não encontrada."));

        String creatorName = creatorJpaRepository.findById(donation.getCreatorId())
                .map(Creator::getFullName)
                .orElse("Criador");

        byte[] pdfBytes = com.donations.donations.util.PdfReceiptGenerator.generateReceipt(
                donation.isAnonymous() ? "Apoiador Anónimo" : donation.getSupporterEmail(),
                creatorName,
                donation.getAmount() != null ? donation.getAmount().stripTrailingZeros().toPlainString() : "0",
                donation.getReference(),
                donation.getMethod() != null ? donation.getMethod().name() : "M-Pesa / e-Mola"
        );

        return org.springframework.http.ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"Recibo-" + cleanRef + ".pdf\"")
                .header(org.springframework.http.HttpHeaders.CONTENT_TYPE, "application/pdf")
                .body(pdfBytes);
    }

    @PostMapping("/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> createReport(@Valid @RequestBody ReportRequestDto request) {
        if (request.getWebsite() != null && !request.getWebsite().isBlank()) {
            throw new IllegalArgumentException("Submissão inválida detetada.");
        }
        Report report = Report.builder()
                .creatorId(request.getCreatorId())
                .reason(InputSanitizer.sanitizeText(request.getReason(), 140))
                .details(InputSanitizer.sanitizeText(request.getDetails(), 1500))
                .reporterEmail(request.getReporterEmail() != null ? request.getReporterEmail().trim().toLowerCase() : null)
                .status(ReportStatus.OPEN)
                .build();
        Report saved = createReportUseCase.execute(report);
        // Trim resposta (Item 17): não expor objeto interno completo na rota pública
        return Map.of(
                "id", saved.getId().toString(),
                "message", "Denúncia registada com sucesso. A nossa equipa de moderação irá analisar."
        );
    }
}
