package pl.apiraszewski.app.teryt.sync.domain.service;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pl.apiraszewski.app.teryt.history.domain.model.Register;
import pl.apiraszewski.app.teryt.infrastructure.config.SyncProperties;
import pl.apiraszewski.app.teryt.infrastructure.exception.SourceUnavailableException;
import pl.apiraszewski.app.teryt.sync.domain.model.RegisterFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SourceClientTest {

  private static final String FORM = """
      <form method="post"><input type="hidden" name="__VIEWSTATE" id="__VIEWSTATE" value="a+b/c&amp;d==" />
      <input name="ctl00$body$TBData" type="text" value="27 grudnia 2026" id="body_TBData" />
      <input type="submit" name="search" value="Szukaj" /></form>""";

  private final AtomicReference<String> sentForm = new AtomicReference<>();
  private byte[] file;
  private HttpServer server;
  private SourceClient client;
  private String url;

  @BeforeEach
  void startServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/form", exchange -> {
      byte[] response = FORM.getBytes(StandardCharsets.UTF_8);
      if (exchange.getRequestMethod().equals("POST")) {
        sentForm.set(URLDecoder.decode(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8), StandardCharsets.UTF_8));
        response = file;
      }
      exchange.sendResponseHeaders(200, response.length);
      exchange.getResponseBody().write(response);
      exchange.close();
    });
    server.createContext("/file.zip", exchange -> {
      exchange.getResponseHeaders().add("Last-Modified", "Wed, 23 Dec 2026 23:30:00 GMT");
      exchange.sendResponseHeaders(200, -1);
      exchange.close();
    });
    server.start();
    url = "http://localhost:" + server.getAddress().getPort();
    SyncProperties properties = new SyncProperties();
    properties.setEterytUrl(url + "/form");
    client = new SourceClient(properties);
  }

  @AfterEach
  void stopServer() {
    server.stop(0);
  }

  @Test
  void sendsFormOfGusPageAndReadsCsvFromArchive() throws IOException {
    file = zip("TERC_Urzedowy_2026-12-27.xml", "<xml/>", "TERC_Urzedowy_2026-12-27.csv", "WOJ;POW");

    RegisterFile register = client.downloadRegister(Register.TERC);

    assertThat(register.date()).isEqualTo(LocalDate.of(2026, 12, 27));
    assertThat(new String(register.csv(), StandardCharsets.UTF_8)).isEqualTo("WOJ;POW");
    assertThat(sentForm.get()).contains("__VIEWSTATE=a+b/c&d==", "ctl00$body$TBData=27 grudnia 2026",
        "__EVENTTARGET=ctl00$body$BTERCUrzedowyPobierz").doesNotContain("Szukaj");
  }

  @Test
  void rejectsOtherResponsesThanTheRequestedFile() throws IOException {
    file = "<html>Error</html>".getBytes(StandardCharsets.UTF_8);
    assertThatThrownBy(() -> client.downloadRegister(Register.TERC)).isInstanceOf(SourceUnavailableException.class);

    file = zip("SIMC_Urzedowy_2026-12-27.csv", "WOJ");
    assertThatThrownBy(() -> client.downloadRegister(Register.TERC)).isInstanceOf(SourceUnavailableException.class);
  }

  @Test
  void readsDateOfFileInPolishTime() {
    assertThat(client.findFileDate(url + "/file.zip")).isEqualTo(LocalDate.of(2026, 12, 24));
    assertThatThrownBy(() -> client.findFileDate(url + "/missing.zip"))
        .isInstanceOf(SourceUnavailableException.class).hasMessageContaining("404");
  }

  private static byte[] zip(String... namesAndContents) throws IOException {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
      for (int i = 0; i < namesAndContents.length; i += 2) {
        zip.putNextEntry(new ZipEntry(namesAndContents[i]));
        zip.write(namesAndContents[i + 1].getBytes(StandardCharsets.UTF_8));
      }
    }
    return bytes.toByteArray();
  }
}
