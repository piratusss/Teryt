package pl.apiraszewski.app.teryt.border.domain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.apiraszewski.app.teryt.border.domain.mapper.BorderEntityToBorderMapper;
import pl.apiraszewski.app.teryt.border.domain.model.repository.BorderRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.service.TercService;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class BorderServiceTest {

    @Mock
    private BorderRepository borderRepository;

    @Mock
    private TercService tercService;

    @Mock
    private BorderEntityToBorderMapper borderEntityToBorderMapper;

    @InjectMocks
    private BorderService borderService;

    @Test
    void shouldRejectInvalidCoordinates() {
        assertThatThrownBy(() -> borderService.findByCoordinates(-91.0, 21.0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> borderService.findByCoordinates(91.0, 21.0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> borderService.findByCoordinates(Double.NaN, 21.0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> borderService.findByCoordinates(52.0, -181.0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> borderService.findByCoordinates(52.0, 181.0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> borderService.findByCoordinates(52.0, Double.POSITIVE_INFINITY))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectInvalidNearbyRadiusAndCoordinates() {
        assertThatThrownBy(() -> borderService.findNearby(52.0, 21.0, 0.0, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> borderService.findNearby(52.0, 21.0, -5.0, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> borderService.findNearby(52.0, 21.0, 500.1, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> borderService.findNearby(52.0, 21.0, Double.NaN, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> borderService.findNearby(95.0, 21.0, 10.0, 10))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectInvalidSimplifyTolerance() {
        TercCode code = new TercCode("0201011");
        assertThatThrownBy(() -> borderService.getByTercCode(code, Optional.empty(), -0.1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> borderService.getByTercCode(code, Optional.empty(), 10.1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> borderService.getByTercCode(code, Optional.empty(), Double.NaN))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
