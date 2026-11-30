package com.donations.donations;

import com.donations.donations.model.*;
import com.donations.donations.model.enums.DonationStatus;
import com.donations.donations.model.enums.PaymentMethod;
import com.donations.donations.model.enums.PayoutStatus;
import com.donations.donations.model.enums.TransactionCategory;
import com.donations.donations.model.enums.TransactionType;
import com.donations.donations.repository.*;
import com.donations.donations.service.admin.ReviewPayoutUseCase;
import com.donations.donations.service.creator.GetCreatorStatsUseCase;
import com.donations.donations.service.creator.RequestPayoutUseCase;
import com.donations.donations.service.impl.AsyncPaymentProcessor;
import com.donations.donations.service.realtime.RealtimeEventPublisher;
import com.donations.donations.service.wallet.WalletService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FinancialAndSecurityAuditTests {

    @Mock private DonationRepository donationRepository;
    @Mock private PayoutRepository payoutRepository;
    @Mock private PlatformSettingsRepository settingsRepository;
    @Mock private CreatorRepository creatorRepository;
    @Mock private UserRepository userRepository;
    @Mock private RealtimeEventPublisher realtimeEventPublisher;
    @Mock private EmailRepository emailRepository;
    @Mock private WalletService walletService;
    @Mock private NotificationRepository notificationRepository;
    @Mock private SpringDataAuditLogRepository auditLogRepository;
    @Mock private PaymentGatewayRepository paymentGatewayRepository;
    @Mock private CampaignRepository campaignRepository;

    @Test
    void creatorStatsExcludesCancelledAndFailedPayoutsAndCountsAnonymousSupporters() {
        UUID creatorId = UUID.randomUUID();
        PlatformSettings settings = new PlatformSettings();
        settings.setPlatformFeePercentage(new BigDecimal("10.00"));
        when(settingsRepository.getSettings()).thenReturn(Optional.of(settings));

        Donation d1 = Donation.builder()
                .creatorId(creatorId)
                .amount(new BigDecimal("1000.00"))
                .feeAmount(BigDecimal.ZERO)
                .netAmount(new BigDecimal("1000.00"))
                .status(DonationStatus.SUCCESS)
                .supporterName("Ana")
                .anonymous(false)
                .createdAt(LocalDateTime.now())
                .build();
        Donation d2 = Donation.builder()
                .creatorId(creatorId)
                .amount(new BigDecimal("500.00"))
                .feeAmount(BigDecimal.ZERO)
                .netAmount(new BigDecimal("500.00"))
                .status(DonationStatus.SUCCESS)
                .supporterName("Anónimo")
                .anonymous(true)
                .createdAt(LocalDateTime.now())
                .build();
        Donation d3 = Donation.builder()
                .creatorId(creatorId)
                .amount(new BigDecimal("500.00"))
                .feeAmount(BigDecimal.ZERO)
                .netAmount(new BigDecimal("500.00"))
                .status(DonationStatus.SUCCESS)
                .supporterName("Anónimo")
                .anonymous(true)
                .createdAt(LocalDateTime.now())
                .build();
        when(donationRepository.findByCreatorId(creatorId)).thenReturn(List.of(d1, d2, d3));

        Payout paid = Payout.builder()
                .id(UUID.randomUUID())
                .creatorId(creatorId)
                .amount(new BigDecimal("500.00"))
                .feeAmount(new BigDecimal("50.00"))
                .status(PayoutStatus.PAID)
                .build();
        Payout cancelled = Payout.builder()
                .id(UUID.randomUUID())
                .creatorId(creatorId)
                .amount(new BigDecimal("400.00"))
                .feeAmount(new BigDecimal("40.00"))
                .status(PayoutStatus.CANCELLED)
                .build();
        Payout failed = Payout.builder()
                .id(UUID.randomUUID())
                .creatorId(creatorId)
                .amount(new BigDecimal("300.00"))
                .feeAmount(new BigDecimal("30.00"))
                .status(PayoutStatus.FAILED)
                .build();
        when(payoutRepository.findByCreatorId(creatorId)).thenReturn(List.of(paid, cancelled, failed));

        GetCreatorStatsUseCase useCase = new GetCreatorStatsUseCase(donationRepository, payoutRepository, settingsRepository);
        Map<String, Object> result = useCase.execute(creatorId);
        @SuppressWarnings("unchecked")
        Map<String, Object> stats = (Map<String, Object>) result.get("stats");

        // Total net = 2000; only PAID (500 + 50 = 550) should be deducted -> available = 1450.00
        assertEquals(new BigDecimal("1450.00"), stats.get("available"));
        assertEquals(3L, stats.get("supporterCount"));
    }

    @Test
    void requestPayoutUsesPessimisticLockAndPersistsFeeAmount() {
        UUID creatorId = UUID.randomUUID();
        Creator creator = Creator.builder()
                .id(creatorId)
                .fullName("Criador Teste")
                .email("c@txopa.co.mz")
                .mpesaPhone("841234567")
                .status(CreatorStatus.VERIFIED)
                .build();
        when(creatorRepository.findByIdForUpdate(creatorId)).thenReturn(Optional.of(creator));

        PlatformSettings settings = new PlatformSettings();
        settings.setPayoutsEnabled(true);
        settings.setMinPayoutAmount(new BigDecimal("100.00"));
        settings.setPlatformFeePercentage(new BigDecimal("10.00"));
        when(settingsRepository.getSettings()).thenReturn(Optional.of(settings));

        Donation d1 = Donation.builder()
                .creatorId(creatorId)
                .netAmount(new BigDecimal("1000.00"))
                .status(DonationStatus.SUCCESS)
                .build();
        when(donationRepository.findByCreatorId(creatorId)).thenReturn(List.of(d1));

        Payout existingPending = Payout.builder()
                .amount(new BigDecimal("500.00"))
                .feeAmount(new BigDecimal("50.00"))
                .status(PayoutStatus.PENDING)
                .build();
        when(payoutRepository.findByCreatorId(creatorId)).thenReturn(List.of(existingPending));
        when(payoutRepository.save(any(Payout.class))).thenAnswer(inv -> {
            Payout p = inv.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });

        RequestPayoutUseCase useCase = new RequestPayoutUseCase(
                payoutRepository, creatorRepository, userRepository, settingsRepository,
                donationRepository, realtimeEventPublisher, emailRepository, walletService
        );

        // Available after existing pending (500 + 50) = 450. Requesting 450 + 45 fee = 495 > 450 -> must fail!
        assertThrows(IllegalArgumentException.class, () ->
                useCase.execute(creatorId, new BigDecimal("450.00"), PaymentMethod.MPESA, "841234567"));

        // Requesting 400 + 40 fee = 440 <= 450 -> must succeed and store feeAmount=40.00
        Payout created = useCase.execute(creatorId, new BigDecimal("400.00"), PaymentMethod.MPESA, "841234567");
        assertEquals(new BigDecimal("40.00"), created.getFeeAmount());
        verify(creatorRepository, atLeastOnce()).findByIdForUpdate(creatorId);
    }

    @Test
    void reviewPayoutPreventsDoubleRefundAndLogsAudit() {
        UUID payoutId = UUID.randomUUID();
        UUID creatorId = UUID.randomUUID();
        Payout pending = Payout.builder()
                .id(payoutId)
                .creatorId(creatorId)
                .amount(new BigDecimal("200.00"))
                .feeAmount(new BigDecimal("20.00"))
                .method(PaymentMethod.MPESA)
                .status(PayoutStatus.PENDING)
                .build();

        when(payoutRepository.findByIdForUpdate(payoutId)).thenReturn(Optional.of(pending));
        when(payoutRepository.save(any(Payout.class))).thenAnswer(inv -> inv.getArgument(0));
        when(creatorRepository.findById(creatorId)).thenReturn(Optional.empty());

        ReviewPayoutUseCase useCase = new ReviewPayoutUseCase(
                payoutRepository, notificationRepository, creatorRepository, userRepository,
                realtimeEventPublisher, emailRepository, walletService, settingsRepository, auditLogRepository
        );

        Payout cancelled = useCase.execute(payoutId, PayoutStatus.CANCELLED, "Dados incorretos", null);
        assertEquals(PayoutStatus.CANCELLED, cancelled.getStatus());
        verify(walletService).recordTransaction(eq(creatorId), eq(TransactionType.CREDIT), eq(TransactionCategory.PAYOUT_REFUND), eq(new BigDecimal("200.00")), any(), any(), any(), any());
        verify(walletService).recordTransaction(eq(creatorId), eq(TransactionType.CREDIT), eq(TransactionCategory.PLATFORM_FEE_REFUND), eq(new BigDecimal("20.00")), any(), any(), any(), any());
        verify(auditLogRepository).save(any(AuditLog.class));

        // Second attempt on already CANCELLED payout must fail with IllegalStateException (HTTP 409)
        assertThrows(IllegalStateException.class, () ->
                useCase.execute(payoutId, PayoutStatus.CANCELLED, "Duplicado", null));
    }

    @Test
    void asyncPaymentProcessorSkipsAlreadySuccessfulDonation() {
        Donation alreadyPaid = Donation.builder()
                .id(UUID.randomUUID())
                .reference("TX-123")
                .amount(new BigDecimal("100.00"))
                .status(DonationStatus.SUCCESS)
                .build();

        AsyncPaymentProcessor processor = new AsyncPaymentProcessor(
                paymentGatewayRepository, donationRepository, campaignRepository,
                notificationRepository, creatorRepository, emailRepository,
                realtimeEventPublisher, null, walletService
        );

        processor.processPayment(alreadyPaid, "841234567");
        verifyNoInteractions(paymentGatewayRepository);
        verifyNoInteractions(walletService);
        verifyNoInteractions(campaignRepository);
    }

    @Test
    void pdfReceiptGeneratorProducesValidTxopaBrandedPdf() {
        byte[] pdf = com.donations.donations.util.PdfReceiptGenerator.generateReceipt(
                "apoiante@txopa.co.mz",
                "Binex The Tropa",
                "500.00",
                "TX-2026-001",
                "MPESA"
        );
        assertNotNull(pdf);
        assertTrue(pdf.length > 1000);
        String content = new String(pdf, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertTrue(content.startsWith("%PDF-1.4"));
        assertTrue(content.contains("Txopa"));
        assertTrue(content.contains("WinAnsiEncoding"));
        assertTrue(content.trim().endsWith("%%EOF"));
    }
}
