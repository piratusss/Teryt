package pl.apiraszewski.app.teryt.sync.domain.service;

import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.apache.commons.io.input.BOMInputStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.apiraszewski.app.teryt.history.domain.model.Register;
import pl.apiraszewski.app.teryt.infrastructure.config.SyncProperties;
import pl.apiraszewski.app.teryt.sync.domain.model.RegisterDiff;
import pl.apiraszewski.app.teryt.sync.domain.model.RegisterDiff.Difference;
import pl.apiraszewski.app.teryt.sync.domain.model.RegisterDiff.Kind;
import pl.apiraszewski.app.teryt.sync.domain.model.repository.RegisterStateRepository;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Compares a register file with the current data without changing anything.
 */
@Service
@RequiredArgsConstructor
public class RegisterDiffService {

  /** Examples of each kind of difference. */
  static final int MAX_EXAMPLES = 20;
  private static final int VERSION_LENGTH = 16;

  private final RegisterStateRepository repository;
  private final SyncProperties properties;

  private record FileContent(int year, Map<String, String> records) {
  }

  @Transactional(readOnly = true)
  public RegisterDiff compare(Register register, byte[] csv) {
    FileContent file = readFile(register, csv);
    Map<String, String> current = repository.findCurrent(register);

    Map<Kind, Integer> counts = new EnumMap<>(Kind.class);
    List<Difference> examples = new ArrayList<>();
    file.records().forEach((key, incoming) -> {
      String existing = current.remove(key);
      if (existing == null) {
        add(counts, examples, new Difference(Kind.ADDED, key, null, incoming));
      } else if (!existing.equals(incoming)) {
        add(counts, examples, new Difference(Kind.CHANGED, key, existing, incoming));
      }
    });
    // the remaining records are missing in the file
    int unchangedOrChanged = file.records().size() - counts.getOrDefault(Kind.ADDED, 0);
    int currentRecords = unchangedOrChanged + current.size();
    new TreeMap<>(current).forEach((key, existing) -> add(counts, examples, new Difference(Kind.REMOVED, key, existing, null)));

    int differences = counts.values().stream().mapToInt(Integer::intValue).sum();
    double percent = currentRecords == 0 ? 0 : 100.0 * differences / currentRecords;
    return new RegisterDiff(register.name(), versionOf(csv), file.year(), currentRecords, file.records().size(),
        counts.getOrDefault(Kind.ADDED, 0), counts.getOrDefault(Kind.CHANGED, 0), counts.getOrDefault(Kind.REMOVED, 0),
        Math.round(percent * 100) / 100.0, percent > properties.getMaxChangePercent(), examples);
  }

  private static void add(Map<Kind, Integer> counts, List<Difference> examples, Difference difference) {
    if (counts.merge(difference.kind(), 1, Integer::sum) <= MAX_EXAMPLES) {
      examples.add(difference);
    }
  }

  private static FileContent readFile(Register register, byte[] csv) {
    try (var reader = new InputStreamReader(
        BOMInputStream.builder().setInputStream(new ByteArrayInputStream(csv)).get(), StandardCharsets.UTF_8)) {
      Map<String, String> records = new TreeMap<>();
      Integer year = null;
      for (CSVRecord row : CSVFormat.newFormat(';').withFirstRecordAsHeader().withIgnoreEmptyLines().parse(reader)) {
        if (!row.isConsistent()) {
          throw new IllegalArgumentException("Row %d of the %s file is incomplete".formatted(row.getRecordNumber() + 1, register));
        }
        if (year == null) {
          year = Integer.valueOf(row.get("STAN_NA").substring(0, 4));
        }
        switch (register) {
          case TERC -> records.put(code(row, "RODZ"), String.join(" | ", row.get("NAZWA"), row.get("NAZWA_DOD")));
          case SIMC -> records.put(row.get("SYM") + "_" + row.get("SYMPOD"),
              String.join(" | ", row.get("NAZWA"), code(row, "RODZ_GMI"), row.get("RM"), row.get("MZ")));
          case ULIC -> records.put(row.get("SYM") + "_" + row.get("SYM_UL"),
              String.join(" | ", row.get("CECHA"), row.get("NAZWA_1"), row.get("NAZWA_2").strip(), code(row, "RODZ_GMI")));
        }
      }
      if (year == null) {
        throw new IllegalArgumentException("The " + register + " file has no records");
      }
      return new FileContent(year, records);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (IndexOutOfBoundsException | NumberFormatException e) {
      throw new IllegalArgumentException("Column STAN_NA of the " + register + " file has no date", e);
    }
  }

  private static String code(CSVRecord row, String categoryColumn) {
    return (row.get("WOJ") + row.get("POW") + row.get("GMI") + row.get(categoryColumn)).strip();
  }

  private static String versionOf(byte[] csv) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(csv)).substring(0, VERSION_LENGTH);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
