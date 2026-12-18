package com.coachbook.backend.transaction.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.coachbook.backend.auth.CurrentUser;
import com.coachbook.backend.auth.Roles;
import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.master.coach.Coach;
import com.coachbook.backend.master.coach.CoachRepository;
import com.coachbook.backend.master.customer.Customer;
import com.coachbook.backend.master.customer.CustomerRepository;
import com.coachbook.backend.master.venue.Venue;
import com.coachbook.backend.master.venue.VenueRepository;
import com.coachbook.backend.notification.BookingEvent;
import com.coachbook.backend.schedule.ScheduleService;
import com.coachbook.backend.transaction.payment.PaymentService;
import com.coachbook.backend.transaction.trainingpackage.TrainingPackage;
import com.coachbook.backend.transaction.trainingpackage.TrainingPackageRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    private static final LocalDate SATURDAY = LocalDate.of(2027, 1, 9);
    private static final CurrentUser ADMIN = new CurrentUser("admin", Roles.ADMIN, null, null);
    private static final CurrentUser RAKA = new CurrentUser("raka", Roles.CUSTOMER, 1L, null);
    private static final CurrentUser NADIA = new CurrentUser("nadia", Roles.CUSTOMER, 2L, null);
    private static final CurrentUser MADE = new CurrentUser("made", Roles.COACH, null, 1L);
    private static final CurrentUser BAYU = new CurrentUser("bayu", Roles.COACH, null, 4L);

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private TrainingPackageRepository packageRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CoachRepository coachRepository;

    @Mock
    private VenueRepository venueRepository;

    @Mock
    private ScheduleService scheduleService;

    @Mock
    private PaymentService paymentService;

    @Mock
    private ApplicationEventPublisher events;

    // Monday 14 December 2026, 10:00 in Jakarta
    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Jakarta"));

    @InjectMocks
    private BookingService bookingService;

    private final Customer raka = new Customer();
    private final Coach made = new Coach();
    private final Venue batuBolong = new Venue();
    private final TrainingPackage surfing = new TrainingPackage();
    private Booking request;

    @BeforeEach
    void setUp() {
        raka.setCustomerId(1L);
        raka.setCustomerName("Raka Pratama");
        raka.setPhoneNumber("081300000001");
        made.setCoachId(1L);
        made.setCoachName("Coach Made");
        batuBolong.setVenueId(1L);
        surfing.setPackageId(1L);
        surfing.setPackageName("Surfing pemula");
        surfing.setCoach(made);
        surfing.setVenue(batuBolong);
        surfing.setDurationMinutes(90);
        surfing.setPrice(new BigDecimal("350000"));
        surfing.setMaxParticipants(2);
        surfing.setActive(true);
        lenient().when(customerRepository.findById(1L)).thenReturn(Optional.of(raka));
        lenient().when(packageRepository.findById(1L)).thenReturn(Optional.of(surfing));
        lenient().when(bookingRepository.save(any())).thenAnswer(call -> {
            Booking saved = call.getArgument(0);
            if (saved.getBookingId() == null) {
                saved.setBookingId(42L);
            }
            return saved;
        });

        request = new Booking();
        TrainingPackage stub = new TrainingPackage();
        stub.setPackageId(1L);
        request.setTrainingPackage(stub);
        request.setBookingDate(SATURDAY);
        request.setStartTime(LocalTime.of(7, 0));
        request.setParticipants(1);
        request.setNotes("  belum pernah surfing ");
    }

    @Test
    void testCustomerBooksForThemselvesWithCopiedPackageData() {
        Booking saved = bookingService.saveBooking(request, RAKA);

        assertSame(raka, saved.getCustomer());
        assertSame(made, saved.getCoach());
        assertSame(batuBolong, saved.getVenue());
        assertEquals(LocalTime.of(8, 30), saved.getEndTime());
        assertEquals(90, saved.getDurationMinutes());
        assertEquals(new BigDecimal("350000"), saved.getTotalPrice());
        assertEquals(BookingStatus.PENDING_PAYMENT, saved.getStatus());
        assertEquals("BKG-20270109-0042", saved.getBookingNumber());
        assertEquals("belum pernah surfing", saved.getNotes());
        verify(paymentService).newPayment(saved, null);
    }

    @Test
    void testCustomerCannotBookForSomeoneElse() {
        Customer nadia = new Customer();
        nadia.setCustomerId(2L);
        request.setCustomer(nadia);

        Booking saved = bookingService.saveBooking(request, RAKA);

        assertSame(raka, saved.getCustomer());
    }

    @Test
    void testLocksCoachThenVenueBeforeTheClashCheck() {
        bookingService.saveBooking(request, RAKA);

        InOrder order = inOrder(coachRepository, venueRepository, scheduleService);
        order.verify(coachRepository).lockById(1L);
        order.verify(venueRepository).lockById(1L);
        order.verify(scheduleService).requireBookable(surfing, SATURDAY, LocalTime.of(7, 0), null);
    }

    @Test
    void testAdminMustNameTheCustomer() {
        ServiceException e = assertThrows(ServiceException.class, () -> bookingService.saveBooking(request, ADMIN));

        assertEquals("Field customer.customerId is required", e.getMessage());
    }

    @Test
    void testPhoneNumberNeededBeforeBooking() {
        raka.setPhoneNumber(null);

        ServiceException e = assertThrows(ServiceException.class, () -> bookingService.saveBooking(request, RAKA));

        assertEquals("Fill in a phone number in the profile before booking", e.getMessage());
    }

    @Test
    void testInactivePackageCannotBeBooked() {
        surfing.setActive(false);

        ServiceException e = assertThrows(ServiceException.class, () -> bookingService.saveBooking(request, RAKA));

        assertEquals("Package Surfing pemula is not active", e.getMessage());
    }

    @Test
    void testABookingIsForOnePerson() {
        request.setParticipants(2);

        ServiceException e = assertThrows(ServiceException.class, () -> bookingService.saveBooking(request, RAKA));

        assertEquals(
                "A booking is for one person; book Surfing pemula again for every other participant", e.getMessage());
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void testParticipantsDefaultToOne() {
        request.setParticipants(null);

        bookingService.saveBooking(request, RAKA);

        assertEquals(1, request.getParticipants());
    }

    @Test
    void testCustomerCancelsOwnUnpaidBooking() {
        Booking booking = stored(BookingStatus.PENDING_PAYMENT, SATURDAY);

        bookingService.updateStatus(10L, BookingStatus.CANCELLED, "ganti jadwal", RAKA);

        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertEquals("ganti jadwal", booking.getCancelledReason());
        verify(paymentService).closePaymentsOfCancelledBooking(10L);
        verify(events).publishEvent(BookingEvent.of(BookingEvent.CANCELLED, booking));
    }

    @Test
    void testAdminCancelsAPaidBooking() {
        Booking booking = stored(BookingStatus.CONFIRMED, SATURDAY);

        bookingService.updateStatus(10L, BookingStatus.CANCELLED, "coach sakit", ADMIN);

        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        verify(paymentService).closePaymentsOfCancelledBooking(10L);
    }

    @Test
    void testCustomerCannotCancelAPaidBooking() {
        stored(BookingStatus.CONFIRMED, SATURDAY);

        AccessDeniedException e = assertThrows(
                AccessDeniedException.class,
                () -> bookingService.updateStatus(10L, BookingStatus.CANCELLED, null, RAKA));
        assertEquals("Only an admin can cancel a paid booking", e.getMessage());
    }

    @Test
    void testCustomerCannotTouchAnotherCustomersBooking() {
        stored(BookingStatus.PENDING_PAYMENT, SATURDAY);

        assertThrows(
                AccessDeniedException.class,
                () -> bookingService.updateStatus(10L, BookingStatus.CANCELLED, null, NADIA));
    }

    @Test
    void testCoachCompletesOwnSessionAfterItStarted() {
        Booking booking = stored(BookingStatus.CONFIRMED, LocalDate.of(2026, 12, 12));

        bookingService.updateStatus(10L, BookingStatus.COMPLETED, null, MADE);

        assertEquals(BookingStatus.COMPLETED, booking.getStatus());
        verify(events).publishEvent(BookingEvent.of(BookingEvent.COMPLETED, booking));
    }

    @Test
    void testCoachCannotCompleteBeforeTheSessionStarts() {
        stored(BookingStatus.CONFIRMED, SATURDAY);

        ServiceException e = assertThrows(
                ServiceException.class, () -> bookingService.updateStatus(10L, BookingStatus.COMPLETED, null, MADE));

        assertEquals("A session can only be completed after it has started", e.getMessage());
    }

    @Test
    void testAnotherCoachCannotSeeTheSession() {
        stored(BookingStatus.CONFIRMED, LocalDate.of(2026, 12, 12));

        assertThrows(
                AccessDeniedException.class,
                () -> bookingService.updateStatus(10L, BookingStatus.COMPLETED, null, BAYU));
    }

    @Test
    void testConfirmedOnlyComesFromPayment() {
        stored(BookingStatus.PENDING_PAYMENT, SATURDAY);

        ServiceException e = assertThrows(
                ServiceException.class, () -> bookingService.updateStatus(10L, BookingStatus.CONFIRMED, null, ADMIN));

        assertEquals(
                "Status can only be set to CANCELLED or COMPLETED here; "
                        + "CONFIRMED comes from payment and EXPIRED from the payment deadline",
                e.getMessage());
    }

    @Test
    void testUnpaidBookingCannotBeCompleted() {
        stored(BookingStatus.PENDING_PAYMENT, LocalDate.of(2026, 12, 12));

        ServiceException e = assertThrows(
                ServiceException.class, () -> bookingService.updateStatus(10L, BookingStatus.COMPLETED, null, ADMIN));

        assertEquals("Booking BKG-20270109-001 cannot move from PENDING_PAYMENT to COMPLETED", e.getMessage());
    }

    @Test
    void testPaidBookingCannotBeDeleted() {
        stored(BookingStatus.CONFIRMED, SATURDAY);

        ServiceException e = assertThrows(ServiceException.class, () -> bookingService.deleteBookingById(10L));

        assertEquals(
                "Booking BKG-20270109-001 is CONFIRMED and has been paid; cancel it instead of deleting",
                e.getMessage());
    }

    @Test
    void testUnpaidBookingIsDeletedWithItsPaymentAttempts() {
        Booking booking = stored(BookingStatus.EXPIRED, SATURDAY);

        bookingService.deleteBookingById(10L);

        InOrder order = inOrder(paymentService, bookingRepository);
        order.verify(paymentService).requireNoMoneyReceived(booking);
        order.verify(paymentService).deletePaymentsOf(10L);
        order.verify(bookingRepository).delete(booking);
    }

    @Test
    void testPackageOfABookingCannotBeChanged() {
        stored(BookingStatus.PENDING_PAYMENT, SATURDAY);
        request.getTrainingPackage().setPackageId(2L);

        ServiceException e = assertThrows(ServiceException.class, () -> bookingService.updateBooking(10L, request));

        assertEquals("The package of a booking cannot be changed; cancel it and book again", e.getMessage());
    }

    @Test
    void testMovingABookingRechecksWithoutItself() {
        Booking booking = stored(BookingStatus.CONFIRMED, SATURDAY);
        request.setStartTime(LocalTime.of(9, 0));

        bookingService.updateBooking(10L, request);

        verify(scheduleService).requireBookable(surfing, SATURDAY, LocalTime.of(9, 0), 10L);
        assertEquals(LocalTime.of(10, 30), booking.getEndTime());
    }

    private Booking stored(BookingStatus status, LocalDate date) {
        Booking booking = new Booking();
        booking.setBookingId(10L);
        booking.setBookingNumber("BKG-20270109-001");
        booking.setCustomer(raka);
        booking.setCoach(made);
        booking.setVenue(batuBolong);
        booking.setTrainingPackage(surfing);
        booking.setBookingDate(date);
        booking.setStartTime(LocalTime.of(7, 0));
        booking.setEndTime(LocalTime.of(8, 30));
        booking.setDurationMinutes(90);
        booking.setStatus(status);
        lenient().when(bookingRepository.findById(10L)).thenReturn(Optional.of(booking));
        lenient().when(bookingRepository.lockById(10L)).thenReturn(Optional.of(booking));
        return booking;
    }
}
