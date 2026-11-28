package com.donations.donations.dto.creator;

import com.donations.donations.model.enums.CampaignStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO estrito para criação/edição de campanhas (previne Mass Assignment em Campaign - Item 8 e Item 14).
 */
@Data
public class CampaignRequestDto {

    @Size(min = 3, max = 140, message = "O título da campanha deve ter entre 3 e 140 caracteres.")
    private String title;

    @Size(max = 2000, message = "A descrição da campanha não pode exceder 2000 caracteres.")
    private String description;

    @Size(max = 512, message = "O URL da imagem é demasiado longo.")
    private String imageUrl;

    @DecimalMin(value = "100.00", message = "A meta mínima da campanha é 100 MT.")
    @DecimalMax(value = "50000000.00", message = "A meta excede o limite permitido.")
    private BigDecimal goalAmount;

    private LocalDate startDate;
    private LocalDate endDate;
    private CampaignStatus status;
}
