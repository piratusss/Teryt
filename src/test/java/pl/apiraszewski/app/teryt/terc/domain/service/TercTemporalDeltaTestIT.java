package pl.apiraszewski.app.teryt.terc.domain.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import pl.apiraszewski.app.teryt.BaseIT;
import pl.apiraszewski.app.teryt.infrastructure.exception.NewerYearImportedException;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;
import pl.apiraszewski.app.teryt.terc.domain.model.TercDetails;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercRepository;
import pl.apiraszewski.app.teryt.terc.domain.model.repository.TercYearRepository;

import java.io.StringReader;
import java.time.Year;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import pl.apiraszewski.app.teryt.terc.domain.model.entity.TercEntity;

class TercTemporalDeltaTestIT extends BaseIT {

    @Autowired
    private TercImportService importService;

    @Autowired
    private TercService tercService;

    @Autowired
    private TercRepository tercRepository;

    @Autowired
    private TercYearRepository tercYearRepository;

    @Test
    void testDeltaImportAndTemporalQuerying() throws Exception {
        // Initial CSV for 2052 with 3 records:
        // 1) 9901011 - "Wieś A" (gmina wiejska)
        // 2) 9901021 - "Miasto B" (miasto)
        // 3) 9901031 - "Do Usuniecia C" (gmina wiejska)
        String csv2052 = "WOJ;POW;GMI;RODZ;NAZWA;NAZWA_DOD;STAN_NA\n" +
                "99;01;01;1;Wieś A;gmina wiejska;2052-01-01\n" +
                "99;01;02;1;Miasto B;miasto;2052-01-01\n" +
                "99;01;03;1;Do Usuniecia C;gmina wiejska;2052-01-01\n";

        importService.importTerc(new StringReader(csv2052));

        Assertions.assertTrue(tercYearRepository.existsById(Year.of(2052)));
        TercDetails wiesA2052 = tercService.getByTercCode(new TercCode("9901011"), Optional.of(Year.of(2052)));
        Assertions.assertNotNull(wiesA2052);
        Assertions.assertEquals("Wieś A", wiesA2052.name());

        // Delta CSV for 2055:
        // 1) 9901011 - Unchanged ("Wieś A")
        // 2) 9901021 - Modified name ("Miasto B Nowe")
        // 3) 9901031 - Deleted (missing in 2055)
        // 4) 9901041 - New record ("Nowa Gmina D")
        String csv2055 = "WOJ;POW;GMI;RODZ;NAZWA;NAZWA_DOD;STAN_NA\n" +
                "99;01;01;1;Wieś A;gmina wiejska;2055-01-01\n" +
                "99;01;02;1;Miasto B Nowe;miasto;2055-01-01\n" +
                "99;01;04;1;Nowa Gmina D;gmina wiejska;2055-01-01\n";

        importService.importTerc(new StringReader(csv2055));

        Assertions.assertTrue(tercYearRepository.existsById(Year.of(2055)));

        // Verification 1: Unchanged record (9901011) has only 1 row in DB across both years
        long wiesACount = tercRepository.findAll().stream()
                .filter(e -> e.getCode().code().equals("9901011"))
                .count();
        Assertions.assertEquals(1, wiesACount, "Unchanged record should not be duplicated");

        TercDetails wiesAIn2052 = tercService.getByTercCode(new TercCode("9901011"), Optional.of(Year.of(2052)));
        TercDetails wiesAIn2055 = tercService.getByTercCode(new TercCode("9901011"), Optional.of(Year.of(2055)));
        Assertions.assertEquals("Wieś A", wiesAIn2052.name());
        Assertions.assertEquals("Wieś A", wiesAIn2055.name());

        // Verification 2: Modified record (9901021) has 2 versions (old valid in 2052, new in 2055)
        TercDetails miastoBIn2052 = tercService.getByTercCode(new TercCode("9901021"), Optional.of(Year.of(2052)));
        TercDetails miastoBIn2055 = tercService.getByTercCode(new TercCode("9901021"), Optional.of(Year.of(2055)));
        Assertions.assertEquals("Miasto B", miastoBIn2052.name());
        Assertions.assertEquals("Miasto B Nowe", miastoBIn2055.name());

        // Verification 3: Deleted record (9901031) exists in 2052 but not in 2055
        TercDetails deletedIn2052 = tercService.getByTercCode(new TercCode("9901031"), Optional.of(Year.of(2052)));
        TercDetails deletedIn2055 = tercService.getByTercCode(new TercCode("9901031"), Optional.of(Year.of(2055)));
        Assertions.assertNotNull(deletedIn2052);
        Assertions.assertNull(deletedIn2055);

        // Verification 4: New record (9901041) exists in 2055 but not in 2052
        TercDetails newIn2052 = tercService.getByTercCode(new TercCode("9901041"), Optional.of(Year.of(2052)));
        TercDetails newIn2055 = tercService.getByTercCode(new TercCode("9901041"), Optional.of(Year.of(2055)));
        Assertions.assertNull(newIn2052);
        Assertions.assertNotNull(newIn2055);
        Assertions.assertEquals("Nowa Gmina D", newIn2055.name());
    }

    @Test
    void testReimportAllTercFromResources() throws Exception {
        importService.reimportAllTerc();

        List<Year> years = tercYearRepository.findAllYearsOrdered();
        Assertions.assertEquals(10, years.size());
        Assertions.assertEquals(Year.of(2017), years.get(0));
        Assertions.assertEquals(Year.of(2026), years.get(years.size() - 1));

        long totalCount = tercRepository.count();
        Assertions.assertEquals(4469, totalCount);

        Set<TercEntity> active2017 = tercRepository.findActiveByYear(Year.of(2017));
        Assertions.assertEquals(4153, active2017.size());

        Set<TercEntity> active2026 = tercRepository.findActiveByYear(Year.of(2026));
        Assertions.assertEquals(4360, active2026.size());
    }

    /** The files in the application end in 2026, so a full re-import cannot restore a newer year. */
    @Test
    void reimportKeepsDataWhenItWouldLoseNewerYear() throws Exception {
        importService.importTerc(new StringReader("WOJ;POW;GMI;RODZ;NAZWA;NAZWA_DOD;STAN_NA\n"
                + "99;01;01;1;Nowa Gmina;gmina wiejska;2052-01-01\n"));
        List<Year> yearsBefore = tercYearRepository.findAllYearsOrdered();
        long recordsBefore = tercRepository.count();

        Assertions.assertThrows(NewerYearImportedException.class, () -> importService.reimportAllTerc());

        Assertions.assertEquals(yearsBefore, tercYearRepository.findAllYearsOrdered());
        Assertions.assertEquals(recordsBefore, tercRepository.count());
    }
}
