package pl.apiraszewski.app.teryt.search.endpoint.model;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;


@Getter
@Setter
@Builder
public class SearchResponse {

    private String codeTerc;
    private String codeSimc;
    private String codeSimcPod;
    private String name;
    private String levelName;
    private String districtName;
    private String voivodeshipName;
    private String communeName;
    private String source;

}
