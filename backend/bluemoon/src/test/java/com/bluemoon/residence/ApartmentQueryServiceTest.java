package com.bluemoon.residence;

import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.residence.api.ApartmentQueryService;
import com.bluemoon.residence.api.BillingApartmentDTO;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.support.ResidenceTestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class ApartmentQueryServiceTest {

    @Autowired
    private ApartmentQueryService apartmentQueryService;

    @Autowired
    private ApartmentRepository apartmentRepository;

    @Autowired
    private HouseholdRepository householdRepository;

    @Autowired
    private ResidenceTestData residenceTestData;

    @BeforeEach
    void setUp() {
        residenceTestData.clean();
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
    }

    @Test
    void includesVacantApartmentsWithNullHousehold() {
        Apartment vacant = saveApartment("A2", 2, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        Apartment occupied = saveApartment("A1", 1, new BigDecimal("80.50"), ApartmentType.STANDARD, ApartmentStatus.OCCUPIED);
        Household activeHousehold = saveHousehold(occupied, LocalDate.of(2025, 1, 1), null);

        List<BillingApartmentDTO> result = apartmentQueryService.getApartmentsForBilling();

        assertEquals(2, result.size());
        assertEquals(occupied.getId(), result.get(0).apartmentId());
        assertEquals("A1", result.get(0).apartmentCode());
        assertEquals(activeHousehold.getId(), result.get(0).activeHouseholdId());
        assertEquals(vacant.getId(), result.get(1).apartmentId());
        assertEquals("A2", result.get(1).apartmentCode());
        assertNull(result.get(1).activeHouseholdId());
    }

    @Test
    void ignoresHouseholdsThatMovedOut() {
        Apartment formerOnly = saveApartment("B1", 2, new BigDecimal("65.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        saveHousehold(formerOnly, LocalDate.of(2023, 1, 1), LocalDate.of(2023, 12, 31));
        saveHousehold(formerOnly, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31));

        Apartment movedOutThenActive = saveApartment("B2", 2, new BigDecimal("75.00"), ApartmentType.STANDARD, ApartmentStatus.OCCUPIED);
        saveHousehold(movedOutThenActive, LocalDate.of(2023, 1, 1), LocalDate.of(2024, 6, 30));
        Household currentHousehold = saveHousehold(movedOutThenActive, LocalDate.of(2025, 1, 1), null);

        List<BillingApartmentDTO> result = apartmentQueryService.getApartmentsForBilling();

        assertEquals(2, result.size());
        assertEquals(formerOnly.getId(), result.get(0).apartmentId());
        assertNull(result.get(0).activeHouseholdId());
        assertEquals(movedOutThenActive.getId(), result.get(1).apartmentId());
        assertEquals(currentHousehold.getId(), result.get(1).activeHouseholdId());
    }

    @Test
    void sortedByCodeWithAreaAndCode() {
        Apartment a301 = saveApartment("301", 3, new BigDecimal("85.25"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        Apartment a201 = saveApartment("201", 2, new BigDecimal("60.50"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        Apartment ph01 = saveApartment("PH01", 30, new BigDecimal("150.00"), ApartmentType.PENTHOUSE, ApartmentStatus.VACANT);

        List<BillingApartmentDTO> result = apartmentQueryService.getApartmentsForBilling();

        assertEquals(3, result.size());
        assertEquals(List.of("201", "301", "PH01"), result.stream().map(BillingApartmentDTO::apartmentCode).toList());
        assertEquals(a201.getId(), result.get(0).apartmentId());
        assertEquals(0, new BigDecimal("60.50").compareTo(result.get(0).areaM2()));
        assertEquals(a301.getId(), result.get(1).apartmentId());
        assertEquals(0, new BigDecimal("85.25").compareTo(result.get(1).areaM2()));
        assertEquals(ph01.getId(), result.get(2).apartmentId());
        assertEquals(0, new BigDecimal("150.00").compareTo(result.get(2).areaM2()));
    }

    @Test
    void emptyWhenNoApartments() {
        List<BillingApartmentDTO> result = apartmentQueryService.getApartmentsForBilling();

        assertTrue(result.isEmpty());
    }

    @Test
    void findActiveHouseholdIdReturnsActiveHouseholdWhenOccupied() {
        Apartment occupied = saveApartment("C1", 1, new BigDecimal("80.00"), ApartmentType.STANDARD, ApartmentStatus.OCCUPIED);
        saveHousehold(occupied, LocalDate.of(2023, 1, 1), LocalDate.of(2024, 6, 30));
        Household activeHousehold = saveHousehold(occupied, LocalDate.of(2025, 1, 1), null);

        Optional<Long> result = apartmentQueryService.findActiveHouseholdId(occupied.getId());

        assertEquals(Optional.of(activeHousehold.getId()), result);
    }

    @Test
    void findActiveHouseholdIdReturnsEmptyWhenVacantOrOnlyMovedOutHouseholds() {
        Apartment vacant = saveApartment("C2", 2, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        Apartment formerOnly = saveApartment("C3", 3, new BigDecimal("75.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        saveHousehold(formerOnly, LocalDate.of(2023, 1, 1), LocalDate.of(2024, 12, 31));

        assertEquals(Optional.empty(), apartmentQueryService.findActiveHouseholdId(vacant.getId()));
        assertEquals(Optional.empty(), apartmentQueryService.findActiveHouseholdId(formerOnly.getId()));
    }

    @Test
    void findActiveHouseholdIdThrowsNotFoundWhenApartmentDoesNotExist() {
        assertThrows(NotFoundException.class, () -> apartmentQueryService.findActiveHouseholdId(999_999L));
        assertThrows(NotFoundException.class, () -> apartmentQueryService.findActiveHouseholdId(null));
    }

    @Test
    void getApartmentIdOfHouseholdReturnsApartmentIdForActiveAndMovedOutHouseholds() {
        Apartment apartment = saveApartment("D1", 4, new BigDecimal("90.00"), ApartmentType.STANDARD, ApartmentStatus.OCCUPIED);
        Household movedOut = saveHousehold(apartment, LocalDate.of(2023, 1, 1), LocalDate.of(2024, 6, 30));
        Household active = saveHousehold(apartment, LocalDate.of(2025, 1, 1), null);

        assertEquals(apartment.getId(), apartmentQueryService.getApartmentIdOfHousehold(active.getId()));
        assertEquals(apartment.getId(), apartmentQueryService.getApartmentIdOfHousehold(movedOut.getId()));
    }

    @Test
    void getApartmentIdOfHouseholdThrowsNotFoundWhenHouseholdDoesNotExist() {
        assertThrows(NotFoundException.class, () -> apartmentQueryService.getApartmentIdOfHousehold(999_999L));
        assertThrows(NotFoundException.class, () -> apartmentQueryService.getApartmentIdOfHousehold(null));
    }

    private Apartment saveApartment(
            String code,
            int floor,
            BigDecimal areaM2,
            ApartmentType type,
            ApartmentStatus status
    ) {
        Apartment apartment = new Apartment();
        apartment.setCode(code);
        apartment.setFloor(floor);
        apartment.setAreaM2(areaM2);
        apartment.setType(type);
        apartment.setStatus(status);
        return apartmentRepository.save(apartment);
    }

    private Household saveHousehold(Apartment apartment, LocalDate moveInDate, LocalDate moveOutDate) {
        Household household = new Household();
        household.setApartment(apartment);
        household.setMoveInDate(moveInDate);
        household.setMoveOutDate(moveOutDate);
        return householdRepository.save(household);
    }
}
