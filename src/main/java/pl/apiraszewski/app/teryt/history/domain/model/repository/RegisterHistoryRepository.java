package pl.apiraszewski.app.teryt.history.domain.model.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pl.apiraszewski.app.teryt.history.domain.model.ChangeType;
import pl.apiraszewski.app.teryt.history.domain.model.RecordVersion;
import pl.apiraszewski.app.teryt.history.domain.model.Register;
import pl.apiraszewski.app.teryt.history.domain.model.RegisterChange;
import pl.apiraszewski.app.teryt.history.domain.model.RelatedUnit;

import java.util.ArrayList;
import java.util.List;

/**
 * Compares versions of register records. All SQL fragments are constants of this class; values are always bound.
 */
@Repository
@RequiredArgsConstructor
public class RegisterHistoryRepository {

  private final JdbcTemplate jdbcTemplate;

  /** Columns of a register under common names. {@code detail} holds what counts as a change other than the name. */
  private static String columns(Register register) {
    return switch (register) {
      case TERC -> "TRIM(code) AS code, NULL::text AS simc, TRIM(code) AS terc_code, name::text AS name, type::text AS type, "
          + "type::text AS detail, voivodeship, year_from, year_to FROM terc";
      case SIMC -> "symbol::text AS code, NULL::text AS simc, code::text AS terc_code, name::text AS name, rm::text AS type, "
          + "concat_ws('|', code, rm, mz, symbol_pod) AS detail, voivodeship, year_from, year_to FROM simc";
      case ULIC -> "sym_ul::text AS code, sym::text AS simc, code::text AS terc_code, "
          + "TRIM(concat_ws(' ', NULLIF(name_2, ''), name_1)) AS name, type::text AS type, "
          + "concat_ws('|', code, type) AS detail, voivodeship, year_from, year_to FROM ulic";
    };
  }

  private static String keyColumn(Register register) {
    return switch (register) {
      case TERC -> "code = CAST(? AS CHAR(7))";
      case SIMC -> "symbol = ?";
      case ULIC -> "sym_ul = ?";
    };
  }

  public List<Integer> findYears(Register register) {
    return jdbcTemplate.queryForList("SELECT year FROM " + register.name().toLowerCase() + "_year ORDER BY year", Integer.class);
  }

  /** @param simc locality of a street, {@code null} for other registers */
  public List<RecordVersion> findVersions(Register register, String code, String simc) {
    String sql = "SELECT " + columns(register) + " WHERE " + keyColumn(register) + (simc == null ? "" : " AND sym = ?")
        + " ORDER BY year_from, simc, terc_code";
    Object[] args = simc == null ? new Object[]{code} : new Object[]{code, simc};
    return jdbcTemplate.query(sql, (row, index) -> new RecordVersion(row.getString("code"), row.getString("simc"),
        row.getString("terc_code"), row.getString("name"), row.getString("type"), row.getInt("year_from"),
        row.getObject("year_to", Integer.class)), args);
  }

