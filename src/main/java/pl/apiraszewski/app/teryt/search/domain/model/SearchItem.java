package pl.apiraszewski.app.teryt.search.domain.model;

import lombok.Builder;

@Builder
public record SearchItem(
    String codeTerc,
    String codeSimc,
    String codeSimcPod,
    String name,
    String levelName,
    String districtName,
    String voivodeshipName,
    String communeName,
    String source
) {
}
