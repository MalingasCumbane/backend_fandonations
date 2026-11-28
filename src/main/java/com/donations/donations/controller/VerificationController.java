package com.donations.donations.controller;

import com.donations.donations.dto.creator.SubmitVerificationRequestDto;
import com.donations.donations.model.VerificationRequest;
import com.donations.donations.repository.CreatorRepository;
import com.donations.donations.security.InputSanitizer;
import com.donations.donations.security.UserDetailsImpl;
import com.donations.donations.security.rls.RowLevelSecurityService;
import com.donations.donations.service.creator.CancelVerificationUseCase;
import com.donations.donations.service.creator.GetCreatorVerificationUseCase;
import com.donations.donations.service.creator.SubmitVerificationUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/verifications")
@RequiredArgsConstructor
public class VerificationController {

    private final SubmitVerificationUseCase submitVerificationUseCase;
    private final GetCreatorVerificationUseCase getCreatorVerificationUseCase;
    private final CancelVerificationUseCase cancelVerificationUseCase;
    private final CreatorRepository creatorRepository;
    private final RowLevelSecurityService rlsService;

    private UUID getCreatorId(UUID userId) {
        rlsService.assertUserRowAccess(userId);
        return creatorRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("Creator not found"))
                .getId();
    }

    @GetMapping("/me")
    public ResponseEntity<VerificationRequest> getMine(@AuthenticationPrincipal UserDetailsImpl userDetails) {
        return getCreatorVerificationUseCase.execute(getCreatorId(userDetails.getId()))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.noContent().build());
    }

    @PostMapping("/me")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<VerificationRequest> submit(
            @Valid @RequestBody SubmitVerificationRequestDto dto,
            @AuthenticationPrincipal UserDetailsImpl userDetails
    ) {
        // Previne Mass Assignment (Item 8) e sanitiza inputs (Item 14)
        VerificationRequest request = VerificationRequest.builder()
                .documentType(InputSanitizer.sanitizeText(dto.getDocumentType(), 60))
                .documentNumber(InputSanitizer.sanitizeText(dto.getDocumentNumber(), 64))
                .fullName(InputSanitizer.sanitizeText(dto.getFullName(), 150))
                .documentFile(dto.getDocumentFile())
                .documentFileType(InputSanitizer.sanitizeText(dto.getDocumentFileType(), 64))
                .selfieImage(dto.getSelfieImage())
                .note(InputSanitizer.sanitizeText(dto.getNote(), 1000))
                .build();
        return ResponseEntity.ok(submitVerificationUseCase.execute(getCreatorId(userDetails.getId()), request));
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@AuthenticationPrincipal UserDetailsImpl userDetails) {
        cancelVerificationUseCase.execute(getCreatorId(userDetails.getId()));
    }
}
