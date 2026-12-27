package pl.apiraszewski.app.teryt.terc.domain.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.terc.domain.model.NutsUnits;
import pl.apiraszewski.app.teryt.terc.domain.model.PopulationHistory;
import pl.apiraszewski.app.teryt.terc.domain.model.PopulationHistory.YearPopulation;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercRanking;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.RankingLevel;
import pl.apiraszewski.app.teryt.terc.domain.model.enums.RankingMetric;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercStatisticsRepository;

import java.util.List;
import java.util.Optional;

/**
 * Compares units by official figures and links them with European statistics.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TercStatisticsService {

  public static final int MAX_RANKED_UNITS = 100;

  private final TercStatisticsRepository repository;

  /**
   * @param within code of a voivodeship or district that contains the units, {@code null} for the whole country
   */
  public TercRanking rank(RankingLevel level, RankingMetric metric, boolean descending, String within, int limit) {
    String parent = within == null || within.isBlank() ? "" : new TercCode(within).toString();
    if (parent.length() >= level.getCodeLength() || (!parent.isEmpty() && parent.length() != 2 && parent.length() != 4)) {
      throw new IllegalArgumentException("within must be the code of a voivodeship (2 digits) or district (4 digits) that contains the ranked units");
    }
    return repository.rank(level, metric, descending, parent, Math.clamp(limit, 1, MAX_RANKED_UNITS));
  }

  /** Empty when there is no data for the unit. */
  public Optional<PopulationHistory> findPopulation(String tercCode) {
    String code = new TercCode(tercCode).toString();
    List<YearPopulation> years = repository.findPopulation(code);
    return years.isEmpty() ? Optional.empty() : Optional.of(PopulationHistory.of(code, years));
  }

  /** Empty when the unit does not exist. */
  public Optional<NutsUnits> findNuts(String tercCode) {
    String code = new TercCode(tercCode).toString();
    List<NutsUnits.Nuts> nuts3 = repository.findNuts(code, 3);
    return nuts3.isEmpty() ? Optional.empty()
        : Optional.of(new NutsUnits(code, repository.findNuts(code, 1), repository.findNuts(code, 2), nuts3));
  }
}
