package com.coachbook.backend.master.sport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.transaction.trainingpackage.TrainingPackageRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SportServiceTest {

    @Mock
    private SportRepository sportRepository;

    @Mock
    private TrainingPackageRepository packageRepository;

    @InjectMocks
    private SportService sportService;

    private Sport sport;

    @BeforeEach
    void setUp() {
        sport = new Sport();
        sport.setSportName("Surfing");
        sport.setCategory(" outdoor ");
        sport.setMinPlayers(1);
        sport.setMaxPlayers(2);
    }

    @Test
    void testSaveSportNormalizesCategoryAndDefaultsActive() {
        sportService.saveSport(sport);

        assertEquals("OUTDOOR", sport.getCategory());
        assertTrue(sport.getActive());
        verify(sportRepository).save(sport);
    }

    @Test
    void testSaveSportInvalidCategory() {
        sport.setCategory("WATER");

        ServiceException e = assertThrows(ServiceException.class, () -> sportService.saveSport(sport));

        assertEquals("Field category must be INDOOR or OUTDOOR", e.getMessage());
        verify(sportRepository, never()).save(any());
    }

    @Test
    void testSaveSportMaxBelowMin() {
        sport.setMinPlayers(5);
        sport.setMaxPlayers(2);

        ServiceException e = assertThrows(ServiceException.class, () -> sportService.saveSport(sport));

        assertEquals("Field maxPlayers must not be less than minPlayers", e.getMessage());
    }

    @Test
    void testSaveSportDuplicateName() {
        Sport existing = new Sport();
        existing.setSportId(7L);
        when(sportRepository.findBySportNameIgnoreCase("Surfing")).thenReturn(Optional.of(existing));

        ServiceException e = assertThrows(ServiceException.class, () -> sportService.saveSport(sport));

        assertEquals("Sport Surfing already exists", e.getMessage());
    }

    @Test
    void testUpdateSportKeepsOwnName() {
        Sport existing = new Sport();
        existing.setSportId(1L);
        when(sportRepository.existsById(1L)).thenReturn(true);
        when(sportRepository.findBySportNameIgnoreCase("Surfing")).thenReturn(Optional.of(existing));

        sportService.updateSport(1L, sport);

        assertEquals(1L, sport.getSportId());
        verify(sportRepository).save(sport);
    }

    @Test
    void testDeleteSportStillUsedByPackages() {
        sport.setSportName("Surfing");
        when(sportRepository.findById(1L)).thenReturn(Optional.of(sport));
        when(packageRepository.countBySportSportId(1L)).thenReturn(3L);

        ServiceException e = assertThrows(ServiceException.class, () -> sportService.deleteSportById(1L));

        assertEquals("Sport Surfing is still used by 3 packages; deactivate the sport instead", e.getMessage());
        verify(sportRepository, never()).deleteById(any());
    }

    @Test
    void testGetSportByIdNotFound() {
        when(sportRepository.findById(99L)).thenReturn(Optional.empty());

        ServiceException e = assertThrows(ServiceException.class, () -> sportService.getSportById(99L));

        assertEquals("Sport with id 99 not found", e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"#19c3cf", "#FF6B1A", "#3FBF55", "#7AA0FF"})
    void testThemeColorFromBrandGuideIsAccepted(String color) {
        sport.setThemeColor(color);

        sportService.saveSport(sport);

        assertEquals(color.toUpperCase(), sport.getThemeColor());
    }

    @Test
    void testThemeColorTooDarkForInkIsRejected() {
        sport.setThemeColor("#4D7CFF");

        ServiceException e = assertThrows(ServiceException.class, () -> sportService.saveSport(sport));

        assertEquals("Field themeColor #4D7CFF is too dark for ink text (contrast 4.46, needs 4.50)", e.getMessage());
    }

    @Test
    void testThemeColorMustBeHex() {
        sport.setThemeColor("blue");

        ServiceException e = assertThrows(ServiceException.class, () -> sportService.saveSport(sport));

        assertEquals("Field themeColor must be a hex colour like #19C3CF", e.getMessage());
    }

    @Test
    void testBlankThemeAndIconBecomeNull() {
        sport.setThemeColor(" ");
        sport.setIcon("");

        sportService.saveSport(sport);

        assertNull(sport.getThemeColor());
        assertNull(sport.getIcon());
    }

    @Test
    void testUnknownIconIsRejected() {
        sport.setIcon("tennis");

        ServiceException e = assertThrows(ServiceException.class, () -> sportService.saveSport(sport));

        assertEquals("Field icon must be one of surf, skate, soccer, swim", e.getMessage());
    }
}
