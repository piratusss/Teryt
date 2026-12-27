package pl.apiraszewski.app.teryt.dataset.endpoint;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.apiraszewski.app.teryt.dataset.domain.model.DatasetInfo;
import pl.apiraszewski.app.teryt.dataset.domain.service.DatasetService;

import java.util.List;

@RequiredArgsConstructor
@RestController
@RequestMapping("/v1/datasets")
@Tag(name = "Datasets", description = "Sources and dates of the served data")
public class DatasetController {

  private final DatasetService datasetService;

  @GetMapping
  @Operation(summary = "List data sets with their source, date, available years and size")
  public List<DatasetInfo> getDatasets() {
    return datasetService.findAll();
  }
}
