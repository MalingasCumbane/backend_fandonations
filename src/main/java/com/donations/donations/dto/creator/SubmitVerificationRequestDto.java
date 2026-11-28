package com.donations.donations.dto.creator;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * DTO estrito para submissão de verificação KYC (previne Mass Assignment em VerificationRequest - Item 8 e Item 14).
 */
@Data
public class SubmitVerificationRequestDto {

    @NotBlank(message = "O tipo de documento é obrigatório.")
    @Size(max = 60, message = "Tipo de documento inválido.")
    private String documentType;

    @NotBlank(message = "O número do documento é obrigatório.")
    @Size(min = 4, max = 64, message = "O número do documento deve ter entre 4 e 64 caracteres.")
    private String documentNumber;

    @NotBlank(message = "O nome completo é obrigatório.")
    @Size(min = 2, max = 150, message = "O nome completo deve ter entre 2 e 150 caracteres.")
    private String fullName;

    @NotBlank(message = "O ficheiro do documento é obrigatório.")
    private String documentFile;

    @Size(max = 64)
    private String documentFileType;

    private String selfieImage;

    @Size(max = 1000, message = "A nota não pode exceder 1000 caracteres.")
    private String note;
}
