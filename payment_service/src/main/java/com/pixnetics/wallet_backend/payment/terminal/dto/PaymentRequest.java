package com.pixnetics.wallet_backend.payment.terminal.dto;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.validation.constraints.*;

public record PaymentRequest(
        @NotBlank
        String receiptNumber,

        @NotNull
        Instant terminalTimestamp,

        @NotNull
        @DecimalMin("0.01")
        @Digits(integer = 8, fraction = 2)
        BigDecimal orderAmount,

        @NotNull
        @DecimalMin("0.00")
        @DecimalMax("100.00")
        @Digits(integer = 3, fraction = 2)
        BigDecimal vatRate,

        @NotNull
        byte[] qrBlob
) {}