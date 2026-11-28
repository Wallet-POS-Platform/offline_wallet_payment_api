package com.pixnetics.wallet_backend.payment.transaction;

import com.pixnetics.wallet_backend.common.enums.TransactionStatus;
import com.pixnetics.wallet_backend.common.enums.TransactionType;
import com.pixnetics.wallet_backend.payment.ledger.Ledger;
import com.pixnetics.wallet_backend.payment.ledger.LedgerRepository;
import com.pixnetics.wallet_backend.payment.transaction.dto.TransactionResponse;
import com.pixnetics.wallet_backend.payment.transaction.exception.InsufficientFundsException;
import com.pixnetics.wallet_backend.payment.wallet.Wallet;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionService {
    private final TransactionRepository transactionRepository;
    private final LedgerRepository ledgerRepository;

    private final EntityManager entityManager;

    @Transactional(propagation = Propagation.MANDATORY)
    public void setActor(UUID userId) {
        entityManager.createNativeQuery("select set_config('app.user_id', :id, true)")
                .setParameter("id", userId == null ? "" : userId.toString())
                .getSingleResult();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public TransactionResponse performTopup(Wallet debitWallet, Wallet creditWallet, BigDecimal amount){
        return doTransaction(debitWallet, creditWallet, amount, BigDecimal.ZERO, TransactionType.TOPUP, TransactionStatus.SUCCESS, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public TransactionResponse performWithdraw(Wallet debitWallet, Wallet creditWallet, BigDecimal amount){
        return doTransaction(debitWallet, creditWallet, amount, BigDecimal.ZERO, TransactionType.WITHDRAW, TransactionStatus.SUCCESS, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public TransactionResponse performPurchase(Wallet debitWallet, Wallet creditWallet, BigDecimal amount, BigDecimal vatRate){
        return doTransaction(debitWallet, creditWallet, amount, vatRate, TransactionType.PURCHASE, TransactionStatus.SUCCESS, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public TransactionResponse performFailed(Wallet debitWallet, Wallet creditWallet, BigDecimal amount, BigDecimal vatRate, String message){
        return doTransaction(debitWallet, creditWallet, amount, vatRate, TransactionType.PURCHASE, TransactionStatus.FAILED, message);
    }

    private TransactionResponse doTransaction(Wallet debitWallet,
                                              Wallet creditWallet,
                                              BigDecimal amount,
                                              BigDecimal vatRate,
                                              TransactionType type,
                                              TransactionStatus status,
                                              String message) {

        if (debitWallet.getBalance().compareTo(amount) < 0) {
            log.error("Insufficient funds in wallet: {}, balance: {}, requiredAmount: {}", debitWallet.getId(), debitWallet.getBalance(), amount);
            status = TransactionStatus.FAILED;
            message = "Insufficient funds in debitor wallet";
        }

        // Create transaction.
        Transaction transaction = new Transaction();
        transaction.setType(type);
        transaction.setStatus(status);
        transaction.setFromWalletId(debitWallet);
        transaction.setToWalletId(creditWallet);
        transaction.setAmount(amount);
        transaction.setCurrency(debitWallet.getCurrency());
        transaction.setVatRate(vatRate);
        transaction.setFailureReason(message);

        transaction = transactionRepository.saveAndFlush(transaction);

        // Create double-entry ledger records only in success transactions. Which means money has been moved
        if(status == TransactionStatus.SUCCESS){
            Ledger debitEntry = createLedgerEntry(transaction, debitWallet, amount.negate(), vatRate);
            Ledger creditEntry = createLedgerEntry(transaction, creditWallet, amount, vatRate);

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

    private Ledger createLedgerEntry(Transaction transaction, Wallet wallet, BigDecimal amount, BigDecimal vatRate) {

        BigDecimal vat = amount
                .multiply(vatRate)
                .divide(BigDecimal.ONE.add(vatRate), 2, RoundingMode.HALF_UP);

        Ledger ledger = new Ledger();
        ledger.setTransaction(transaction);
        ledger.setWallet(wallet);
        ledger.setAmount(amount);
        ledger.setVat(vat);
        ledger.setVatRate(vatRate);
        ledger.setCurrency(wallet.getCurrency());

        //Update the wallet balance
        wallet.setBalance(wallet.getBalance().add(amount));

        return ledger;
    }
}
