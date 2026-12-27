package pl.apiraszewski.app.teryt.dataset.domain.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Data sets of the application with their official sources. The names are the keys of table {@code dataset_version}.
 */
@Getter
@RequiredArgsConstructor
public enum Dataset {

  TERC("Jednostki podziału terytorialnego", "GUS, TERYT", Dataset.ETERYT),
  SIMC("Miejscowości", "GUS, TERYT", Dataset.ETERYT),
  ULIC("Ulice", "GUS, TERYT", Dataset.ETERYT),
  BORDER("Granice jednostek", "GUGiK, PRG", "https://opendata.geoportal.gov.pl/prg/granice/00_jednostki_administracyjne.zip"),
  BUILDINGS("Adresy budynków", "GUGiK, PRG", "https://opendata.geoportal.gov.pl/prg/adresy/PRG-punkty_adresowe.zip"),
  POST_CODE("Kody pocztowe", "opracowanie własne na podstawie adresów PRG (GUGiK)",
      "https://opendata.geoportal.gov.pl/prg/adresy/PRG-punkty_adresowe.zip"),
  SIMC_GEOGRAPHY("Położenie i odmiana nazw miejscowości", "GUGiK, PRNG",
      "https://opendata.geoportal.gov.pl/prng/PRNG_MIEJSCOWOSCI_XLSX.zip"),
  TERC_STATISTICS("Powierzchnia i ludność jednostek", "GUGiK i GUS", "https://bdl.stat.gov.pl/"),
  TERC_POPULATION("Ludność jednostek od 1995 roku", "GUS, Bank Danych Lokalnych", "https://bdl.stat.gov.pl/"),
  NUTS("Jednostki statystyczne NUTS 2024", "Eurostat", "https://ec.europa.eu/eurostat/web/nuts");

  private static final String ETERYT = "https://eteryt.stat.gov.pl/";

  private final String polishName;
  private final String source;
  private final String sourceUrl;
}
