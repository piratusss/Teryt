package pl.apiraszewski.app.teryt.history.endpoint;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Slice;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.common.util.SearchPaging;
import pl.apiraszewski.app.teryt.history.domain.model.ChangeType;
import pl.apiraszewski.app.teryt.history.domain.model.RecordHistory;
import pl.apiraszewski.app.teryt.history.domain.model.Register;
import pl.apiraszewski.app.teryt.history.domain.model.RegisterChange;
import pl.apiraszewski.app.teryt.history.domain.service.RegisterHistoryService;

import java.util.List;
import java.util.Optional;

@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/history")
@Tag(name = "History", description = "Versions of register codes and differences between years")
public class RegisterHistoryController {

  private final RegisterHistoryService historyService;

  @GetMapping("/terc/{tercCode}")
  @Operation(summary = "Versions of a TERC code with the units that it replaced or that replaced it",
      description = "TERYT does not publish successors, so they are derived; certain=false marks a link by name only.")
  public ResponseEntity<RecordHistory> getTerc(@PathVariable String tercCode) {
    return ResponseEntity.of(historyService.findTerc(tercCode));
  }

  @GetMapping("/simc/{symbol}")
  @Operation(summary = "Versions of a locality")
  public ResponseEntity<RecordHistory> getSimc(@PathVariable String symbol) {
    return ResponseEntity.of(historyService.findSimc(symbol));
  }

  @GetMapping("/ulic/{symbol}")
  @Operation(summary = "Versions of a street in a locality")
  public ResponseEntity<RecordHistory> getUlic(@PathVariable String symbol,
      @Parameter(description = "SIMC symbol of the locality") @RequestParam String simc) {
    return ResponseEntity.of(historyService.findUlic(symbol, simc));
  }

  @GetMapping("/changes")
  @Operation(summary = "Differences of a register between two imported years",
      description = "Compares the newest year with the previous one by default. Header X-Has-Next tells whether another page exists.")
  public ResponseEntity<List<RegisterChange>> getChanges(
      @RequestParam(defaultValue = "TERC") Register register,
      @RequestParam Optional<Integer> from,
      @RequestParam Optional<Integer> to,
      @Parameter(description = "Two-digit voivodeship code") @RequestParam(required = false) String voivodeship,
      @RequestParam(required = false) ChangeType type,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = SearchPaging.DEFAULT_LIMIT) int limit
  ) {
    Slice<RegisterChange> changes = historyService.findChanges(register, from, to, voivodeship, type, SearchPaging.of(page, limit));
    return ResponseEntity.ok().header(SearchPaging.HAS_NEXT_HEADER, String.valueOf(changes.hasNext())).body(changes.getContent());
  }
}
