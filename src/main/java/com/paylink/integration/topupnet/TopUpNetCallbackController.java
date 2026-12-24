package com.paylink.integration.topupnet;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.common.Hmac;
import com.paylink.common.Json;
import com.paylink.integration.BillerCallbackHandler;
import com.paylink.integration.BillerOperationResult;
import com.paylink.integration.BillerOutcome;

/** Public endpoint, so the signature is what proves that TopUpNet sent the message (FR-14). */
@RestController
public class TopUpNetCallbackController {

    private final BillerCallbackHandler handler;
    private final String secret;

    public TopUpNetCallbackController(BillerCallbackHandler handler,
                                      @Value("${paylink.billers.topupnet.secret}") String secret) {
        this.handler = handler;
        this.secret = secret;
    }

    @PostMapping("/api/callbacks/topupnet")
    public Map<String, String> receive(
            @RequestBody String body,
            @RequestHeader(name = "X-Signature", required = false) String signature) {

        if (!Hmac.matches(secret, body, signature)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid signature");
        }

        String reference;
        BillerOperationResult result;
        try {
            Map<String, Object> message = Json.readMap(body);
            reference = (String) message.get("transactionId");
            result = TopUpNetAdapter.fromMessage(message);
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The message could not be read");
        }
        if (reference == null
                || (result.outcome() != BillerOutcome.CONFIRMED && result.outcome() != BillerOutcome.REFUSED)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expected transactionId and status success or failed");
        }

        // A duplicate also gets 200, otherwise TopUpNet would keep sending it.
        boolean processed = handler.handleCallback(TopUpNetAdapter.CODE, reference, result);
        return Map.of("result", processed ? "processed" : "ignored");
    }
}
