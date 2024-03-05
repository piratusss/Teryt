package pl.apiraszewski.app.teryt.postcode.domain.service;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.postcode.domain.mapper.PostCodeEntityMapper;
import pl.apiraszewski.app.teryt.postcode.domain.model.PostCodeDetails;
import pl.apiraszewski.app.teryt.postcode.domain.model.enitty.PostCodeProjection;
import pl.apiraszewski.app.teryt.postcode.domain.model.repository.PostCodeRepository;

import java.time.Year;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@AllArgsConstructor
public class PostCodeService {

    private final PostCodeRepository repository;
    private final PostCodeEntityMapper postCodeEntityMapper;

    public Set<PostCodeDetails> getByPostCode(final String postCode, final Optional<Year> year) {
        if (postCode == null || StringUtils.isEmpty(postCode)) {
            return Collections.EMPTY_SET;
        }
        List<PostCodeProjection> byIdPostCodeAndIdYear = repository.findByIdPostCodeAndIdYear(postCode, getYear(year));
        Set<PostCodeDetails> collect = byIdPostCodeAndIdYear.stream().map(postCodeEntityMapper::toPostCodeDetails).collect(Collectors.toSet());
        return collect;

    }
    public Set<PostCodeDetails> searchByPostCode(final String postCode, final Optional<Year> year) {
        if (postCode == null || StringUtils.isEmpty(postCode)) {
            return Collections.EMPTY_SET;
        }
        List<PostCodeProjection> byIdPostCodeAndIdYear = repository.searchByIdPostCodeAndIdYear(postCode, getYear(year));
        Set<PostCodeDetails> collect = byIdPostCodeAndIdYear.stream().map(postCodeEntityMapper::toPostCodeDetails).collect(Collectors.toSet());
        return collect;

    }


    private Year getYear(final Optional<Year> optionalYear) {
        Year year = Year.now();
        if (optionalYear.isPresent()) {
            if (!repository.existsByIdYear(optionalYear.get())) {
                throw new YearDataNotExistsException("Not found data in POSTCODE for year: " + optionalYear.get(), UUID.randomUUID());
            } else {
                year = optionalYear.get();
            }
        } else {
            if (!repository.existsByIdYear(year)) {
                List<Integer> allYearOrderByYear = repository.getAllYearOrderByYear();
                year = Year.of(allYearOrderByYear.get(0));
            }
        }
        return year;
    }
}
