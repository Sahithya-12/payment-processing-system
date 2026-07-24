package com.payments.notification.client;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class TransactionServiceClient {

    private final RestTemplate restTemplate;

    @Value("${transaction-service.base-url}")
    private String transactionServiceBaseUrl;

    public void updateStatus(String transactionRef, String status, String remarks) {
        String url = transactionServiceBaseUrl + "/internal/v1/transactions/" + transactionRef + "/status";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, String> body = Map.of("status", status, "remarks", remarks);

        try {
            restTemplate.exchange(url, org.springframework.http.HttpMethod.PUT,
                    new HttpEntity<>(body, headers), Void.class);
            log.info("Updated transaction-service: ref={} status={}", transactionRef, status);
        } catch (Exception ex) {
            log.error("Failed to update transaction-service for ref={}: {}", transactionRef, ex.getMessage());
            // Re-throw so the Kafka listener's error handler retries this message, and — if
            // retries are exhausted — publishes it to the dead-letter topic instead of the
            // update being silently lost.
            throw new TransactionUpdateFailedException(
                    "Failed to update transaction-service for ref=" + transactionRef, ex);
        }
    }
}
