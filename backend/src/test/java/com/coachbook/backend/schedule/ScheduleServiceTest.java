package com.coachbook.backend.schedule;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;

import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.master.coach.Coach;
import com.coachbook.backend.master.coach.CoachAvailability;
import com.coachbook.backend.master.coach.CoachAvailabilityRepository;
import com.coachbook.backend.master.venue.Venue;
import com.coachbook.backend.transaction.booking.Booking;
import com.coachbook.backend.transaction.booking.BookingRepository;
import com.coachbook.backend.transaction.trainingpackage.TrainingPackage;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ScheduleServiceTest {

    // Saturday 9 January 2027 is the session day; "now" is Monday 14 December 2026, 10:00 in Jakarta.
    private static final LocalDate SATURDAY = LocalDate.of(2027, 1, 9);

    @Mock
    private CoachAvailabilityRepository availabilityRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Jakarta"));

    @InjectMocks
    private ScheduleService scheduleService;

    private final Coach made = new Coach();
    private final Venue arena = new Venue();
    private final TrainingPackage surfing90 = new TrainingPackage();
    private final List<Booking> coachDay = new ArrayList<>();
    private final List<Booking> venueDay = new ArrayList<>();

    @BeforeEach
    void setUp() {
        made.setCoachId(1L);
        made.setCoachName("Coach Made");
        arena.setVenueId(4L);
        arena.setVenueName("Arena Kemang");
        arena.setCourtCount(1);
        arena.setOpenTime(LocalTime.of(5, 30));
        arena.setCloseTime(LocalTime.of(18, 0));
        surfing90.setCoach(made);
        surfing90.setVenue(arena);
        surfing90.setDurationMinutes(90);

        CoachAvailability saturday = new CoachAvailability(6, LocalTime.of(5, 30), LocalTime.of(12, 0));
        CoachAvailability monday = new CoachAvailability(1, LocalTime.of(6, 0), LocalTime.of(11, 0));
        lenient()
                .when(availabilityRepository.findByCoachCoachIdOrderByDayOfWeekAscStartTimeAsc(1L))
                .thenReturn(List.of(monday, saturday));
        lenient()
                .when(bookingRepository.findByCoachCoachIdAndBookingDateAndStatusIn(eq(1L), eq(SATURDAY), any()))
                .thenReturn(coachDay);
        lenient()
                .when(bookingRepository.findByVenueVenueIdAndBookingDateAndStatusIn(eq(4L), eq(SATURDAY), any()))
                .thenReturn(venueDay);
    }

    @Test
    void testSlotsEvery30MinutesInsideCoachHours() {
        List<Slot> slots = scheduleService.slots(surfing90, SATURDAY);

        assertEquals(11, slots.size());
        assertEquals(LocalTime.of(5, 30), slots.get(0).startTime());
        assertEquals(LocalTime.of(10, 30), slots.get(10).startTime());
        assertEquals(LocalTime.of(12, 0), slots.get(10).endTime());
        assertTrue(slots.stream().allMatch(Slot::available));
    }

    @Test
    void testSlotsOverlappingABookingAreMarkedNotHidden() {
        coachDay.add(booking(made, arena, "07:00", "08:30"));
        venueDay.addAll(coachDay);

        List<Slot> slots = scheduleService.slots(surfing90, SATURDAY);

        List<String> busy = slots.stream()
                .filter(s -> !s.available())
                .map(s -> s.startTime().toString())
                .toList();
        assertEquals(List.of("06:00", "06:30", "07:00", "07:30", "08:00"), busy);
        assertEquals(
                "Coach Made already has a booking on 2027-01-09 07:00-08:30",
                slots.get(1).reason());
    }

    @Test
    void testNoSlotsOnADayOff() {
        assertTrue(scheduleService.slots(surfing90, LocalDate.of(2027, 1, 10)).isEmpty());
    }

    @Test
    void testVenueHoursCutTheCoachHours() {
        arena.setOpenTime(LocalTime.of(8, 0));

        List<Slot> slots = scheduleService.slots(surfing90, SATURDAY);

        assertEquals(LocalTime.of(8, 0), slots.get(0).startTime());
    }

    @Test
    void testRequireBookableOutsideCoachHours() {
        ServiceException e = assertThrows(
                ServiceException.class,
                () -> scheduleService.requireBookable(surfing90, SATURDAY, LocalTime.of(11, 0), null));

        assertEquals("Coach Made is not available on Saturday 11:00-12:30", e.getMessage());
    }

    @Test
    void testRequireBookableOnTheHalfHourOnly() {
        ServiceException e = assertThrows(
                ServiceException.class,
                () -> scheduleService.requireBookable(surfing90, SATURDAY, LocalTime.of(7, 15), null));

        assertEquals("Field startTime must be on the hour or half hour", e.getMessage());
    }

    @Test
    void testRequireBookableInThePast() {
        ServiceException e = assertThrows(
                ServiceException.class,
                () -> scheduleService.requireBookable(surfing90, LocalDate.of(2026, 12, 14), LocalTime.of(9, 0), null));

        assertEquals("The start time 2026-12-14 09:00 has already passed", e.getMessage());
    }

    @Test
    void testRequireBookableCoachBusy() {
        coachDay.add(booking(made, arena, "07:00", "08:30"));

        ServiceException e = assertThrows(
                ServiceException.class,
                () -> scheduleService.requireBookable(surfing90, SATURDAY, LocalTime.of(8, 0), null));

        assertEquals("Coach Made already has a booking on 2027-01-09 07:00-08:30", e.getMessage());
    }

    @Test
    void testEditingABookingIgnoresItsOwnSlot() {
        Booking own = booking(made, arena, "07:00", "08:30");
        own.setBookingId(5L);
        coachDay.add(own);
        venueDay.add(own);

        assertDoesNotThrow(() -> scheduleService.requireBookable(surfing90, SATURDAY, LocalTime.of(7, 30), 5L));
    }

    @Test
    void testVenueFullWhenAllCourtsAreTaken() {
        Coach other = new Coach();
        other.setCoachName("Coach Bayu");
        venueDay.add(booking(other, arena, "07:00", "09:00"));

        ServiceException e = assertThrows(
                ServiceException.class,
                () -> scheduleService.requireBookable(surfing90, SATURDAY, LocalTime.of(7, 30), null));

        assertEquals("Arena Kemang is full at 07:30-09:00 (1 of 1 courts)", e.getMessage());
    }

    @Test
    void testSecondCourtStillFree() {
        arena.setCourtCount(2);
        Coach other = new Coach();
        venueDay.add(booking(other, arena, "07:00", "09:00"));

        assertDoesNotThrow(() -> scheduleService.requireBookable(surfing90, SATURDAY, LocalTime.of(7, 30), null));
    }

    @Test
    void testMaxConcurrentCountsSessionsRunningTogether() {
        List<Booking> back2back =
                List.of(booking(made, arena, "07:00", "08:00"), booking(made, arena, "08:00", "09:00"));
        List<Booking> stacked = List.of(booking(made, arena, "07:00", "09:00"), booking(made, arena, "08:00", "09:00"));

        assertEquals(1, ScheduleService.maxConcurrent(back2back, LocalTime.of(7, 0), LocalTime.of(9, 0)));
        assertEquals(2, ScheduleService.maxConcurrent(stacked, LocalTime.of(7, 0), LocalTime.of(9, 0)));
        assertEquals(0, ScheduleService.maxConcurrent(back2back, LocalTime.of(9, 0), LocalTime.of(10, 0)));
        assertFalse(ScheduleService.maxConcurrent(stacked, LocalTime.of(6, 0), LocalTime.of(7, 0)) > 0);
    }

    private static Booking booking(Coach coach, Venue venue, String start, String end) {
        Booking booking = new Booking();
        booking.setCoach(coach);
        booking.setVenue(venue);
        booking.setBookingDate(SATURDAY);
        booking.setStartTime(LocalTime.parse(start));
        booking.setEndTime(LocalTime.parse(end));
        return booking;
    }
}
