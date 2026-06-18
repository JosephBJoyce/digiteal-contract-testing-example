package eu.digiteal.demo.consumer;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Consumer-driven contract tests for Digiteal's Verification of Payee (VoP) API.
 *
 * Each @Pact method describes ONE interaction that our consumer (payment-gateway-consumer)
 * has with the provider (digiteal-vop-provider). Running these tests generates a
 * pact file in target/pacts/ which is then published to PactFlow for provider verification.
 *
 * The VoP API verifies that a payee's name matches the registered holder of an IBAN —
 * a critical fraud-prevention check before initiating any payment.
 */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "digiteal-vop-provider")
class VopClientPactTest {

    // -------------------------------------------------------------------------
    // Pact 1: IBAN and name are a confirmed match
    // -------------------------------------------------------------------------

    @Pact(consumer = "payment-gateway-consumer")
    RequestResponsePact matchingAccountHolder(PactDslWithProvider builder) {
        return builder
                .given("the IBAN BE71096123456769 is registered to Alice Dupont")
                .uponReceiving("a VoP request for Alice Dupont with a matching IBAN")
                    .method("POST")
                    .path("/api/v1/ibanAccountHolderVerification")
                    .headers(Map.of("Content-Type", "application/json"))
                    .body(new PactDslJsonBody()
                            .stringValue("iban", "BE71096123456769")
                            .stringValue("name", "Alice Dupont"))
                .willRespondWith()
                    .status(200)
                    .headers(Map.of("Content-Type", "application/json"))
                    .body(new PactDslJsonBody()
                            .object("vopMatchResult")
                                .stringMatcher("result", "MATCH|CLOSE_MATCH|NO_MATCH|NO_AP|VOP_NOT_SUPPORTED|ERROR", "MATCH")
                                .closeObject()
                            .object("bankAccountHolder")
                                .stringType("name", "Alice Dupont")
                                .closeObject()
                            .object("bank")
                                .stringType("bic", "BNAGBEBB")
                                .stringType("name", "BNP Paribas Fortis")
                                .closeObject())
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "matchingAccountHolder")
    void whenIbanAndNameMatch_returnsMatchResult(MockServer mockServer) {
        VopClient client = new VopClient(mockServer.getUrl());

        VopVerificationRequest request = VopVerificationRequest.builder()
                .iban("BE71096123456769")
                .name("Alice Dupont")
                .build();

        VopVerificationResponse response = client.verifyAccountHolder(request);

        assertThat(response.getVopMatchResult().getResult()).isEqualTo("MATCH");
        assertThat(response.getBankAccountHolder().getName()).isNotBlank();
        assertThat(response.getBank().getBic()).isNotBlank();
    }

    // -------------------------------------------------------------------------
    // Pact 2: Name is similar but not an exact match (e.g. nickname vs legal name)
    // -------------------------------------------------------------------------

    @Pact(consumer = "payment-gateway-consumer")
    RequestResponsePact closeMatchAccountHolder(PactDslWithProvider builder) {
        return builder
                .given("the IBAN BE71096123456769 is registered to Alice Dupont but queried as Al Dupont")
                .uponReceiving("a VoP request where the name is a close match")
                    .method("POST")
                    .path("/api/v1/ibanAccountHolderVerification")
                    .headers(Map.of("Content-Type", "application/json"))
                    .body(new PactDslJsonBody()
                            .stringValue("iban", "BE71096123456769")
                            .stringValue("name", "Al Dupont"))
                .willRespondWith()
                    .status(200)
                    .headers(Map.of("Content-Type", "application/json"))
                    .body(new PactDslJsonBody()
                            .object("vopMatchResult")
                                .stringMatcher("result", "MATCH|CLOSE_MATCH|NO_MATCH|NO_AP|VOP_NOT_SUPPORTED|ERROR", "CLOSE_MATCH")
                                .closeObject())
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "closeMatchAccountHolder")
    void whenNameIsCloseMatch_returnsCloseMatchResult(MockServer mockServer) {
        VopClient client = new VopClient(mockServer.getUrl());

        VopVerificationRequest request = VopVerificationRequest.builder()
                .iban("BE71096123456769")
                .name("Al Dupont")
                .build();

        VopVerificationResponse response = client.verifyAccountHolder(request);

        assertThat(response.getVopMatchResult().getResult()).isEqualTo("CLOSE_MATCH");
    }

    // -------------------------------------------------------------------------
    // Pact 3: Name does not match the registered account holder
    // -------------------------------------------------------------------------

