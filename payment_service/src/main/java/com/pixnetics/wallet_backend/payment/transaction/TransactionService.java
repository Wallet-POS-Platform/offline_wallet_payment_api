package com.pixnetics.wallet_backend.payment.transaction;

import com.pixnetics.wallet_backend.common.enums.TransactionStatus;
import com.pixnetics.wallet_backend.common.enums.TransactionType;
import com.pixnetics.wallet_backend.payment.ledger.Ledger;
import com.pixnetics.wallet_backend.payment.ledger.LedgerRepository;
import com.pixnetics.wallet_backend.payment.terminal.Terminal;
import com.pixnetics.wallet_backend.payment.transaction.dto.TransactionResponse;
import com.pixnetics.wallet_backend.payment.wallet.Wallet;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionService {
    private final TransactionRepository transactionRepository;
    private final LedgerRepository ledgerRepository;

    private final EntityManager entityManager;

    @Value("${payment.token.expiry-time}")
    int expiryTime;

    @Transactional(propagation = Propagation.MANDATORY)
    public void setActor(UUID userId) {
        entityManager.createNativeQuery("select set_config('app.user_id', :id, true)")
                .setParameter("id", userId == null ? "" : userId.toString())
                .getSingleResult();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public TransactionResponse performPurchase(Wallet debitWallet, Wallet creditWallet, Terminal terminal, BigDecimal amount, BigDecimal vatRate, Instant qrTimeStamp, BigDecimal maxAmount){
        if (qrTimeStamp.plusSeconds(expiryTime).isBefore(Instant.now())) {
            log.warn("Payment declined: QR authorization token has expired");
            return insertTransaction(debitWallet, creditWallet, amount, vatRate, TransactionType.PURCHASE,
                    TransactionStatus.FAILED, terminal, "QR authorization token expired");
        }

        if (maxAmount.compareTo(amount) < 0) {
            log.warn("Payment declined: Requested amount exceeds QR authorization limit");
            return insertTransaction(debitWallet, creditWallet, amount, vatRate, TransactionType.PURCHASE,
                    TransactionStatus.FAILED, terminal, "Amount exceeds authorized limit");
        }

        if (!debitWallet.getCurrency().equals(creditWallet.getCurrency())) {
            log.warn("Payment declined: Currency mismatch between payer and merchant wallets");
            return insertTransaction(debitWallet, creditWallet, amount, vatRate, TransactionType.PURCHASE,
                    TransactionStatus.FAILED, terminal, "Currency mismatch");
        }

        if (debitWallet.getBalance().compareTo(amount) < 0) {
            log.warn("Payment declined: Insufficient funds in wallet: {}, balance: {}", debitWallet.getId(), debitWallet.getBalance());
            return insertTransaction(debitWallet, creditWallet, amount, vatRate, TransactionType.PURCHASE,
                    TransactionStatus.FAILED, terminal, "Insufficient funds in debitor wallet");
        }


        log.info("Payment Transaction Processed Successfully!");
        return insertTransaction(debitWallet, creditWallet, amount, vatRate, TransactionType.PURCHASE,
                TransactionStatus.SUCCESS, terminal, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public TransactionResponse performRefund(Wallet debitWallet, Wallet creditWallet, BigDecimal amount, BigDecimal vatRate){
        return insertTransaction(debitWallet, creditWallet, amount, vatRate, TransactionType.REFUND, TransactionStatus.SUCCESS, null, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public TransactionResponse performTransfer(Wallet debitWallet, Wallet creditWallet, BigDecimal amount, BigDecimal vatRate){
        return insertTransaction(debitWallet, creditWallet, amount, vatRate, TransactionType.TRANSFER, TransactionStatus.SUCCESS, null, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public TransactionResponse performWithdraw(Wallet debitWallet, Wallet creditWallet, BigDecimal amount){
        if (debitWallet.getBalance().compareTo(amount) < 0) {
            log.warn("Payment declined: Insufficient funds in client wallet: {}, balance: {}", debitWallet.getId(), debitWallet.getBalance());
            return insertTransaction(debitWallet, creditWallet, amount, BigDecimal.ZERO, TransactionType.PURCHASE,
                    TransactionStatus.FAILED, null, "Insufficient funds in debitor wallet");
        }

        return insertTransaction(debitWallet, creditWallet, amount, BigDecimal.ZERO, TransactionType.WITHDRAW, TransactionStatus.SUCCESS, null, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public TransactionResponse performTopup(Wallet debitWallet, Wallet creditWallet, BigDecimal amount){
        if (debitWallet.getBalance().compareTo(amount) < 0) {
            log.warn("Payment declined: Insufficient funds in pool account wallet: {}, balance: {}", debitWallet.getId(), debitWallet.getBalance());
            return insertTransaction(debitWallet, creditWallet, amount, BigDecimal.ZERO, TransactionType.PURCHASE,
                    TransactionStatus.FAILED, null, "Insufficient funds in debitor wallet");
        }

        return insertTransaction(debitWallet, creditWallet, amount, BigDecimal.ZERO, TransactionType.TOPUP, TransactionStatus.SUCCESS, null, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public TransactionResponse performSettle(Wallet debitWallet, Wallet creditWallet, BigDecimal amount){
        return insertTransaction(debitWallet, creditWallet, amount, BigDecimal.ZERO, TransactionType.SETTLE, TransactionStatus.SUCCESS, null, null);
    }


    private TransactionResponse insertTransaction(Wallet debitWallet,
                                                  Wallet creditWallet,
                                                  BigDecimal amount,
                                                  BigDecimal vatRate,
                                                  TransactionType type,
                                                  TransactionStatus status,
                                                  Terminal terminal,
                                                  String message) {

        // Create transaction.
        Transaction transaction = new Transaction();
        transaction.setType(type);
        transaction.setStatus(status);
        transaction.setFromWalletId(debitWallet);
        transaction.setToWalletId(creditWallet);
        transaction.setTerminal(terminal);
        transaction.setAmount(amount);
        transaction.setCurrency(debitWallet.getCurrency());
        transaction.setVatRate(vatRate);
        transaction.setFailureReason(message);

        transaction = transactionRepository.saveAndFlush(transaction);

        // Create double-entry ledger records only in success transactions. Which means money has been moved
        if(status == TransactionStatus.SUCCESS){
            BigDecimal vat = amount
                    .multiply(vatRate)
                    .divide(BigDecimal.ONE.add(vatRate), 2, RoundingMode.HALF_UP);

            Ledger debitEntry = createLedgerEntry(transaction, debitWallet, amount.negate(), vatRate, vat.negate());
            Ledger creditEntry = createLedgerEntry(transaction, creditWallet, amount, vatRate, vat);

            //Update the wallet balance
            debitWallet.setBalance(debitWallet.getBalance().subtract(amount));
            creditWallet.setBalance(creditWallet.getBalance().add(amount));

            ledgerRepository.saveAll(List.of(debitEntry, creditEntry));
        }

        log.info("Transaction Id:{} Type: {} Status:{} Amount: {} {}",
                transaction.getId(),
                type,
                status,
                amount,
                debitWallet.getCurrency()
        );

        return new TransactionResponse(
                transaction.getId(),
                transaction.getType(),
                transaction.getStatus(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getFailureReason()
        );
    }

    private Ledger createLedgerEntry(Transaction transaction, Wallet wallet, BigDecimal amount, BigDecimal vatRate, BigDecimal vat) {
        Ledger ledger = new Ledger();
        ledger.setTransaction(transaction);
        ledger.setWallet(wallet);
        ledger.setAmount(amount);
        ledger.setVat(vat);
        ledger.setVatRate(vatRate);
        ledger.setCurrency(wallet.getCurrency());

        return ledger;
    }
}
