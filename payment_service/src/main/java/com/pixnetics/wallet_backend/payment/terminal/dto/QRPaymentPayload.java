package com.pixnetics.wallet_backend.payment.terminal.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record QRPaymentPayload(
        UUID walletId,
        Instant qrTimestamp,
        BigDecimal maxAmount,
        String randToken
) {}