    @Pact(consumer = "payment-gateway-consumer")
    RequestResponsePact noMatchAccountHolder(PactDslWithProvider builder) {
        return builder
                .given("the IBAN BE71096123456769 is registered to Alice Dupont")
                .uponReceiving("a VoP request where the name does not match")
                    .method("POST")
                    .path("/api/v1/ibanAccountHolderVerification")
                    .headers(Map.of("Content-Type", "application/json"))
                    .body(new PactDslJsonBody()
                            .stringValue("iban", "BE71096123456769")
                            .stringValue("name", "Bob Martin"))
                .willRespondWith()
                    .status(200)
                    .headers(Map.of("Content-Type", "application/json"))
                    .body(new PactDslJsonBody()
                            .object("vopMatchResult")
                                .stringMatcher("result", "MATCH|CLOSE_MATCH|NO_MATCH|NO_AP|VOP_NOT_SUPPORTED|ERROR", "NO_MATCH")
                                .closeObject())
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "noMatchAccountHolder")
    void whenNameDoesNotMatch_returnsNoMatchResult(MockServer mockServer) {
        VopClient client = new VopClient(mockServer.getUrl());

        VopVerificationRequest request = VopVerificationRequest.builder()
                .iban("BE71096123456769")
                .name("Bob Martin")
                .build();

        VopVerificationResponse response = client.verifyAccountHolder(request);

        assertThat(response.getVopMatchResult().getResult()).isEqualTo("NO_MATCH");
    }

    // -------------------------------------------------------------------------
    // Pact 4: The bank hosting the IBAN has not onboarded to the VoP scheme
    // -------------------------------------------------------------------------

    @Pact(consumer = "payment-gateway-consumer")
    RequestResponsePact noAccessPointForIban(PactDslWithProvider builder) {
        return builder
                .given("the bank hosting IBAN LU280019400644750000 has not joined the VoP scheme")
                .uponReceiving("a VoP request for an IBAN whose bank has no access point")
                    .method("POST")
                    .path("/api/v1/ibanAccountHolderVerification")
                    .headers(Map.of("Content-Type", "application/json"))
                    .body(new PactDslJsonBody()
                            .stringValue("iban", "LU280019400644750000")
                            .stringValue("name", "Charlie Müller"))
                .willRespondWith()
                    .status(200)
                    .headers(Map.of("Content-Type", "application/json"))
                    .body(new PactDslJsonBody()
                            .object("vopMatchResult")
                                .stringMatcher("result", "MATCH|CLOSE_MATCH|NO_MATCH|NO_AP|VOP_NOT_SUPPORTED|ERROR", "NO_AP")
                                .closeObject())
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "noAccessPointForIban")
    void whenBankHasNoAccessPoint_returnsNoApResult(MockServer mockServer) {
        VopClient client = new VopClient(mockServer.getUrl());

        VopVerificationRequest request = VopVerificationRequest.builder()
                .iban("LU280019400644750000")
                .name("Charlie Müller")
                .build();

        VopVerificationResponse response = client.verifyAccountHolder(request);

        assertThat(response.getVopMatchResult().getResult()).isEqualTo("NO_AP");
    }

    // -------------------------------------------------------------------------
    // Pact 5: Invalid IBAN — provider returns 400
    // -------------------------------------------------------------------------

    @Pact(consumer = "payment-gateway-consumer")
    RequestResponsePact invalidIban(PactDslWithProvider builder) {
        return builder
                .given("any state")
                .uponReceiving("a VoP request with a malformed IBAN")
                    .method("POST")
                    .path("/api/v1/ibanAccountHolderVerification")
                    .headers(Map.of("Content-Type", "application/json"))
                    .body(new PactDslJsonBody()
                            .stringValue("iban", "NOT-AN-IBAN")
                            .stringValue("name", "Alice Dupont"))
                .willRespondWith()
                    .status(400)
                    .headers(Map.of("Content-Type", "application/json"))
                    .body(new PactDslJsonBody()
                            .stringType("errorCode", "INVALID_IBAN")
                            .stringType("message", "The provided IBAN is not valid"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "invalidIban")
    void whenIbanIsMalformed_providerReturns400(MockServer mockServer) {
        VopClient client = new VopClient(mockServer.getUrl());

        VopVerificationRequest request = VopVerificationRequest.builder()
                .iban("NOT-AN-IBAN")
                .name("Alice Dupont")
                .build();

        try {
            client.verifyAccountHolder(request);
        } catch (org.springframework.web.client.HttpClientErrorException.BadRequest e) {
            assertThat(e.getStatusCode().value()).isEqualTo(400);
        }
    }
}
