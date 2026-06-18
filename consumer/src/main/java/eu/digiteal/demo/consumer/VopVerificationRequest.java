package eu.digiteal.demo.consumer;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class VopVerificationRequest {

    private String iban;
    private String name;
    private Identifier identifier;

    @Data
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Identifier {
        private String type;
        private String value;
    }
}
