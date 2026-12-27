package pl.apiraszewski.app.teryt.sync.domain.service;

import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import pl.apiraszewski.app.teryt.history.domain.model.Register;
import pl.apiraszewski.app.teryt.infrastructure.config.SyncProperties;
import pl.apiraszewski.app.teryt.infrastructure.exception.SourceUnavailableException;
import pl.apiraszewski.app.teryt.sync.domain.model.RegisterFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Reads official sources. The addresses come only from the configuration, never from a request.
 */
@Component
public class SourceClient {

  private static final int MAX_DOWNLOAD_BYTES = 64 * 1024 * 1024;
  private static final int MAX_CSV_BYTES = 256 * 1024 * 1024;
  private static final ZoneId POLAND = ZoneId.of("Europe/Warsaw");
  private static final Pattern INPUT = Pattern.compile("<input\\b[^>]*>");
  private static final Pattern ATTRIBUTE = Pattern.compile("\\b(type|name|value)=\"([^\"]*)\"");
  private static final Pattern FILE_DATE = Pattern.compile("_(\\d{4}-\\d{2}-\\d{2})\\.csv$");

  private final SyncProperties properties;
  private final HttpClient httpClient = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(20))
      .followRedirects(HttpClient.Redirect.NORMAL)
      .build();

  public SourceClient(SyncProperties properties) {
    this.properties = properties;
  }

  /** Date of a file from its HTTP header, without downloading it. */
  public LocalDate findFileDate(String url) {
    HttpResponse<Void> response = send(HttpRequest.newBuilder(URI.create(url)).method("HEAD", HttpRequest.BodyPublishers.noBody()),
        BodyHandlers.discarding());
    return response.headers().firstValue("Last-Modified")
        .map(value -> ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).withZoneSameInstant(POLAND).toLocalDate())
        .orElseThrow(() -> new SourceUnavailableException("The source gives no date of the file"));
  }

  /**
   * Downloads the current file of a register. The page of GUS returns files only in response to its form, so the form is
   * sent like by its "Pobierz" button.
   */
  public RegisterFile downloadRegister(Register register) {
    URI page = URI.create(properties.getEterytUrl());
    HttpResponse<byte[]> form = send(HttpRequest.newBuilder(page), limited());
    Map<String, String> fields = readFields(new String(form.body(), StandardCharsets.UTF_8));
    fields.put("__EVENTTARGET", "ctl00$body$B" + register + "UrzedowyPobierz");
    fields.put("__EVENTARGUMENT", "");
    String body = fields.entrySet().stream()
        .map(field -> encode(field.getKey()) + "=" + encode(field.getValue()))
        .collect(Collectors.joining("&"));

    HttpResponse<byte[]> file = send(HttpRequest.newBuilder(page)
        .header("Content-Type", "application/x-www-form-urlencoded")
        .POST(HttpRequest.BodyPublishers.ofString(body)), limited());
    return unzip(register, file.body());
  }

  private <T> HttpResponse<T> send(HttpRequest.Builder request, HttpResponse.BodyHandler<T> handler) {
    try {
      HttpResponse<T> response = httpClient.send(request.timeout(properties.getTimeout()).build(), handler);
      if (response.statusCode() != 200) {
        throw new SourceUnavailableException("The source responded with status " + response.statusCode());
      }
      return response;
    } catch (IOException e) {
      throw new SourceUnavailableException("The source is not available: " + e.getClass().getSimpleName(), e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new SourceUnavailableException("The check was interrupted", e);
    }
  }

  private static HttpResponse.BodyHandler<byte[]> limited() {
    return BodyHandlers.limiting(BodyHandlers.ofByteArray(), MAX_DOWNLOAD_BYTES);
  }

  private static Map<String, String> readFields(String html) {
    Map<String, String> fields = new LinkedHashMap<>();
    Matcher input = INPUT.matcher(html);
    while (input.find()) {
      Map<String, String> attributes = ATTRIBUTE.matcher(input.group()).results()
          .collect(Collectors.toMap(match -> match.group(1), match -> match.group(2), (first, second) -> first));
      String type = attributes.getOrDefault("type", "text");
      if (attributes.containsKey("name") && (type.equals("hidden") || type.equals("text"))) {
        fields.put(attributes.get("name"), HtmlUtils.htmlUnescape(attributes.getOrDefault("value", "")));
      }
    }
    return fields;
  }

  private static RegisterFile unzip(Register register, byte[] archive) {
    try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
      for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
        Matcher date = FILE_DATE.matcher(entry.getName());
        if (date.find() && entry.getName().startsWith(register.name())) {
          return new RegisterFile(LocalDate.parse(date.group(1)), readLimited(zip));
        }
      }
    } catch (IOException e) {
      throw new SourceUnavailableException("The archive from GUS cannot be read", e);
    }
    throw new SourceUnavailableException("GUS did not return a " + register + " file; its page may have changed");
  }

  private static byte[] readLimited(InputStream input) throws IOException {
    byte[] bytes = input.readNBytes(MAX_CSV_BYTES);
    if (input.read() != -1) {
      throw new IOException("The file is larger than expected");
    }
    return bytes;
  }

  private static String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }
}
