package com.tongtheanh.simplebank.transfer;

import com.tongtheanh.simplebank.transfer.dto.TransferRequest;
import com.tongtheanh.simplebank.transfer.dto.TransferResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/transfers")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;

    // The sender always comes from the token, never from the request body.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransferResponse transfer(@AuthenticationPrincipal Jwt jwt,
                                     @RequestHeader("Idempotency-Key") UUID idempotencyKey,
                                     @Valid @RequestBody TransferRequest request) {
        return transferService.transfer(Long.valueOf(jwt.getSubject()), idempotencyKey, request);
    }
}
