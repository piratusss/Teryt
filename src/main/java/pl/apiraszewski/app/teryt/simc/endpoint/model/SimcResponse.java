package pl.apiraszewski.app.teryt.simc.endpoint.model;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Builder

public class SimcResponse {
    private String symbol;
    private String name;
    private String tercCode;

    public SimcResponse() {
    }

    public SimcResponse(String symbol, String name, String tercCode) {
        this.symbol = symbol;
        this.name = name;
        this.tercCode = tercCode;
    }
}
