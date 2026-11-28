package com.donations.donations.service;

import com.donations.donations.repository.CreatorRepository;
import com.donations.donations.repository.CountryRepository;
import com.donations.donations.repository.CategoryRepository;
import com.donations.donations.model.Creator;
import com.donations.donations.model.Country;
import com.donations.donations.model.Category;
import com.donations.donations.model.CreatorStatus;
import com.donations.donations.dto.creator.CreatorProfileRequestDto;
import com.donations.donations.service.storage.FileStoragePort;
import com.donations.donations.service.storage.StorageFileHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SaveCreatorProfileUseCase {

    private final CreatorRepository creatorRepository;
    private final CountryRepository countryRepository;
    private final CategoryRepository categoryRepository;
    private final FileStoragePort fileStoragePort;

    @Transactional
    public Creator execute(UUID userId, CreatorProfileRequestDto input) {
        if (input.getFullName() != null) {
            input.setFullName(com.donations.donations.security.InputSanitizer.sanitizeText(input.getFullName(), 120));
        }
        if (input.getBio() != null) {
            input.setBio(com.donations.donations.security.InputSanitizer.sanitizeText(input.getBio(), 1000));
        }
        if (input.getCity() != null) {
            input.setCity(com.donations.donations.security.InputSanitizer.sanitizeText(input.getCity(), 100));
        }
        if (input.getUsername() != null && !input.getUsername().isBlank()) {
            String cleanUser = input.getUsername().trim().toLowerCase().replaceAll("[^a-z0-9._-]", "");
            if (cleanUser.length() < 3 || cleanUser.length() > 40) {
                throw new IllegalArgumentException("O username deve ter entre 3 e 40 caracteres válidos.");
            }
            input.setUsername(cleanUser);
        }
        if (input.getFacebookUrl() != null) input.setFacebookUrl(com.donations.donations.security.InputSanitizer.sanitizeUrl(input.getFacebookUrl()));
        if (input.getTwitterUrl() != null) input.setTwitterUrl(com.donations.donations.security.InputSanitizer.sanitizeUrl(input.getTwitterUrl()));
        if (input.getInstagramUrl() != null) input.setInstagramUrl(com.donations.donations.security.InputSanitizer.sanitizeUrl(input.getInstagramUrl()));
        if (input.getYoutubeUrl() != null) input.setYoutubeUrl(com.donations.donations.security.InputSanitizer.sanitizeUrl(input.getYoutubeUrl()));
        if (input.getTiktokUrl() != null) input.setTiktokUrl(com.donations.donations.security.InputSanitizer.sanitizeUrl(input.getTiktokUrl()));

        Optional<Creator> existingOpt = creatorRepository.findByUserId(userId);

        // If updating username, check uniqueness
        if (input.getUsername() != null && !input.getUsername().isBlank()) {
            Optional<Creator> byUsername = creatorRepository.findByUsername(input.getUsername());
            if (byUsername.isPresent() && !byUsername.get().getUserId().equals(userId)) {
                throw new IllegalArgumentException("Username already taken");
            }
        }

        Country country = null;
        if (input.getCountry() != null && !input.getCountry().isBlank()) {
            try {
                country = countryRepository.findById(UUID.fromString(input.getCountry())).orElse(null);
            } catch (IllegalArgumentException e) {
                country = countryRepository.findByName(input.getCountry()).orElse(null);
            }
        }

        Category category = null;
        if (input.getCategory() != null && !input.getCategory().isBlank()) {
            try {
                category = categoryRepository.findById(UUID.fromString(input.getCategory())).orElse(null);
            } catch (IllegalArgumentException e) {
                category = categoryRepository.findByName(input.getCategory()).orElse(null);
            }
        }

        Creator creatorToSave;

        if (existingOpt.isPresent()) {
            Creator existing = existingOpt.get();

            String processedAvatar = processAvatar(existing.getId(), input.getAvatarUrl(), existing.getAvatarUrl());

            if (existing.getStatus() == CreatorStatus.VERIFIED) {
                // Modelo Meta/Instagram: Dados de Apresentação são livres para edição
                if (input.getBio() != null) existing.setBio(input.getBio());
                if (category != null) existing.setCategory(category);
                if (input.getCity() != null) existing.setCity(input.getCity());
                existing.setAvatarUrl(processedAvatar);
                existing.setFacebookUrl(input.getFacebookUrl() != null ? input.getFacebookUrl() : existing.getFacebookUrl());
                existing.setTwitterUrl(input.getTwitterUrl() != null ? input.getTwitterUrl() : existing.getTwitterUrl());
                existing.setInstagramUrl(input.getInstagramUrl() != null ? input.getInstagramUrl() : existing.getInstagramUrl());
                existing.setYoutubeUrl(input.getYoutubeUrl() != null ? input.getYoutubeUrl() : existing.getYoutubeUrl());
                existing.setTiktokUrl(input.getTiktokUrl() != null ? input.getTiktokUrl() : existing.getTiktokUrl());
                existing.setAcceptsMarketing(input.getAcceptsMarketing() != null ? input.getAcceptsMarketing() : existing.isAcceptsMarketing());
                // Dados de Identidade (fullName, username, birthDate, country) são protegidos e não alterados diretamente aqui
                return creatorRepository.save(existing);
            }

            // Update fields
            existing.setFullName(input.getFullName() != null ? input.getFullName() : existing.getFullName());
            existing.setBirthDate(input.getBirthDate() != null ? input.getBirthDate() : existing.getBirthDate());
            existing.setUsername(input.getUsername() != null ? input.getUsername() : existing.getUsername());
            existing.setEmail(input.getEmail() != null ? input.getEmail() : existing.getEmail());

            existing.setCountry(country != null ? country : existing.getCountry());
            existing.setCity(input.getCity() != null ? input.getCity() : existing.getCity());
            existing.setCategory(category != null ? category : existing.getCategory());
            existing.setBio(input.getBio() != null ? input.getBio() : existing.getBio());
            existing.setAvatarUrl(processedAvatar);
            existing.setFacebookUrl(input.getFacebookUrl() != null ? input.getFacebookUrl() : existing.getFacebookUrl());
            existing.setTwitterUrl(input.getTwitterUrl() != null ? input.getTwitterUrl() : existing.getTwitterUrl());
            existing.setInstagramUrl(input.getInstagramUrl() != null ? input.getInstagramUrl() : existing.getInstagramUrl());
            existing.setYoutubeUrl(input.getYoutubeUrl() != null ? input.getYoutubeUrl() : existing.getYoutubeUrl());
            existing.setTiktokUrl(input.getTiktokUrl() != null ? input.getTiktokUrl() : existing.getTiktokUrl());
            existing.setAcceptsMarketing(input.getAcceptsMarketing() != null ? input.getAcceptsMarketing() : existing.isAcceptsMarketing());

            creatorToSave = existing;
        } else {
            UUID newCreatorId = UUID.randomUUID();
            String processedAvatar = processAvatar(newCreatorId, input.getAvatarUrl(), null);

            creatorToSave = Creator.builder()
                    .id(newCreatorId)
                    .userId(userId)
                    .fullName(input.getFullName())
                    .birthDate(input.getBirthDate())
                    .username(input.getUsername())
                    .email(input.getEmail())
                    .country(country)
                    .city(input.getCity())
                    .category(category)
                    .bio(input.getBio())
                    .avatarUrl(processedAvatar)
                    .facebookUrl(input.getFacebookUrl())
                    .twitterUrl(input.getTwitterUrl())
                    .instagramUrl(input.getInstagramUrl())
                    .youtubeUrl(input.getYoutubeUrl())
                    .tiktokUrl(input.getTiktokUrl())
                    .acceptsMarketing(input.getAcceptsMarketing() != null ? input.getAcceptsMarketing() : false)
                    .status(CreatorStatus.DRAFT)
                    .build();
        }

        return creatorRepository.save(creatorToSave);
    }

    private String processAvatar(UUID creatorId, String avatarInput, String currentAvatar) {
        if (avatarInput == null || avatarInput.isBlank()) {
            return currentAvatar;
        }
        if (StorageFileHelper.isDataUrlOrBase64(avatarInput)) {
            byte[] bytes = StorageFileHelper.extractBytes(avatarInput);
            String verifiedMime = StorageFileHelper.validateAndDetectMimeType(
                    bytes,
                    false,
                    StorageFileHelper.MAX_AVATAR_BYTES
            );
            String ext = StorageFileHelper.getExtensionFromMime(verifiedMime);
            String key = "avatars/" + creatorId + "/avatar_" + UUID.randomUUID() + "." + ext;
            fileStoragePort.upload(key, bytes, verifiedMime);
            return fileStoragePort.resolveUrl(key);
        }
        return avatarInput;
    }
}
