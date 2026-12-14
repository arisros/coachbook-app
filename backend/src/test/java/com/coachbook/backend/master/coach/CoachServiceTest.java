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
}
