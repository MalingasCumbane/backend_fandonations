package com.donations.donations.config;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;

/**
 * Proteção Global contra Mass Assignment (Item 8).
 * Bloqueia o binding direto de campos sensíveis ou de controlo interno em qualquer Controller.
 */
@ControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class WebSecurityBinderAdvice {

    @InitBinder
    public void setDisallowedFields(WebDataBinder binder) {
        binder.setDisallowedFields(
                "id",
                "userId",
                "creatorId",
                "role",
                "active",
                "passwordHash",
                "balanceAfter",
                "raisedAmount",
                "feeAmount",
                "netAmount",
                "reviewedAt",
                "submittedAt",
                "rejectionReason",
                "createdAt",
                "updatedAt",
                "class.*",
                "Class.*",
                "*.class.*",
                "*.Class.*"
        );
    }
}
