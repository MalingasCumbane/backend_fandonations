package com.donations.donations.controller;

import com.donations.donations.security.rls.RowLevelSecurityService;
import com.donations.donations.service.storage.FileStoragePort;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/public/media")
@RequiredArgsConstructor
public class MediaController {

    private final FileStoragePort fileStoragePort;
    private final RowLevelSecurityService rlsService;

    @GetMapping("/**")
    public ResponseEntity<?> getMedia(HttpServletRequest request) {
        String fullPath = request.getRequestURI();
        String prefix = "/api/public/media/";
        int idx = fullPath.indexOf(prefix);
        if (idx == -1) {
            return ResponseEntity.notFound().build();
        }
        String key = fullPath.substring(idx + prefix.length());
        if (key.isBlank() || key.contains("..") || key.contains("\\")) {
            return ResponseEntity.badRequest().build();
        }

        // Proteção contra vazamento de documentos de verificação KYC (Item 4, 7, 15, 16)
        boolean isPrivateVerificationDoc = key.startsWith("verifications/");
        if (isPrivateVerificationDoc) {
            if (rlsService.getCurrentPrincipal().isEmpty()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            if (!rlsService.isAdmin()) {
                // Extrair creatorId de "verifications/<creatorId>/..."
                String[] parts = key.split("/");
                if (parts.length < 3) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
                }
                try {
                    UUID targetCreatorId = UUID.fromString(parts[1]);
                    rlsService.assertCreatorRowAccess(targetCreatorId);
                } catch (IllegalArgumentException | AccessDeniedException ex) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
                }
            }
        }

        try {
            byte[] bytes = fileStoragePort.download(key);
            MediaType mediaType = determineMediaType(key);

            String cacheControl = isPrivateVerificationDoc
                    ? "private, no-store, no-cache, must-revalidate"
                    : "public, max-age=86400, must-revalidate";

            return ResponseEntity.ok()
                    .header(HttpHeaders.CACHE_CONTROL, cacheControl)
                    .header("X-Content-Type-Options", "nosniff")
                    .header("Content-Security-Policy", "default-src 'none'; img-src 'self'; style-src 'unsafe-inline'; sandbox")
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                    .contentType(mediaType)
                    .body(bytes);
        } catch (Exception e) {
            log.warn("Ficheiro de media não encontrado: {}", key);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    private MediaType determineMediaType(String key) {
        String lower = key.toLowerCase();
        if (lower.endsWith(".png")) return MediaType.IMAGE_PNG;
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return MediaType.IMAGE_JPEG;
        if (lower.endsWith(".webp")) return MediaType.parseMediaType("image/webp");
        if (lower.endsWith(".pdf")) return MediaType.APPLICATION_PDF;
        return MediaType.APPLICATION_OCTET_STREAM;
    }
}
