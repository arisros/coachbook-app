package com.coachbook.backend.schedule;

import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.master.coach.CoachAvailability;
import com.coachbook.backend.master.coach.CoachAvailabilityRepository;
import com.coachbook.backend.master.venue.Venue;
import com.coachbook.backend.transaction.booking.Booking;
import com.coachbook.backend.transaction.booking.BookingRepository;
import com.coachbook.backend.transaction.booking.BookingStatus;
import com.coachbook.backend.transaction.trainingpackage.TrainingPackage;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class ScheduleService {

    public static final int STEP_MINUTES = 30;

    @Autowired
    private CoachAvailabilityRepository availabilityRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private Clock clock;

    // Start times for the booking form: inside the coach's hours and the venue's opening hours,
    // every 30 minutes, with taken ones marked instead of hidden.
    public List<Slot> slots(TrainingPackage trainingPackage, LocalDate date) {
        Day day = load(trainingPackage, date, null);
        List<Slot> slots = new ArrayList<>();
        for (CoachAvailability window : day.windows) {
            for (LocalTime start = roundUp(window.getStartTime());
                    fits(start, trainingPackage.getDurationMinutes(), window.getEndTime());
                    start = start.plusMinutes(STEP_MINUTES)) {
                LocalTime end = start.plusMinutes(trainingPackage.getDurationMinutes());
                if (!insideVenueHours(day.venue, start, end) || isPast(date, start)) {
                    continue;
                }
                String busy = clash(day, start, end);
                slots.add(new Slot(start, end, busy == null, busy));
            }
        }
        return slots;
    }

    // The final check before a booking is saved; the caller holds the coach and venue row locks.
    public void requireBookable(
            TrainingPackage trainingPackage, LocalDate date, LocalTime start, Long excludeBookingId) {
        if (start.getMinute() % STEP_MINUTES != 0 || start.getSecond() != 0) {
            throw new ServiceException("Field startTime must be on the hour or half hour");
        }
        if (isPast(date, start)) {
            throw new ServiceException("The start time " + date + " " + start + " has already passed");
        }
        int duration = trainingPackage.getDurationMinutes();
        LocalTime end = start.plusMinutes(duration);
        if (!end.isAfter(start)) {
            throw new ServiceException("A session must end on the same day");
        }
        Day day = load(trainingPackage, date, excludeBookingId);
        boolean insideCoachHours =
                day.windows.stream().anyMatch(w -> !start.isBefore(w.getStartTime()) && !end.isAfter(w.getEndTime()));
        if (!insideCoachHours) {
            throw new ServiceException(trainingPackage.getCoach().getCoachName() + " is not available on "
                    + date.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + start + "-" + end);
        }
        if (!insideVenueHours(day.venue, start, end)) {
            throw new ServiceException(
                    day.venue.getVenueName() + " is open " + day.venue.getOpenTime() + "-" + day.venue.getCloseTime());
        }
        String busy = clash(day, start, end);
        if (busy != null) {
            throw new ServiceException(busy);
        }
    }

    private String clash(Day day, LocalTime start, LocalTime end) {
        for (Booking other : day.coachBookings) {
            if (overlaps(other, start, end)) {
                return other.getCoach().getCoachName() + " already has a booking on " + other.getBookingDate() + " "
                        + other.getStartTime() + "-" + other.getEndTime();
            }
        }
        int courts = day.venue.getCourtCount();
        int busy = maxConcurrent(day.venueBookings, start, end);
        if (busy >= courts) {
            return day.venue.getVenueName() + " is full at " + start + "-" + end + " (" + busy + " of " + courts
                    + " courts)";
        }
        return null;
    }

    // Most sessions running at the same moment within [start, end). Counting every overlapping booking
    // would be wrong: 07-08 and 08-09 both overlap 07-09 but never run together.
    static int maxConcurrent(List<Booking> bookings, LocalTime start, LocalTime end) {
        List<LocalTime> moments = new ArrayList<>();
        moments.add(start);
        for (Booking b : bookings) {
            if (b.getStartTime().isAfter(start) && b.getStartTime().isBefore(end)) {
                moments.add(b.getStartTime());
            }
        }
        int max = 0;
        for (LocalTime moment : moments) {
            int running = 0;
            for (Booking b : bookings) {
                if (!b.getStartTime().isAfter(moment) && b.getEndTime().isAfter(moment)) {
                    running++;
                }
            }
            max = Math.max(max, running);
        }
        return max;
    }

    private Day load(TrainingPackage trainingPackage, LocalDate date, Long excludeBookingId) {
        Long coachId = trainingPackage.getCoach().getCoachId();
        Venue venue = trainingPackage.getVenue();
        List<CoachAvailability> windows =
                availabilityRepository.findByCoachCoachIdOrderByDayOfWeekAscStartTimeAsc(coachId).stream()
                        .filter(w -> w.getDayOfWeek() == date.getDayOfWeek().getValue())
                        .toList();
        List<Booking> coachBookings = without(
                bookingRepository.findByCoachCoachIdAndBookingDateAndStatusIn(coachId, date, BookingStatus.HOLDS_SLOT),
                excludeBookingId);
        List<Booking> venueBookings = without(
                bookingRepository.findByVenueVenueIdAndBookingDateAndStatusIn(
                        venue.getVenueId(), date, BookingStatus.HOLDS_SLOT),
                excludeBookingId);
        return new Day(venue, windows, coachBookings, venueBookings);
    }

    private static List<Booking> without(List<Booking> bookings, Long excludeBookingId) {
        return excludeBookingId == null
                ? bookings
                : bookings.stream()
                        .filter(b -> !Objects.equals(b.getBookingId(), excludeBookingId))
                        .toList();
    }

    private static boolean overlaps(Booking other, LocalTime start, LocalTime end) {
        return other.getStartTime().isBefore(end) && other.getEndTime().isAfter(start);
    }

    private static boolean insideVenueHours(Venue venue, LocalTime start, LocalTime end) {
        return !start.isBefore(venue.getOpenTime()) && !end.isAfter(venue.getCloseTime());
    }

    private static boolean fits(LocalTime start, int durationMinutes, LocalTime windowEnd) {
        LocalTime end = start.plusMinutes(durationMinutes);
        return end.isAfter(start) && !end.isAfter(windowEnd);
    }

    private static LocalTime roundUp(LocalTime time) {
        int minutes = time.getHour() * 60 + time.getMinute();
        int rounded = ((minutes + STEP_MINUTES - 1) / STEP_MINUTES) * STEP_MINUTES;
        return LocalTime.MIDNIGHT.plusMinutes(rounded);
    }

    private boolean isPast(LocalDate date, LocalTime start) {
        return !LocalDateTime.of(date, start).isAfter(LocalDateTime.now(clock));
    }

    private record Day(
            Venue venue, List<CoachAvailability> windows, List<Booking> coachBookings, List<Booking> venueBookings) {}
}
