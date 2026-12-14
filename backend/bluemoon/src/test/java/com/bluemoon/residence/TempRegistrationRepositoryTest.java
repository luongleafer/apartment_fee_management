package com.bluemoon.residence;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChangeType;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.entity.TempAbsence;
import com.bluemoon.residence.entity.TempResidence;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidenceChangeRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import com.bluemoon.residence.repository.TempAbsenceRepository;
import com.bluemoon.residence.repository.TempResidenceRepository;
import com.bluemoon.support.ResidenceTestData;
import com.bluemoon.support.TestUsers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class TempRegistrationRepositoryTest {

    @Autowired
    private TempResidenceRepository tempResidenceRepository;

    @Autowired
    private TempAbsenceRepository tempAbsenceRepository;

    @Autowired
    private ResidenceChangeRepository residenceChangeRepository;

    @Autowired
    private HouseholdRepository householdRepository;

    @Autowired
    private ResidentRepository residentRepository;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private ResidenceTestData residenceTestData;

    @Autowired
    private TestUsers testUsers;

    @BeforeEach
    void setUp() {
        residenceTestData.clean();
        userAccountRepository.deleteAll();
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
        userAccountRepository.deleteAll();
    }

    @Test
    void overlapIncludesBoundaryDays() {
        long apt = residenceTestData.apartment("101");
        long household = residenceTestData.household(apt, LocalDate.of(2025, 1, 1), null);
        long resident = residenceTestData.resident(
                household, "Nguyễn Văn A", LocalDate.of(1990, 1, 1), Gender.MALE,
                "001090000001", RelationToHead.HEAD, ResidenceType.TEMPORARY, ResidentStatus.ACTIVE
        );
        long otherResident = residenceTestData.resident(
                household, "Trần Thị B", LocalDate.of(1992, 2, 2), Gender.FEMALE,
                "001092000002", RelationToHead.SPOUSE, ResidenceType.TEMPORARY, ResidentStatus.ACTIVE
        );

        residenceTestData.tempResidence(resident, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31));

        assertTrue(tempResidenceRepository.existsOverlapping(
                resident, LocalDate.of(2026, 3, 31), LocalDate.of(2026, 4, 30)
        ));
        assertFalse(tempResidenceRepository.existsOverlapping(
                resident, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30)
        ));
        assertTrue(tempResidenceRepository.existsOverlapping(
                resident, LocalDate.of(2025, 12, 1), LocalDate.of(2026, 1, 1)
        ));
        assertFalse(tempResidenceRepository.existsOverlapping(
                resident, LocalDate.of(2025, 12, 1), LocalDate.of(2025, 12, 31)
        ));
        assertFalse(tempResidenceRepository.existsOverlapping(
                otherResident, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)
        ));

        residenceTestData.tempAbsence(resident, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31));

        assertTrue(tempAbsenceRepository.existsOverlapping(
                resident, LocalDate.of(2026, 3, 31), LocalDate.of(2026, 4, 30)
        ));
        assertFalse(tempAbsenceRepository.existsOverlapping(
                resident, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30)
        ));
        assertTrue(tempAbsenceRepository.existsOverlapping(
                resident, LocalDate.of(2025, 12, 1), LocalDate.of(2026, 1, 1)
        ));
        assertFalse(tempAbsenceRepository.existsOverlapping(
                resident, LocalDate.of(2025, 12, 1), LocalDate.of(2025, 12, 31)
        ));
        assertFalse(tempAbsenceRepository.existsOverlapping(
                otherResident, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)
        ));
    }

    @Test
    void searchFiltersByResidentHouseholdAndActiveOn() {
        long apt1 = residenceTestData.apartment("201");
        long apt2 = residenceTestData.apartment("202");
        long h1 = residenceTestData.household(apt1, LocalDate.of(2025, 1, 1), null);
        long h2 = residenceTestData.household(apt2, LocalDate.of(2025, 1, 1), null);

        long r1 = residenceTestData.resident(
                h1, "Nguyễn Văn Một", LocalDate.of(1990, 1, 1), Gender.MALE,
                "001090000101", RelationToHead.HEAD, ResidenceType.TEMPORARY, ResidentStatus.ACTIVE
        );
        long r1MovedOut = residenceTestData.resident(
                h1, "Nguyễn Văn Đã Đi", LocalDate.of(1993, 3, 3), Gender.MALE,
                "001093000102", RelationToHead.CHILD, ResidenceType.TEMPORARY, ResidentStatus.MOVED_OUT
        );
        long r2 = residenceTestData.resident(
                h2, "Trần Thị Hai", LocalDate.of(1991, 2, 2), Gender.FEMALE,
                "001091000201", RelationToHead.HEAD, ResidenceType.TEMPORARY, ResidentStatus.ACTIVE
        );

        long tr1Current = residenceTestData.tempResidence(r1, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31));
        long tr1Future = residenceTestData.tempResidence(r1, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30));
        long trMovedOut = residenceTestData.tempResidence(r1MovedOut, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31));
        long tr2Current = residenceTestData.tempResidence(r2, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28));

        Page<TempResidence> trByR1 = tempResidenceRepository.search(r1, null, null, Pageable.unpaged());
        assertEquals(Set.of(tr1Current, tr1Future), trByR1.getContent().stream().map(TempResidence::getId).collect(Collectors.toSet()));
        assertEquals("Nguyễn Văn Một", trByR1.getContent().get(0).getResident().getFullName());
        assertEquals(h1, trByR1.getContent().get(0).getResident().getHousehold().getId());
        assertEquals("201", trByR1.getContent().get(0).getResident().getHousehold().getApartment().getCode());

        Page<TempResidence> trByH2 = tempResidenceRepository.search(null, h2, null, Pageable.unpaged());
        assertEquals(List.of(tr2Current), trByH2.getContent().stream().map(TempResidence::getId).toList());

        Page<TempResidence> trActive = tempResidenceRepository.search(
                null, null, LocalDate.of(2026, 2, 15), Pageable.unpaged()
        );
        assertEquals(
                Set.of(tr1Current, tr2Current),
                trActive.getContent().stream().map(TempResidence::getId).collect(Collectors.toSet())
        );
        assertFalse(trActive.getContent().stream().anyMatch(t -> t.getId().equals(tr1Future) || t.getId().equals(trMovedOut)));

        Page<TempResidence> trPaged = tempResidenceRepository.search(
                r1, null, null, PageRequest.of(0, 1, Sort.by(Sort.Order.desc("fromDate"), Sort.Order.desc("id")))
        );
        assertEquals(2L, trPaged.getTotalElements());
        assertEquals(1, trPaged.getContent().size());
        assertEquals(tr1Future, trPaged.getContent().get(0).getId());

        long ta1Current = residenceTestData.tempAbsence(r1, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31));
        long ta1Future = residenceTestData.tempAbsence(r1, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30));
        long taMovedOut = residenceTestData.tempAbsence(r1MovedOut, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31));
        long ta2Current = residenceTestData.tempAbsence(r2, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28));

        Page<TempAbsence> taByR1 = tempAbsenceRepository.search(r1, null, null, Pageable.unpaged());
        assertEquals(Set.of(ta1Current, ta1Future), taByR1.getContent().stream().map(TempAbsence::getId).collect(Collectors.toSet()));
        assertEquals("201", taByR1.getContent().get(0).getResident().getHousehold().getApartment().getCode());

        Page<TempAbsence> taByH2 = tempAbsenceRepository.search(null, h2, null, Pageable.unpaged());
        assertEquals(List.of(ta2Current), taByH2.getContent().stream().map(TempAbsence::getId).toList());

        Page<TempAbsence> taActive = tempAbsenceRepository.search(
                null, null, LocalDate.of(2026, 2, 15), Pageable.unpaged()
        );
        assertEquals(
                Set.of(ta1Current, ta2Current),
                taActive.getContent().stream().map(TempAbsence::getId).collect(Collectors.toSet())
        );
        assertFalse(taActive.getContent().stream().anyMatch(t -> t.getId().equals(ta1Future) || t.getId().equals(taMovedOut)));

        Page<TempAbsence> taPaged = tempAbsenceRepository.search(
                r1, null, null, PageRequest.of(0, 1, Sort.by(Sort.Order.desc("fromDate"), Sort.Order.desc("id")))
        );
        assertEquals(2L, taPaged.getTotalElements());
        assertEquals(1, taPaged.getContent().size());
        assertEquals(ta1Future, taPaged.getContent().get(0).getId());
    }

    @Test
    void findCoveringForResidentsReturnsOnlyCoveringRows() {
        long apt = residenceTestData.apartment("301");
        long h = residenceTestData.household(apt, LocalDate.of(2025, 1, 1), null);
        long r1 = residenceTestData.resident(
                h, "Người 1", LocalDate.of(1990, 1, 1), Gender.MALE,
                "001090000301", RelationToHead.HEAD, ResidenceType.TEMPORARY, ResidentStatus.ACTIVE
        );
        long r2 = residenceTestData.resident(
                h, "Người 2", LocalDate.of(1992, 2, 2), Gender.FEMALE,
                "001092000302", RelationToHead.SPOUSE, ResidenceType.TEMPORARY, ResidentStatus.ACTIVE
        );
        long r3 = residenceTestData.resident(
                h, "Người 3", LocalDate.of(1995, 3, 3), Gender.MALE,
                "001095000303", RelationToHead.CHILD, ResidenceType.TEMPORARY, ResidentStatus.ACTIVE
        );

        LocalDate queryDate = LocalDate.of(2026, 2, 15);

        long tr1Covering = residenceTestData.tempResidence(r1, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31));
        residenceTestData.tempResidence(r1, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 6, 30));
        long tr2Covering = residenceTestData.tempResidence(r2, queryDate, queryDate);
        residenceTestData.tempResidence(r3, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

        List<TempResidence> coveringTr = tempResidenceRepository.findCoveringForResidents(List.of(r1, r2), queryDate);
        assertEquals(
                Set.of(tr1Covering, tr2Covering),
                coveringTr.stream().map(TempResidence::getId).collect(Collectors.toSet())
        );

        long ta1Covering = residenceTestData.tempAbsence(r1, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 20));
        residenceTestData.tempAbsence(r1, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 10));
        long ta2Covering = residenceTestData.tempAbsence(r2, queryDate, queryDate);
        residenceTestData.tempAbsence(r3, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

        List<TempAbsence> coveringTa = tempAbsenceRepository.findCoveringForResidents(List.of(r1, r2), queryDate);
        assertEquals(
                Set.of(ta1Covering, ta2Covering),
                coveringTa.stream().map(TempAbsence::getId).collect(Collectors.toSet())
        );
    }

    @Test
    void latestEntryDateIgnoresTransferAndHeadChange() {
        UserAccount staff = testUsers.create("temp_repo_staff", Role.STAFF, AccountStatus.ACTIVE, false);
        long apt1 = residenceTestData.apartment("401");
        long apt2 = residenceTestData.apartment("402");
        long h1 = residenceTestData.household(apt1, LocalDate.of(2026, 1, 1), null);
        long h2 = residenceTestData.household(apt2, LocalDate.of(2026, 1, 1), null);

        long head2 = residenceTestData.resident(
                h2, "Chủ Hộ 2", LocalDate.of(1985, 1, 1), Gender.MALE,
                "001085000401", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        long resident = residenceTestData.resident(
                h1, "Thành Viên", LocalDate.of(1990, 5, 5), Gender.FEMALE,
                "001090000402", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        long bornResident = residenceTestData.resident(
                h1, "Trẻ Mới Sinh", LocalDate.of(2025, 5, 5), Gender.MALE,
                null, RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        long withoutChanges = residenceTestData.resident(
                h1, "Không Có Biến Động", LocalDate.of(1995, 6, 6), Gender.FEMALE,
                "001095000403", RelationToHead.SPOUSE, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        residenceTestData.change(
                resident, ResidenceChangeType.MOVE_IN, h1, null, null,
                RelationToHead.HEAD, LocalDate.of(2026, 1, 1), staff.getId()
        );
        residenceTestData.change(
                resident, ResidenceChangeType.TRANSFER, h2, h1, null,
                RelationToHead.SPOUSE, LocalDate.of(2026, 6, 1), staff.getId()
        );
        residenceTestData.change(
                resident, ResidenceChangeType.HEAD_CHANGE, h2, null, head2,
                null, LocalDate.of(2026, 7, 1), staff.getId()
        );

        assertEquals(
                Optional.of(LocalDate.of(2026, 1, 1)),
                residenceChangeRepository.findLatestEntryDateOfResident(resident)
        );

        residenceTestData.change(
                resident, ResidenceChangeType.MOVE_OUT, h2, null, null,
                null, LocalDate.of(2026, 8, 1), staff.getId()
        );
        assertEquals(
                Optional.of(LocalDate.of(2026, 1, 1)),
                residenceChangeRepository.findLatestEntryDateOfResident(resident)
        );

        residenceTestData.change(
                resident, ResidenceChangeType.MOVE_IN, h1, null, null,
                RelationToHead.HEAD, LocalDate.of(2026, 9, 1), staff.getId()
        );
        assertEquals(
                Optional.of(LocalDate.of(2026, 9, 1)),
                residenceChangeRepository.findLatestEntryDateOfResident(resident)
        );

        residenceTestData.change(
                bornResident, ResidenceChangeType.BIRTH, h1, null, null,
                RelationToHead.CHILD, LocalDate.of(2025, 5, 5), staff.getId()
        );
        residenceTestData.change(
                bornResident, ResidenceChangeType.TRANSFER, h2, h1, null,
                RelationToHead.CHILD, LocalDate.of(2026, 2, 1), staff.getId()
        );
        assertEquals(
                Optional.of(LocalDate.of(2025, 5, 5)),
                residenceChangeRepository.findLatestEntryDateOfResident(bornResident)
        );

        assertEquals(Optional.empty(), residenceChangeRepository.findLatestEntryDateOfResident(withoutChanges));
    }

    @Test
    void activeHouseholdsByApartmentIds() {
        long apt1 = residenceTestData.apartment("501");
        long apt2 = residenceTestData.apartment("502");
        long apt3 = residenceTestData.apartment("503");

        residenceTestData.household(apt1, LocalDate.of(2024, 1, 1), LocalDate.of(2025, 12, 31));
        long activeH1 = residenceTestData.household(apt1, LocalDate.of(2026, 1, 1), null);
        residenceTestData.household(apt2, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31));
        residenceTestData.household(apt3, LocalDate.of(2026, 1, 1), null);

        List<Household> active = householdRepository.findByApartmentIdInAndMoveOutDateIsNull(List.of(apt1, apt2));
        assertEquals(List.of(activeH1), active.stream().map(Household::getId).toList());
    }

    @Test
    void tempAbsencePersistsDestinationAndReason() {
        long apt = residenceTestData.apartment("601");
        long h = residenceTestData.household(apt, LocalDate.of(2025, 1, 1), null);
        long residentId = residenceTestData.resident(
                h, "Phạm Văn C", LocalDate.of(1988, 8, 8), Gender.MALE,
                "001088000601", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        Resident resident = residentRepository.findById(residentId).orElseThrow();

        TempAbsence absence = new TempAbsence();
        absence.setResident(resident);
        absence.setFromDate(LocalDate.of(2026, 5, 1));
        absence.setToDate(LocalDate.of(2026, 5, 20));
        absence.setDestination("Đà Nẵng");
        absence.setReason("Công tác");
        TempAbsence saved = tempAbsenceRepository.save(absence);

        assertNotNull(saved.getId());
        TempAbsence loaded = tempAbsenceRepository.findById(saved.getId()).orElseThrow();
        assertEquals(LocalDate.of(2026, 5, 1), loaded.getFromDate());
        assertEquals(LocalDate.of(2026, 5, 20), loaded.getToDate());
        assertEquals("Đà Nẵng", loaded.getDestination());
        assertEquals("Công tác", loaded.getReason());
    }
}
