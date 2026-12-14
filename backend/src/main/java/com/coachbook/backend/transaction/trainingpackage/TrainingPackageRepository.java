package com.coachbook.backend.transaction.trainingpackage;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TrainingPackageRepository extends JpaRepository<TrainingPackage, Long> {

    List<TrainingPackage> findBySportSportId(Long sportId);

    List<TrainingPackage> findByActiveTrue();

    List<TrainingPackage> findBySportSportIdAndActiveTrue(Long sportId);

    Optional<TrainingPackage> findTopByPackageNumberStartingWithOrderByPackageNumberDesc(String prefix);

    long countByCoachCoachId(Long coachId);

    long countBySportSportId(Long sportId);

    long countByVenueVenueId(Long venueId);
}
