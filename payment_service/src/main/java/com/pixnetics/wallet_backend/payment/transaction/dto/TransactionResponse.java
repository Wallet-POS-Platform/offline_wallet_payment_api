package com.pixnetics.wallet_backend.payment.transaction.dto;

import com.pixnetics.wallet_backend.common.enums.TransactionStatus;
import com.pixnetics.wallet_backend.common.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "Result of a wallet top-up or withdrawal")
public record TransactionResponse(

        @Schema(description = "Unique identifier of the transaction")
        UUID transactionId,

        @Schema(description = "Transaction type", example = "TOPUP")
        TransactionType type,

        @Schema(description = "Transaction status", example = "SUCCESS")
        TransactionStatus status,

        @Schema(description = "Transaction amount", example = "50.00")
        BigDecimal amount,

        @Schema(description = "Wallet currency", example = "EUR")
        String currency,

        @Schema(description = "Specific Message to describe the status")
        String message
) {}