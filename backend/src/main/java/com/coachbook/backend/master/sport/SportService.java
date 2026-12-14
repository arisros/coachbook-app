package com.coachbook.backend.master.sport;

import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.base.Validation;
import com.coachbook.backend.transaction.trainingpackage.TrainingPackageRepository;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class SportService {

    static final Set<String> CATEGORIES = Set.of("INDOOR", "OUTDOOR");
    static final Set<String> ICONS = Set.of("surf", "skate", "soccer", "swim");

    @Autowired
    private SportRepository sportRepository;

    @Autowired
    private TrainingPackageRepository packageRepository;

    public List<Sport> getAllSport() {
        return sportRepository.findAll();
    }

    public Sport getSportById(Long sportId) throws ServiceException {
        return sportRepository.findById(sportId).orElseThrow(() -> notFound(sportId));
    }

    public void saveSport(Sport sport) throws ServiceException {
        validate(sport, null);
        sport.setSportId(null);
        sportRepository.save(sport);
    }

    public void updateSport(Long sportId, Sport sport) throws ServiceException {
        if (!sportRepository.existsById(sportId)) {
            throw notFound(sportId);
        }
        validate(sport, sportId);
        sport.setSportId(sportId);
        sportRepository.save(sport);
    }

    public void deleteSportById(Long sportId) throws ServiceException {
        Sport sport = getSportById(sportId);
        long packages = packageRepository.countBySportSportId(sportId);
        if (packages > 0) {
            throw new ServiceException("Sport " + sport.getSportName() + " is still used by "
                    + Validation.count(packages, "package") + "; deactivate the sport instead");
        }
        sportRepository.deleteById(sportId);
    }

    private void validate(Sport sport, Long sportId) {
        Validation.requireText(sport.getSportName(), "sportName");
        Validation.requireText(sport.getCategory(), "category");
        String category = sport.getCategory().trim().toUpperCase(Locale.ROOT);
        if (!CATEGORIES.contains(category)) {
            throw new ServiceException("Field category must be INDOOR or OUTDOOR");
        }
        sport.setCategory(category);
        if (sport.getMinPlayers() == null || sport.getMinPlayers() < 1) {
            throw new ServiceException("Field minPlayers must be 1 or more");
        }
        if (sport.getMaxPlayers() == null || sport.getMaxPlayers() < sport.getMinPlayers()) {
            throw new ServiceException("Field maxPlayers must not be less than minPlayers");
        }
        if (sport.getActive() == null) {
            sport.setActive(true);
        }
        validateTheme(sport);
        sportRepository
                .findBySportNameIgnoreCase(sport.getSportName().trim())
                .filter(existing -> !existing.getSportId().equals(sportId))
                .ifPresent(existing -> {
                    throw new ServiceException("Sport " + sport.getSportName() + " already exists");
                });
    }

    private static void validateTheme(Sport sport) {
        String color = blankToNull(sport.getThemeColor());
        if (color != null) {
            if (!ThemeColor.isHex(color)) {
                throw new ServiceException("Field themeColor must be a hex colour like #19C3CF");
            }
            color = color.toUpperCase(Locale.ROOT);
            double contrast = ThemeColor.contrastWithInk(color);
            if (contrast < ThemeColor.MIN_CONTRAST) {
                throw new ServiceException(String.format(
                        Locale.ROOT,
                        "Field themeColor %s is too dark for ink text (contrast %.2f, needs %.2f)",
                        color,
                        contrast,
                        ThemeColor.MIN_CONTRAST));
            }
        }
        sport.setThemeColor(color);
        String icon = blankToNull(sport.getIcon());
        if (icon != null && !ICONS.contains(icon)) {
            throw new ServiceException("Field icon must be one of surf, skate, soccer, swim");
        }
        sport.setIcon(icon);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static ServiceException notFound(Long sportId) {
        return new ServiceException("Sport with id " + sportId + " not found");
    }
}
