package pl.apiraszewski.app.teryt.border.domain.service;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.border.domain.mapper.BorderEntityToBorderMapper;
import pl.apiraszewski.app.teryt.border.domain.model.Border;
import pl.apiraszewski.app.teryt.border.domain.model.entity.BorderEntity;
import pl.apiraszewski.app.teryt.border.domain.model.repository.BorderRepository;
import pl.apiraszewski.app.teryt.infrastructure.config.CacheStore;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;

import java.time.Year;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@AllArgsConstructor
@Slf4j
public class BorderService {

  private final BorderRepository borderRepository;

  private final TercService tercService;

  private final BorderEntityToBorderMapper borderEntityToBorderMapper;

  private final CacheStore<List<Border>> voivodeshipsBorderCache;

  public List<Border> voivodeships(Optional<Year> optionalYear) {

    Set<TercDetails> voivodeships = tercService.voivodeships(optionalYear);
    Set<TercCode> collect = voivodeships.stream()
        .map(TercDetails::code)
        .collect(Collectors.toSet());
    List<BorderEntity> byTercCodeIn = borderRepository.findByTercCodeIn(collect);
    return borderEntityToBorderMapper.mapBorderEntityToBorder(byTercCodeIn);
  }

  public List<Border> districts(@NotNull TercCode tercCode, Optional<Year> optionalYear) {
    Set<TercDetails> districts = tercService.districts(tercCode, optionalYear);
    Set<TercCode> collect = districts.stream()
        .map(TercDetails::code)
        .collect(Collectors.toSet());
    List<BorderEntity> byTercCodeIn = borderRepository.findByTercCodeIn(collect);
    return borderEntityToBorderMapper.mapBorderEntityToBorder(byTercCodeIn);
  }

  public List<Border> communes(@NotNull TercCode tercCode, Optional<Year> optionalYear) {
    Set<TercDetails> communes = tercService.communes(tercCode, optionalYear, false);
    Set<TercCode> collect = communes.stream()
        .map(TercDetails::code)
        .collect(Collectors.toSet());
    List<BorderEntity> byTercCodeIn = borderRepository.findByTercCodeIn(collect);
    return borderEntityToBorderMapper.mapBorderEntityToBorder(byTercCodeIn);
  }

  public Border getByTercCode(TercCode tercCode, Optional<Year> optionalYear) {
    TercDetails byTercCode = tercService.getByTercCode(tercCode, optionalYear);
    List<BorderEntity> borderEntities = borderRepository.findByTercCodeIn(Collections.singleton(byTercCode.code()));
    return borderEntityToBorderMapper.mapBorderEntityToBorder(borderEntities.get(0));
  }

  public String findByTercCode(String tercCode, Optional<Year> optionalYear) {
    List<BorderEntity> borderEntities = borderRepository.findByTercCode(tercCode);
    if (borderEntities != null && !borderEntities.isEmpty()) {
      return borderEntities.get(0).getTercCode().code();
    }
    return null;
  }

}
