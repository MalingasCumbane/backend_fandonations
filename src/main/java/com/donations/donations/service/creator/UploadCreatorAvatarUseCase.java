package com.donations.donations.service.creator;

import com.donations.donations.model.Creator;
import com.donations.donations.repository.CreatorRepository;
import com.donations.donations.service.storage.FileStoragePort;
import com.donations.donations.service.storage.StorageFileHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class UploadCreatorAvatarUseCase {

    private final CreatorRepository creatorRepository;
    private final FileStoragePort fileStoragePort;

    @Transactional
    public String execute(UUID userId, byte[] imageBytes, String contentType) {
        // Validação estrita por tamanho + Magic Bytes (Item 16)
        String verifiedMime = StorageFileHelper.validateAndDetectMimeType(
                imageBytes,
                false,
                StorageFileHelper.MAX_AVATAR_BYTES
        );

        Creator creator = creatorRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("Perfil de criador não encontrado"));

        String ext = StorageFileHelper.getExtensionFromMime(verifiedMime);
        String key = "avatars/" + creator.getId() + "/avatar_" + UUID.randomUUID() + "." + ext;

        // Upload to storage (Cloudflare R2 or Local fallback)
        fileStoragePort.upload(key, imageBytes, verifiedMime);

        // Resolve public URL (CDN, public bucket URL, or app media endpoint)
        String avatarUrl = fileStoragePort.resolveUrl(key);

        creator.setAvatarUrl(avatarUrl);
        creatorRepository.save(creator);

        log.info("Foto de perfil atualizada para o criador {}: {}", creator.getUsername(), avatarUrl);
        return avatarUrl;
    }
}
