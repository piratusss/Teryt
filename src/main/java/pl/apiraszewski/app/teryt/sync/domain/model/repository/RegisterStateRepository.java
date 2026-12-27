package pl.apiraszewski.app.teryt.sync.domain.model.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.history.domain.model.Register;

import java.util.HashMap;
import java.util.Map;

/**
 * Current records of the registers as text, in the form used to compare them with source files.
 */
@Repository
@RequiredArgsConstructor
public class RegisterStateRepository {

  private static final int FETCH_SIZE = 10_000;

  private final JdbcTemplate jdbcTemplate;

  /** Keys and values must be built like in {@code RegisterDiffService.readFile}. */
  public Map<String, String> findCurrent(Register register) {
    String sql = switch (register) {
      case TERC -> "SELECT trim(code), concat_ws(' | ', name, type) FROM terc WHERE year_to IS NULL";
      case SIMC -> "SELECT concat_ws('_', symbol, symbol_pod), concat_ws(' | ', name, trim(code), rm, mz) FROM simc WHERE year_to IS NULL";
      case ULIC -> "SELECT concat_ws('_', sym, sym_ul), concat_ws(' | ', type, name_1, coalesce(name_2, ''), trim(code)) "
          + "FROM ulic WHERE year_to IS NULL";
    };
    Map<String, String> records = new HashMap<>();
    jdbcTemplate.query(connection -> {
      var statement = connection.prepareStatement(sql);
      statement.setFetchSize(FETCH_SIZE);
      return statement;
    }, row -> {
      records.put(row.getString(1), row.getString(2));
    });
    return records;
  }
}
