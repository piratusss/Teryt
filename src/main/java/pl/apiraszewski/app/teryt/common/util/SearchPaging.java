package pl.apiraszewski.app.teryt.common.util;

import lombok.experimental.UtilityClass;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * Paging rules shared by all public search endpoints.
 */
@UtilityClass
public class SearchPaging {

  public static final String DEFAULT_LIMIT = "500";
  public static final int MAX_LIMIT = 1000;
  public static final int MAX_PAGE = 100_000;
  /** Response header telling whether another page exists. */
  public static final String HAS_NEXT_HEADER = "X-Has-Next";

  /**
   * Limits the page size to 1..{@value #MAX_LIMIT} and rejects page numbers outside 0..{@value #MAX_PAGE}.
   */
  public static Pageable of(int page, int limit) {
    if (page < 0 || page > MAX_PAGE) {
      throw new IllegalArgumentException("page must be between 0 and " + MAX_PAGE);
    }
    return PageRequest.of(page, Math.clamp(limit, 1, MAX_LIMIT));
  }
}
