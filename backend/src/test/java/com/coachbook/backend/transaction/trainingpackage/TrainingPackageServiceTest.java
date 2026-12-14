package com.coachbook.backend.transaction.trainingpackage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.master.coach.Coach;
import com.coachbook.backend.master.coach.CoachRepository;
import com.coachbook.backend.master.sport.Sport;
import com.coachbook.backend.master.sport.SportRepository;
import com.coachbook.backend.master.venue.Venue;
import com.coachbook.backend.master.venue.VenueRepository;
import com.coachbook.backend.transaction.booking.BookingRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TrainingPackageServiceTest {

    @Mock
    private TrainingPackageRepository packageRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private CoachRepository coachRepository;

    @Mock
    private SportRepository sportRepository;

    @Mock
    private VenueRepository venueRepository;

    // 14 December 2026, 22:00 in Jakarta, so the package number date is 20261214
    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), ZoneId.of("Asia/Jakarta"));

    @InjectMocks
    private TrainingPackageService packageService;

    private final Coach made = new Coach();
    private final Sport surfing = new Sport();
    private final Venue batuBolong = new Venue();
    private TrainingPackage request;

    @BeforeEach
    void setUp() {
        made.setCoachId(1L);
        made.setCoachName("Coach Made");
        made.setActive(true);
        surfing.setSportId(1L);
        surfing.setSportName("Surfing");
        surfing.setMaxPlayers(2);
        surfing.setActive(true);
        batuBolong.setVenueId(1L);
        lenient().when(coachRepository.findById(1L)).thenReturn(Optional.of(made));
        lenient().when(sportRepository.findById(1L)).thenReturn(Optional.of(surfing));
        lenient().when(venueRepository.findById(1L)).thenReturn(Optional.of(batuBolong));
        lenient().when(packageRepository.save(any())).thenAnswer(call -> {
            TrainingPackage saved = call.getArgument(0);
            if (saved.getPackageId() == null) {
                saved.setPackageId(7L);
            }
            return saved;
        });

        request = new TrainingPackage();
        request.setCoach(stubCoach(1L));
        request.setSport(stubSport(1L));
        request.setVenue(stubVenue(1L));
        request.setPackageName("Surfing pemula");
        request.setDurationMinutes(90);
        request.setPrice(new BigDecimal("350000"));
        request.setMaxParticipants(2);
    }

    @Test
    void testSaveReplacesStubsWithStoredRowsAndNumbersItFromTheId() {
        packageService.savePackage(request);

        assertSame(made, request.getCoach());
        assertSame(surfing, request.getSport());
        assertSame(batuBolong, request.getVenue());
        assertEquals("PKT-20261214-0007", request.getPackageNumber());
        assertTrue(request.getActive());
        verify(packageRepository).save(request);
    }

    @Test
    void testUnknownCoach() {
        request.setCoach(stubCoach(9L));
        when(coachRepository.findById(9L)).thenReturn(Optional.empty());

        ServiceException e = assertThrows(ServiceException.class, () -> packageService.savePackage(request));

        assertEquals("Coach with id 9 not found", e.getMessage());
        verify(packageRepository, never()).save(any());
    }

    @Test
    void testMissingVenue() {
        request.setVenue(null);

        ServiceException e = assertThrows(ServiceException.class, () -> packageService.savePackage(request));

        assertEquals("Field venue.venueId is required", e.getMessage());
    }

    @Test
    void testInactiveCoachCannotGetAnActivePackage() {
        made.setActive(false);

        ServiceException e = assertThrows(ServiceException.class, () -> packageService.savePackage(request));

        assertEquals("Coach Made is not active", e.getMessage());
    }

    @Test
    void testInactiveCoachMayKeepAnInactivePackage() {
        made.setActive(false);
        request.setActive(false);

        packageService.savePackage(request);

        verify(packageRepository).save(request);
    }

    @ParameterizedTest
    @ValueSource(ints = {15, 20, 250, 95})
    void testDurationMustBe30To240InStepsOf15(int minutes) {
        request.setDurationMinutes(minutes);

        ServiceException e = assertThrows(ServiceException.class, () -> packageService.savePackage(request));

        assertEquals("Field durationMinutes must be 30 to 240, in steps of 15", e.getMessage());
    }

    @Test
    void testPriceMustBePositive() {
        request.setPrice(BigDecimal.ZERO);

        ServiceException e = assertThrows(ServiceException.class, () -> packageService.savePackage(request));

        assertEquals("Field price must be more than 0", e.getMessage());
    }

    @Test
    void testPriceMustBeWholeRupiah() {
        request.setPrice(new BigDecimal("350000.50"));

        ServiceException e = assertThrows(ServiceException.class, () -> packageService.savePackage(request));

        assertEquals("Field price must be whole rupiah", e.getMessage());
    }

    @Test
    void testParticipantsLimitedBySport() {
        request.setMaxParticipants(3);

        ServiceException e = assertThrows(ServiceException.class, () -> packageService.savePackage(request));

        assertEquals("Field maxParticipants must be 1 to 2 for Surfing", e.getMessage());
    }

    @Test
    void testUpdateKeepsNumber() {
        TrainingPackage existing = new TrainingPackage();
        existing.setPackageNumber("PKT-20261201-001");
        when(packageRepository.findById(1L)).thenReturn(Optional.of(existing));
        request.setPackageNumber("PKT-HACKED");

        packageService.updatePackage(1L, request);

        assertEquals("PKT-20261201-001", request.getPackageNumber());
        assertEquals(1L, request.getPackageId());
    }

    @Test
    void testDeleteUnknownPackage() {
        when(packageRepository.findById(99L)).thenReturn(Optional.empty());

        ServiceException e = assertThrows(ServiceException.class, () -> packageService.deletePackageById(99L));

        assertEquals("Package with id 99 not found", e.getMessage());
    }

    @Test
    void testDeletePackageWithBookings() {
        TrainingPackage existing = new TrainingPackage();
        existing.setPackageName("Surfing pemula");
        when(packageRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(bookingRepository.countByTrainingPackagePackageId(1L)).thenReturn(3L);

        ServiceException e = assertThrows(ServiceException.class, () -> packageService.deletePackageById(1L));

        assertEquals("Package Surfing pemula is still used by 3 bookings; deactivate it instead", e.getMessage());
        verify(packageRepository, never()).deleteById(any());
    }

    private static Coach stubCoach(Long id) {
        Coach coach = new Coach();
        coach.setCoachId(id);
        return coach;
    }

    private static Sport stubSport(Long id) {
        Sport sport = new Sport();
        sport.setSportId(id);
        return sport;
    }

    private static Venue stubVenue(Long id) {
        Venue venue = new Venue();
        venue.setVenueId(id);
        return venue;
    }
}
