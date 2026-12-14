package com.coachbook.backend.master.venue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.transaction.trainingpackage.TrainingPackageRepository;
import java.time.LocalTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VenueServiceTest {

    @Mock
    private VenueRepository venueRepository;

    @Mock
    private TrainingPackageRepository packageRepository;

    @InjectMocks
    private VenueService venueService;

    private Venue venue;

    @BeforeEach
    void setUp() {
        venue = new Venue();
        venue.setVenueName("Arena Kemang");
        venue.setAddress("Jl. Kemang Raya 10");
        venue.setCity("Jakarta Selatan");
        venue.setPhoneNumber("0217199001");
    }

    @Test
    void testSaveVenueReadsCoordinateFromGmapsUrl() {
        venue.setGmapsUrl("https://www.google.com/maps/place/X/@-6.26,106.81,17z/data=!3d-6.2615!4d106.8131");

        venueService.saveVenue(venue);

        assertEquals(-6.2615, venue.getLatitude());
        assertEquals(106.8131, venue.getLongitude());
        verify(venueRepository).save(venue);
    }

    @Test
    void testSaveVenueKeepsExplicitCoordinate() {
        venue.setLatitude(-6.2);
        venue.setLongitude(106.8);
        venue.setGmapsUrl("https://www.google.com/maps/@-1.0,100.0,15z");

        venueService.saveVenue(venue);

        assertEquals(-6.2, venue.getLatitude());
        assertEquals(106.8, venue.getLongitude());
    }

    @Test
    void testSaveVenueWithoutCoordinateIsAllowed() {
        venueService.saveVenue(venue);

        assertNull(venue.getLatitude());
        verify(venueRepository).save(venue);
    }

    @Test
    void testSaveVenueOnlyLatitude() {
        venue.setLatitude(-6.2);

        ServiceException e = assertThrows(ServiceException.class, () -> venueService.saveVenue(venue));

        assertEquals("Fields latitude and longitude must be filled together", e.getMessage());
    }

    @Test
    void testSaveVenueShortLinkRejected() {
        venue.setGmapsUrl("https://maps.app.goo.gl/x7Yk2");

        ServiceException e = assertThrows(ServiceException.class, () -> venueService.saveVenue(venue));

        assertEquals("Short Google Maps links are not supported, use the full URL from the browser", e.getMessage());
        verify(venueRepository, never()).save(any());
    }

    @Test
    void testSaveVenueLatitudeOutOfRange() {
        venue.setLatitude(-95.0);
        venue.setLongitude(106.8);

        ServiceException e = assertThrows(ServiceException.class, () -> venueService.saveVenue(venue));

        assertEquals("Field latitude must be between -90 and 90", e.getMessage());
    }

    @Test
    void testSaveVenueDefaultsCourtsAndOpeningHours() {
        venueService.saveVenue(venue);

        assertEquals(1, venue.getCourtCount());
        assertEquals(LocalTime.of(6, 0), venue.getOpenTime());
        assertEquals(LocalTime.of(22, 0), venue.getCloseTime());
    }

    @Test
    void testSaveVenueCloseBeforeOpen() {
        venue.setOpenTime(LocalTime.of(20, 0));
        venue.setCloseTime(LocalTime.of(8, 0));

        ServiceException e = assertThrows(ServiceException.class, () -> venueService.saveVenue(venue));

        assertEquals("Field closeTime must be after openTime", e.getMessage());
    }

    @Test
    void testSaveVenueNoCourts() {
        venue.setCourtCount(0);

        ServiceException e = assertThrows(ServiceException.class, () -> venueService.saveVenue(venue));

        assertEquals("Field courtCount must be 1 or more", e.getMessage());
    }

    @Test
    void testDeleteVenueStillUsedByPackages() {
        when(venueRepository.findById(4L)).thenReturn(Optional.of(venue));
        when(packageRepository.countByVenueVenueId(4L)).thenReturn(1L);

        ServiceException e = assertThrows(ServiceException.class, () -> venueService.deleteVenueById(4L));

        assertEquals("Venue Arena Kemang is still used by 1 package", e.getMessage());
        verify(venueRepository, never()).deleteById(any());
    }

    @Test
    void testUpdateVenueNotFound() {
        when(venueRepository.existsById(99L)).thenReturn(false);

        ServiceException e = assertThrows(ServiceException.class, () -> venueService.updateVenue(99L, venue));

        assertEquals("Venue with id 99 not found", e.getMessage());
    }
}
