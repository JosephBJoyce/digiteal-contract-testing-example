package eu.digiteal.demo.consumer;

import lombok.Data;

@Data
public class VopVerificationResponse {

    private VopMatchResult vopMatchResult;
    private BankAccountHolder bankAccountHolder;
    private Bank bank;

    @Data
    public static class VopMatchResult {
        /** MATCH | CLOSE_MATCH | NO_MATCH | NO_AP | VOP_NOT_SUPPORTED | ERROR */
        private String result;
    }

    @Data
    public static class BankAccountHolder {
        private String name;
    }

    @Data
    public static class Bank {
        private String bic;
        private String name;
    }
}
