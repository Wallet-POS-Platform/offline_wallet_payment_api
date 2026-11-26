package com.pixnetics.wallet_backend.payment.terminal.dto;

import com.pixnetics.wallet_backend.common.enums.TransactionStatus;

import java.math.BigDecimal;
import java.util.UUID;

public record PaymentResponse(
        UUID transactionId,
        TransactionStatus status,
        String receiptNumber,
        BigDecimal orderAmount,
        BigDecimal vatAmount,
        String currency,
        String message
) {}