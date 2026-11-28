package com.donations.donations.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * DTO de registo de utilizador (Item 8, 12, 14).
 * Nota: O campo 'role' foi removido intencionalmente para impedir Mass Assignment / escalação de privilégio.
 */
@Data
public class SignupCommand {

    @Size(min = 2, max = 120, message = "O nome deve ter entre 2 e 120 caracteres.")
    private String name;

    @Size(min = 2, max = 120, message = "O nome completo deve ter entre 2 e 120 caracteres.")
    private String fullName;

    @NotBlank(message = "O email é obrigatório.")
    @Email(message = "Formato de email inválido.")
    @Size(max = 180)
    private String email;

    @NotBlank(message = "A palavra-passe é obrigatória.")
    @Size(min = 6, max = 128, message = "A palavra-passe deve ter entre 6 e 128 caracteres.")
    private String password;

    // Campo armadilha Anti-Bot (Honeypot - Item 12): deve permanecer vazio
    private String website;

    public String getName() {
        if (name != null && !name.isBlank()) return name.trim();
        if (fullName != null && !fullName.isBlank()) return fullName.trim();
        return null;
    }
}
