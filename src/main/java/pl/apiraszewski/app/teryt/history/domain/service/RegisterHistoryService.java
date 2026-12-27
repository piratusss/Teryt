package pl.apiraszewski.app.teryt.history.domain.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.history.domain.model.ChangeType;
import pl.apiraszewski.app.teryt.history.domain.model.RecordHistory;
import pl.apiraszewski.app.teryt.history.domain.model.RecordVersion;
import pl.apiraszewski.app.teryt.history.domain.model.Register;
import pl.apiraszewski.app.teryt.history.domain.model.RegisterChange;
import pl.apiraszewski.app.teryt.history.domain.model.RelatedUnit;
import pl.apiraszewski.app.teryt.history.domain.model.repository.RegisterHistoryRepository;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Shows how codes of the registers changed over the imported years.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RegisterHistoryService {

  private static final Pattern SYMBOL = Pattern.compile("\\d{5,7}");
  private static final Pattern VOIVODESHIP = Pattern.compile("\\d{2}");

  private final RegisterHistoryRepository repository;

  public Optional<RecordHistory> findTerc(String tercCode) {
    String code = new TercCode(tercCode).toString();
    List<RecordVersion> versions = repository.findVersions(Register.TERC, code, null);
    if (versions.isEmpty()) {
      return Optional.empty();
    }
    RecordVersion first = versions.getFirst();
    RecordVersion last = versions.getLast();
    int oldestYear = repository.findYears(Register.TERC).stream().min(Integer::compare).orElse(first.yearFrom());
    List<RelatedUnit> predecessors = first.yearFrom() <= oldestYear ? List.of()
        : repository.findPredecessors(code, first.name(), first.yearFrom());
    List<RelatedUnit> successors = last.yearTo() == null ? List.of()
        : repository.findSuccessors(code, last.name(), last.yearTo());
    return Optional.of(new RecordHistory(Register.TERC, code, last.yearTo() == null, versions, predecessors, successors));
  }

  public Optional<RecordHistory> findSimc(String symbol) {
    return findSimple(Register.SIMC, symbol, null);
  }

  /** @param simc symbol of the locality, because one street code is used in many of them */
  public Optional<RecordHistory> findUlic(String symbol, String simc) {
    requireSymbol(simc);
    return findSimple(Register.ULIC, symbol, simc);
  }

  /**
   * @param from earlier year, the previous imported one when empty
   * @param to   later year, the newest imported one when empty
   * @throws YearDataNotExistsException when a given year was not imported
   */
  public Slice<RegisterChange> findChanges(Register register, Optional<Integer> from, Optional<Integer> to, String voivodeship,
      ChangeType type, Pageable pageable) {
    if (voivodeship != null && !VOIVODESHIP.matcher(voivodeship).matches()) {
      throw new IllegalArgumentException("voivodeship must have 2 digits");
    }
    List<Integer> years = repository.findYears(register);
    int later = to.or(() -> years.isEmpty() ? Optional.empty() : Optional.of(years.getLast()))
        .orElseThrow(() -> notImported(register, null));
    int earlier = from.or(() -> years.stream().filter(year -> year < later).max(Integer::compare))
        .orElseThrow(() -> new IllegalArgumentException("There is no earlier year to compare with " + later));
    for (int year : new int[]{earlier, later}) {
      if (!years.contains(year)) {
        throw notImported(register, year);
      }
    }
    if (earlier >= later) {
      throw new IllegalArgumentException("from must be earlier than to");
    }
    return repository.findChanges(register, earlier, later, voivodeship, type, pageable);
  }

  private Optional<RecordHistory> findSimple(Register register, String symbol, String simc) {
    requireSymbol(symbol);
    List<RecordVersion> versions = repository.findVersions(register, symbol, simc);
    return versions.isEmpty() ? Optional.empty()
        : Optional.of(new RecordHistory(register, symbol, versions.getLast().yearTo() == null, versions, List.of(), List.of()));
  }

  private static void requireSymbol(String symbol) {
    if (symbol == null || !SYMBOL.matcher(symbol).matches()) {
      throw new IllegalArgumentException("Symbol must have 5 to 7 digits");
    }
  }

  private static YearDataNotExistsException notImported(Register register, Integer year) {
    return new YearDataNotExistsException("Not found data in " + register + (year == null ? "" : " for year: " + year), UUID.randomUUID());
  }
}
