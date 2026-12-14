package com.bluemoon.residence;

import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.RequestValidationException;
import com.bluemoon.common.security.CurrentUser;
import com.bluemoon.identity.api.AccountQueryService;
import com.bluemoon.identity.api.AccountSummaryDTO;
import com.bluemoon.residence.dto.RelationItem;
import com.bluemoon.residence.dto.ResidenceChangeRequest;
import com.bluemoon.residence.dto.ResidenceChangeResponse;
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
import com.bluemoon.residence.service.ResidenceChangeService;
import com.bluemoon.residence.service.ResidenceEventWriter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ResidenceChangeServiceTest {

    private HouseholdRepository householdRepository;
    private ResidentRepository residentRepository;
    private ResidenceChangeRepository residenceChangeRepository;
    private AccountQueryService accountQueryService;
    private ResidenceChangeService service;

    @BeforeEach
    void setUp() {
        householdRepository = mock(HouseholdRepository.class);
        residentRepository = mock(ResidentRepository.class);
        residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        accountQueryService = mock(AccountQueryService.class);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

        ResidenceEventWriter eventWriter = new ResidenceEventWriter(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                fixedClock
        );
        service = new ResidenceChangeService(
                residentRepository,
                householdRepository,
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

    private Household household(long id, String apartmentCode, LocalDate moveInDate) {
        Apartment apartment = new Apartment();
        apartment.setId(id);
        apartment.setCode(apartmentCode);
        apartment.setStatus(ApartmentStatus.OCCUPIED);

        Household household = new Household();
        household.setId(id);
        household.setApartment(apartment);
        household.setMoveInDate(moveInDate);
        return household;
    }

    private Resident resident(long id, Household household, RelationToHead relation, ResidentStatus status) {
        Resident resident = new Resident();
        resident.setId(id);
        resident.setHousehold(household);
        resident.setFullName("Nguyễn Văn A");
        resident.setDateOfBirth(LocalDate.of(1990, 1, 1));
        resident.setGender(Gender.MALE);
        resident.setRelationToHead(relation);
        resident.setResidenceType(ResidenceType.PERMANENT);
        resident.setStatus(status);
        return resident;
    }

    @Test
    void reloadAfterLockDeceasedRejectsWithoutWriting() {
        Household source = household(10L, "701", LocalDate.of(2026, 1, 1));
        Resident lockedDeceased = resident(100L, source, RelationToHead.CHILD, ResidentStatus.DECEASED);

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(source));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(lockedDeceased));

        ResidenceChangeRequest request = new ResidenceChangeRequest(
                ResidenceChangeType.DEATH,
                LocalDate.of(2026, 12, 10),
                null,
                null,
                null,
                null,
                null
        );

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.record(100L, request));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        assertEquals("RESIDENT_INACTIVE", ex.getCode());
        assertEquals("Nhân khẩu không còn ở BlueMoon, không thể thay đổi", ex.getMessage());

        verify(residentRepository, never()).save(any());
        verify(residentRepository, never()).saveAndFlush(any());
        verify(residentRepository, never()).flush();
        verify(residenceChangeRepository, never()).save(any());
        verify(householdRepository, never()).save(any());
        verify(householdRepository, never()).saveAndFlush(any());
    }

    @Test
    void reloadAfterLockDifferentHouseholdConflictsWithoutWriting() {
        Household source = household(10L, "701", LocalDate.of(2026, 1, 1));
        Household other = household(20L, "702", LocalDate.of(2026, 1, 1));
        Resident movedResident = resident(100L, other, RelationToHead.SPOUSE, ResidentStatus.ACTIVE);

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(source));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(movedResident));

        ResidenceChangeRequest request = new ResidenceChangeRequest(
                ResidenceChangeType.DEATH,
                LocalDate.of(2026, 12, 10),
                null,
                null,
                null,
                null,
                null
        );

        ConflictException ex = assertThrows(ConflictException.class, () -> service.record(100L, request));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("CONFLICT", ex.getCode());
        assertEquals("Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại", ex.getMessage());

        verify(residentRepository, never()).save(any());
        verify(residentRepository, never()).saveAndFlush(any());
        verify(residentRepository, never()).flush();
        verify(residenceChangeRepository, never()).save(any());
        verify(householdRepository, never()).save(any());
        verify(householdRepository, never()).saveAndFlush(any());
    }

    @Test
    void locksHouseholdBeforeReloadingResident() {
        Household source = household(10L, "701", LocalDate.of(2026, 1, 1));
        Resident lockedActive = resident(100L, source, RelationToHead.CHILD, ResidentStatus.ACTIVE);

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(source));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(lockedActive));
        when(residentRepository.countByHouseholdIdAndStatus(10L, ResidentStatus.ACTIVE)).thenReturn(2L);
        when(residenceChangeRepository.findLatestChangeDateOfResident(100L))
                .thenReturn(Optional.of(LocalDate.of(2026, 1, 1)));
        when(residenceChangeRepository.save(any(ResidenceChange.class))).thenAnswer(inv -> {
            ResidenceChange change = inv.getArgument(0);
            change.setId(500L);
            return change;
        });
        when(accountQueryService.getAccountSummaries(Set.of(1L)))
                .thenReturn(Map.of(1L, new AccountSummaryDTO(1L, "Nhân Viên")));

        ResidenceChangeRequest request = new ResidenceChangeRequest(
                ResidenceChangeType.DEATH,
                LocalDate.of(2026, 12, 10),
                null,
                null,
                null,
                null,
                null
        );

        List<ResidenceChangeResponse> responses = service.record(100L, request);
        assertEquals(1, responses.size());
        assertEquals(ResidentStatus.DECEASED, lockedActive.getStatus());

        InOrder inOrder = inOrder(householdRepository, residentRepository, residenceChangeRepository);
        inOrder.verify(residentRepository).findHouseholdIdById(100L);
        inOrder.verify(householdRepository).findWithLockById(10L);
        inOrder.verify(residentRepository).findWithLockById(100L);
        inOrder.verify(residentRepository).countByHouseholdIdAndStatus(10L, ResidentStatus.ACTIVE);
        inOrder.verify(residenceChangeRepository).findLatestChangeDateOfResident(100L);
        inOrder.verify(residentRepository).flush();
        inOrder.verify(residenceChangeRepository).save(any(ResidenceChange.class));
    }

    @Test
    void transferLocksBothHouseholdsInAscendingOrderBeforeReloadingResident() {
        Household target = household(10L, "701", LocalDate.of(2026, 1, 1));
        Household source = household(20L, "702", LocalDate.of(2026, 1, 1));
        Resident lockedActive = resident(100L, source, RelationToHead.CHILD, ResidentStatus.ACTIVE);

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(20L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(target));
        when(householdRepository.findWithLockById(20L)).thenReturn(Optional.of(source));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(lockedActive));
        when(residentRepository.countByHouseholdIdAndStatus(20L, ResidentStatus.ACTIVE)).thenReturn(2L);
        when(residenceChangeRepository.findLatestChangeDateOfResident(100L))
                .thenReturn(Optional.of(LocalDate.of(2026, 1, 1)));
        when(residenceChangeRepository.save(any(ResidenceChange.class))).thenAnswer(inv -> {
            ResidenceChange change = inv.getArgument(0);
            change.setId(501L);
            return change;
        });
        when(accountQueryService.getAccountSummaries(Set.of(1L)))
                .thenReturn(Map.of(1L, new AccountSummaryDTO(1L, "Nhân Viên")));

        ResidenceChangeRequest request = new ResidenceChangeRequest(
                ResidenceChangeType.TRANSFER,
                LocalDate.of(2026, 12, 10),
                null,
                10L,
                RelationToHead.OTHER,
                null,
                null
        );

        List<ResidenceChangeResponse> responses = service.record(100L, request);
        assertEquals(1, responses.size());
        assertEquals(target, lockedActive.getHousehold());
        assertEquals(RelationToHead.OTHER, lockedActive.getRelationToHead());

        InOrder inOrder = inOrder(householdRepository, residentRepository, residenceChangeRepository);
        inOrder.verify(residentRepository).findHouseholdIdById(100L);
        inOrder.verify(householdRepository).findWithLockById(10L);
        inOrder.verify(householdRepository).findWithLockById(20L);
        inOrder.verify(residentRepository).findWithLockById(100L);
        inOrder.verify(residentRepository).countByHouseholdIdAndStatus(20L, ResidentStatus.ACTIVE);
        inOrder.verify(residenceChangeRepository).findLatestChangeDateOfResident(100L);
        inOrder.verify(residentRepository).flush();
        inOrder.verify(residenceChangeRepository).save(any(ResidenceChange.class));
    }

    @Test
    void headChangeLocksHouseholdBeforeReloadingNewHead() {
        Household source = household(10L, "701", LocalDate.of(2026, 1, 1));
        Resident oldHead = resident(100L, source, RelationToHead.HEAD, ResidentStatus.ACTIVE);
        Resident newHead = resident(101L, source, RelationToHead.SPOUSE, ResidentStatus.ACTIVE);
        Resident child = resident(102L, source, RelationToHead.CHILD, ResidentStatus.ACTIVE);

        when(residentRepository.findHouseholdIdById(101L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(source));
        when(residentRepository.findWithLockById(101L)).thenReturn(Optional.of(newHead));
        when(residentRepository.findByHouseholdIdAndStatus(10L, ResidentStatus.ACTIVE))
                .thenReturn(List.of(oldHead, newHead, child));
        when(residenceChangeRepository.findLatestChangeDateOfResident(101L))
                .thenReturn(Optional.of(LocalDate.of(2026, 2, 1)));
        when(residenceChangeRepository.findLatestChangeDateOfResident(100L))
                .thenReturn(Optional.of(LocalDate.of(2026, 1, 1)));
        when(residenceChangeRepository.save(any(ResidenceChange.class))).thenAnswer(inv -> {
            ResidenceChange change = inv.getArgument(0);
            change.setId(502L);
            return change;
        });
        when(accountQueryService.getAccountSummaries(Set.of(1L)))
                .thenReturn(Map.of(1L, new AccountSummaryDTO(1L, "Nhân Viên")));

        ResidenceChangeRequest request = new ResidenceChangeRequest(
                ResidenceChangeType.HEAD_CHANGE,
                LocalDate.of(2026, 12, 10),
                "Bàn giao chủ hộ",
                null,
                null,
                null,
                List.of(
                        new RelationItem(100L, RelationToHead.PARENT),
                        new RelationItem(102L, RelationToHead.SIBLING)
                )
        );

        List<ResidenceChangeResponse> responses = service.record(101L, request);
        assertEquals(1, responses.size());
        assertEquals(ResidenceChangeType.HEAD_CHANGE, responses.get(0).type());
        assertEquals(101L, responses.get(0).residentId());
        assertEquals(100L, responses.get(0).previousHeadId());
        assertEquals("Bàn giao chủ hộ", responses.get(0).note());
        assertEquals(RelationToHead.HEAD, newHead.getRelationToHead());
        assertEquals(RelationToHead.PARENT, oldHead.getRelationToHead());
        assertEquals(RelationToHead.SIBLING, child.getRelationToHead());

        InOrder inOrder = inOrder(householdRepository, residentRepository, residenceChangeRepository);
        inOrder.verify(residentRepository).findHouseholdIdById(101L);
        inOrder.verify(householdRepository).findWithLockById(10L);
        inOrder.verify(residentRepository).findWithLockById(101L);
        inOrder.verify(residentRepository).findByHouseholdIdAndStatus(10L, ResidentStatus.ACTIVE);
        inOrder.verify(residenceChangeRepository).findLatestChangeDateOfResident(101L);
        inOrder.verify(residenceChangeRepository).findLatestChangeDateOfResident(100L);
        inOrder.verify(residentRepository, times(3)).flush();
        inOrder.verify(residenceChangeRepository).save(any(ResidenceChange.class));
        verify(residentRepository, never()).findById(any());
    }

    @Test
    void headChangeValidatesRequestBeforeTouchingRepositories() {
        ResidenceChangeRequest request = new ResidenceChangeRequest(
                ResidenceChangeType.HEAD_CHANGE,
                LocalDate.of(2026, 12, 10),
                null,
                10L,
                RelationToHead.SPOUSE,
                null,
                null
        );

        RequestValidationException ex = assertThrows(
                RequestValidationException.class,
                () -> service.record(999L, request)
        );
        assertEquals(3, ex.getErrors().size());
        verifyNoInteractions(householdRepository, residentRepository, residenceChangeRepository, accountQueryService);
    }
}
