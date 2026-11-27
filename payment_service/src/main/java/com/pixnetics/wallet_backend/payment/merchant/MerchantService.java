package com.pixnetics.wallet_backend.payment.merchant;

import com.pixnetics.wallet_backend.common.enums.UserRole;
import com.pixnetics.wallet_backend.common.enums.WalletType;
import com.pixnetics.wallet_backend.payment.merchant.dto.MerchantCreationRequest;
import com.pixnetics.wallet_backend.payment.merchant.dto.MerchantResponse;
import com.pixnetics.wallet_backend.payment.merchant.exception.MerchantNotFoundException;
import com.pixnetics.wallet_backend.payment.user.User;
import com.pixnetics.wallet_backend.payment.user.UserService;
import com.pixnetics.wallet_backend.payment.user.exception.UsernameAlreadyExistsException;
import com.pixnetics.wallet_backend.payment.wallet.Wallet;
import com.pixnetics.wallet_backend.payment.wallet.WalletService;
import com.pixnetics.wallet_backend.payment.wallet.dto.WalletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MerchantService {
    private final WalletService walletService;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;

    private final MerchantRepository merchantRepository;

    @Transactional(readOnly = true)
    public MerchantResponse getById(UUID id) {
        log.info("Getting merchant by ID: {}", id);

        Merchant merchant = merchantRepository.findById(id)
                .orElseThrow(() -> new MerchantNotFoundException(id));

        return toResponse(merchant, walletService.getMerchantWalletById(merchant.getId()));
    }

    @Transactional
    public MerchantResponse create(MerchantCreationRequest request){
        log.info("Creating merchant account");

        if(userService.existsByUsername(request.username())){
            log.warn("Merchant account creation rejected: username already exists");
            throw new UsernameAlreadyExistsException(request.username());
        }
        log.debug("Merchant username is available");

        User user = new User();
        user.setRole(UserRole.MERCHANT);
        user.setUsername(request.username());
        user.setPasswordHash(passwordEncoder.encode(request.password()));

        Wallet initialWallet = new Wallet();
        initialWallet.setUser(user);
        initialWallet.setWalletType(WalletType.MAIN);
        initialWallet.setName("Main");
        initialWallet.setCurrency(request.currency());
        initialWallet.setBalance(BigDecimal.ZERO);
        log.info("Merchant main wallet entity created");

        Merchant merchant = new Merchant();
        merchant.setUser(user);
        merchant.setName(request.businessName());
        merchant.setCategory(request.category());
        merchant.setAddress(request.address());
        merchant.setCountry(request.countryCode());
        merchant.setWallet(initialWallet);
        merchant.setPayoutIBAN(request.payoutIBAN());
        merchant.setSettleType(request.settleType());

        Merchant savedMerchant = merchantRepository.save(merchant);
        log.info("Merchant account created: {}", savedMerchant.getId());

        WalletResponse walletResponse = walletService.toResponse(initialWallet);
        return toResponse(savedMerchant, walletResponse);
    }

    private MerchantResponse toResponse(Merchant merchant, WalletResponse mainWallet) {
        return new MerchantResponse(
                merchant.getId(),
                merchant.getUser().getUsername(),
                merchant.getName(),
                merchant.getCategory(),
                merchant.getAddress(),
                merchant.getCountry(),
                merchant.getSettleType(),
                mainWallet
        );
    }
}
