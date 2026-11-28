package com.donations.donations.service.impl;

import com.donations.donations.model.Campaign;
import com.donations.donations.model.Creator;
import com.donations.donations.model.CreatorStatus;
import com.donations.donations.model.Donation;
import com.donations.donations.model.enums.CampaignStatus;
import com.donations.donations.model.enums.DonationStatus;
import com.donations.donations.model.enums.PaymentMethod;
import com.donations.donations.repository.CampaignRepository;
import com.donations.donations.repository.CreatorRepository;
import com.donations.donations.repository.DonationRepository;
import com.donations.donations.security.InputSanitizer;
import com.donations.donations.service.publics.ProcessDonationUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProcessDonationUseCaseImpl implements ProcessDonationUseCase {

    private final CreatorRepository creatorRepository;
    private final CampaignRepository campaignRepository;
    private final DonationRepository donationRepository;
    private final AsyncPaymentProcessor asyncPaymentProcessor;

    @Override
    public DonationResult process(DonationCommand command) {
        if (command.getCreatorId() == null) {
            throw new IllegalArgumentException("O criador é obrigatório.");
        }
        if (command.getAmount() == null || command.getAmount().compareTo(BigDecimal.ONE) < 0 || command.getAmount().compareTo(new BigDecimal("500000")) > 0) {
            throw new IllegalArgumentException("O valor da doação deve estar entre 1 MT e 500.000 MT.");
        }
        if (command.getMethod() == null) {
            throw new IllegalArgumentException("O método de pagamento é obrigatório.");
        }
        if (command.getPhone() == null || command.getPhone().isBlank()) {
            throw new IllegalArgumentException("O número de telemóvel é obrigatório.");
        }

        Creator creator = creatorRepository.findById(command.getCreatorId())
                .orElseThrow(() -> new IllegalArgumentException("Criador não encontrado."));

        if (creator.getStatus() != CreatorStatus.VERIFIED) {
            throw new IllegalArgumentException("O criador não está verificado para receber doações.");
        }

        if (command.getCampaignId() != null) {
            Campaign campaign = campaignRepository.findById(command.getCampaignId())
                    .orElseThrow(() -> new IllegalArgumentException("Campanha não encontrada."));
            if (campaign.getStatus() != CampaignStatus.ACTIVE) {
                throw new IllegalArgumentException("A campanha não está ativa.");
            }
            if (!campaign.getCreatorId().equals(creator.getId())) {
                throw new IllegalArgumentException("A campanha não pertence a este criador.");
            }
        }

        String normalizedPhone = command.getPhone().replaceAll("\\D", "").replaceFirst("^258", "");
        if (command.getMethod() == PaymentMethod.MPESA) {
            if (!normalizedPhone.matches("^(84|85)\\d{7}$")) {
                throw new IllegalArgumentException("Número M-Pesa inválido (deve começar por 84 ou 85 e ter 9 dígitos).");
            }
        } else if (command.getMethod() == PaymentMethod.EMOLA) {
            if (!normalizedPhone.matches("^(86|87)\\d{7}$")) {
                throw new IllegalArgumentException("Número e-Mola inválido (deve começar por 86 ou 87 e ter 9 dígitos).");
            }
        }

        String sanitizedMessage = InputSanitizer.sanitizeText(command.getMessage(), 500);
        String sanitizedSupporterName = InputSanitizer.sanitizeText(command.getSupporterName(), 120);
        String sanitizedSupporterEmail = command.getSupporterEmail() != null && !command.getSupporterEmail().isBlank()
                ? command.getSupporterEmail().trim().toLowerCase()
                : null;

        Donation donation = Donation.builder()
                .creatorId(creator.getId())
                .campaignId(command.getCampaignId())
                .amount(command.getAmount())
                .feeAmount(BigDecimal.ZERO)
                .netAmount(command.getAmount())
                .method(command.getMethod())
                .status(DonationStatus.PROCESSING)
                .anonymous(command.isAnonymous())
                .message(sanitizedMessage)
                .supporterName(sanitizedSupporterName)
                .supporterEmail(sanitizedSupporterEmail)
                .supporterPhone(normalizedPhone)
                .reference("APO" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase())
                .build();

        donation = donationRepository.save(donation);

        asyncPaymentProcessor.processPayment(donation, normalizedPhone);

        return DonationResult.builder()
                .reference(donation.getReference())
                .status(donation.getStatus().name())
                .amount(donation.getAmount())
                .method(donation.getMethod().name())
                .creatorUsername(creator.getUsername())
                .build();
    }
}
