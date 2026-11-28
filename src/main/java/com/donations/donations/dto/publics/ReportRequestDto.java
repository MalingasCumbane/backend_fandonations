package com.donations.donations.dto.publics;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.UUID;

@Data
public class ReportRequestDto {

    @NotNull(message = "O criador denunciado é obrigatório.")
    private UUID creatorId;

    @NotBlank(message = "O motivo da denúncia é obrigatório.")
    @Size(min = 3, max = 140, message = "O motivo deve ter entre 3 e 140 caracteres.")
    private String reason;

    @Size(max = 1500, message = "Os detalhes não podem exceder 1500 caracteres.")
    private String details;

    @Email(message = "O email informado é inválido.")
    @Size(max = 180)
    private String reporterEmail;

    // Campo armadilha Anti-Bot (Honeypot - Item 12)
    private String website;
}
