package com.pixnetics.wallet_backend.payment.terminal;

import com.pixnetics.wallet_backend.payment.client.Client;
import com.pixnetics.wallet_backend.payment.client.ClientRepository;
import com.pixnetics.wallet_backend.payment.terminal.dto.PaymentRequest;
import com.pixnetics.wallet_backend.payment.terminal.dto.QREnvelope;
import com.pixnetics.wallet_backend.payment.terminal.dto.QRPaymentPayload;
import com.pixnetics.wallet_backend.payment.terminal.exception.TerminalNotFoundException;
import com.pixnetics.wallet_backend.payment.transaction.TransactionService;
import com.pixnetics.wallet_backend.payment.transaction.dto.TransactionResponse;
import com.pixnetics.wallet_backend.payment.user.exception.UserNotFoundException;
import com.pixnetics.wallet_backend.payment.wallet.Wallet;
import com.pixnetics.wallet_backend.payment.wallet.WalletRepository;
import com.pixnetics.wallet_backend.payment.wallet.exception.WalletNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PSSParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final TerminalRepository terminalRepository;
    private final WalletRepository walletRepository;
    private final ClientRepository clientRepository;
    private final TransactionService transactionService;
    private final ObjectMapper objectMapper;
    private final RSAPrivateKey backendPrivateKey;

    @Transactional
    public TransactionResponse processPayment(UUID terminalId, PaymentRequest request) {

        QREnvelope envelope = objectMapper.readValue(request.qrBlob(), QREnvelope.class);

        QRPaymentPayload payload = decryptAndVerify(envelope);

        Wallet fromWallet = walletRepository.findWalletById(payload.walletId())
                .orElseThrow(() -> new WalletNotFoundException(payload.walletId()));

        Terminal terminal = terminalRepository.findById(terminalId)
                .orElseThrow(() -> new TerminalNotFoundException(terminalId));

        if (payload.qrTimestamp().plusSeconds(30).isBefore(Instant.now())) {
            log.warn("Client generated payment authorization token has been expired!");
            return transactionService.performFailed(
                    fromWallet,
                    terminal.getWallet(),
                    request.orderAmount(),
                    request.vatRate(),
                    "Payment Token Expired"
            );
        }

        if (payload.maxAmount().compareTo(request.orderAmount()) < 0) {
            log.warn("Order amount is exceed Client configured max amount");
            return transactionService.performFailed(
                    fromWallet,
                    terminal.getWallet(),
                    request.orderAmount(),
                    request.vatRate(),
                    "Order Amount is Exceed"
            );
        }

        if (!fromWallet.getCurrency().equals(terminal.getWallet().getCurrency())) {
            log.warn("Different Currency Wallets. Not supported");
            return transactionService.performFailed(
                    fromWallet,
                    terminal.getWallet(),
                    request.orderAmount(),
                    request.vatRate(),
                    "Currencies are different"
            );
        }

        log.info("Payment Transaction Processed Successfully!");
        return transactionService.performPurchase(
                fromWallet,
                terminal.getWallet(),
                request.orderAmount(),
                request.vatRate()
        );
    }

    private QRPaymentPayload decryptAndVerify(QREnvelope envelope) {
        try {
            byte[] aesKey = decryptAESKeyWithRSA(envelope.encryptedKey());

            byte[] payloadWithSignature = decryptPayloadWithAES(envelope.ciphertext(), envelope.nonce(), aesKey);

            JsonNode root = objectMapper.readTree(payloadWithSignature);
            byte[] payloadBytes = root.get("payload").asString().getBytes(StandardCharsets.UTF_8);
            byte[] signatureBytes = Base64.getDecoder().decode(root.get("signature").asString());

            QRPaymentPayload payload = objectMapper.readValue(payloadBytes, QRPaymentPayload.class);

            Wallet fromWallet = walletRepository.findWalletById(payload.walletId())
                    .orElseThrow(() -> new WalletNotFoundException(payload.walletId()));

            Client client = clientRepository.findById(fromWallet.getUserId())
                    .orElseThrow(() -> new UserNotFoundException(fromWallet.getUserId()));

            if (!verify(payloadBytes, signatureBytes, client.getPublicKey())) {
                log.warn("Client signature verification failed");
                throw new SignatureException();
            }

            return payload;
        } catch (GeneralSecurityException e) {
            throw new RuntimeException("Failed to decrypt or verify QR payment", e);
        }
    }

    private byte[] decryptAESKeyWithRSA(byte[] encryptedKey) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPPadding");

        OAEPParameterSpec spec = new OAEPParameterSpec(
            "SHA-256",
            "MGF1",
            MGF1ParameterSpec.SHA256,
            PSource.PSpecified.DEFAULT
        );

        cipher.init(Cipher.DECRYPT_MODE, backendPrivateKey, spec);
        return cipher.doFinal(encryptedKey);
    }

    private byte[] decryptPayloadWithAES(byte[] ciphertext, byte[] nonce, byte[] key) throws GeneralSecurityException {
        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(
            Cipher.DECRYPT_MODE,
            new SecretKeySpec(key, "AES"),
            new GCMParameterSpec(128, nonce)
        );

        return aes.doFinal(ciphertext);
    }

    private boolean verify(byte[] payload, byte[] signature, byte[] encodedPublicKey) throws GeneralSecurityException {
        byte[] decodedPublicKey = Base64.getDecoder().decode(encodedPublicKey);
        PublicKey publicKey = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(decodedPublicKey));

        Signature verifier = Signature.getInstance("RSASSA-PSS");
        verifier.setParameter(new PSSParameterSpec(
            "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, 222, 1
        ));

        verifier.initVerify(publicKey);
        verifier.update(payload);

        return verifier.verify(signature);
    }
}
