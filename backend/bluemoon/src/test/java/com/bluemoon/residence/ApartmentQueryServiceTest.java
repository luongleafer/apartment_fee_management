package com.bluemoon.residence;

import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.residence.api.ApartmentQueryService;
import com.bluemoon.residence.api.ApartmentSummaryDTO;
import com.bluemoon.residence.api.BillingApartmentDTO;
import com.bluemoon.residence.api.NoticeRecipientDTO;
import com.bluemoon.residence.api.NoticeRecipientType;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentOwner;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.repository.ApartmentOwnerRepository;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import com.bluemoon.support.ResidenceTestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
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
    private ResidentRepository residentRepository;

    @Autowired
    private ApartmentOwnerRepository apartmentOwnerRepository;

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

    @Test
    void getApartmentSummariesReturnsMatchingMapIgnoringNullsDuplicatesAndMissingIds() {
        Apartment a1 = saveApartment("E1", 5, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        Apartment a2 = saveApartment("E2", 5, new BigDecimal("85.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        saveApartment("E3", 5, new BigDecimal("95.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);

        assertTrue(apartmentQueryService.getApartmentSummaries(null).isEmpty());
        assertTrue(apartmentQueryService.getApartmentSummaries(List.of()).isEmpty());

        Map<Long, ApartmentSummaryDTO> result = apartmentQueryService.getApartmentSummaries(
                Arrays.asList(a1.getId(), null, a2.getId(), a1.getId(), 999_999L)
        );

        assertEquals(2, result.size());
        assertEquals(new ApartmentSummaryDTO(a1.getId(), "E1"), result.get(a1.getId()));
        assertEquals(new ApartmentSummaryDTO(a2.getId(), "E2"), result.get(a2.getId()));
    }

    @Test
    void getNoticeRecipientsResolvesHouseholdHeadOrPrimaryOwnerAtPrintTime() {
        // 1. Occupied apartment where head is NOT linked to an owner -> HOUSEHOLD_HEAD, phone = null
        Apartment tenantApt = saveApartment("F1", 6, new BigDecimal("75.00"), ApartmentType.STANDARD, ApartmentStatus.OCCUPIED);
        saveOwner(tenantApt, "Chủ nhà F1", "0900000001", null, true, LocalDate.of(2020, 1, 1), null);
        Household oldHh = saveHousehold(tenantApt, LocalDate.of(2022, 1, 1), LocalDate.of(2024, 12, 31));
        saveResident(oldHh, "Chủ hộ cũ", RelationToHead.HEAD, ResidentStatus.MOVED_OUT);
        Household tenantHh = saveHousehold(tenantApt, LocalDate.of(2025, 1, 1), null);
        saveResident(tenantHh, "Chủ hộ thuê F1", RelationToHead.HEAD, ResidentStatus.ACTIVE);
        saveResident(tenantHh, "Thành viên F1", RelationToHead.SPOUSE, ResidentStatus.ACTIVE);

        // 2. Occupied apartment where head IS a current owner -> HOUSEHOLD_HEAD with owner's phone
        Apartment ownerOccupiedApt = saveApartment("F2", 6, new BigDecimal("80.00"), ApartmentType.STANDARD, ApartmentStatus.OCCUPIED);
        Household ownerHh = saveHousehold(ownerOccupiedApt, LocalDate.of(2024, 1, 1), null);
        Resident ownerHead = saveResident(ownerHh, "Chủ hộ kiêm chủ nhà F2", RelationToHead.HEAD, ResidentStatus.ACTIVE);
        saveOwner(ownerOccupiedApt, "Chủ hộ kiêm chủ nhà F2", "0900000002", ownerHead.getId(), true, LocalDate.of(2024, 1, 1), null);

        // 3. Vacant apartment (only ended household & ended former primary owner) -> current PRIMARY_OWNER
        Apartment vacantApt = saveApartment("F3", 6, new BigDecimal("90.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        Household movedOutHh = saveHousehold(vacantApt, LocalDate.of(2021, 1, 1), LocalDate.of(2023, 12, 31));
        saveResident(movedOutHh, "Cựu chủ hộ F3", RelationToHead.HEAD, ResidentStatus.MOVED_OUT);
        saveOwner(vacantApt, "Chủ cũ F3", "0900000099", null, true, LocalDate.of(2020, 1, 1), LocalDate.of(2023, 12, 31));
        saveOwner(vacantApt, "Đồng sở hữu F3", "0900000033", null, false, LocalDate.of(2024, 1, 1), null);
        saveOwner(vacantApt, "Chủ đại diện F3", "0900000003", null, true, LocalDate.of(2024, 1, 1), null);

        assertTrue(apartmentQueryService.getNoticeRecipients(null).isEmpty());
        assertTrue(apartmentQueryService.getNoticeRecipients(List.of()).isEmpty());

        Map<Long, NoticeRecipientDTO> result = apartmentQueryService.getNoticeRecipients(
                Arrays.asList(tenantApt.getId(), ownerOccupiedApt.getId(), vacantApt.getId(), null, 999_999L)
        );

        assertEquals(3, result.size());

        NoticeRecipientDTO r1 = result.get(tenantApt.getId());
        assertEquals("F1", r1.apartmentCode());
        assertEquals(tenantHh.getId(), r1.activeHouseholdId());
        assertEquals("Chủ hộ thuê F1", r1.fullName());
        assertNull(r1.phone());
        assertEquals(NoticeRecipientType.HOUSEHOLD_HEAD, r1.type());

        NoticeRecipientDTO r2 = result.get(ownerOccupiedApt.getId());
        assertEquals("F2", r2.apartmentCode());
        assertEquals(ownerHh.getId(), r2.activeHouseholdId());
        assertEquals("Chủ hộ kiêm chủ nhà F2", r2.fullName());
        assertEquals("0900000002", r2.phone());
        assertEquals(NoticeRecipientType.HOUSEHOLD_HEAD, r2.type());

        NoticeRecipientDTO r3 = result.get(vacantApt.getId());
        assertEquals("F3", r3.apartmentCode());
        assertNull(r3.activeHouseholdId());
        assertEquals("Chủ đại diện F3", r3.fullName());
        assertEquals("0900000003", r3.phone());
        assertEquals(NoticeRecipientType.PRIMARY_OWNER, r3.type());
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

    private Resident saveResident(
            Household household,
            String fullName,
            RelationToHead relationToHead,
            ResidentStatus status
    ) {
        Resident resident = new Resident();
        resident.setHousehold(household);
        resident.setFullName(fullName);
        resident.setDateOfBirth(LocalDate.of(1990, 1, 1));
        resident.setGender(Gender.MALE);
        resident.setRelationToHead(relationToHead);
        resident.setResidenceType(ResidenceType.PERMANENT);
        resident.setStatus(status);
        return residentRepository.save(resident);
    }

    private ApartmentOwner saveOwner(
            Apartment apartment,
            String fullName,
            String phone,
            Long residentId,
            boolean primary,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        ApartmentOwner owner = new ApartmentOwner();
        owner.setApartment(apartment);
        owner.setFullName(fullName);
        owner.setPhone(phone);
        owner.setResidentId(residentId);
        owner.setPrimary(primary);
        owner.setFromDate(fromDate);
        owner.setToDate(toDate);
        return apartmentOwnerRepository.save(owner);
    }
}
