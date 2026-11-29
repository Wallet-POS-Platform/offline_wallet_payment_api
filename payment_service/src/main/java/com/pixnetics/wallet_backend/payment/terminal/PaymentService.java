package com.pixnetics.wallet_backend.payment.terminal;

import com.pixnetics.wallet_backend.payment.client.Client;
import com.pixnetics.wallet_backend.payment.client.ClientRepository;
import com.pixnetics.wallet_backend.payment.terminal.dto.PaymentRequest;
import com.pixnetics.wallet_backend.payment.terminal.dto.QREnvelope;
import com.pixnetics.wallet_backend.payment.terminal.dto.QRPaymentPayload;
import com.pixnetics.wallet_backend.payment.terminal.exception.InvalidPaymentRequestException;
import com.pixnetics.wallet_backend.payment.terminal.exception.TerminalNotFoundException;
import com.pixnetics.wallet_backend.payment.transaction.TransactionService;
import com.pixnetics.wallet_backend.payment.transaction.dto.TransactionResponse;
import com.pixnetics.wallet_backend.payment.user.exception.UserNotFoundException;
import com.pixnetics.wallet_backend.payment.wallet.Wallet;
import com.pixnetics.wallet_backend.payment.wallet.WalletRepository;
import com.pixnetics.wallet_backend.payment.wallet.exception.WalletInactiveException;
import com.pixnetics.wallet_backend.payment.wallet.exception.WalletNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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

    @Value("${payment.crypto.key-encryption.algorithm}")
    private String keyEncryptionAlgorithm;

    @Value("${payment.crypto.key-encryption.key-id}")
    private String keyId;

    @Value("${payment.crypto.payload-encryption.algorithm}")
    private String payloadEncryptionAlgorithm;

    @Value("${payment.crypto.payload-encryption.key-size}")
    private int payloadKeySize;

    @Value("${payment.crypto.payload-encryption.nonce-size}")
    private int nonceSize;

    @Value("${payment.crypto.payload-encryption.tag-size}")
    private int tagSize;

    @Value("${payment.crypto.signature.algorithm}")
    private String signatureAlgorithm;

    @Value("${payment.crypto.signature.hash}")
    private String signatureHash;

    @Value("${payment.crypto.signature.mgf}")
    private String signatureMgf;

    @Value("${payment.crypto.signature.mgf-hash}")
    private String signatureMgfHash;

    @Value("${payment.crypto.signature.salt-length}")
    private int signatureSaltLength;

    @Transactional
    public TransactionResponse processPayment(UUID terminalId, PaymentRequest request) {

        QREnvelope envelope = objectMapper.readValue(request.qrBlob(), QREnvelope.class);

        QRPaymentPayload payload = decryptAndVerify(envelope);

        Wallet fromWallet = walletRepository.findWalletById(payload.walletId())
                .orElseThrow(() -> new WalletNotFoundException(payload.walletId()));

        if(!fromWallet.isActive()){
            throw new WalletInactiveException(fromWallet.getId());
        }

        Terminal terminal = terminalRepository.findById(terminalId)
                .orElseThrow(() -> new TerminalNotFoundException(terminalId));

        Wallet toWallet = terminal.getWallet();

        if(!toWallet.isActive()){
            throw new WalletInactiveException(fromWallet.getId());
        }

        return transactionService.performPurchase(fromWallet, toWallet, terminal, request.orderAmount(), request.vatRate(), payload.qrTimestamp(), payload.maxAmount());
    }

    private QRPaymentPayload decryptAndVerify(QREnvelope envelope) {
        try {
            validateEnvelope(envelope);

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
                log.error("Client signature verification failed");
                throw new InvalidPaymentRequestException("Client signature verification failed");
            }

            return payload;
        } catch (GeneralSecurityException e) {
            throw new SecurityException("Failed to process payment request", e);
        }
    }

    private void validateEnvelope(QREnvelope envelope) {

        if (!keyId.equals(envelope.kid())) {
            throw new InvalidPaymentRequestException("Unsupported QR key ID");
        }

        String algorithm = keyEncryptionAlgorithm + '+' +
                payloadEncryptionAlgorithm + '+' +
                signatureAlgorithm;

        if (!algorithm.equals(envelope.alg())) {
            throw new InvalidPaymentRequestException("Unsupported QR encryption algorithm");
        }
    }

    private byte[] decryptAESKeyWithRSA(byte[] encryptedKey) throws GeneralSecurityException {
        if (!"RSA-OAEP-256".equals(keyEncryptionAlgorithm)) {
            throw new IllegalStateException("Unsupported configured key encryption algorithm");
        }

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
        if (!"A256GCM".equals(payloadEncryptionAlgorithm)) {
            throw new IllegalStateException("Unsupported configured encryption algorithm");
        }

        if (key.length != payloadKeySize / 8) {
            throw new InvalidPaymentRequestException("Invalid AES key");
        }

        if (nonce.length != nonceSize) {
            throw new InvalidPaymentRequestException("Invalid QR nonce size");
        }

        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(
            Cipher.DECRYPT_MODE,
            new SecretKeySpec(key, "AES"),
            new GCMParameterSpec(tagSize, nonce)
        );

        return aes.doFinal(ciphertext);
    }

    private boolean verify(byte[] payload, byte[] signature, byte[] encodedPublicKey) throws GeneralSecurityException {
        if (!"PS256".equals(signatureAlgorithm)) {
            throw new IllegalStateException("Unsupported configured encryption algorithm");
        }

        byte[] decodedPublicKey = Base64.getDecoder().decode(encodedPublicKey);

        PublicKey publicKey = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(decodedPublicKey));

        Signature verifier = Signature.getInstance("RSASSA-PSS");
        verifier.setParameter(new PSSParameterSpec(
            signatureHash,
            signatureMgf,
            getMgfParameterSpec(),
            signatureSaltLength,
            1
        ));

        verifier.initVerify(publicKey);
        verifier.update(payload);

        return verifier.verify(signature);
    }

    private MGF1ParameterSpec getMgfParameterSpec() {

        return switch (signatureMgfHash) {
            case "SHA-256" -> MGF1ParameterSpec.SHA256;
            case "SHA-384" -> MGF1ParameterSpec.SHA384;
            case "SHA-512" -> MGF1ParameterSpec.SHA512;
            default -> throw new IllegalStateException("Unsupported MGF hash");
        };
    }
}
