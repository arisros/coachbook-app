package com.coachbook.backend.master.venue;

import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.base.Validation;
import com.coachbook.backend.transaction.trainingpackage.TrainingPackageRepository;
import java.time.LocalTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class VenueService {

    static final LocalTime DEFAULT_OPEN = LocalTime.of(6, 0);
    static final LocalTime DEFAULT_CLOSE = LocalTime.of(22, 0);

    @Autowired
    private VenueRepository venueRepository;

    @Autowired
    private TrainingPackageRepository packageRepository;

    public List<Venue> getAllVenue() {
        return venueRepository.findAll();
    }

    public Venue getVenueById(Long venueId) throws ServiceException {
        return venueRepository.findById(venueId).orElseThrow(() -> notFound(venueId));
    }

    public void saveVenue(Venue venue) throws ServiceException {
        validate(venue);
        venue.setVenueId(null);
        venueRepository.save(venue);
    }

    public void updateVenue(Long venueId, Venue venue) throws ServiceException {
        if (!venueRepository.existsById(venueId)) {
            throw notFound(venueId);
        }
        validate(venue);
        venue.setVenueId(venueId);
        venueRepository.save(venue);
    }

    public void deleteVenueById(Long venueId) throws ServiceException {
        Venue venue = getVenueById(venueId);
        long packages = packageRepository.countByVenueVenueId(venueId);
        if (packages > 0) {
            throw new ServiceException(
                    "Venue " + venue.getVenueName() + " is still used by " + Validation.count(packages, "package"));
        }
        venueRepository.deleteById(venueId);
    }

    private void validate(Venue venue) {
        Validation.requireText(venue.getVenueName(), "venueName");
        Validation.requireText(venue.getAddress(), "address");
        Validation.requireText(venue.getCity(), "city");
        Validation.requirePhone(venue.getPhoneNumber(), "phoneNumber");
        if (venue.getCourtCount() == null) {
            venue.setCourtCount(1);
        }
        if (venue.getCourtCount() < 1) {
            throw new ServiceException("Field courtCount must be 1 or more");
        }
        validateOpeningHours(venue);
        resolveCoordinate(venue);
    }

    private static void validateOpeningHours(Venue venue) {
        if (venue.getOpenTime() == null && venue.getCloseTime() == null) {
            venue.setOpenTime(DEFAULT_OPEN);
            venue.setCloseTime(DEFAULT_CLOSE);
        }
        if (venue.getOpenTime() == null || venue.getCloseTime() == null) {
            throw new ServiceException("Fields openTime and closeTime must be filled together");
        }
        if (!venue.getCloseTime().isAfter(venue.getOpenTime())) {
            throw new ServiceException("Field closeTime must be after openTime");
        }
    }

    // A venue may have no coordinate yet; it then does not show up in the nearest coach search.
    private static void resolveCoordinate(Venue venue) {
        boolean hasLatitude = venue.getLatitude() != null;
        boolean hasLongitude = venue.getLongitude() != null;
        if (hasLatitude != hasLongitude) {
            throw new ServiceException("Fields latitude and longitude must be filled together");
        }
        String gmapsUrl = venue.getGmapsUrl();
        if (!hasLatitude && gmapsUrl != null && !gmapsUrl.isBlank()) {
            if (GmapsUrlParser.isShortLink(gmapsUrl)) {
                throw new ServiceException(
                        "Short Google Maps links are not supported, use the full URL from the browser");
            }
            Coordinate coordinate = GmapsUrlParser.parse(gmapsUrl)
                    .orElseThrow(() -> new ServiceException("Cannot read a coordinate from gmapsUrl"));
            venue.setLatitude(coordinate.latitude());
            venue.setLongitude(coordinate.longitude());
        }
        if (venue.getLatitude() == null) {
            return;
        }
        if (venue.getLatitude() < -90 || venue.getLatitude() > 90) {
            throw new ServiceException("Field latitude must be between -90 and 90");
        }
        if (venue.getLongitude() < -180 || venue.getLongitude() > 180) {
            throw new ServiceException("Field longitude must be between -180 and 180");
        }
    }

    private static ServiceException notFound(Long venueId) {
        return new ServiceException("Venue with id " + venueId + " not found");
    }
}
