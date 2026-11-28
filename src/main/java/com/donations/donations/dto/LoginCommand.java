package com.donations.donations.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class LoginCommand {

    @NotBlank(message = "O email é obrigatório.")
    @Email(message = "Formato de email inválido.")
    @Size(max = 180)
    private String email;

    @NotBlank(message = "A palavra-passe é obrigatória.")
    @Size(min = 1, max = 128)
    private String password;
}
