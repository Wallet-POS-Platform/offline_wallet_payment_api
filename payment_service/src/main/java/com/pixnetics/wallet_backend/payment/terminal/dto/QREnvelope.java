package com.pixnetics.wallet_backend.payment.terminal.dto;

public record QREnvelope(
        String kid,
        String alg,
        byte[] encryptedKey,
        byte[] nonce,
        byte[] ciphertext
) {}
