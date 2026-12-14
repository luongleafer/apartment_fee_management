package com.bluemoon.residence;

import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.residence.dto.CreateTempAbsenceRequest;
import com.bluemoon.residence.dto.CreateTempResidenceRequest;
import com.bluemoon.residence.dto.TempAbsenceResponse;
import com.bluemoon.residence.dto.TempResidenceResponse;
import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChangeType;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidenceChangeRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import com.bluemoon.residence.repository.TempAbsenceRepository;
import com.bluemoon.residence.repository.TempResidenceRepository;
import com.bluemoon.residence.service.ResidenceEventWriter;
import com.bluemoon.residence.service.TempRegistrationService;
import com.bluemoon.support.ResidenceTestData;
import com.bluemoon.support.TestUsers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * Real multi-threaded concurrency tests for temporary registrations. Intentionally non-transactional so
 * worker threads execute independent {@code READ_COMMITTED} transactions with row-level locks.
 */
@SpringBootTest
@ActiveProfiles("test")
class TempRegistrationConcurrencyTest {

    @Autowired
    private TempRegistrationService tempRegistrationService;

    @Autowired
    private ResidenceTestData residenceTestData;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private JdbcTemplate jdbcTemplate;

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
    @Timeout(value = 15, unit = TimeUnit.SECONDS)
    void concurrentOverlappingTempResidencesOnlyOneSucceeds() throws Exception {
        UserAccount staff = testUsers.create("staff_conc", Role.STAFF, AccountStatus.ACTIVE, false);
        long aptId = residenceTestData.apartment("1401");
        long householdId = residenceTestData.household(aptId, LocalDate.of(2026, 1, 1), null);
        long residentId = residenceTestData.resident(
                householdId,
                "Nguyễn Văn Đồng Thời",
                LocalDate.of(1991, 4, 15),
                Gender.MALE,
                "001091001401",
                RelationToHead.HEAD,
                ResidenceType.TEMPORARY,
                ResidentStatus.ACTIVE
        );
        residenceTestData.change(
                residentId,
                ResidenceChangeType.MOVE_IN,
                householdId,
                null,
                null,
                RelationToHead.HEAD,
                LocalDate.of(2026, 1, 1),
                staff.getId()
        );

        CreateTempResidenceRequest req1 = new CreateTempResidenceRequest(
                residentId, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 12, 31), "Lần 1"
        );
        CreateTempResidenceRequest req2 = new CreateTempResidenceRequest(
                residentId, LocalDate.of(2026, 10, 1), LocalDate.of(2027, 3, 31), "Lần 2"
        );

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Object> f1 = executor.submit(() -> {
                ready.countDown();
                assertTrue(start.await(5, TimeUnit.SECONDS));
                try {
                    return tempRegistrationService.createTempResidence(req1);
                } catch (Throwable t) {
                    return t;
                }
            });
            Future<Object> f2 = executor.submit(() -> {
                ready.countDown();
                assertTrue(start.await(5, TimeUnit.SECONDS));
                try {
                    return tempRegistrationService.createTempResidence(req2);
                } catch (Throwable t) {
                    return t;
                }
            });

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            List<TempResidenceResponse> successes = new ArrayList<>();
            List<ConflictException> conflicts = new ArrayList<>();
            List<Throwable> unexpected = new ArrayList<>();

            for (Object outcome : List.of(f1.get(10, TimeUnit.SECONDS), f2.get(10, TimeUnit.SECONDS))) {
                if (outcome instanceof TempResidenceResponse response) {
                    successes.add(response);
                } else if (outcome instanceof ConflictException conflict) {
                    conflicts.add(conflict);
                } else if (outcome instanceof Throwable t) {
                    unexpected.add(t);
                }
            }

