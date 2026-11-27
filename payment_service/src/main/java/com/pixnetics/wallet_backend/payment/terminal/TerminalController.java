package com.pixnetics.wallet_backend.payment.terminal;

import com.pixnetics.wallet_backend.payment.terminal.dto.PaymentRequest;
import com.pixnetics.wallet_backend.payment.transaction.dto.TransactionResponse;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Slf4j
@Tag(name = "Terminal Operations")
@RestController
@RequestMapping("/api/v1/terminals")
@RequiredArgsConstructor
public class TerminalController {

    private final PaymentService paymentService;

    //This is temporary. Security will be handled accordingly
    @PostMapping("/{id}/pay")
    public ResponseEntity<TransactionResponse> pay(
            @Parameter(description = "Unique identifier of the terminal")
            @PathVariable UUID id,

            @Valid @RequestBody PaymentRequest request) {

        TransactionResponse response = paymentService.processPayment(id, request);

        return ResponseEntity.ok(response);
    }
}
