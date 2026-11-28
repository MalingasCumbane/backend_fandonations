package com.donations.donations.dto.publics;

import com.donations.donations.model.enums.PaymentMethod;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class DonationRequestDto {

    @NotNull(message = "O criador é obrigatório.")
    private UUID creatorId;

    private UUID campaignId;

    @NotNull(message = "O valor da doação é obrigatório.")
    @DecimalMin(value = "1.00", message = "O valor mínimo de doação é 1 MT.")
    @DecimalMax(value = "500000.00", message = "O valor máximo por doação é 500.000 MT.")
    private BigDecimal amount;

    @NotNull(message = "O método de pagamento é obrigatório.")
    private PaymentMethod method;

    @NotBlank(message = "O número de telemóvel é obrigatório.")
    @Pattern(regexp = "^(\\+?258)?(84|85|86|87)\\d{7}$", message = "Número de telemóvel M-Pesa/e-Mola inválido.")
    private String phone;

    @Size(max = 500, message = "A mensagem não pode exceder 500 caracteres.")
    private String message;

    private boolean anonymous;

    @Size(max = 120, message = "O nome do apoiador não pode exceder 120 caracteres.")
    private String supporterName;

    @Email(message = "O email do apoiador é inválido.")
    @Size(max = 180)
    private String supporterEmail;

    // Campo armadilha Anti-Bot (Honeypot - Item 12): deve permanecer vazio
    private String website;
}
