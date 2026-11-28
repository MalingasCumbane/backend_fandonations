package com.donations.donations.dto.creator;

import com.donations.donations.model.enums.PaymentMethod;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayoutRequestDto {

    @NotNull(message = "O valor do levantamento é obrigatório.")
    @DecimalMin(value = "1.00", message = "O valor do levantamento deve ser positivo.")
    @DecimalMax(value = "1000000.00", message = "O valor excede o limite permitido por operação.")
    private BigDecimal amount;

    @NotNull(message = "O método de pagamento é obrigatório.")
    private PaymentMethod method;

    @Size(max = 20, message = "Número de telefone inválido.")
    private String phone;

    @Size(max = 10, message = "Código OTP inválido.")
    private String otp;
}
