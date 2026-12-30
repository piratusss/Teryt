package pl.apiraszewski.app.teryt.verification.domain.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo;
import pl.apiraszewski.app.teryt.common.model.ImportJobInfo.ImportStatus;
import pl.apiraszewski.app.teryt.common.service.ImportJobTracker;
import pl.apiraszewski.app.teryt.infrastructure.config.AddressBatchProperties;
import pl.apiraszewski.app.teryt.infrastructure.exception.ImportInProgressException;
import pl.apiraszewski.app.teryt.verification.domain.model.AddressParseResult;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AddressBatchServiceTest {

  @Mock
  private AddressVerificationService verificationService;

  private final ImportJobTracker jobTracker = new ImportJobTracker();
  private final AddressBatchProperties properties = new AddressBatchProperties();
  private final Deque<Runnable> tasks = new ArrayDeque<>();
  private AddressBatchService service;

  @BeforeEach
  void setUp() {
    properties.setMaxRows(3);
    service = new AddressBatchService(verificationService, jobTracker, properties, tasks::add);
    when(verificationService.parseAndVerifyAddress(anyString())).thenAnswer(call -> result(call.getArgument(0), null));
    when(verificationService.parseAndVerifyAddress("Żółta 1, Łódź")).thenReturn(result("Żółta 1, Łódź", true));
    when(verificationService.parseAndVerifyAddress("Zła 9")).thenReturn(result("Zła 9", false));
  }

  @Test
  void addsResultToEveryRowAndKeepsColumns() throws IOException {
    ImportJobInfo job = run("id;adres\n1;Żółta 1, Łódź\n2;Zła 9\n3;\"Inna; 5\"\n".getBytes(StandardCharsets.UTF_8), null);

    assertThat(job.getStatus()).isEqualTo(ImportStatus.COMPLETED);
    assertThat(job.getMessage()).isEqualTo("Rows: 3, confirmed: 1, not in PRG: 1, not checked: 1");
    List<String> lines = Files.readAllLines(resultOf(job));
    assertThat(lines.get(0)).startsWith("\uFEFFid;adres;teryt_status;teryt_budynek_istnieje;");
    assertThat(lines.get(1)).startsWith("1;Żółta 1, Łódź;OK;tak;").endsWith(";nie");
    assertThat(lines.get(0)).endsWith(";teryt_poprawiono_literowke");
    assertThat(lines.get(2)).startsWith("2;Zła 9;OK;nie;");
    assertThat(lines.get(3)).startsWith("3;\"Inna; 5\";OK;nie sprawdzono;");
    service.deleteResults();
  }

  @Test
  void readsFilesSavedByPolishExcel() throws IOException {
    ImportJobInfo job = run("Klient;Lokalizacja\r\nA;Żółta 1, Łódź\r\n".getBytes(Charset.forName("windows-1250")), "lokalizacja");

    assertThat(Files.readAllLines(resultOf(job)).get(1)).startsWith("A;Żółta 1, Łódź;OK;tak;");
    service.deleteResults();
  }

  @Test
  void wrongRowDoesNotStopTheFile() throws IOException {
    when(verificationService.parseAndVerifyAddress("za długi")).thenThrow(new IllegalArgumentException("too long"));

    ImportJobInfo job = run("adres\nza długi\nZła 9\n".getBytes(StandardCharsets.UTF_8), null);

    assertThat(Files.readAllLines(resultOf(job))).element(1).asString().startsWith("za długi,ERROR,nie sprawdzono");
    assertThat(job.getMessage()).contains("not in PRG: 1, not checked: 1");
    service.deleteResults();
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "adres\n", "id;miasto\n1;Łódź\n", "adres\na\nb\nc\nd\n"})
  void rejectsWrongFiles(String content) {
    assertThatThrownBy(() -> service.start(content.getBytes(StandardCharsets.UTF_8), null)).isInstanceOf(IllegalArgumentException.class);
    assertThat(tasks).isEmpty();
  }

  @Test
  void verifiesOneFileAtATime() {
    byte[] file = "adres\nZła 9\n".getBytes(StandardCharsets.UTF_8);
    ImportJobInfo first = service.start(file, null);

    assertThatThrownBy(() -> service.start(file, null)).isInstanceOf(ImportInProgressException.class);
    assertThat(service.findResult(first.getJobId())).isEmpty();
    tasks.remove().run();
    service.start(file, null);
    service.deleteResults();
  }

  private ImportJobInfo run(byte[] file, String column) {
    ImportJobInfo job = service.start(file, column);
    tasks.remove().run();
    return jobTracker.getJob(job.getJobId()).orElseThrow();
  }

  private Path resultOf(ImportJobInfo job) {
    return service.findResult(job.getJobId()).orElseThrow();
  }

  private static AddressParseResult result(String address, Boolean exists) {
    return AddressParseResult.builder().rawAddress(address).status("OK").buildingExists(exists).build();
  }
}
