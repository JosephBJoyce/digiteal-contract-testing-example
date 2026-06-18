package eu.digiteal.demo.provider;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class VopResponse {

    private VopMatchResult vopMatchResult;
    private BankAccountHolder bankAccountHolder;
    private Bank bank;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VopMatchResult {
        private String result;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BankAccountHolder {
        private String name;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Bank {
        private String bic;
        private String name;
    }
}
