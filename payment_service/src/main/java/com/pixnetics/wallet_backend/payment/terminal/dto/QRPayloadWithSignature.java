package com.pixnetics.wallet_backend.payment.terminal.dto;

public record QRPayloadWithSignature(
        QRPaymentPayload payload,
        byte[] signature
) {}
