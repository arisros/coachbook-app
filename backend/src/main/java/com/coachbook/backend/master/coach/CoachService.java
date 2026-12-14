package com.coachbook.backend.master.coach;

import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.base.Validation;
import com.coachbook.backend.transaction.trainingpackage.TrainingPackageRepository;
import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CoachService {

    @Autowired
    private CoachRepository coachRepository;

    @Autowired
    private CoachAvailabilityRepository availabilityRepository;

    @Autowired
    private TrainingPackageRepository packageRepository;

    public List<Coach> getAllCoach() {
        return coachRepository.findAll();
    }

    public Coach getCoachById(Long coachId) throws ServiceException {
        return coachRepository.findById(coachId).orElseThrow(() -> notFound(coachId));
    }

    public void saveCoach(Coach coach) throws ServiceException {
        validate(coach, null);
        coach.setCoachId(null);
        coachRepository.save(coach);
    }

    public void updateCoach(Long coachId, Coach coach) throws ServiceException {
        if (!coachRepository.existsById(coachId)) {
            throw notFound(coachId);
        }
        validate(coach, coachId);
        coach.setCoachId(coachId);
        coachRepository.save(coach);
    }

    public void deleteCoachById(Long coachId) throws ServiceException {
        Coach coach = getCoachById(coachId);
        long packages = packageRepository.countByCoachCoachId(coachId);
        if (packages > 0) {
            throw new ServiceException(coach.getCoachName() + " is still used by "
                    + Validation.count(packages, "package") + "; deactivate the coach instead");
        }
        coachRepository.deleteById(coachId);
    }

    public List<CoachAvailability> getAvailability(Long coachId) throws ServiceException {
        if (!coachRepository.existsById(coachId)) {
            throw notFound(coachId);
        }
        return availabilityRepository.findByCoachCoachIdOrderByDayOfWeekAscStartTimeAsc(coachId);
    }

    // The form sends the whole week at once, so the old rows are replaced instead of merged.
    @Transactional
    public void replaceAvailability(Long coachId, List<CoachAvailability> availability) throws ServiceException {
        Coach coach = getCoachById(coachId);
        List<CoachAvailability> rows = availability == null ? List.of() : availability;
        validateAvailability(rows);
        availabilityRepository.deleteAllForCoach(coachId);
        List<CoachAvailability> saved = new ArrayList<>();
        for (CoachAvailability row : rows) {
            CoachAvailability copy = new CoachAvailability(row.getDayOfWeek(), row.getStartTime(), row.getEndTime());
            copy.setCoach(coach);
            saved.add(copy);
        }
        availabilityRepository.saveAll(saved);
    }

    static void validateAvailability(List<CoachAvailability> rows) {
        for (CoachAvailability row : rows) {
            if (row.getDayOfWeek() == null || row.getDayOfWeek() < 1 || row.getDayOfWeek() > 7) {
                throw new ServiceException("Field dayOfWeek must be between 1 (Monday) and 7 (Sunday)");
            }
            if (row.getStartTime() == null || row.getEndTime() == null) {
                throw new ServiceException("Fields startTime and endTime are required");
            }
            if (!row.getEndTime().isAfter(row.getStartTime())) {
                throw new ServiceException("Field endTime must be after startTime");
            }
        }
        List<CoachAvailability> sorted = rows.stream()
                .sorted(Comparator.comparing(CoachAvailability::getDayOfWeek)
                        .thenComparing(CoachAvailability::getStartTime))
                .toList();
        for (int i = 1; i < sorted.size(); i++) {
            CoachAvailability before = sorted.get(i - 1);
            CoachAvailability current = sorted.get(i);
            if (before.getDayOfWeek().equals(current.getDayOfWeek())
                    && current.getStartTime().isBefore(before.getEndTime())) {
                throw new ServiceException(String.format(
                        "%s-%s overlaps %s-%s on %s",
                        current.getStartTime(),
                        current.getEndTime(),
                        before.getStartTime(),
                        before.getEndTime(),
                        DayOfWeek.of(current.getDayOfWeek()).getDisplayName(TextStyle.FULL, Locale.ENGLISH)));
            }
        }
    }

    private void validate(Coach coach, Long coachId) {
        Validation.requireText(coach.getCoachName(), "coachName");
        Validation.requirePhone(coach.getPhoneNumber(), "phoneNumber");
        coach.setEmail(Validation.normalizeEmail(coach.getEmail()));
        Validation.requireEmail(coach.getEmail(), "email");
        if (coach.getExperienceYears() == null || coach.getExperienceYears() < 0) {
            throw new ServiceException("Field experienceYears must be 0 or more");
        }
        if (coach.getRating() != null && (coach.getRating() < 0 || coach.getRating() > 5)) {
            throw new ServiceException("Field rating must be between 0 and 5");
        }
        if (coach.getActive() == null) {
            coach.setActive(true);
        }
        coachRepository
                .findByEmailIgnoreCase(coach.getEmail())
                .filter(existing -> !existing.getCoachId().equals(coachId))
                .ifPresent(existing -> {
                    throw new ServiceException("Coach with email " + coach.getEmail() + " already exists");
                });
    }

    private static ServiceException notFound(Long coachId) {
        return new ServiceException("Coach with id " + coachId + " not found");
    }
}
