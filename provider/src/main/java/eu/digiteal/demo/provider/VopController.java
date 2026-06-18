package eu.digiteal.demo.provider;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class VopController {

    // Simulated registry: IBAN -> account holder name
    private static final Map<String, String> REGISTRY = Map.of(
            "BE71096123456769", "Alice Dupont",
            "BE68539007547034", "Bob Martin"
    );

    // IBANs whose banks haven't joined the VoP scheme
    private static final java.util.Set<String> NO_AP_IBANS = java.util.Set.of(
            "LU280019400644750000"
    );

    @PostMapping("/ibanAccountHolderVerification")
    public ResponseEntity<?> verifyAccountHolder(@RequestBody VopRequest request) {
        String iban = request.getIban();

        if (iban == null || !iban.matches("[A-Z]{2}[0-9]{2}[A-Z0-9]{1,30}")) {
            return ResponseEntity.badRequest().body(Map.of(
                    "errorCode", "INVALID_IBAN",
                    "message", "The provided IBAN is not valid"
            ));
        }

        if (NO_AP_IBANS.contains(iban)) {
            return ResponseEntity.ok(VopResponse.builder()
                    .vopMatchResult(new VopResponse.VopMatchResult("NO_AP"))
                    .build());
        }

        String registeredName = REGISTRY.get(iban);
        if (registeredName == null) {
            return ResponseEntity.ok(VopResponse.builder()
                    .vopMatchResult(new VopResponse.VopMatchResult("NO_MATCH"))
                    .build());
        }

        String result = determineMatchResult(registeredName, request.getName());

        VopResponse.Builder responseBuilder = VopResponse.builder()
                .vopMatchResult(new VopResponse.VopMatchResult(result))
                .bank(VopResponse.Bank.builder()
                        .bic("BNAGBEBB")
                        .name("BNP Paribas Fortis")
                        .build());

        if ("MATCH".equals(result) || "CLOSE_MATCH".equals(result)) {
            responseBuilder.bankAccountHolder(new VopResponse.BankAccountHolder(registeredName));
        }

        return ResponseEntity.ok(responseBuilder.build());
    }

    private String determineMatchResult(String registered, String provided) {
        if (provided == null) return "NO_MATCH";
        if (registered.equalsIgnoreCase(provided.trim())) return "MATCH";

        // Rudimentary close-match: same last name, first name shortened
        String[] regParts = registered.split(" ");
        String[] provParts = provided.trim().split(" ");
        if (regParts.length >= 2 && provParts.length >= 2
                && regParts[regParts.length - 1].equalsIgnoreCase(provParts[provParts.length - 1])
                && registered.toLowerCase().startsWith(provParts[0].toLowerCase())) {
            return "CLOSE_MATCH";
        }

        return "NO_MATCH";
    }
}
