package eu.digiteal.demo.consumer;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

/**
 * HTTP client that calls Digiteal's Verification of Payee (VoP) API.
 *
 * In production this points at https://app.digiteal.eu.
 * In tests the base URL is overridden to the Pact mock server.
 */
public class VopClient {

    private final String baseUrl;
    private final RestTemplate restTemplate;

    public VopClient(String baseUrl) {
        this.baseUrl = baseUrl;
        this.restTemplate = new RestTemplate();
    }

    public VopVerificationResponse verifyAccountHolder(VopVerificationRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<VopVerificationRequest> entity = new HttpEntity<>(request, headers);

        ResponseEntity<VopVerificationResponse> response = restTemplate.postForEntity(
                baseUrl + "/api/v1/ibanAccountHolderVerification",
                entity,
                VopVerificationResponse.class
        );

        return response.getBody();
    }
}
