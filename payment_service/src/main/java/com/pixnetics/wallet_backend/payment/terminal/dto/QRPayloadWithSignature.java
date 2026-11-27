package com.pixnetics.wallet_backend.payment.terminal.dto;

public record QRPayloadWithSignature(
        QRPaymentPayload payload,
        String signature
) {}
