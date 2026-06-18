package eu.digiteal.demo.provider;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class VopRequest {
    private String iban;
    private String name;
}
