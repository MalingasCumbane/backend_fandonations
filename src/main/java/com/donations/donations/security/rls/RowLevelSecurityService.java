package com.donations.donations.security.rls;

import com.donations.donations.model.Creator;
import com.donations.donations.repository.CreatorRepository;
import com.donations.donations.security.UserDetailsImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Serviço de Row Level Security (RLS - Item 4 e Item 7).
 * Garante isolamento estrito ao nível da linha (tenant/owner isolation):
 * - Um Criador apenas pode ler ou modificar linhas cujo creator_id ou user_id lhe pertençam.
 * - Administradores autorizados podem aceder conforme a sua função (RBAC).
 */
@Component
@RequiredArgsConstructor
public class RowLevelSecurityService {

    private static final Set<String> ADMIN_AUTHORITIES = Set.of(
            "ROLE_SUPER_ADMIN",
            "ROLE_ADMIN",
            "ROLE_FINANCE",
            "ROLE_COMPLIANCE",
            "ROLE_SUPPORT"
    );

    private final CreatorRepository creatorRepository;

    public Optional<UserDetailsImpl> getCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof UserDetailsImpl principal) {
            return Optional.of(principal);
        }
        return Optional.empty();
    }

    public boolean isAdmin() {
        return getCurrentPrincipal()
                .map(p -> p.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .anyMatch(ADMIN_AUTHORITIES::contains))
                .orElse(false);
    }

    public UUID requireCurrentUserId() {
        return getCurrentPrincipal()
                .map(UserDetailsImpl::getId)
                .orElseThrow(() -> new AccessDeniedException("Autenticação obrigatória para aceder a este registo."));
    }

    public UUID requireCurrentCreatorId() {
        UUID userId = requireCurrentUserId();
        return creatorRepository.findByUserId(userId)
                .map(Creator::getId)
                .orElseThrow(() -> new AccessDeniedException("Perfil de criador não encontrado para o utilizador autenticado."));
    }

    public void assertUserRowAccess(UUID targetUserId) {
        if (targetUserId == null) {
            throw new AccessDeniedException("Identificador de utilizador inválido.");
        }
        if (isAdmin()) {
            return;
        }
        UUID currentUserId = requireCurrentUserId();
        if (!currentUserId.equals(targetUserId)) {
            throw new AccessDeniedException("Violação de Row-Level Security (RLS): acesso negado a registo de outro utilizador.");
        }
    }

    public void assertCreatorRowAccess(UUID targetCreatorId) {
        if (targetCreatorId == null) {
            throw new AccessDeniedException("Identificador de criador inválido.");
        }
        if (isAdmin()) {
            return;
        }
        UUID currentCreatorId = requireCurrentCreatorId();
        if (!currentCreatorId.equals(targetCreatorId)) {
            throw new AccessDeniedException("Violação de Row-Level Security (RLS): acesso negado a dados de outro criador.");
        }
    }
}
