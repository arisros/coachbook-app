package com.coachbook.backend.transaction.trainingpackage;

import com.coachbook.backend.base.Numbers;
import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.base.Validation;
import com.coachbook.backend.master.coach.Coach;
import com.coachbook.backend.master.coach.CoachRepository;
import com.coachbook.backend.master.sport.Sport;
import com.coachbook.backend.master.sport.SportRepository;
import com.coachbook.backend.master.venue.Venue;
import com.coachbook.backend.master.venue.VenueRepository;
import com.coachbook.backend.transaction.booking.BookingRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrainingPackageService {

    static final int MIN_DURATION = 30;
    static final int MAX_DURATION = 240;
    static final int DURATION_STEP = 15;

    @Autowired
    private TrainingPackageRepository packageRepository;

    @Autowired
    private CoachRepository coachRepository;

    @Autowired
    private SportRepository sportRepository;

    @Autowired
    private VenueRepository venueRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private Clock clock;

    public List<TrainingPackage> getAllPackage(Long sportId, boolean activeOnly) {
        if (sportId != null) {
            return activeOnly
                    ? packageRepository.findBySportSportIdAndActiveTrue(sportId)
                    : packageRepository.findBySportSportId(sportId);
        }
        return activeOnly ? packageRepository.findByActiveTrue() : packageRepository.findAll();
    }

    public TrainingPackage getPackageById(Long packageId) throws ServiceException {
        return packageRepository.findById(packageId).orElseThrow(() -> notFound(packageId));
    }

    @Transactional
    public void savePackage(TrainingPackage trainingPackage) throws ServiceException {
        validate(trainingPackage);
        trainingPackage.setPackageId(null);
        trainingPackage.setPackageNumber(Numbers.placeholder());
        TrainingPackage saved = packageRepository.save(trainingPackage);
        saved.setPackageNumber(Numbers.dated("PKT", LocalDate.now(clock), saved.getPackageId()));
    }

    @Transactional
    public void updatePackage(Long packageId, TrainingPackage trainingPackage) throws ServiceException {
        TrainingPackage existing = getPackageById(packageId);
        validate(trainingPackage);
        trainingPackage.setPackageId(packageId);
        trainingPackage.setPackageNumber(existing.getPackageNumber());
        packageRepository.save(trainingPackage);
    }

    public void deletePackageById(Long packageId) throws ServiceException {
        TrainingPackage trainingPackage = getPackageById(packageId);
        long bookings = bookingRepository.countByTrainingPackagePackageId(packageId);
        if (bookings > 0) {
            throw new ServiceException("Package " + trainingPackage.getPackageName() + " is still used by "
                    + Validation.count(bookings, "booking") + "; deactivate it instead");
        }
        packageRepository.deleteById(packageId);
    }

    // Replaces the {coachId}, {sportId}, {venueId} stubs from the request with the stored rows.
    private void validate(TrainingPackage trainingPackage) {
        Validation.requireText(trainingPackage.getPackageName(), "packageName");
        if (trainingPackage.getActive() == null) {
            trainingPackage.setActive(true);
        }
        Coach coach = findCoach(trainingPackage.getCoach());
        Sport sport = findSport(trainingPackage.getSport());
        Venue venue = findVenue(trainingPackage.getVenue());
        if (trainingPackage.getActive()) {
            if (!coach.getActive()) {
                throw new ServiceException(coach.getCoachName() + " is not active");
            }
            if (!sport.getActive()) {
                throw new ServiceException("Sport " + sport.getSportName() + " is not active");
            }
        }
        Integer duration = trainingPackage.getDurationMinutes();
        if (duration == null || duration < MIN_DURATION || duration > MAX_DURATION || duration % DURATION_STEP != 0) {
            throw new ServiceException("Field durationMinutes must be 30 to 240, in steps of 15");
        }
        if (trainingPackage.getPrice() == null || trainingPackage.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("Field price must be more than 0");
        }
        if (trainingPackage.getPrice().stripTrailingZeros().scale() > 0) {
            throw new ServiceException("Field price must be whole rupiah");
        }
        Integer participants = trainingPackage.getMaxParticipants();
        if (participants == null || participants < 1 || participants > sport.getMaxPlayers()) {
            throw new ServiceException(
                    "Field maxParticipants must be 1 to " + sport.getMaxPlayers() + " for " + sport.getSportName());
        }
        trainingPackage.setCoach(coach);
        trainingPackage.setSport(sport);
        trainingPackage.setVenue(venue);
    }

    private Coach findCoach(Coach requested) {
        Long id = requireId(requested == null ? null : requested.getCoachId(), "coach.coachId");
        return coachRepository
                .findById(id)
                .orElseThrow(() -> new ServiceException("Coach with id " + id + " not found"));
    }

    private Sport findSport(Sport requested) {
        Long id = requireId(requested == null ? null : requested.getSportId(), "sport.sportId");
        return sportRepository
                .findById(id)
                .orElseThrow(() -> new ServiceException("Sport with id " + id + " not found"));
    }

    private Venue findVenue(Venue requested) {
        Long id = requireId(requested == null ? null : requested.getVenueId(), "venue.venueId");
        return venueRepository
                .findById(id)
                .orElseThrow(() -> new ServiceException("Venue with id " + id + " not found"));
    }

    private static Long requireId(Long id, String field) {
        if (id == null) {
            throw new ServiceException("Field " + field + " is required");
        }
        return id;
    }

    private static ServiceException notFound(Long packageId) {
        return new ServiceException("Package with id " + packageId + " not found");
    }
}
