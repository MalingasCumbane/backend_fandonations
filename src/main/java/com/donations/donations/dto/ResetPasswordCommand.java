package com.donations.donations.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResetPasswordCommand {

    @NotBlank(message = "O token de redefinição é obrigatório.")
    @Size(max = 256)
    private String token;

    @NotBlank(message = "A nova palavra-passe é obrigatória.")
    @Size(min = 6, max = 128, message = "A nova palavra-passe deve ter entre 6 e 128 caracteres.")
    private String newPassword;
}
