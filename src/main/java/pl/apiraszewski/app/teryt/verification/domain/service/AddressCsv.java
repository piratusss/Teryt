package pl.apiraszewski.app.teryt.verification.domain.service;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * CSV file with an address column. Files saved by Excel in Poland often use semicolons and Windows-1250, so both the
 * separator and the encoding are recognised.
 *
 * @param addressColumn index of the column with addresses
 */
record AddressCsv(List<String> header, List<CSVRecord> rows, int addressColumn, char separator) {

  private static final Set<String> ADDRESS_COLUMNS = Set.of("adres", "address", "rawaddress");
  private static final String BOM = "\uFEFF";

  /**
   * @param column name of the address column; when blank, the column "adres" or "address", or the only one, is used
   * @throws IllegalArgumentException when the file cannot be read or has no such column
   */
  static AddressCsv parse(byte[] file, String column, int maxRows) {
    String text = decode(file);
    if (text.isBlank()) {
      throw new IllegalArgumentException("CSV file is empty");
    }
    char separator = findSeparator(text.lines().findFirst().orElseThrow());
    CSVFormat format = CSVFormat.DEFAULT.builder().setDelimiter(separator).setIgnoreEmptyLines(true).get();
    try (CSVParser parser = format.parse(new StringReader(text))) {
      List<CSVRecord> records = parser.stream().limit(maxRows + 2L).toList();
      List<String> header = records.getFirst().toList().stream().map(String::trim).toList();
      List<CSVRecord> rows = records.subList(1, records.size());
      if (rows.isEmpty()) {
        throw new IllegalArgumentException("CSV file has a header only");
      }
      if (rows.size() > maxRows) {
        throw new IllegalArgumentException("CSV file has more than " + maxRows + " rows");
      }
      return new AddressCsv(header, rows, findColumn(header, column), separator);
    } catch (IOException | java.io.UncheckedIOException e) {
      throw new IllegalArgumentException("File is not a valid CSV: " + e.getMessage(), e);
    }
  }

  private static String decode(byte[] file) {
    String text;
    try {
      text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file)).toString();
    } catch (CharacterCodingException e) {
      text = new String(file, Charset.forName("windows-1250"));
    }
    return text.startsWith(BOM) ? text.substring(1) : text;
  }

  private static char findSeparator(String header) {
    if (header.indexOf(';') >= 0) {
      return ';';
    }
    return header.indexOf('\t') >= 0 ? '\t' : ',';
  }

  private static int findColumn(List<String> header, String column) {
    boolean given = column != null && !column.isBlank();
    for (int i = 0; i < header.size(); i++) {
      String name = header.get(i);
      if (given ? name.equalsIgnoreCase(column.trim()) : ADDRESS_COLUMNS.contains(name.toLowerCase(Locale.ROOT))) {
        return i;
      }
    }
    if (!given && header.size() == 1) {
      return 0;
    }
    throw new IllegalArgumentException("Address column not found, available columns: " + String.join(", ", header));
  }
}
