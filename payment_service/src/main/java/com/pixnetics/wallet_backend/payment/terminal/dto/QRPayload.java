package com.pixnetics.wallet_backend.payment.terminal.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record QRPayload(
        String kid,
        String alg,
        byte[] encryptedKey,
        byte[] nonce,
        byte[] ciphertext
) {}
