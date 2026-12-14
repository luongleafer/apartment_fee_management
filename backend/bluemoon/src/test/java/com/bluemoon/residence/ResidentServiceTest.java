package com.bluemoon.residence;

import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.security.CurrentUser;
import com.bluemoon.identity.api.AccountQueryService;
import com.bluemoon.identity.api.AccountSummaryDTO;
import com.bluemoon.residence.dto.AccountRef;
import com.bluemoon.residence.dto.AddResidentRequest;
import com.bluemoon.residence.dto.ResidenceChangeResponse;
import com.bluemoon.residence.dto.ResidentResponse;
import com.bluemoon.residence.dto.UpdateResidentRequest;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChange;
import com.bluemoon.residence.entity.ResidenceChangeType;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidenceChangeRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import com.bluemoon.residence.repository.TempResidenceRepository;
import com.bluemoon.residence.service.ResidenceEventWriter;
import com.bluemoon.residence.service.ResidentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class ResidentServiceTest {

    private HouseholdRepository householdRepository;
    private ResidentRepository residentRepository;
    private ResidenceChangeRepository residenceChangeRepository;
    private AccountQueryService accountQueryService;
    private ResidentService service;

    @BeforeEach
    void setUp() {
        householdRepository = mock(HouseholdRepository.class);
        residentRepository = mock(ResidentRepository.class);
        residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        accountQueryService = mock(AccountQueryService.class);
        Clock fixedClock = Clock.fixed(
                Instant.parse("2026-12-14T03:00:00.987654321Z"),
                ZoneId.of("Asia/Ho_Chi_Minh")
        );

        ResidenceEventWriter eventWriter = new ResidenceEventWriter(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                fixedClock
        );
        service = new ResidentService(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                accountQueryService,
                eventWriter
        );

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        new CurrentUser(1L, "staff", "STAFF", false),
                        null,
                        List.of()
                )
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private Household household(long id, String aptCode, LocalDate moveIn, LocalDate moveOut) {
        Apartment apartment = new Apartment();
        apartment.setId(id);
        apartment.setCode(aptCode);
        apartment.setStatus(moveOut == null ? ApartmentStatus.OCCUPIED : ApartmentStatus.VACANT);

        Household household = new Household();
        household.setId(id);
        household.setApartment(apartment);
        household.setMoveInDate(moveIn);
        household.setMoveOutDate(moveOut);
        return household;
    }

    @Test
    void addExistingResidentLocksHouseholdsInAscendingOrderBeforeLockingResident() {
        // targetId=20 > oldHouseholdId=10: must lock 10 then 20, then lock resident 100
        Household oldHousehold = household(10L, "601", LocalDate.of(2025, 1, 1), LocalDate.of(2026, 5, 1));
        Household targetHousehold = household(20L, "702", LocalDate.of(2026, 3, 1), null);

        Resident former = new Resident();
        former.setId(100L);
        former.setHousehold(oldHousehold);
        former.setFullName("Đỗ Thị R");
        former.setDateOfBirth(LocalDate.of(1995, 7, 7));
        former.setGender(Gender.FEMALE);
        former.setRelationToHead(RelationToHead.HEAD);
        former.setResidenceType(ResidenceType.PERMANENT);
        former.setStatus(ResidentStatus.MOVED_OUT);

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(oldHousehold));
        when(householdRepository.findWithLockById(20L)).thenReturn(Optional.of(targetHousehold));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(former));
        when(residenceChangeRepository.findLatestChangeDateOfResident(100L))
                .thenReturn(Optional.of(LocalDate.of(2026, 5, 1)));
        when(residenceChangeRepository.save(any(ResidenceChange.class))).thenAnswer(inv -> inv.getArgument(0));

        AddResidentRequest request = new AddResidentRequest(
                100L,
                null,
                null,
                null,
                null,
                RelationToHead.SPOUSE,
                ResidenceType.PERMANENT,
                ResidenceChangeType.MOVE_IN,
                LocalDate.of(2026, 12, 10),
                null,
                null
        );

        ResidentResponse response = service.add(20L, request);
        assertEquals(100L, response.id());
        assertEquals(20L, response.householdId());
        assertEquals(ResidentStatus.ACTIVE, response.status());
        assertEquals(RelationToHead.SPOUSE, response.relationToHead());

        InOrder inOrder = inOrder(householdRepository, residentRepository, residenceChangeRepository);
        inOrder.verify(residentRepository).findHouseholdIdById(100L);
        inOrder.verify(householdRepository).findWithLockById(10L);
        inOrder.verify(householdRepository).findWithLockById(20L);
        inOrder.verify(residentRepository).findWithLockById(100L);
        inOrder.verify(residenceChangeRepository).findLatestChangeDateOfResident(100L);
        inOrder.verify(residentRepository).flush();
        inOrder.verify(residenceChangeRepository).save(any(ResidenceChange.class));
        verify(residentRepository, never()).findById(any());
        verifyNoMoreInteractions(residentRepository);
    }

    @Test
    void addExistingResidentLocksHouseholdsInAscendingOrderWhenTargetIdLowerThanOldHouseholdId() {
        // targetId=10 < oldHouseholdId=20: must lock 10 then 20, then lock resident 100
        Household targetHousehold = household(10L, "601", LocalDate.of(2026, 3, 1), null);
        Household oldHousehold = household(20L, "702", LocalDate.of(2025, 1, 1), LocalDate.of(2026, 5, 1));

        Resident former = new Resident();
        former.setId(100L);
        former.setHousehold(oldHousehold);
        former.setFullName("Đỗ Thị R");
        former.setDateOfBirth(LocalDate.of(1995, 7, 7));
        former.setGender(Gender.FEMALE);
        former.setRelationToHead(RelationToHead.HEAD);
        former.setResidenceType(ResidenceType.PERMANENT);
        former.setStatus(ResidentStatus.MOVED_OUT);

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(20L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(targetHousehold));
        when(householdRepository.findWithLockById(20L)).thenReturn(Optional.of(oldHousehold));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(former));
        when(residenceChangeRepository.findLatestChangeDateOfResident(100L))
                .thenReturn(Optional.of(LocalDate.of(2026, 5, 1)));
        when(residenceChangeRepository.save(any(ResidenceChange.class))).thenAnswer(inv -> inv.getArgument(0));

        AddResidentRequest request = new AddResidentRequest(
                100L,
                null,
                null,
                null,
                null,
                RelationToHead.SPOUSE,
                ResidenceType.PERMANENT,
                ResidenceChangeType.MOVE_IN,
                LocalDate.of(2026, 12, 10),
                null,
                null
        );

        ResidentResponse response = service.add(10L, request);
        assertEquals(100L, response.id());
        assertEquals(10L, response.householdId());
        assertEquals(ResidentStatus.ACTIVE, response.status());
        assertEquals(RelationToHead.SPOUSE, response.relationToHead());

        InOrder inOrder = inOrder(householdRepository, residentRepository, residenceChangeRepository);
        inOrder.verify(residentRepository).findHouseholdIdById(100L);
        inOrder.verify(householdRepository).findWithLockById(10L);
        inOrder.verify(householdRepository).findWithLockById(20L);
        inOrder.verify(residentRepository).findWithLockById(100L);
        inOrder.verify(residenceChangeRepository).findLatestChangeDateOfResident(100L);
        inOrder.verify(residentRepository).flush();
        inOrder.verify(residenceChangeRepository).save(any(ResidenceChange.class));
        verify(residentRepository, never()).findById(any());
        verifyNoMoreInteractions(residentRepository);
    }

    @Test
    void addExistingResidentDifferentHouseholdAfterLockConflicts() {
        Household oldHousehold = household(10L, "601", LocalDate.of(2025, 1, 1), LocalDate.of(2026, 5, 1));
        Household targetHousehold = household(20L, "702", LocalDate.of(2026, 3, 1), null);
        Household concurrentHousehold = household(30L, "803", LocalDate.of(2026, 12, 1), null);

        Resident moved = new Resident();
        moved.setId(100L);
        moved.setHousehold(concurrentHousehold);
        moved.setStatus(ResidentStatus.ACTIVE);

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(oldHousehold));
        when(householdRepository.findWithLockById(20L)).thenReturn(Optional.of(targetHousehold));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(moved));

        AddResidentRequest request = new AddResidentRequest(
                100L,
                null,
                null,
                null,
                null,
                RelationToHead.OTHER,
                ResidenceType.PERMANENT,
                ResidenceChangeType.MOVE_IN,
                LocalDate.of(2026, 12, 10),
                null,
                null
        );

        ConflictException ex = assertThrows(ConflictException.class, () -> service.add(20L, request));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại", ex.getMessage());

        InOrder inOrder = inOrder(householdRepository, residentRepository);
        inOrder.verify(residentRepository).findHouseholdIdById(100L);
        inOrder.verify(householdRepository).findWithLockById(10L);
        inOrder.verify(householdRepository).findWithLockById(20L);
        inOrder.verify(residentRepository).findWithLockById(100L);
        verify(residentRepository, never()).findById(any());
        verify(residentRepository, never()).flush();
        verifyNoMoreInteractions(residentRepository);
        verify(residenceChangeRepository, never()).save(any());
    }

    @Test
    void updateLocksHouseholdBeforeLockingResidentAndUsesExistsCheckForIdNumber() {
        Household h = household(10L, "601", LocalDate.of(2026, 12, 1), null);

        Resident child = new Resident();
        child.setId(100L);
        child.setHousehold(h);
        child.setFullName("Trần Bé B");
        child.setDateOfBirth(LocalDate.of(2026, 12, 5));
        child.setGender(Gender.FEMALE);
        child.setRelationToHead(RelationToHead.CHILD);
        child.setResidenceType(ResidenceType.PERMANENT);
        child.setStatus(ResidentStatus.ACTIVE);

        ResidenceChange birthRow = new ResidenceChange();
        birthRow.setId(55L);
        birthRow.setResident(child);
        birthRow.setHousehold(h);
        birthRow.setType(ResidenceChangeType.BIRTH);
        birthRow.setRelationToHead(RelationToHead.CHILD);
        birthRow.setChangeDate(LocalDate.of(2026, 12, 5));

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(h));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(child));
        when(residentRepository.existsByIdNumberAndIdNot("001095000999", 100L)).thenReturn(false);
        when(residenceChangeRepository.findEarliestChangeDateOfResidentExcludingType(100L, ResidenceChangeType.BIRTH))
                .thenReturn(Optional.empty());
        when(residenceChangeRepository.findFirstByResidentIdAndType(100L, ResidenceChangeType.BIRTH))
                .thenReturn(Optional.of(birthRow));

        UpdateResidentRequest request = new UpdateResidentRequest(
                "Trần Bé B Mới",
                LocalDate.of(2026, 12, 3),
                Gender.FEMALE,
                "001095000999",
                RelationToHead.CHILD
        );

        ResidentResponse response = service.update(100L, request);
        assertEquals("Trần Bé B Mới", response.fullName());
        assertEquals(LocalDate.of(2026, 12, 3), response.dateOfBirth());
        assertEquals("001095000999", response.idNumber());
        assertEquals(LocalDate.of(2026, 12, 3), birthRow.getChangeDate());
        assertEquals(LocalDate.of(2026, 12, 5), birthRow.getOriginalChangeDate());
        assertNotNull(birthRow.getCorrectedAt());
        assertEquals(0, birthRow.getCorrectedAt().getNano());
        assertEquals(1L, birthRow.getCorrectedBy());

        InOrder inOrder = inOrder(householdRepository, residentRepository, residenceChangeRepository);
        inOrder.verify(residentRepository).findHouseholdIdById(100L);
        inOrder.verify(householdRepository).findWithLockById(10L);
        inOrder.verify(residentRepository).findWithLockById(100L);
        inOrder.verify(residentRepository).existsByIdNumberAndIdNot("001095000999", 100L);
        inOrder.verify(residenceChangeRepository)
                .findEarliestChangeDateOfResidentExcludingType(100L, ResidenceChangeType.BIRTH);
        inOrder.verify(residenceChangeRepository)
                .findFirstByResidentIdAndType(100L, ResidenceChangeType.BIRTH);
        inOrder.verify(residentRepository).flush();
        verify(residentRepository, never()).findById(any());
        verifyNoMoreInteractions(residentRepository);
    }

    @Test
    void updateDifferentHouseholdAfterLockConflicts() {
        Household oldHousehold = household(10L, "601", LocalDate.of(2026, 1, 1), null);
        Household concurrentHousehold = household(20L, "702", LocalDate.of(2026, 1, 1), null);

        Resident moved = new Resident();
        moved.setId(100L);
        moved.setHousehold(concurrentHousehold);
        moved.setStatus(ResidentStatus.ACTIVE);
        moved.setRelationToHead(RelationToHead.CHILD);
        moved.setDateOfBirth(LocalDate.of(2000, 1, 1));

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(oldHousehold));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(moved));

        UpdateResidentRequest request = new UpdateResidentRequest(
                "Tên Mới",
                LocalDate.of(2000, 1, 1),
                Gender.MALE,
                null,
                RelationToHead.CHILD
        );

        ConflictException ex = assertThrows(ConflictException.class, () -> service.update(100L, request));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại", ex.getMessage());

        verify(residentRepository, never()).findById(any());
        verify(residentRepository, never()).flush();
    }

    @Test
    void updateUniqueIdNumberRaceOnFlushReturnsConflict() {
        Household h = household(10L, "601", LocalDate.of(2026, 1, 1), null);

        Resident resident = new Resident();
        resident.setId(100L);
        resident.setHousehold(h);
        resident.setFullName("Nguyễn Văn A");
        resident.setDateOfBirth(LocalDate.of(1990, 1, 1));
        resident.setGender(Gender.MALE);
        resident.setRelationToHead(RelationToHead.SPOUSE);
        resident.setResidenceType(ResidenceType.PERMANENT);
        resident.setStatus(ResidentStatus.ACTIVE);

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(h));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(resident));
        when(residentRepository.existsByIdNumberAndIdNot("001090000123", 100L)).thenReturn(false);
        doThrow(new DataIntegrityViolationException("uk_resident_id_number"))
                .when(residentRepository).flush();

        UpdateResidentRequest request = new UpdateResidentRequest(
                "Nguyễn Văn A",
                LocalDate.of(1990, 1, 1),
                Gender.MALE,
                "001090000123",
                RelationToHead.SPOUSE
        );

        ConflictException ex = assertThrows(ConflictException.class, () -> service.update(100L, request));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("CONFLICT", ex.getCode());
        assertEquals("Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại", ex.getMessage());
        verify(residentRepository).flush();
    }

    @Test
    void listChangesMapsMissingAccountToNullFullName() {
        Household h = household(10L, "601", LocalDate.of(2026, 1, 1), null);
        Resident resident = new Resident();
        resident.setId(100L);
        resident.setHousehold(h);

        ResidenceChange change = new ResidenceChange();
        change.setId(500L);
        change.setResident(resident);
        change.setHousehold(h);
        change.setType(ResidenceChangeType.MOVE_IN);
        change.setRelationToHead(RelationToHead.HEAD);
        change.setChangeDate(LocalDate.of(2026, 1, 1));
        change.setRecordedBy(1L);
        change.setCreatedAt(LocalDateTime.of(2026, 1, 1, 10, 0, 0));
        change.setOriginalChangeDate(LocalDate.of(2026, 1, 2));
        change.setCorrectedAt(LocalDateTime.of(2026, 1, 3, 11, 0, 0));
        change.setCorrectedBy(99L);

        when(residentRepository.existsById(100L)).thenReturn(true);
        when(residenceChangeRepository.findByResidentIdOrderByChangeDateDescIdDesc(100L))
                .thenReturn(List.of(change));
        when(accountQueryService.getAccountSummaries(Set.of(1L, 99L)))
                .thenReturn(Map.of(1L, new AccountSummaryDTO(1L, "Nguyễn Thị Thu")));

        List<ResidenceChangeResponse> responses = service.listChanges(100L);
        assertEquals(1, responses.size());
        assertEquals(new AccountRef(1L, "Nguyễn Thị Thu"), responses.get(0).recordedBy());
        assertEquals(new AccountRef(99L, null), responses.get(0).correctedBy());
        assertNull(responses.get(0).correctedBy().fullName());
    }
}
