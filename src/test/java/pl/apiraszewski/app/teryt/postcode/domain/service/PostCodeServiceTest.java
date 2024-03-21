package pl.apiraszewski.app.teryt.postcode.domain.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import pl.apiraszewski.app.teryt.infrastructure.exception.YearDataNotExistsException;
import pl.apiraszewski.app.teryt.postcode.domain.mapper.PostCodeEntityMapper;
import pl.apiraszewski.app.teryt.postcode.domain.model.PostCodeDetails;
import pl.apiraszewski.app.teryt.postcode.domain.model.enitty.PostCodeProjection;
import pl.apiraszewski.app.teryt.postcode.domain.model.repository.PostCodeRepository;

import java.time.Year;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class PostCodeServiceTest {

  private final PostCodeRepository repository = Mockito.mock(PostCodeRepository.class);
  private final PostCodeEntityMapper mapper = Mockito.mock(PostCodeEntityMapper.class);
  private final PostCodeService underTest = new PostCodeService(repository, mapper);

  @Test
  void testGetByPostCodeWhenPostCodeNotNullAndNoYear() {

    // given
    String postCode = "12345";
    PostCodeProjection projection = Mockito.mock(PostCodeProjection.class);
    when(repository.findByIdPostCodeAndIdYear(postCode, Year.now())).thenReturn(Collections.singletonList(projection));

    PostCodeDetails details = Mockito.mock(PostCodeDetails.class);
    when(mapper.toPostCodeDetails(projection)).thenReturn(details);
    when(repository.existsByIdYear(Year.now())).thenReturn(true);

    // when
    Set<PostCodeDetails> actual = underTest.getByPostCode(postCode, Optional.empty());

    // then
    assertTrue(actual.contains(details));
  }

  @Test
  void testThrownYearDataNotExistsExceptionByPostCodeWhenPostCodeNotNullAndYearPresent() {

    // given
    String postCode = "12345";
    Year year = Year.now().minusYears(1);
    PostCodeProjection projection = Mockito.mock(PostCodeProjection.class);
    when(repository.findByIdPostCodeAndIdYear(postCode, year)).thenReturn(Collections.singletonList(projection));

    PostCodeDetails details = Mockito.mock(PostCodeDetails.class);
    when(mapper.toPostCodeDetails(projection)).thenReturn(details);

    // when

    YearDataNotExistsException thrown = assertThrows(
        YearDataNotExistsException.class,
        () -> underTest.getByPostCode(postCode, Optional.of(year)),
        "Expected doThing() to throw, but it didn't"
    );

    assertTrue(thrown.getMessage().contains("Not found data in POSTCODE for year: 2023"));

  }

  @Test
  void testReturnEmptySetWhenPostCodeIsNull() {

    // when
    Set<PostCodeDetails> actual = underTest.getByPostCode(null, Optional.empty());

    // then
    assertTrue(actual.isEmpty());
  }

  @Test
  void testReturnEmptySetWhenPostCodeIsEmpty() {

    // when
    Set<PostCodeDetails> actual = underTest.getByPostCode("", Optional.empty());

    // then
    assertTrue(actual.isEmpty());
  }
}
