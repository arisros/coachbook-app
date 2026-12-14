package com.coachbook.backend.master.coach;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface CoachAvailabilityRepository extends JpaRepository<CoachAvailability, Long> {

    List<CoachAvailability> findByCoachCoachIdOrderByDayOfWeekAscStartTimeAsc(Long coachId);

    @Modifying
    @Query("delete from CoachAvailability a where a.coach.coachId = :coachId")
    void deleteAllForCoach(@Param("coachId") Long coachId);
}
