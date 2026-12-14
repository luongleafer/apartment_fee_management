package com.bluemoon.residence;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChange;
import com.bluemoon.residence.entity.ResidenceChangeType;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.entity.TempResidence;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.HouseholdMemberCount;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidenceChangeRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import com.bluemoon.residence.repository.TempResidenceRepository;
import com.bluemoon.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ResidenceRepositoryTest {

    @Autowired
    private ApartmentRepository apartmentRepository;

    @Autowired
    private HouseholdRepository householdRepository;

    @Autowired
    private ResidentRepository residentRepository;

    @Autowired
    private ResidenceChangeRepository residenceChangeRepository;

    @Autowired
    private TempResidenceRepository tempResidenceRepository;

    @Autowired
    private TestUsers testUsers;

    @Test
    void findLatestChangeDateOfResidentReturnsMax() {
        UserAccount recorder = createStaff("repo_latest_change");
        Apartment apartment = saveApartment("901", 9);
        Household household = saveHousehold(apartment, LocalDate.of(2026, 1, 1), null);
        Resident withChanges = saveResident(
                household, "Nguyễn Văn A", LocalDate.of(1990, 1, 1), Gender.MALE,
                "001090000001", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        Resident withoutChanges = saveResident(
                household, "Trần Thị B", LocalDate.of(1992, 2, 2), Gender.FEMALE,
                "001092000002", RelationToHead.SPOUSE, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        saveChange(
                withChanges, ResidenceChangeType.MOVE_IN, household, null, null,
                RelationToHead.HEAD, LocalDate.of(2026, 1, 1), recorder.getId()
        );
        saveChange(
                withChanges, ResidenceChangeType.MOVE_OUT, household, null, null,
                null, LocalDate.of(2026, 3, 1), recorder.getId()
        );

        assertEquals(
                Optional.of(LocalDate.of(2026, 3, 1)),
                residenceChangeRepository.findLatestChangeDateOfResident(withChanges.getId())
        );
        assertEquals(
                Optional.empty(),
                residenceChangeRepository.findLatestChangeDateOfResident(withoutChanges.getId())
        );
    }

    @Test
    void findFirstByHouseholdIdOrderByIdAscReturnsFoundingRow() {
        UserAccount recorder = createStaff("repo_founding_row");
        Apartment apartment = saveApartment("902", 9);
        Household household = saveHousehold(apartment, LocalDate.of(2026, 12, 10), null);
        Resident head = saveResident(
                household, "Chủ Hộ", LocalDate.of(1985, 5, 5), Gender.MALE,
                "001085000010", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        Resident child = saveResident(
                household, "Con", LocalDate.of(2015, 6, 6), Gender.FEMALE,
                null, RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        ResidenceChange founding = saveChange(
                head, ResidenceChangeType.MOVE_IN, household, null, null,
                RelationToHead.HEAD, LocalDate.of(2026, 12, 10), recorder.getId()
        );
        saveChange(
                child, ResidenceChangeType.MOVE_IN, household, null, null,
                RelationToHead.CHILD, LocalDate.of(2026, 12, 11), recorder.getId()
        );

        Optional<ResidenceChange> found = residenceChangeRepository.findFirstByHouseholdIdOrderByIdAsc(household.getId());
        assertTrue(found.isPresent());
        assertEquals(founding.getId(), found.get().getId());
    }

    @Test
    void latestChangeTouchingHouseholdIncludesTransfersOut() {
        UserAccount recorder = createStaff("repo_touching_household");
        Apartment apartment1 = saveApartment("903", 9);
        Apartment apartment2 = saveApartment("904", 9);
        Household source = saveHousehold(apartment1, LocalDate.of(2026, 12, 1), null);
        Household target = saveHousehold(apartment2, LocalDate.of(2026, 12, 1), null);
        Resident head = saveResident(
                source, "Chủ Hộ Nguồn", LocalDate.of(1980, 1, 1), Gender.MALE,
                "001080000001", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        Resident member = saveResident(
                target, "Thành Viên Chuyển Đi", LocalDate.of(1995, 1, 1), Gender.FEMALE,
                "001095000001", RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        saveChange(
                head, ResidenceChangeType.MOVE_IN, source, null, null,
                RelationToHead.HEAD, LocalDate.of(2026, 12, 1), recorder.getId()
        );
        saveChange(
                member, ResidenceChangeType.TRANSFER, target, source, null,
                RelationToHead.CHILD, LocalDate.of(2026, 12, 12), recorder.getId()
        );

        assertEquals(
                Optional.of(LocalDate.of(2026, 12, 12)),
                residenceChangeRepository.findLatestChangeDateTouchingHousehold(source.getId())
        );
    }

    @Test
    void earliestChangeInHouseholdExcludingFoundingRow() {
        UserAccount recorder = createStaff("repo_earliest_excl");
        Apartment apartment = saveApartment("905", 9);
        Household household = saveHousehold(apartment, LocalDate.of(2026, 12, 10), null);
        Resident head = saveResident(
                household, "Chủ Hộ", LocalDate.of(1982, 3, 3), Gender.MALE,
                "001082000001", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        Resident member1 = saveResident(
                household, "Thành Viên 1", LocalDate.of(1986, 4, 4), Gender.FEMALE,
                "001086000001", RelationToHead.SPOUSE, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        Resident member2 = saveResident(
                household, "Thành Viên 2", LocalDate.of(2012, 5, 5), Gender.MALE,
                null, RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        ResidenceChange founding = saveChange(
                head, ResidenceChangeType.MOVE_IN, household, null, null,
                RelationToHead.HEAD, LocalDate.of(2026, 12, 10), recorder.getId()
        );
        saveChange(
                member1, ResidenceChangeType.MOVE_IN, household, null, null,
                RelationToHead.SPOUSE, LocalDate.of(2026, 12, 11), recorder.getId()
        );
        saveChange(
                member2, ResidenceChangeType.MOVE_IN, household, null, null,
                RelationToHead.CHILD, LocalDate.of(2026, 12, 13), recorder.getId()
        );

        assertEquals(
                Optional.of(LocalDate.of(2026, 12, 11)),
                residenceChangeRepository.findEarliestChangeDateInHouseholdExcluding(
                        household.getId(), founding.getId()
                )
        );
    }

    @Test
    void residentSearchMatchesNameOrIdNumberCaseInsensitive() {
        Apartment apartment1 = saveApartment("906", 9);
        Apartment apartment2 = saveApartment("907", 9);
        Household household1 = saveHousehold(apartment1, LocalDate.of(2026, 1, 1), null);
        Household household2 = saveHousehold(apartment2, LocalDate.of(2026, 1, 1), null);

        Resident a = saveResident(
                household1, "Nguyễn Văn A", LocalDate.of(1985, 3, 2), Gender.MALE,
                "001085000001", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        saveResident(
                household2, "Trần Thị B", LocalDate.of(1990, 4, 5), Gender.FEMALE,
                "079090000002", RelationToHead.HEAD, ResidenceType.TEMPORARY, ResidentStatus.ACTIVE
        );

        PageRequest pageable = PageRequest.of(0, 10, Sort.by(Sort.Order.asc("fullName").ignoreCase(), Sort.Order.asc("id")));

        Page<Resident> byName = residentRepository.search("%nguyễn%", null, null, null, null, pageable);
        assertEquals(1, byName.getTotalElements());
        assertEquals(a.getId(), byName.getContent().get(0).getId());
        assertEquals("906", byName.getContent().get(0).getHousehold().getApartment().getCode());

        Page<Resident> byIdNumber = residentRepository.search("%0010%", null, null, null, null, pageable);
        assertEquals(1, byIdNumber.getTotalElements());
        assertEquals(a.getId(), byIdNumber.getContent().get(0).getId());

        Page<Resident> byFilters = residentRepository.search(
                null, household2.getId(), apartment2.getId(), ResidentStatus.ACTIVE, ResidenceType.TEMPORARY, pageable
        );
        assertEquals(1, byFilters.getTotalElements());
        assertEquals("Trần Thị B", byFilters.getContent().get(0).getFullName());
    }

    @Test
    void householdSearchByApartmentCodeOrHeadName() {
        Apartment apartment1 = saveApartment("A-101", 1);
        Apartment apartment2 = saveApartment("B-202", 2);
        Household h1 = saveHousehold(apartment1, LocalDate.of(2026, 1, 10), null);
        Household h2 = saveHousehold(apartment2, LocalDate.of(2026, 2, 10), null);

        saveResident(
                h1, "Lê Minh Hoàng", LocalDate.of(1984, 1, 1), Gender.MALE,
                "001084000001", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        // Non-head ACTIVE member and inactive former heads matching "thu hà" must not match h1.
        saveResident(
                h1, "Nguyễn Thu Hà", LocalDate.of(1986, 3, 3), Gender.FEMALE,
                "001086000011", RelationToHead.SPOUSE, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        saveResident(
                h1, "Trần Thu Hà", LocalDate.of(1955, 4, 4), Gender.FEMALE,
                "001055000012", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.DECEASED
        );
        saveResident(
                h1, "Đỗ Thu Hà", LocalDate.of(1960, 5, 5), Gender.FEMALE,
                "001060000013", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );
        saveResident(
                h2, "Phạm Thu Hà", LocalDate.of(1988, 2, 2), Gender.FEMALE,
                "001088000002", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        // Second member in h2 also matching "thu hà" must not duplicate h2 in search results.
        saveResident(
                h2, "Ngô Thu Hà", LocalDate.of(1990, 6, 6), Gender.FEMALE,
                "001090000014", RelationToHead.SPOUSE, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        PageRequest pageable = PageRequest.of(
                0, 10, Sort.by(Sort.Order.asc("apartment.code").ignoreCase(), Sort.Order.asc("id"))
        );

        Page<Household> byCode = householdRepository.search("%a-10%", null, null, pageable);
        assertEquals(1, byCode.getTotalElements());
        assertEquals(h1.getId(), byCode.getContent().get(0).getId());

        Page<Household> byHeadName = householdRepository.search("%thu hà%", null, null, pageable);
        assertEquals(1, byHeadName.getTotalElements());
        assertEquals(1, byHeadName.getContent().size());
        assertEquals(h2.getId(), byHeadName.getContent().get(0).getId());
    }

    @Test
    void householdSearchActiveFilter() {
        Apartment apartment1 = saveApartment("C-301", 3);
        Apartment apartment2 = saveApartment("C-302", 3);
        Household active = saveHousehold(apartment1, LocalDate.of(2026, 1, 1), null);
        Household ended = saveHousehold(apartment2, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31));

        PageRequest pageable = PageRequest.of(0, 10, Sort.by(Sort.Order.asc("id")));

        Page<Household> activeOnly = householdRepository.search(null, null, true, pageable);
        assertTrue(activeOnly.getContent().stream().anyMatch(h -> h.getId().equals(active.getId())));
        assertFalse(activeOnly.getContent().stream().anyMatch(h -> h.getId().equals(ended.getId())));

        Page<Household> endedOnly = householdRepository.search(null, null, false, pageable);
        assertTrue(endedOnly.getContent().stream().anyMatch(h -> h.getId().equals(ended.getId())));
        assertFalse(endedOnly.getContent().stream().anyMatch(h -> h.getId().equals(active.getId())));

        Page<Household> both = householdRepository.search(null, apartment1.getId(), null, pageable);
        assertEquals(1, both.getTotalElements());
        assertEquals(active.getId(), both.getContent().get(0).getId());
    }

    @Test
    void auxiliaryRepositoryQueriesWork() {
        UserAccount recorder = createStaff("repo_aux_queries");
        Apartment apartment = saveApartment("D-401", 4);
        Household household = saveHousehold(apartment, LocalDate.of(2026, 1, 1), null);
        Resident head = saveResident(
                household, "Chủ Hộ D", LocalDate.of(1980, 1, 1), Gender.MALE,
                "001080000401", RelationToHead.HEAD, ResidenceType.TEMPORARY, ResidentStatus.ACTIVE
        );
        saveResident(
                household, "Thành Viên D", LocalDate.of(2005, 1, 1), Gender.FEMALE,
                "001005000401", RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        saveResident(
                household, "Đã Chuyển Đi", LocalDate.of(1999, 1, 1), Gender.MALE,
                "001099000401", RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );

        assertTrue(householdRepository.existsByApartmentIdAndMoveOutDateIsNull(apartment.getId()));
        assertTrue(householdRepository.findWithLockById(household.getId()).isPresent());

        Map<Long, Long> counts = residentRepository
                .countByHouseholdIds(List.of(household.getId()), ResidentStatus.ACTIVE)
                .stream()
                .collect(Collectors.toMap(HouseholdMemberCount::householdId, HouseholdMemberCount::count));
        assertEquals(2L, counts.get(household.getId()));

        ResidenceChange c1 = saveChange(
                head, ResidenceChangeType.MOVE_IN, household, null, null,
                RelationToHead.HEAD, LocalDate.of(2026, 1, 1), recorder.getId()
        );
        ResidenceChange c2 = saveChange(
                head, ResidenceChangeType.MOVE_OUT, household, null, null,
                null, LocalDate.of(2026, 2, 1), recorder.getId()
        );
        ResidenceChange c3 = saveChange(
                head, ResidenceChangeType.MOVE_IN, household, null, null,
                RelationToHead.HEAD, LocalDate.of(2026, 3, 1), recorder.getId()
        );

        assertEquals(
                Optional.of(LocalDate.of(2026, 2, 1)),
                residenceChangeRepository.findLatestChangeDateOfResidentBefore(head.getId(), c3.getId())
        );
        assertEquals(
                Optional.of(LocalDate.of(2026, 2, 1)),
                residenceChangeRepository.findEarliestChangeDateOfResidentExcludingType(
                        head.getId(), ResidenceChangeType.MOVE_IN
                )
        );
        assertEquals(
                List.of(c3.getId(), c2.getId(), c1.getId()),
                residenceChangeRepository.findByResidentIdOrderByChangeDateDescIdDesc(head.getId())
                        .stream()
                        .map(ResidenceChange::getId)
                        .toList()
        );

        TempResidence tr1 = new TempResidence();
        tr1.setResident(head);
        tr1.setFromDate(LocalDate.of(2025, 12, 1));
        tr1.setToDate(LocalDate.of(2025, 12, 31));
        tr1.setReason("Old");
        tempResidenceRepository.save(tr1);

        TempResidence tr2 = new TempResidence();
        tr2.setResident(head);
        tr2.setFromDate(LocalDate.of(2026, 1, 1));
        tr2.setToDate(LocalDate.of(2026, 6, 30));
        tr2.setReason("Current");
        tempResidenceRepository.save(tr2);

        List<TempResidence> foundTemp = tempResidenceRepository.findByResidentIdAndFromDateGreaterThanEqual(
                head.getId(), LocalDate.of(2026, 1, 1)
        );
        assertEquals(1, foundTemp.size());
        assertEquals(tr2.getId(), foundTemp.get(0).getId());
    }

    @Test
    void findLatestMoveOutDateByApartmentIdReturnsMaxEndedDate() {
        Apartment aptWithHistory = saveApartment("D-402", 4);
        Apartment aptWithoutEnded = saveApartment("D-403", 4);

        saveHousehold(aptWithHistory, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 6, 30));
        saveHousehold(aptWithHistory, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 5));
        saveHousehold(aptWithHistory, LocalDate.of(2026, 12, 6), null);
        saveHousehold(aptWithoutEnded, LocalDate.of(2026, 1, 1), null);

        assertEquals(
                Optional.of(LocalDate.of(2026, 12, 5)),
                householdRepository.findLatestMoveOutDateByApartmentId(aptWithHistory.getId())
        );
        assertEquals(
                Optional.empty(),
                householdRepository.findLatestMoveOutDateByApartmentId(aptWithoutEnded.getId())
        );
    }

    private UserAccount createStaff(String username) {
        return testUsers.create(username, Role.STAFF, AccountStatus.ACTIVE, false);
    }

    private Apartment saveApartment(String code, int floor) {
        Apartment apartment = new Apartment();
        apartment.setCode(code);
        apartment.setFloor(floor);
        apartment.setAreaM2(new BigDecimal("75.00"));
        apartment.setType(ApartmentType.STANDARD);
        apartment.setStatus(ApartmentStatus.OCCUPIED);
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
            LocalDate dateOfBirth,
            Gender gender,
            String idNumber,
            RelationToHead relationToHead,
            ResidenceType residenceType,
            ResidentStatus status
    ) {
        Resident resident = new Resident();
        resident.setHousehold(household);
        resident.setFullName(fullName);
        resident.setDateOfBirth(dateOfBirth);
        resident.setGender(gender);
        resident.setIdNumber(idNumber);
        resident.setRelationToHead(relationToHead);
        resident.setResidenceType(residenceType);
        resident.setStatus(status);
        return residentRepository.save(resident);
    }

    private ResidenceChange saveChange(
            Resident resident,
            ResidenceChangeType type,
            Household household,
            Household fromHousehold,
            Resident previousHead,
            RelationToHead relationToHead,
            LocalDate changeDate,
            Long recordedBy
    ) {
        ResidenceChange change = new ResidenceChange();
        change.setResident(resident);
        change.setType(type);
        change.setHousehold(household);
        change.setFromHousehold(fromHousehold);
        change.setPreviousHead(previousHead);
        change.setRelationToHead(relationToHead);
        change.setChangeDate(changeDate);
        change.setRecordedBy(recordedBy);
        change.setCreatedAt(LocalDateTime.of(2026, 12, 14, 9, 0, 0));
        return residenceChangeRepository.save(change);
    }
}
