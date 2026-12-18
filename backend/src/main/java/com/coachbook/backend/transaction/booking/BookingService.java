package com.coachbook.backend.transaction.booking;

import com.coachbook.backend.auth.CurrentUser;
import com.coachbook.backend.base.GlobalExceptionHandler;
import com.coachbook.backend.base.Numbers;
import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.master.coach.CoachRepository;
import com.coachbook.backend.master.customer.Customer;
import com.coachbook.backend.master.customer.CustomerRepository;
import com.coachbook.backend.master.venue.VenueRepository;
import com.coachbook.backend.notification.BookingEvent;
import com.coachbook.backend.schedule.ScheduleService;
import com.coachbook.backend.schedule.Slot;
import com.coachbook.backend.transaction.payment.PaymentService;
import com.coachbook.backend.transaction.trainingpackage.TrainingPackage;
import com.coachbook.backend.transaction.trainingpackage.TrainingPackageRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

    static final int PARTICIPANTS_PER_BOOKING = 1;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private TrainingPackageRepository packageRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CoachRepository coachRepository;

    @Autowired
    private VenueRepository venueRepository;

    @Autowired
    private ScheduleService scheduleService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private ApplicationEventPublisher events;

    @Autowired
    private Clock clock;

    public List<Slot> getSlots(Long packageId, LocalDate date) throws ServiceException {
        TrainingPackage trainingPackage = activePackage(packageId);
        if (date == null || date.isBefore(LocalDate.now(clock))) {
            throw new ServiceException("Field date must be today or later");
        }
        return scheduleService.slots(trainingPackage, date);
    }

    // Admin sees everything (optionally one day); a customer only their bookings; a coach only their sessions.
    public List<Booking> getAllBooking(CurrentUser user, LocalDate date) {
        if (user.isAdmin()) {
            return date == null
                    ? bookingRepository.findAll()
                    : bookingRepository.findByBookingDateOrderByStartTime(date);
        }
        if (user.isCustomer(user.customerId())) {
            return bookingRepository.findByCustomerCustomerIdOrderByBookingDateDescStartTimeDesc(user.customerId());
        }
        if (user.isCoach(user.coachId())) {
            return bookingRepository.findByCoachCoachIdOrderByBookingDateDescStartTimeDesc(user.coachId());
        }
        return List.of();
    }

    public Booking getBookingById(Long bookingId, CurrentUser user) throws ServiceException {
        Booking booking = bookingRepository.findById(bookingId).orElseThrow(() -> notFound(bookingId));
        requireCanSee(booking, user);
        return booking;
    }

    // READ_COMMITTED, not MySQL's default REPEATABLE_READ: after waiting for the coach lock, the clash check
    // must see bookings committed meanwhile instead of the snapshot taken at the first read.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Booking saveBooking(Booking request, CurrentUser user) throws ServiceException {
        Customer customer = bookingCustomer(request, user);
        TrainingPackage trainingPackage = activePackage(
                request.getTrainingPackage() == null
                        ? null
                        : request.getTrainingPackage().getPackageId());
        requireDateAndTime(request);
        requireParticipants(request, trainingPackage);
        lockCoachAndVenue(trainingPackage);
        scheduleService.requireBookable(trainingPackage, request.getBookingDate(), request.getStartTime(), null);

        Booking booking = new Booking();
        booking.setCustomer(customer);
        booking.setTrainingPackage(trainingPackage);
        booking.setCoach(trainingPackage.getCoach());
        booking.setVenue(trainingPackage.getVenue());
        booking.setDurationMinutes(trainingPackage.getDurationMinutes());
        booking.setTotalPrice(trainingPackage.getPrice());
        booking.setBookingDate(request.getBookingDate());
        booking.setStartTime(request.getStartTime());
        booking.setEndTime(request.getStartTime().plusMinutes(trainingPackage.getDurationMinutes()));
        booking.setParticipants(request.getParticipants());
        booking.setNotes(blankToNull(request.getNotes()));
        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        booking.setBookingNumber(Numbers.placeholder());
        Booking saved = bookingRepository.save(booking);
        saved.setBookingNumber(Numbers.dated("BKG", saved.getBookingDate(), saved.getBookingId()));
        paymentService.newPayment(saved, null);
        return saved;
    }

    // Admin only: move the session or change participants and notes. The package and price stay as bought.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateBooking(Long bookingId, Booking request) throws ServiceException {
        Booking booking = bookingRepository.findById(bookingId).orElseThrow(() -> notFound(bookingId));
        if (!BookingStatus.HOLDS_SLOT.contains(booking.getStatus()) || booking.getStatus() == BookingStatus.COMPLETED) {
            throw new ServiceException("Booking " + booking.getBookingNumber() + " is " + booking.getStatus()
                    + " and can no longer be changed");
        }
        if (request.getTrainingPackage() != null
                && request.getTrainingPackage().getPackageId() != null
                && !request.getTrainingPackage()
                        .getPackageId()
                        .equals(booking.getTrainingPackage().getPackageId())) {
            throw new ServiceException("The package of a booking cannot be changed; cancel it and book again");
        }
        requireDateAndTime(request);
        requireParticipants(request, booking.getTrainingPackage());
        lockCoachAndVenue(booking.getTrainingPackage());
        scheduleService.requireBookable(
                booking.getTrainingPackage(), request.getBookingDate(), request.getStartTime(), bookingId);
        booking.setBookingDate(request.getBookingDate());
        booking.setStartTime(request.getStartTime());
        booking.setEndTime(request.getStartTime().plusMinutes(booking.getDurationMinutes()));
        booking.setParticipants(request.getParticipants());
        booking.setNotes(blankToNull(request.getNotes()));
        bookingRepository.save(booking);
    }

    @Transactional
    public void updateStatus(Long bookingId, BookingStatus next, String reason, CurrentUser user)
            throws ServiceException {
        Booking booking = bookingRepository.lockById(bookingId).orElseThrow(() -> notFound(bookingId));
        requireCanSee(booking, user);
        if (next != BookingStatus.CANCELLED && next != BookingStatus.COMPLETED) {
            throw new ServiceException("Status can only be set to CANCELLED or COMPLETED here; "
                    + "CONFIRMED comes from payment and EXPIRED from the payment deadline");
        }
        if (!booking.getStatus().canMoveTo(next)) {
            throw new ServiceException("Booking " + booking.getBookingNumber() + " cannot move from "
                    + booking.getStatus() + " to " + next);
        }
        if (next == BookingStatus.CANCELLED) {
            boolean ownUnpaid = user.isCustomer(booking.getCustomer().getCustomerId())
                    && booking.getStatus() == BookingStatus.PENDING_PAYMENT;
            if (!user.isAdmin() && !ownUnpaid) {
                throw new AccessDeniedException("Only an admin can cancel a paid booking");
            }
            booking.setCancelledReason(blankToNull(reason));
            paymentService.closePaymentsOfCancelledBooking(bookingId);
        }
        if (next == BookingStatus.COMPLETED) {
            if (!user.isAdmin() && !user.isCoach(booking.getCoach().getCoachId())) {
                throw new AccessDeniedException("Only the coach of this session can complete it");
            }
            if (LocalDateTime.of(booking.getBookingDate(), booking.getStartTime())
                    .isAfter(LocalDateTime.now(clock))) {
                throw new ServiceException("A session can only be completed after it has started");
            }
        }
        booking.setStatus(next);
        bookingRepository.save(booking);
        events.publishEvent(BookingEvent.of(
                next == BookingStatus.CANCELLED ? BookingEvent.CANCELLED : BookingEvent.COMPLETED, booking));
    }

    // Only bookings that never received money; their unpaid payment attempts go with them.
    @Transactional
    public void deleteBookingById(Long bookingId) throws ServiceException {
        Booking booking = bookingRepository.lockById(bookingId).orElseThrow(() -> notFound(bookingId));
        if (booking.getStatus() == BookingStatus.CONFIRMED || booking.getStatus() == BookingStatus.COMPLETED) {
            throw new ServiceException("Booking " + booking.getBookingNumber() + " is " + booking.getStatus()
                    + " and has been paid; cancel it instead of deleting");
        }
        paymentService.requireNoMoneyReceived(booking);
        paymentService.deletePaymentsOf(bookingId);
        bookingRepository.delete(booking);
    }

    private Customer bookingCustomer(Booking request, CurrentUser user) {
        Long customerId;
        if (user.isAdmin()) {
            customerId =
                    request.getCustomer() == null ? null : request.getCustomer().getCustomerId();
            if (customerId == null) {
                throw new ServiceException("Field customer.customerId is required");
            }
        } else {
            customerId = user.customerId();
        }
        Customer customer = customerRepository
                .findById(customerId)
                .orElseThrow(() -> new ServiceException("Customer with id " + customerId + " not found"));
        if (customer.getPhoneNumber() == null || customer.getPhoneNumber().isBlank()) {
            throw new ServiceException("Fill in a phone number in the profile before booking");
        }
        return customer;
    }

    private TrainingPackage activePackage(Long packageId) {
        if (packageId == null) {
            throw new ServiceException("Field trainingPackage.packageId is required");
        }
        TrainingPackage trainingPackage = packageRepository
                .findById(packageId)
                .orElseThrow(() -> new ServiceException("Package with id " + packageId + " not found"));
        if (!trainingPackage.getActive()) {
            throw new ServiceException("Package " + trainingPackage.getPackageName() + " is not active");
        }
        return trainingPackage;
    }

    private static void requireDateAndTime(Booking request) {
        if (request.getBookingDate() == null) {
            throw new ServiceException("Field bookingDate is required");
        }
        if (request.getStartTime() == null) {
            throw new ServiceException("Field startTime is required");
        }
    }

    // One booking is one person, so each participant books and pays for their own session.
    private static void requireParticipants(Booking request, TrainingPackage trainingPackage) {
        if (request.getParticipants() == null) {
            request.setParticipants(PARTICIPANTS_PER_BOOKING);
        }
        if (request.getParticipants() != PARTICIPANTS_PER_BOOKING) {
            throw new ServiceException("A booking is for one person; book " + trainingPackage.getPackageName()
                    + " again for every other participant");
        }
    }

    private void lockCoachAndVenue(TrainingPackage trainingPackage) {
        coachRepository.lockById(trainingPackage.getCoach().getCoachId());
        venueRepository.lockById(trainingPackage.getVenue().getVenueId());
    }

    private static void requireCanSee(Booking booking, CurrentUser user) {
        if (!user.isAdmin()
                && !user.isCustomer(booking.getCustomer().getCustomerId())
                && !user.isCoach(booking.getCoach().getCoachId())) {
            throw new AccessDeniedException(GlobalExceptionHandler.ACCESS_DENIED);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static ServiceException notFound(Long bookingId) {
        return new ServiceException("Booking with id " + bookingId + " not found");
    }
}
