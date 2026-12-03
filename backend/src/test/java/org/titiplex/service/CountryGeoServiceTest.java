package org.titiplex.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.titiplex.api.dto.CountryAtCoordinatesDto;

import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CountryGeoServiceTest {

    private CountryGeoService service;

    @BeforeEach
    void setUp() throws Exception {
        service = new CountryGeoService(new com.fasterxml.jackson.databind.ObjectMapper());
        service.loadCountryShapes();
    }

    @Test
    void findCountryByCoordinates_returnsFranceForParis() {
        CountryAtCoordinatesDto result = service.findCountryByCoordinates(48.8566, 2.3522);

        assertEquals("FRA", result.isoA3());
        assertEquals(48.8566, result.latitude());
        assertEquals(2.3522, result.longitude());
    }

    @Test
    void findCountryByCoordinates_returnsCanadaForMontreal() {
        CountryAtCoordinatesDto result = service.findCountryByCoordinates(45.5017, -73.5673);

        assertEquals("CAN", result.isoA3());
    }

    @Test
    void findCountryByCoordinates_findsSmallCountries() {
        assertEquals("COM", service.findCountryByCoordinates(-11.70, 43.26).isoA3()); // Moroni
        assertEquals("MUS", service.findCountryByCoordinates(-20.16, 57.50).isoA3()); // Port Louis
        assertEquals("SGP", service.findCountryByCoordinates(1.35, 103.82).isoA3());
        assertEquals("MLT", service.findCountryByCoordinates(35.90, 14.45).isoA3());
    }

    @Test
    void findCountryByCoordinates_prefersEnclaveOverSurroundingCountry() {
        assertEquals("SMR", service.findCountryByCoordinates(43.94, 12.45).isoA3()); // inside Italy
    }

    @Test
    void findCountryByCoordinates_rejectsInvalidLatitude() {
        assertThrows(IllegalArgumentException.class, () -> service.findCountryByCoordinates(120, 2.0));
    }

    @Test
    void findCountryByCoordinates_rejectsInvalidLongitude() {
        assertThrows(IllegalArgumentException.class, () -> service.findCountryByCoordinates(10, 200));
    }

    @Test
    void findCountryByCoordinates_returnsNotFoundForOceanPoint() {
        assertThrows(NoSuchElementException.class, () -> service.findCountryByCoordinates(0, -160));
    }
}
