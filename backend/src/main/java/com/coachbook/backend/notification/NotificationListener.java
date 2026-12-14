package com.coachbook.backend.notification;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// Stands in for an email sender: the message is written to the log and to notification_log instead of a mailbox.
// It runs after the commit, so nobody is told about a change that was rolled back.
@Component
public class NotificationListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    @Autowired
    private NotificationLogRepository notificationLogRepository;

    @Autowired
    private Clock clock;

    // REQUIRES_NEW: after the commit the original transaction can no longer write.
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onBookingEvent(BookingEvent event) {
        NotificationLog entry = new NotificationLog();
        entry.setBookingId(event.bookingId());
        entry.setEventType(event.type());
        entry.setRecipient(event.customerEmail());
        entry.setMessage(message(event));
        entry.setSentAt(LocalDateTime.now(clock));
        notificationLogRepository.save(entry);
        log.info("email to {}: {}", entry.getRecipient(), entry.getMessage());
    }

    static String message(BookingEvent event) {
        String session = event.coachName() + ", " + event.bookingDate().format(DATE) + " " + event.startTime();
        String text = switch (event.type()) {
            case BookingEvent.CONFIRMED -> "Pembayaran diterima. Booking %s terkonfirmasi: %s.";
            case BookingEvent.CANCELLED -> "Booking %s dibatalkan: %s.";
            case BookingEvent.EXPIRED -> "Booking %s hangus karena belum dibayar: %s.";
            case BookingEvent.COMPLETED -> "Sesi %s selesai: %s. Terima kasih sudah berlatih.";
            default -> "Booking %s berubah: %s.";
        };
        return "Halo " + event.customerName() + ". " + String.format(text, event.bookingNumber(), session);
    }
}
