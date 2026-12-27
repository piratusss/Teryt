package pl.apiraszewski.app.teryt.search.domain.model;

import java.util.List;

/**
 * First records of a search and the number of all matching ones.
 */
public record FoundRecords<T>(long total, List<T> items) {

  public static <T> FoundRecords<T> none() {
    return new FoundRecords<>(0, List.of());
  }
}
