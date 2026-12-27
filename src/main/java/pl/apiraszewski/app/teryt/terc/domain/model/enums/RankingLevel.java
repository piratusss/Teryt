package pl.apiraszewski.app.teryt.terc.domain.model.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Level of ranked units; communes do not include parts of communes and city districts. */
@Getter
@RequiredArgsConstructor
public enum RankingLevel {
  VOIVODESHIP(2), DISTRICT(4), COMMUNE(7);

  private final int codeLength;
}
