package eu.digiteal.demo.provider;

import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactBroker;
import au.com.dius.pact.provider.junitsupport.loader.PactBrokerAuth;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Provider verification test for digiteal-vop-provider.
 *
 * This test:
 *  1. Starts the Spring Boot application on a random port.
 *  2. Pulls all consumer pacts from PactFlow that need verification
 *     (current consumer main branch + any version deployed/released to an environment).
 *  3. Replays each interaction against the running app.
 *  4. Publishes verification results back to PactFlow so that
 *     `can-i-deploy` gates reflect the current compatibility state.
 *
 * Provider states map to the @State methods below, which pre-seed
 * the in-memory registry before each interaction is replayed.
 */
@Provider("digiteal-vop-provider")
@PactBroker(
        url = "${PACT_BROKER_BASE_URL}",
        authentication = @PactBrokerAuth(token = "${PACT_BROKER_TOKEN}")
)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class VopProviderPactTest {

    @LocalServerPort
    private int port;

    @BeforeEach
    void setUp(PactVerificationContext context) {
        context.setTarget(
                new au.com.dius.pact.provider.junit5.HttpTestTarget("localhost", port)
        );
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void verifyPact(PactVerificationContext context) {
        context.verifyInteraction();
    }

    // -------------------------------------------------------------------------
    // Provider state handlers — called before each matching interaction
    // -------------------------------------------------------------------------

    @State("the IBAN BE71096123456769 is registered to Alice Dupont")
    void ibanRegisteredToAliceDupont() {
        // The VopController already has this IBAN in its static registry.
        // In a real system this would seed a database or toggle a feature flag.
    }

    @State("the IBAN BE71096123456769 is registered to Alice Dupont but queried as Al Dupont")
    void ibanRegisteredToAliceDupontCloseMatch() {
        // Same registry entry; the controller handles the close-match logic.
    }

    @State("the bank hosting IBAN LU280019400644750000 has not joined the VoP scheme")
    void ibanBankWithNoAccessPoint() {
        // LU280019400644750000 is listed in VopController.NO_AP_IBANS.
    }

    @State("any state")
    void anyState() {
        // Stateless — used for the malformed-IBAN 400 case.
    }
}