  /**
   * Compares the state of a register in two imported years.
   *
   * @param voivodeship two digits, {@code null} for the whole country
   * @param type        kind of change, {@code null} for all
   */
  public Slice<RegisterChange> findChanges(Register register, int from, int to, String voivodeship, ChangeType type, Pageable pageable) {
    String state = "SELECT " + columns(register) + " WHERE year_from <= ? AND (year_to IS NULL OR year_to >= ?)";
    List<Object> args = new ArrayList<>(List.of(from, from, to, to));
    String filter = "";
    if (voivodeship != null) {
      filter += " AND ? IN (before_voivodeship, after_voivodeship)";
      args.add(voivodeship);
    }
    if (type != null) {
      filter += " AND change = ?";
      args.add(type.name());
    }
    args.add(pageable.getPageSize() + 1);
    args.add(pageable.getOffset());
    List<RegisterChange> rows = jdbcTemplate.query("""
        WITH before AS MATERIALIZED (%1$s), after AS MATERIALIZED (%1$s),
        changes AS (
            SELECT coalesce(b.code, a.code) AS code, coalesce(b.simc, a.simc) AS simc,
                   CASE WHEN b.code IS NULL THEN 'ADDED' WHEN a.code IS NULL THEN 'REMOVED'
                        WHEN a.name <> b.name THEN 'RENAMED' ELSE 'MODIFIED' END AS change,
                   b.terc_code AS before_terc, b.name AS before_name, b.type AS before_type, b.voivodeship AS before_voivodeship,
                   a.terc_code AS after_terc, a.name AS after_name, a.type AS after_type, a.voivodeship AS after_voivodeship
            FROM before b
            FULL JOIN after a ON a.code = b.code AND coalesce(a.simc, '') = coalesce(b.simc, '')
            WHERE b.code IS NULL OR a.code IS NULL OR a.name <> b.name OR a.detail <> b.detail
        )
        SELECT * FROM changes WHERE true%2$s
        ORDER BY coalesce(after_terc, before_terc), code, simc LIMIT ? OFFSET ?
        """.formatted(state, filter), (row, index) -> {
      ChangeType change = ChangeType.valueOf(row.getString("change"));
      return new RegisterChange(change, row.getString("code"), row.getString("simc"),
          change == ChangeType.ADDED ? null
              : new RegisterChange.State(row.getString("before_terc"), row.getString("before_name"), row.getString("before_type")),
          change == ChangeType.REMOVED ? null
              : new RegisterChange.State(row.getString("after_terc"), row.getString("after_name"), row.getString("after_type")));
    }, args.toArray());
    boolean hasNext = rows.size() > pageable.getPageSize();
    return new SliceImpl<>(hasNext ? rows.subList(0, pageable.getPageSize()) : rows, pageable, hasNext);
  }

  /** Units first seen in the year after the given TERC code disappeared. */
  public List<RelatedUnit> findSuccessors(String code, String name, int lastYear) {
    return findRelated("""
        t.year_from = (SELECT min(year) FROM terc_year WHERE year > ?)
          AND NOT EXISTS (SELECT 1 FROM terc p WHERE p.code = t.code AND p.year_from < t.year_from AND p.year_to = ?)
        """, "t.year_from", code, name, lastYear);
  }

  /** Units last seen in the year before the given TERC code appeared. */
  public List<RelatedUnit> findPredecessors(String code, String name, int firstYear) {
    int previousYear = firstYear - 1;
    return findRelated("""
        t.year_to = ?
          AND NOT EXISTS (SELECT 1 FROM terc n WHERE n.code = t.code AND n.year_from = ? + 1)
        """, "t.year_to", code, name, previousYear);
  }

  /**
   * The parts of a commune (last digit 4 and 5) follow the commune, so the same number is enough to link them. Without
   * such a unit, a unit of the same level and name in the same voivodeship is only a probable link.
   */
  private List<RelatedUnit> findRelated(String condition, String yearColumn, String code, String name, int year) {
    String select = "SELECT TRIM(t.code) AS code, t.name, t.type, " + yearColumn + " AS year FROM terc t WHERE " + condition;
    if (code.length() == 7) {
      List<RelatedUnit> sameNumber = query(select + " AND TRIM(t.code) <> ? AND TRIM(t.code) LIKE ? ORDER BY t.code", true,
          year, year, code, code.substring(0, 6) + "%");
      if (!sameNumber.isEmpty()) {
        return sameNumber;
      }
    }
    return query(select + " AND TRIM(t.code) <> ? AND lower(t.name) = lower(?) AND length(TRIM(t.code)) = ? AND left(t.code, 2) = ? "
        + "ORDER BY t.code", false, year, year, code, name, code.length(), code.substring(0, 2));
  }

  private List<RelatedUnit> query(String sql, boolean certain, Object... args) {
    return jdbcTemplate.query(sql, (row, index) -> new RelatedUnit(row.getString("code"), row.getString("name"),
        row.getString("type"), row.getInt("year"), certain), args);
  }
}
