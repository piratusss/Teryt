package pl.apiraszewski.app.teryt.terc.enpoint.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class CommuneDetailListResponse {
    List<CommuneDetailResponse> items;
}
