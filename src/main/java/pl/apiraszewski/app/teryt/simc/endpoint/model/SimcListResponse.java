package pl.apiraszewski.app.teryt.simc.endpoint.model;

import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Builder(toBuilder = false)
public class SimcListResponse {

  public SimcListResponse(List<SimcResponse> items) {
    this.items = items;
  }

  public SimcListResponse() {
    super();
  }

  private List<SimcResponse> items;

}
