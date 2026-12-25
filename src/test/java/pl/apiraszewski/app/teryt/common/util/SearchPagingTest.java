package pl.apiraszewski.app.teryt.common.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SearchPagingTest {

  @ParameterizedTest
  @CsvSource({"-5, 1", "0, 1", "1, 1", "500, 500", "1000, 1000", "1001, 1000", "2147483647, 1000"})
  void limitIsClampedToAllowedRange(int requested, int expected) {
    assertThat(SearchPaging.of(0, requested).getPageSize()).isEqualTo(expected);
  }

  @ParameterizedTest
  @ValueSource(ints = {-1, SearchPaging.MAX_PAGE + 1})
  void pageOutOfRangeIsRejected(int page) {
    assertThatThrownBy(() -> SearchPaging.of(page, 10)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void highestAllowedOffsetFitsInInt() {
    assertThat(SearchPaging.of(SearchPaging.MAX_PAGE, SearchPaging.MAX_LIMIT).getOffset()).isLessThan(Integer.MAX_VALUE);
  }
}
