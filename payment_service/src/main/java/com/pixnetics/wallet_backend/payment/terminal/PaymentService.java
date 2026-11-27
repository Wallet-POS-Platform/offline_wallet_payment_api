package com.pixnetics.wallet_backend.payment.terminal;

import com.pixnetics.wallet_backend.payment.client.Client;
import com.pixnetics.wallet_backend.payment.client.ClientRepository;
import com.pixnetics.wallet_backend.payment.terminal.dto.PaymentRequest;
import com.pixnetics.wallet_backend.payment.terminal.dto.QRPayload;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.*;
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

    @Value("${wallet.crypto.private-key}")
    private Resource resource;

    @Transactional
    public TransactionResponse processPayment(UUID terminalId, PaymentRequest request) {
        log.info("Receipt: {}, Timestamp: {}, Amount: {}", request.receiptNumber(), request.orderAmount(), request.terminalTimestamp());

        QRPayload qrPayload = objectMapper.readValue(request.qrBlob(), QRPayload.class);

        try{
            byte[] aesKey = decryptAESKey(qrPayload.encryptedKey());

            SecretKey secretKey = new SecretKeySpec(aesKey, "AES");
            GCMParameterSpec myParams = new GCMParameterSpec(128, qrPayload.nonce());
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, secretKey, myParams);

            // Step 1: {payload, signature} = decrypt(cipher, BE PriKey)
            // To decrypt, same AAD and GCM parameters must be supplied
            //c.updateAAD(myAAD);
            byte[] recoveredText = c.doFinal(qrPayload.ciphertext(), 0, qrPayload.ciphertext().length);
            JsonNode root = objectMapper.readTree(recoveredText);

            byte[] payloadBytes = root.get("payload").asString().getBytes(StandardCharsets.UTF_8);
            byte[] signatureBytes = Base64.getDecoder().decode(root.get("signature").asString());
            QRPaymentPayload payload = objectMapper.readValue(payloadBytes, QRPaymentPayload.class);

            Wallet fromWallet = walletRepository.findWalletById(payload.walletId())
                    .orElseThrow(() -> new WalletNotFoundException(payload.walletId()));

            Terminal terminal = terminalRepository.findById(terminalId)
                    .orElseThrow(() -> new TerminalNotFoundException(terminalId));

            Wallet toWallet = terminal.getWallet();

            // Step 2: Check expiry using timeStamp1. - If Expired: return Declined
            if (payload.qrTimestamp().plusSeconds(30).isBefore(Instant.now())) {
                //Also want to log transaction.

                return transactionService.performPurchase(fromWallet, toWallet, request.orderAmount(), request.vatRate());
            }

            //Step 3: verify(signature, payer PubKey)
            Client client = clientRepository.findById(fromWallet.getUserId()).orElseThrow(() -> new UserNotFoundException(fromWallet.getUserId()));
            byte[] clientPublicKey = client.getPublicKey();
            byte[] publicKeyBytes = Base64.getDecoder().decode(clientPublicKey);

            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            EncodedKeySpec publicKeySpec = new X509EncodedKeySpec(publicKeyBytes);
            PublicKey publicKey = keyFactory.generatePublic(publicKeySpec);

            Signature verifier = Signature.getInstance("RSASSA-PSS");
            verifier.setParameter(new PSSParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, 222, 1));
            verifier.initVerify(publicKey);

            /* Update and verify the data */
            verifier.update(payloadBytes);
            boolean isVerify = verifier.verify(signatureBytes);
            log.info("Signature Verify: {}", isVerify);

            return executePayment();
        } catch (IOException | GeneralSecurityException e) {
            throw new RuntimeException(e);
        }
    }

    RSAPrivateKey backendQrPrivateKey() throws IOException, GeneralSecurityException {

        String pem;

        try (InputStream inputStream = resource.getInputStream()) {
            pem = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        }

        String encoded = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");

        byte[] keyBytes = Base64.getDecoder().decode(encoded);

        KeyFactory keyFactory = KeyFactory.getInstance("RSA");

        return (RSAPrivateKey) keyFactory.generatePrivate(
                new PKCS8EncodedKeySpec(keyBytes)
        );
    }

    private byte[] decryptAESKey(byte[] encryptedKey) throws IOException, GeneralSecurityException {

        RSAPrivateKey privateKey = backendQrPrivateKey();

        Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPPadding");  // algorithm/mode/padding

        OAEPParameterSpec spec = new OAEPParameterSpec(
                "SHA-256",
                "MGF1",
                MGF1ParameterSpec.SHA256,
                PSource.PSpecified.DEFAULT
        );

        cipher.init(Cipher.DECRYPT_MODE, privateKey, spec);

        return cipher.doFinal(encryptedKey);
    }

    @Transactional
    public TransactionResponse executePayment() {

        // 1. Check idempotency again inside the transaction.

        // 2. Lock payer wallet.

        // 3. Lock merchant wallet.

        // 4. Verify both wallets are active and currencies match.

        // 5. Check payer wallet balance.

        // 6. Calculate VAT.

        // 7. Create SUCCESS transaction.

        // 8. Create debit ledger entry for payer.

        // 9. Create credit ledger entry for merchant.

        // 10. Update both wallet balances.

        // 11. Insert consumed QR nonce.

        // 12. Insert payment idempotency record.

        // 13. Return payment response.
        throw new UnsupportedOperationException();
    }
}
