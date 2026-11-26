package com.pixnetics.wallet_backend.payment.terminal;

import com.pixnetics.wallet_backend.payment.client.ClientRepository;
import com.pixnetics.wallet_backend.payment.ledger.LedgerRepository;
import com.pixnetics.wallet_backend.payment.terminal.dto.PaymentRequest;
import com.pixnetics.wallet_backend.payment.terminal.dto.PaymentResponse;
import com.pixnetics.wallet_backend.payment.transaction.TransactionRepository;
import com.pixnetics.wallet_backend.payment.wallet.WalletRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final TerminalRepository terminalRepository;
    private final WalletRepository walletRepository;
    private final ClientRepository clientRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerRepository ledgerRepository;
//    private final PaymentNonceRepository paymentNonceRepository;
//    private final PaymentIdempotencyRepository idempotencyRepository;
//    private final QrPaymentVerifier qrPaymentVerifier;

    public PaymentResponse processPayment(UUID terminalId, PaymentRequest request) {
        log.info("QR: {}", request.qrBlob());
        // 1. Validate terminal
        // 2. Decrypt and verify QR payload
        // 3. Validate QR expiry and order amount limit
        // 4. Identify payer and merchant
        // 5. Check idempotency
        // 6. Execute atomic payment operation
        // 7. Return stored payment result

        return null;
    }

    @Transactional
    public PaymentResponse executePayment() {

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
