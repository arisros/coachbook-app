package com.coachbook.backend.master.coach;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.master.sport.Sport;
import com.coachbook.backend.master.venue.Venue;
import com.coachbook.backend.master.venue.VenueRepository;
import com.coachbook.backend.transaction.trainingpackage.TrainingPackage;
import com.coachbook.backend.transaction.trainingpackage.TrainingPackageRepository;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CoachServiceTest {

    @Mock
    private CoachRepository coachRepository;

    @Mock
    private CoachAvailabilityRepository availabilityRepository;

    @Mock
    private TrainingPackageRepository packageRepository;

    @Mock
    private VenueRepository venueRepository;

    @InjectMocks
    private CoachService coachService;

    private Coach coach;

    @BeforeEach
    void setUp() {
        coach = new Coach();
        coach.setCoachId(55L);
        coach.setCoachName("Coach Made");
        coach.setPhoneNumber("081234567001");
        coach.setEmail(" Made.Surf@Example.com ");
        coach.setExperienceYears(8);
    }

    @Test
    void testSaveCoachDefaultsActiveIgnoresIdAndNormalizesEmail() {
        coachService.saveCoach(coach);

        assertNull(coach.getCoachId());
        assertTrue(coach.getActive());
        assertEquals("made.surf@example.com", coach.getEmail());
        verify(coachRepository).save(coach);
    }

    @Test
    void testSaveCoachDuplicateEmail() {
        Coach existing = new Coach();
        existing.setCoachId(2L);
        when(coachRepository.findByEmailIgnoreCase("made.surf@example.com")).thenReturn(Optional.of(existing));

        ServiceException e = assertThrows(ServiceException.class, () -> coachService.saveCoach(coach));

        assertEquals("Coach with email made.surf@example.com already exists", e.getMessage());
        verify(coachRepository, never()).save(any());
    }

    @Test
    void testSaveCoachInvalidEmail() {
        coach.setEmail("made-at-example");

        ServiceException e = assertThrows(ServiceException.class, () -> coachService.saveCoach(coach));

        assertEquals("Field email is not a valid email address", e.getMessage());
    }

    @Test
    void testSaveCoachInvalidPhone() {
        coach.setPhoneNumber("08-12");

        ServiceException e = assertThrows(ServiceException.class, () -> coachService.saveCoach(coach));

        assertEquals("Field phoneNumber must be 8 to 15 digits", e.getMessage());
    }

    @Test
    void testSaveCoachRatingOutOfRange() {
        coach.setRating(5.5);

        ServiceException e = assertThrows(ServiceException.class, () -> coachService.saveCoach(coach));

        assertEquals("Field rating must be between 0 and 5", e.getMessage());
    }

    @Test
    void testSaveCoachMissingName() {
        coach.setCoachName(" ");

        ServiceException e = assertThrows(ServiceException.class, () -> coachService.saveCoach(coach));

        assertEquals("Field coachName is required", e.getMessage());
    }

    @Test
    void testUpdateCoachKeepsOwnEmail() {
        Coach existing = new Coach();
        existing.setCoachId(1L);
        when(coachRepository.existsById(1L)).thenReturn(true);
        when(coachRepository.findByEmailIgnoreCase("made.surf@example.com")).thenReturn(Optional.of(existing));

        coachService.updateCoach(1L, coach);

        assertEquals(1L, coach.getCoachId());
        verify(coachRepository).save(coach);
    }

    @Test
    void testDeleteCoachByIdNotFound() {
        when(coachRepository.findById(99L)).thenReturn(Optional.empty());

        ServiceException e = assertThrows(ServiceException.class, () -> coachService.deleteCoachById(99L));

        assertEquals("Coach with id 99 not found", e.getMessage());
    }

    @Test
    void testDeleteCoachStillUsedByPackages() {
        coach.setCoachName("Coach Made");
        when(coachRepository.findById(1L)).thenReturn(Optional.of(coach));
        when(packageRepository.countByCoachCoachId(1L)).thenReturn(2L);

        ServiceException e = assertThrows(ServiceException.class, () -> coachService.deleteCoachById(1L));

        assertEquals("Coach Made is still used by 2 packages; deactivate the coach instead", e.getMessage());
        verify(coachRepository, never()).deleteById(any());
    }

    @Test
    void testDeleteUnusedCoach() {
        when(coachRepository.findById(1L)).thenReturn(Optional.of(coach));
        when(packageRepository.countByCoachCoachId(1L)).thenReturn(0L);

        coachService.deleteCoachById(1L);

        verify(coachRepository).deleteById(1L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void testReplaceAvailabilityReplacesWholeWeek() {
        when(coachRepository.findById(1L)).thenReturn(Optional.of(coach));
        List<CoachAvailability> week =
                List.of(row(1, "06:00", "11:00"), row(1, "15:00", "18:00"), row(6, "05:30", "12:00"));

        coachService.replaceAvailability(1L, week);

        verify(availabilityRepository).deleteAllForCoach(1L);
        ArgumentCaptor<List<CoachAvailability>> saved = ArgumentCaptor.forClass(List.class);
        verify(availabilityRepository).saveAll(saved.capture());
        assertEquals(3, saved.getValue().size());
        assertSame(coach, saved.getValue().get(0).getCoach());
    }

    @Test
    void testAvailabilityOverlapOnSameDayIsRejected() {
        List<CoachAvailability> week = List.of(row(3, "06:00", "11:00"), row(3, "10:00", "12:00"));

        ServiceException e = assertThrows(ServiceException.class, () -> CoachService.validateAvailability(week));

        assertEquals("10:00-12:00 overlaps 06:00-11:00 on Wednesday", e.getMessage());
    }

    @Test
    void testAvailabilityTouchingRangesAndOtherDaysAreAllowed() {
        List<CoachAvailability> week =
                List.of(row(1, "06:00", "11:00"), row(1, "11:00", "13:00"), row(2, "06:00", "11:00"));

        assertDoesNotThrow(() -> CoachService.validateAvailability(week));
    }

    @Test
    void testAvailabilityEndBeforeStart() {
        List<CoachAvailability> week = List.of(row(1, "11:00", "06:00"));

        ServiceException e = assertThrows(ServiceException.class, () -> CoachService.validateAvailability(week));

        assertEquals("Field endTime must be after startTime", e.getMessage());
    }

    @Test
    void testAvailabilityDayOutOfRange() {
        List<CoachAvailability> week = List.of(row(8, "06:00", "11:00"));

        ServiceException e = assertThrows(ServiceException.class, () -> CoachService.validateAvailability(week));

        assertEquals("Field dayOfWeek must be between 1 (Monday) and 7 (Sunday)", e.getMessage());
    }

    @Test
    void testAvailabilityForUnknownCoach() {
        when(coachRepository.existsById(99L)).thenReturn(false);

        ServiceException e = assertThrows(ServiceException.class, () -> coachService.getAvailability(99L));

        assertEquals("Coach with id 99 not found", e.getMessage());
    }

    private static CoachAvailability row(int day, String start, String end) {
        return new CoachAvailability(day, LocalTime.parse(start), LocalTime.parse(end));
    }

    // Seed coordinates: Kemang is the reference, Kuningan and Senayan about 5 km away, Kuta (Bali) about 960 km.
    private static final Venue KEMANG = venue(4L, "Arena Kemang", -6.2615, 106.8131);
    private static final Venue KUNINGAN = venue(3L, "Skatepark Kuningan", -6.2211, 106.8320);
    private static final Venue SENAYAN = venue(6L, "Kolam Senayan", -6.2186, 106.8023);
    private static final Venue KUTA = venue(2L, "Pantai Kuta", -8.7184, 115.1686);
    private static final Venue CIBUBUR = venue(5L, "Arena Cibubur", null, null);

    @Test
    void testNearestOneRowPerCoachAtClosestVenueSortedByDistance() {
        Sport soccer = sport(2L, true);
        Coach rendy = coach(5L, "Coach Rendy", true);
        Coach dimas = coach(6L, "Coach Dimas", true);
        TrainingPackage rendyFar = trainingPackage(1L, rendy, soccer, KUTA);
        TrainingPackage rendyHere = trainingPackage(2L, rendy, soccer, KEMANG);
        TrainingPackage dimasKuningan = trainingPackage(3L, dimas, soccer, KUNINGAN);
        when(packageRepository.findBySportSportIdAndActiveTrue(2L))
                .thenReturn(List.of(rendyFar, dimasKuningan, rendyHere));

        List<NearestCoach> nearest = coachService.getNearestCoach(KEMANG, 2L, null);

        assertEquals(2, nearest.size());
        assertSame(rendyHere, nearest.get(0).trainingPackage());
        assertEquals(0.0, nearest.get(0).distanceKm());
        assertSame(dimas, nearest.get(1).coach());
        assertEquals(4.95, nearest.get(1).distanceKm(), 0.05);
    }

    @Test
    void testNearestSkipsInactiveCoachInactiveSportAndVenueWithoutCoordinate() {
        Coach active = coach(1L, "Coach Made", true);
        TrainingPackage ok = trainingPackage(1L, active, sport(1L, true), SENAYAN);
        TrainingPackage inactiveCoach = trainingPackage(2L, coach(2L, "Coach Off", false), sport(1L, true), KEMANG);
        TrainingPackage inactiveSport = trainingPackage(3L, coach(3L, "Coach Ayu", true), sport(9L, false), KEMANG);
        TrainingPackage noCoordinate = trainingPackage(4L, coach(4L, "Coach Bima", true), sport(1L, true), CIBUBUR);
        when(packageRepository.findByActiveTrue()).thenReturn(List.of(inactiveCoach, inactiveSport, noCoordinate, ok));

        List<NearestCoach> nearest = coachService.getNearestCoach(KEMANG, null, null);

        assertEquals(1, nearest.size());
        assertSame(ok, nearest.get(0).trainingPackage());
    }

    @Test
    void testNearestAppliesLimit() {
        Sport surf = sport(1L, true);
        when(packageRepository.findByActiveTrue())
                .thenReturn(List.of(
                        trainingPackage(1L, coach(1L, "Coach A", true), surf, KUTA),
                        trainingPackage(2L, coach(2L, "Coach B", true), surf, SENAYAN),
                        trainingPackage(3L, coach(3L, "Coach C", true), surf, KEMANG)));

        List<NearestCoach> nearest = coachService.getNearestCoach(KEMANG, null, 2);

        assertEquals(
                List.of("Coach C", "Coach B"),
                nearest.stream().map(row -> row.coach().getCoachName()).toList());
    }

    @Test
    void testNearestLimitOutOfRange() {
        ServiceException e = assertThrows(ServiceException.class, () -> coachService.getNearestCoach(KEMANG, null, 21));

        assertEquals("Parameter limit must be between 1 and 20", e.getMessage());
    }

    @Test
    void testNearestFromVenueWithoutCoordinate() {
        ServiceException e =
                assertThrows(ServiceException.class, () -> coachService.getNearestCoach(CIBUBUR, null, null));

        assertEquals("Arena Cibubur has no coordinate yet; fill latitude and longitude first", e.getMessage());
    }

    @Test
    void testNearestFromACoordinateSortsByDistance() {
        Sport surf = sport(1L, true);
        when(packageRepository.findByActiveTrue())
                .thenReturn(List.of(
                        trainingPackage(1L, coach(1L, "Coach A", true), surf, KUTA),
                        trainingPackage(2L, coach(2L, "Coach B", true), surf, KEMANG)));

        List<NearestCoach> nearest =
                coachService.getNearestCoach(KEMANG.getLatitude(), KEMANG.getLongitude(), null, null);

        assertEquals(
                List.of("Coach B", "Coach A"),
                nearest.stream().map(row -> row.coach().getCoachName()).toList());
        assertEquals(0.0, nearest.get(0).distanceKm());
    }

    @Test
    void testNearestRefusesAnIncompleteOrImpossibleCoordinate() {
        ServiceException half =
                assertThrows(ServiceException.class, () -> coachService.getNearestCoach(-6.2, null, null, null));
        ServiceException latitude =
                assertThrows(ServiceException.class, () -> coachService.getNearestCoach(91.0, 106.8, null, null));
        ServiceException longitude =
                assertThrows(ServiceException.class, () -> coachService.getNearestCoach(-6.2, Double.NaN, null, null));

        assertEquals("Parameters latitude and longitude must be filled together", half.getMessage());
        assertEquals("Parameter latitude must be between -90 and 90", latitude.getMessage());
        assertEquals("Parameter longitude must be between -180 and 180", longitude.getMessage());
    }

    @Test
    void testNearestVenueRequiredAndMustExist() {
        when(venueRepository.findById(99L)).thenReturn(Optional.empty());

        ServiceException missing = assertThrows(ServiceException.class, () -> coachService.getNearestVenue(null));
        ServiceException unknown = assertThrows(ServiceException.class, () -> coachService.getNearestVenue(99L));

        assertEquals("Parameter venueId is required", missing.getMessage());
        assertEquals("Venue with id 99 not found", unknown.getMessage());
    }

    private static Venue venue(Long id, String name, Double latitude, Double longitude) {
        Venue venue = new Venue();
        venue.setVenueId(id);
        venue.setVenueName(name);
        venue.setLatitude(latitude);
        venue.setLongitude(longitude);
        return venue;
    }

    private static Sport sport(Long id, boolean active) {
        Sport sport = new Sport();
        sport.setSportId(id);
        sport.setActive(active);
        return sport;
    }

    private static Coach coach(Long id, String name, boolean active) {
        Coach coach = new Coach();
        coach.setCoachId(id);
        coach.setCoachName(name);
        coach.setActive(active);
        return coach;
    }

    private static TrainingPackage trainingPackage(Long id, Coach coach, Sport sport, Venue venue) {
        TrainingPackage trainingPackage = new TrainingPackage();
        trainingPackage.setPackageId(id);
        trainingPackage.setCoach(coach);
        trainingPackage.setSport(sport);
        trainingPackage.setVenue(venue);
        trainingPackage.setActive(true);
        return trainingPackage;
    }
}
