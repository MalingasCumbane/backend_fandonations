package com.donations.donations.service;

import com.donations.donations.dto.SignupCommand;
import com.donations.donations.model.*;
import com.donations.donations.repository.*;
import com.donations.donations.security.InputSanitizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RegisterUserUseCase {

    private final UserRepository userRepository;
    private final VerificationTokenRepository tokenRepository;
    private final PasswordEncoderRepository passwordEncoder;
    private final EmailRepository emailRepository;
    private final CreatorRepository creatorRepository;
    private final PlatformSettingsRepository platformSettingsRepository;

    @Transactional
    public void execute(SignupCommand command) {
        // 1. Proteção Anti-Bot Honeypot (Item 12)
        if (command.getWebsite() != null && !command.getWebsite().isBlank()) {
            throw new IllegalArgumentException("Submissão inválida.");
        }

        // 2. Verificar se novos registos estão abertos nas definições da plataforma (Item 6, 7)
        boolean registrationsOpen = platformSettingsRepository.getSettings()
                .map(PlatformSettings::isRegistrationsOpen)
                .orElse(true);
        if (!registrationsOpen) {
            throw new IllegalStateException("O registo de novas contas está temporariamente desativado.");
        }

        String rawName = command.getName();
        if (rawName == null || rawName.isBlank()) {
            throw new IllegalArgumentException("O nome completo é obrigatório.");
        }
        String sanitizedName = InputSanitizer.sanitizeText(rawName, 120);
        String sanitizedEmail = command.getEmail() != null ? command.getEmail().trim().toLowerCase() : "";

        if (userRepository.findByEmail(sanitizedEmail).isPresent()) {
            throw new IllegalArgumentException("Este endereço de email já está registado.");
        }

        // 3. Bloquear Mass Assignment de Role (Item 8): todo registo público é estritamente CREATOR
        User user = User.builder()
                .email(sanitizedEmail)
                .passwordHash(passwordEncoder.encode(command.getPassword()))
                .role(UserRole.CREATOR)
                .active(false)
                .build();

        user = userRepository.save(user);

        String baseSlug = sanitizedName.toLowerCase().replaceAll("[^a-z0-9]", "");
        if (baseSlug.isBlank()) {
            baseSlug = "criador";
        }
        Creator emptyCreator = Creator.builder()
                .userId(user.getId())
                .fullName(sanitizedName)
                .email(user.getEmail())
                .username(baseSlug + "-" + UUID.randomUUID().toString().substring(0, 5))
                .status(CreatorStatus.DRAFT)
                .build();
        creatorRepository.save(emptyCreator);

        String tokenStr = UUID.randomUUID().toString();
        VerificationToken token = VerificationToken.builder()
                .token(tokenStr)
                .userId(user.getId())
                .expiryDate(LocalDateTime.now().plusHours(24))
                .build();

        tokenRepository.save(token);
        emailRepository.sendVerificationEmail(user.getEmail(), tokenStr);
    }
}
