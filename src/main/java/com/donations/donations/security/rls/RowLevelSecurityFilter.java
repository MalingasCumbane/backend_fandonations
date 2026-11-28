package com.donations.donations.security.rls;

import com.donations.donations.security.UserDetailsImpl;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Filtro que propaga o contexto de Row Level Security (RLS - Item 4) para variáveis
 * de sessão SQL (@app_user_id, @app_user_role) e limpa-as no final da requisição.
 */
@Component
@RequiredArgsConstructor
public class RowLevelSecurityFilter extends OncePerRequestFilter {

    private final RowLevelSecurityService rlsService;
    private final JdbcTemplate jdbcTemplate;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Optional<UserDetailsImpl> principalOpt = rlsService.getCurrentPrincipal();
        if (principalOpt.isPresent()) {
            UserDetailsImpl principal = principalOpt.get();
            String userId = principal.getId() != null ? principal.getId().toString() : null;
            String role = principal.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .findFirst()
                    .orElse("ROLE_CREATOR");
            try {
                jdbcTemplate.update("SET @app_user_id = ?, @app_user_role = ?", userId, role);
            } catch (Exception ignored) {
                // Ignora caso a conexão não esteja ativa em rotas que não usam BD
            }
        }
        try {
            filterChain.doFilter(request, response);
        } finally {
            if (principalOpt.isPresent()) {
                try {
                    jdbcTemplate.update("SET @app_user_id = NULL, @app_user_role = NULL");
                } catch (Exception ignored) {
                }
            }
        }
    }
}
