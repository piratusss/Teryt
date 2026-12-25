package pl.apiraszewski.app.teryt.postcode.domain.service;

import org.springframework.data.domain.SliceImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.postcode.domain.mapper.PostCodeEntityMapper;
import pl.apiraszewski.app.teryt.postcode.domain.model.PostCodeDetails;
import pl.apiraszewski.app.teryt.postcode.domain.model.entity.PostCodeProjection;
import pl.apiraszewski.app.teryt.postcode.domain.model.repository.PostCodeRepository;

import java.time.Year;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * This class provides methods to retrieve PostCodeDetails based on post code and year.
 */
@Slf4j
@Service
@AllArgsConstructor
public class PostCodeService {

    private final PostCodeRepository repository;
    private final PostCodeEntityMapper postCodeEntityMapper;

    /**
     * Retrieves a set of PostCodeDetails based on the given post code and an optional year.
     *
     * @param postCode The post code to search for.
     * @param year     (Optional) The year to filter the results. If not provided, the current year is used.
     * @return A set of PostCodeDetails that match the given post code and year (if provided).
     */
    public Set<PostCodeDetails> getByPostCode(final String postCode, final Optional<Year> year) {
        if (postCode == null || StringUtils.isEmpty(postCode)) {
            return Collections.emptySet();
        }
        List<PostCodeProjection> byIdPostCodeAndIdYear = repository.findByIdPostCodeAndIdYear(postCode, getYear(year));
        Set<PostCodeDetails> collect = byIdPostCodeAndIdYear.stream().map(postCodeEntityMapper::toPostCodeDetails).collect(Collectors.toSet());
        return collect;
    }

    /**
     * Retrieves a set of PostCodeDetails based on the given post code and an optional year.
     *
     * @param postCode The post code to search for.
     * @param year     (Optional) The year to filter the results. If not provided, the current year is used.
     * @param pageable The page to return.
     * @return A page of PostCodeDetails that match the given post code and year (if provided).
     */
    public Slice<PostCodeDetails> searchByPostCode(final String postCode, final Optional<Year> year, final Pageable pageable) {
        if (postCode == null || StringUtils.isEmpty(postCode)) {
            return new SliceImpl<>(List.of(), pageable, false);
        }
        return repository.searchByIdPostCodeAndIdYear(postCode, getYear(year), pageable).map(postCodeEntityMapper::toPostCodeDetails);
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
                if (allYearOrderByYear != null && !allYearOrderByYear.isEmpty()) {
                    year = Year.of(allYearOrderByYear.get(allYearOrderByYear.size() - 1));
                }
            }
        }
        return year;
    }
}