            assertTrue(unexpected.isEmpty(), () -> "Unexpected errors: " + unexpected);
            assertEquals(1, successes.size(), "Exactly one concurrent overlapping request must succeed");
            assertEquals(1, conflicts.size(), "Exactly one concurrent overlapping request must fail with 409");
            assertEquals("Thời gian tạm trú trùng với lần đăng ký khác", conflicts.get(0).getMessage());
        } finally {
            executor.shutdownNow();
        }

        Integer rowCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM temp_residence WHERE resident_id = ?",
                Integer.class,
                residentId
        );
        assertEquals(1, rowCount);
    }

    @Test
    @Timeout(value = 15, unit = TimeUnit.SECONDS)
    void concurrentOverlappingTempAbsencesOnlyOneSucceeds() throws Exception {
        UserAccount staff = testUsers.create("staff_conc_ta", Role.STAFF, AccountStatus.ACTIVE, false);
        long aptId = residenceTestData.apartment("1402");
        long householdId = residenceTestData.household(aptId, LocalDate.of(2026, 1, 1), null);
        long residentId = residenceTestData.resident(
                householdId,
                "Trần Thị Đồng Thời",
                LocalDate.of(1992, 6, 20),
                Gender.FEMALE,
                "001092001402",
                RelationToHead.HEAD,
                ResidenceType.PERMANENT,
                ResidentStatus.ACTIVE
        );
        residenceTestData.change(
                residentId,
                ResidenceChangeType.MOVE_IN,
                householdId,
                null,
                null,
                RelationToHead.HEAD,
                LocalDate.of(2026, 1, 1),
                staff.getId()
        );

        CreateTempAbsenceRequest req1 = new CreateTempAbsenceRequest(
                residentId, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 12, 31), "Đà Nẵng", "Công tác 1"
        );
        CreateTempAbsenceRequest req2 = new CreateTempAbsenceRequest(
                residentId, LocalDate.of(2026, 10, 1), LocalDate.of(2027, 3, 31), "TP.HCM", "Công tác 2"
        );

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Object> f1 = executor.submit(() -> {
                ready.countDown();
                assertTrue(start.await(5, TimeUnit.SECONDS));
                try {
                    return tempRegistrationService.createTempAbsence(req1);
                } catch (Throwable t) {
                    return t;
                }
            });
            Future<Object> f2 = executor.submit(() -> {
                ready.countDown();
                assertTrue(start.await(5, TimeUnit.SECONDS));
                try {
                    return tempRegistrationService.createTempAbsence(req2);
                } catch (Throwable t) {
                    return t;
                }
            });

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            List<TempAbsenceResponse> successes = new ArrayList<>();
            List<ConflictException> conflicts = new ArrayList<>();
            List<Throwable> unexpected = new ArrayList<>();

            for (Object outcome : List.of(f1.get(10, TimeUnit.SECONDS), f2.get(10, TimeUnit.SECONDS))) {
                if (outcome instanceof TempAbsenceResponse response) {
                    successes.add(response);
                } else if (outcome instanceof ConflictException conflict) {
                    conflicts.add(conflict);
                } else if (outcome instanceof Throwable t) {
                    unexpected.add(t);
                }
            }

            assertTrue(unexpected.isEmpty(), () -> "Unexpected errors: " + unexpected);
            assertEquals(1, successes.size(), "Exactly one concurrent overlapping request must succeed");
            assertEquals(1, conflicts.size(), "Exactly one concurrent overlapping request must fail with 409");
            assertEquals("Thời gian tạm vắng trùng với lần đăng ký khác", conflicts.get(0).getMessage());
        } finally {
            executor.shutdownNow();
        }

        Integer rowCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM temp_absence WHERE resident_id = ?",
                Integer.class,
                residentId
        );
        assertEquals(1, rowCount);
    }

    @Test
    void residentMovedBetweenHouseholdLookupAndLockReturnsConcurrentModificationConflict() {
        HouseholdRepository householdRepository = mock(HouseholdRepository.class);
        ResidentRepository residentRepository = mock(ResidentRepository.class);
        ResidenceChangeRepository residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        TempAbsenceRepository tempAbsenceRepository = mock(TempAbsenceRepository.class);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

        ResidenceEventWriter eventWriter = new ResidenceEventWriter(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                fixedClock
        );
        TempRegistrationService service = new TempRegistrationService(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                tempAbsenceRepository,
                eventWriter,
                fixedClock
        );

        Household oldHousehold = new Household();
        oldHousehold.setId(10L);
        Household newHousehold = new Household();
        newHousehold.setId(20L);

        Resident movedResident = new Resident();
        movedResident.setId(42L);
        movedResident.setHousehold(newHousehold);
        movedResident.setStatus(ResidentStatus.ACTIVE);
        movedResident.setResidenceType(ResidenceType.TEMPORARY);

        when(residentRepository.findHouseholdIdById(42L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(oldHousehold));
        when(residentRepository.findWithLockById(42L)).thenReturn(Optional.of(movedResident));

        CreateTempResidenceRequest request = new CreateTempResidenceRequest(
                42L, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 12, 31), "Gia hạn"
        );

        ConflictException ex = assertThrows(
                ConflictException.class,
                () -> service.createTempResidence(request)
        );
        assertEquals("Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại", ex.getMessage());

        InOrder inOrder = inOrder(residentRepository, householdRepository);
        inOrder.verify(residentRepository).findHouseholdIdById(42L);
        inOrder.verify(householdRepository).findWithLockById(10L);
        inOrder.verify(residentRepository).findWithLockById(42L);
        verifyNoMoreInteractions(residentRepository, householdRepository);
        verifyNoInteractions(tempResidenceRepository, tempAbsenceRepository, residenceChangeRepository);
    }

    @Test
    void tempAbsenceResidentMovedBetweenHouseholdLookupAndLockReturnsConcurrentModificationConflict() {
        HouseholdRepository householdRepository = mock(HouseholdRepository.class);
        ResidentRepository residentRepository = mock(ResidentRepository.class);
        ResidenceChangeRepository residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        TempAbsenceRepository tempAbsenceRepository = mock(TempAbsenceRepository.class);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

        ResidenceEventWriter eventWriter = new ResidenceEventWriter(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                fixedClock
        );
        TempRegistrationService service = new TempRegistrationService(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                tempAbsenceRepository,
                eventWriter,
                fixedClock
        );

        Household oldHousehold = new Household();
        oldHousehold.setId(10L);
        Household newHousehold = new Household();
        newHousehold.setId(20L);

        Resident movedResident = new Resident();
        movedResident.setId(42L);
        movedResident.setHousehold(newHousehold);
        movedResident.setStatus(ResidentStatus.ACTIVE);
        movedResident.setResidenceType(ResidenceType.PERMANENT);

        when(residentRepository.findHouseholdIdById(42L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(oldHousehold));
        when(residentRepository.findWithLockById(42L)).thenReturn(Optional.of(movedResident));

        CreateTempAbsenceRequest request = new CreateTempAbsenceRequest(
                42L, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 15), "Đà Nẵng", "Công tác"
        );

        ConflictException ex = assertThrows(
                ConflictException.class,
                () -> service.createTempAbsence(request)
        );
        assertEquals("Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại", ex.getMessage());

        InOrder inOrder = inOrder(residentRepository, householdRepository);
        inOrder.verify(residentRepository).findHouseholdIdById(42L);
        inOrder.verify(householdRepository).findWithLockById(10L);
        inOrder.verify(residentRepository).findWithLockById(42L);
        verifyNoMoreInteractions(residentRepository, householdRepository);
        verifyNoInteractions(tempResidenceRepository, tempAbsenceRepository, residenceChangeRepository);
    }
}
