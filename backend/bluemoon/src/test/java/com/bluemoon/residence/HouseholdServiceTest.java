package com.bluemoon.residence;

import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.security.CurrentUser;
import com.bluemoon.residence.dto.CreateHouseholdRequest;
import com.bluemoon.residence.dto.HeadRequest;
import com.bluemoon.residence.dto.HouseholdDetailResponse;
import com.bluemoon.residence.dto.UpdateHouseholdRequest;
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
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidenceChangeRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import com.bluemoon.residence.repository.TempResidenceRepository;
import com.bluemoon.residence.service.HouseholdService;
import com.bluemoon.residence.service.ResidenceEventWriter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class HouseholdServiceTest {

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateStaff() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        new CurrentUser(1L, "staff", "STAFF", false),
                        null,
                        List.of()
                )
        );
    }

    @Test
    void concurrentCreateReturnsConflict() {
        HouseholdRepository householdRepository = mock(HouseholdRepository.class);
        ResidentRepository residentRepository = mock(ResidentRepository.class);
        ResidenceChangeRepository residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        ApartmentRepository apartmentRepository = mock(ApartmentRepository.class);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

        ResidenceEventWriter eventWriter = new ResidenceEventWriter(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                fixedClock
        );
        HouseholdService service = new HouseholdService(
                householdRepository,
                residentRepository,
                apartmentRepository,
                eventWriter
        );

        Apartment apartment = new Apartment();
        apartment.setId(1L);
        apartment.setCode("1203");
        apartment.setStatus(ApartmentStatus.VACANT);

        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apartment));
        when(householdRepository.existsByApartmentIdAndMoveOutDateIsNull(1L)).thenReturn(false);
        when(residentRepository.existsByIdNumber("001085000001")).thenReturn(false);
        when(householdRepository.saveAndFlush(any(Household.class)))
                .thenThrow(new DataIntegrityViolationException("uk_household_one_active"));

        CreateHouseholdRequest request = new CreateHouseholdRequest(
                1L,
                LocalDate.of(2026, 12, 10),
                null,
                new HeadRequest(
                        null,
                        "Trần Văn A",
                        LocalDate.of(1985, 3, 2),
                        Gender.MALE,
                        "001085000001",
                        ResidenceType.PERMANENT,
                        null,
                        null
                )
        );

        ConflictException ex = assertThrows(ConflictException.class, () -> service.create(request));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("CONFLICT", ex.getCode());
        assertEquals("Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại", ex.getMessage());
        verify(householdRepository).saveAndFlush(any(Household.class));
        verify(residentRepository, never()).saveAndFlush(any());
        verifyNoInteractions(residenceChangeRepository, tempResidenceRepository);
        assertEquals(ApartmentStatus.VACANT, apartment.getStatus());
    }

    @Test
    void createWithNewHeadTruncatesCreatedAtToSeconds() {
        authenticateStaff();

        HouseholdRepository householdRepository = mock(HouseholdRepository.class);
        ResidentRepository residentRepository = mock(ResidentRepository.class);
        ResidenceChangeRepository residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        ApartmentRepository apartmentRepository = mock(ApartmentRepository.class);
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
        HouseholdService service = new HouseholdService(
                householdRepository,
                residentRepository,
                apartmentRepository,
                eventWriter
        );

        Apartment apartment = new Apartment();
        apartment.setId(1L);
        apartment.setCode("1203");
        apartment.setStatus(ApartmentStatus.VACANT);

        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apartment));
        when(householdRepository.existsByApartmentIdAndMoveOutDateIsNull(1L)).thenReturn(false);
        when(residentRepository.existsByIdNumber("001085000001")).thenReturn(false);
        when(householdRepository.saveAndFlush(any(Household.class))).thenAnswer(inv -> {
            Household h = inv.getArgument(0);
            h.setId(10L);
            return h;
        });
        when(residentRepository.saveAndFlush(any(Resident.class))).thenAnswer(inv -> {
            Resident r = inv.getArgument(0);
            r.setId(100L);
            return r;
        });
        when(residenceChangeRepository.save(any(ResidenceChange.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateHouseholdRequest request = new CreateHouseholdRequest(
                1L,
                LocalDate.of(2026, 12, 10),
                null,
                new HeadRequest(
                        null,
                        "Trần Văn A",
                        LocalDate.of(1985, 3, 2),
                        Gender.MALE,
                        "001085000001",
                        ResidenceType.PERMANENT,
                        null,
                        null
                )
        );

        service.create(request);

        ArgumentCaptor<ResidenceChange> changeCaptor = ArgumentCaptor.forClass(ResidenceChange.class);
        verify(residenceChangeRepository).save(changeCaptor.capture());
        ResidenceChange savedChange = changeCaptor.getValue();
        assertNotNull(savedChange.getCreatedAt());
        assertEquals(LocalDateTime.of(2026, 12, 14, 10, 0, 0), savedChange.getCreatedAt());
        assertEquals(0, savedChange.getCreatedAt().getNano());
    }

    @Test
    void createWithExistingActiveHeadLocksOldHouseholdBeforeLockingResident() {
        authenticateStaff();

        HouseholdRepository householdRepository = mock(HouseholdRepository.class);
        ResidentRepository residentRepository = mock(ResidentRepository.class);
        ResidenceChangeRepository residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        ApartmentRepository apartmentRepository = mock(ApartmentRepository.class);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

        ResidenceEventWriter eventWriter = new ResidenceEventWriter(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                fixedClock
        );
        HouseholdService service = new HouseholdService(
                householdRepository,
                residentRepository,
                apartmentRepository,
                eventWriter
        );

        Apartment oldApartment = new Apartment();
        oldApartment.setId(1L);
        oldApartment.setCode("601");
        oldApartment.setStatus(ApartmentStatus.OCCUPIED);

        Household oldHousehold = new Household();
        oldHousehold.setId(10L);
        oldHousehold.setApartment(oldApartment);
        oldHousehold.setMoveInDate(LocalDate.of(2026, 1, 1));

        Resident child = new Resident();
        child.setId(100L);
        child.setHousehold(oldHousehold);
        child.setFullName("Nguyễn Văn C");
        child.setDateOfBirth(LocalDate.of(2000, 6, 15));
        child.setGender(Gender.MALE);
        child.setRelationToHead(RelationToHead.CHILD);
        child.setResidenceType(ResidenceType.PERMANENT);
        child.setStatus(ResidentStatus.ACTIVE);

        Apartment newApartment = new Apartment();
        newApartment.setId(2L);
        newApartment.setCode("702");
        newApartment.setStatus(ApartmentStatus.VACANT);

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(oldHousehold));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(child));
        when(apartmentRepository.findById(2L)).thenReturn(Optional.of(newApartment));
        when(householdRepository.existsByApartmentIdAndMoveOutDateIsNull(2L)).thenReturn(false);
        when(householdRepository.saveAndFlush(any(Household.class))).thenAnswer(inv -> {
            Household h = inv.getArgument(0);
            h.setId(20L);
            return h;
        });
        when(residentRepository.countByHouseholdIdAndStatus(10L, ResidentStatus.ACTIVE)).thenReturn(2L);
        when(residenceChangeRepository.findLatestChangeDateOfResident(100L))
                .thenReturn(Optional.of(LocalDate.of(2026, 1, 1)));
        when(residenceChangeRepository.save(any(ResidenceChange.class))).thenAnswer(inv -> {
            ResidenceChange c = inv.getArgument(0);
            c.setId(500L);
            return c;
        });

        CreateHouseholdRequest request = new CreateHouseholdRequest(
                2L,
                LocalDate.of(2026, 12, 10),
                null,
                new HeadRequest(100L, null, null, null, null, null, null, null)
        );

        HouseholdDetailResponse response = service.create(request);
        assertEquals(20L, response.id());
        assertEquals(100L, response.head().id());
        assertEquals(ApartmentStatus.OCCUPIED, newApartment.getStatus());

        InOrder inOrder = inOrder(householdRepository, residentRepository, residenceChangeRepository);
        inOrder.verify(residentRepository).findHouseholdIdById(100L);
        inOrder.verify(householdRepository).findWithLockById(10L);
        inOrder.verify(residentRepository).findWithLockById(100L);
        inOrder.verify(residenceChangeRepository).findLatestChangeDateOfResident(100L);
        inOrder.verify(householdRepository).saveAndFlush(any(Household.class));
        inOrder.verify(residentRepository).countByHouseholdIdAndStatus(10L, ResidentStatus.ACTIVE);
        inOrder.verify(residentRepository).flush();
        inOrder.verify(residenceChangeRepository).save(any(ResidenceChange.class));
        verify(residentRepository, never()).findById(any());
        verifyNoMoreInteractions(residentRepository);
    }

    @Test
    void createWithExistingActiveHeadBeforeLatestChangeRejectsBeforeSavingHousehold() {
        HouseholdRepository householdRepository = mock(HouseholdRepository.class);
        ResidentRepository residentRepository = mock(ResidentRepository.class);
        ResidenceChangeRepository residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        ApartmentRepository apartmentRepository = mock(ApartmentRepository.class);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

        ResidenceEventWriter eventWriter = new ResidenceEventWriter(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                fixedClock
        );
        HouseholdService service = new HouseholdService(
                householdRepository,
                residentRepository,
                apartmentRepository,
                eventWriter
        );

        Apartment oldApartment = new Apartment();
        oldApartment.setId(1L);
        oldApartment.setCode("601");
        oldApartment.setStatus(ApartmentStatus.OCCUPIED);

        Household oldHousehold = new Household();
        oldHousehold.setId(10L);
        oldHousehold.setApartment(oldApartment);
        oldHousehold.setMoveInDate(LocalDate.of(2026, 1, 1));

        Resident child = new Resident();
        child.setId(100L);
        child.setHousehold(oldHousehold);
        child.setFullName("Nguyễn Văn C");
        child.setDateOfBirth(LocalDate.of(2000, 6, 15));
        child.setGender(Gender.MALE);
        child.setRelationToHead(RelationToHead.CHILD);
        child.setResidenceType(ResidenceType.PERMANENT);
        child.setStatus(ResidentStatus.ACTIVE);

        Apartment newApartment = new Apartment();
        newApartment.setId(2L);
        newApartment.setCode("702");
        newApartment.setStatus(ApartmentStatus.VACANT);

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(oldHousehold));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(child));
        when(apartmentRepository.findById(2L)).thenReturn(Optional.of(newApartment));
        when(householdRepository.existsByApartmentIdAndMoveOutDateIsNull(2L)).thenReturn(false);
        when(residenceChangeRepository.findLatestChangeDateOfResident(100L))
                .thenReturn(Optional.of(LocalDate.of(2026, 12, 10)));

        CreateHouseholdRequest request = new CreateHouseholdRequest(
                2L,
                LocalDate.of(2026, 12, 9),
                null,
                new HeadRequest(100L, null, null, null, null, null, null, null)
        );

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.create(request));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        assertEquals("INVALID_DATE_RANGE", ex.getCode());
        assertEquals("Ngày không hợp lệ so với các biến đổi trước đó", ex.getMessage());

        verify(householdRepository, never()).saveAndFlush(any());
        verify(residentRepository, never()).flush();
        verify(residenceChangeRepository, never()).save(any());
        assertEquals(ApartmentStatus.VACANT, newApartment.getStatus());
    }

    @Test
    void createWithExistingHeadDifferentHouseholdAfterLockConflicts() {
        HouseholdRepository householdRepository = mock(HouseholdRepository.class);
        ResidentRepository residentRepository = mock(ResidentRepository.class);
        ResidenceChangeRepository residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        ApartmentRepository apartmentRepository = mock(ApartmentRepository.class);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

        ResidenceEventWriter eventWriter = new ResidenceEventWriter(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                fixedClock
        );
        HouseholdService service = new HouseholdService(
                householdRepository,
                residentRepository,
                apartmentRepository,
                eventWriter
        );

        Household oldHousehold = new Household();
        oldHousehold.setId(10L);
        Household movedHousehold = new Household();
        movedHousehold.setId(30L);

        Resident moved = new Resident();
        moved.setId(100L);
        moved.setHousehold(movedHousehold);
        moved.setStatus(ResidentStatus.ACTIVE);

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(oldHousehold));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(moved));

        CreateHouseholdRequest request = new CreateHouseholdRequest(
                2L,
                LocalDate.of(2026, 12, 10),
                null,
                new HeadRequest(100L, null, null, null, null, null, null, null)
        );

        ConflictException ex = assertThrows(ConflictException.class, () -> service.create(request));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại", ex.getMessage());

        InOrder inOrder = inOrder(householdRepository, residentRepository);
        inOrder.verify(residentRepository).findHouseholdIdById(100L);
        inOrder.verify(householdRepository).findWithLockById(10L);
        inOrder.verify(residentRepository).findWithLockById(100L);
        verify(residentRepository, never()).findById(any());
        verifyNoMoreInteractions(residentRepository);
        verify(householdRepository, never()).saveAndFlush(any());
        verify(residenceChangeRepository, never()).save(any());
    }

    @Test
    void createWithExistingMovedOutHeadLocksOldEndedHouseholdBeforeLockingResident() {
        authenticateStaff();

        HouseholdRepository householdRepository = mock(HouseholdRepository.class);
        ResidentRepository residentRepository = mock(ResidentRepository.class);
        ResidenceChangeRepository residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        ApartmentRepository apartmentRepository = mock(ApartmentRepository.class);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

        ResidenceEventWriter eventWriter = new ResidenceEventWriter(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                fixedClock
        );
        HouseholdService service = new HouseholdService(
                householdRepository,
                residentRepository,
                apartmentRepository,
                eventWriter
        );

        Household endedHousehold = new Household();
        endedHousehold.setId(10L);
        endedHousehold.setMoveInDate(LocalDate.of(2025, 1, 1));
        endedHousehold.setMoveOutDate(LocalDate.of(2026, 6, 1));

        Resident former = new Resident();
        former.setId(100L);
        former.setHousehold(endedHousehold);
        former.setFullName("Hoàng Văn Q");
        former.setDateOfBirth(LocalDate.of(1988, 8, 8));
        former.setGender(Gender.MALE);
        former.setRelationToHead(RelationToHead.HEAD);
        former.setResidenceType(ResidenceType.PERMANENT);
        former.setStatus(ResidentStatus.MOVED_OUT);

        Apartment newApartment = new Apartment();
        newApartment.setId(2L);
        newApartment.setCode("702");
        newApartment.setStatus(ApartmentStatus.VACANT);

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(endedHousehold));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(former));
        when(apartmentRepository.findById(2L)).thenReturn(Optional.of(newApartment));
        when(householdRepository.existsByApartmentIdAndMoveOutDateIsNull(2L)).thenReturn(false);
        when(residenceChangeRepository.findLatestChangeDateOfResident(100L))
                .thenReturn(Optional.of(LocalDate.of(2026, 6, 1)));
        when(householdRepository.saveAndFlush(any(Household.class))).thenAnswer(inv -> {
            Household h = inv.getArgument(0);
            h.setId(20L);
            return h;
        });
        when(residenceChangeRepository.save(any(ResidenceChange.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateHouseholdRequest request = new CreateHouseholdRequest(
                2L,
                LocalDate.of(2026, 12, 10),
                null,
                new HeadRequest(100L, null, null, null, null, ResidenceType.PERMANENT, null, null)
        );

        HouseholdDetailResponse response = service.create(request);
        assertEquals(20L, response.id());
        assertEquals(100L, response.head().id());
        assertEquals(ResidentStatus.ACTIVE, former.getStatus());
        assertEquals(ApartmentStatus.OCCUPIED, newApartment.getStatus());

        InOrder inOrder = inOrder(householdRepository, residentRepository, residenceChangeRepository);
        inOrder.verify(residentRepository).findHouseholdIdById(100L);
        inOrder.verify(householdRepository).findWithLockById(10L);
        inOrder.verify(residentRepository).findWithLockById(100L);
        inOrder.verify(residenceChangeRepository).findLatestChangeDateOfResident(100L);
        inOrder.verify(householdRepository).saveAndFlush(any(Household.class));
        inOrder.verify(residentRepository).flush();
        inOrder.verify(residenceChangeRepository).save(any(ResidenceChange.class));
        verify(residentRepository, never()).findById(any());
        verifyNoMoreInteractions(residentRepository);
    }

    @Test
    void updateMoveInDateLocksHouseholdAsFirstRepositoryCall() {
        authenticateStaff();

        HouseholdRepository householdRepository = mock(HouseholdRepository.class);
        ResidentRepository residentRepository = mock(ResidentRepository.class);
        ResidenceChangeRepository residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        ApartmentRepository apartmentRepository = mock(ApartmentRepository.class);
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
        HouseholdService service = new HouseholdService(
                householdRepository,
                residentRepository,
                apartmentRepository,
                eventWriter
        );

        Apartment apartment = new Apartment();
        apartment.setId(1L);
        apartment.setCode("1201");
        apartment.setStatus(ApartmentStatus.OCCUPIED);

        Household household = new Household();
        household.setId(10L);
        household.setApartment(apartment);
        household.setMoveInDate(LocalDate.of(2026, 12, 10));

        Resident head = new Resident();
        head.setId(100L);
        head.setHousehold(household);
        head.setFullName("Trần Văn A");
        head.setDateOfBirth(LocalDate.of(1985, 3, 2));
        head.setGender(Gender.MALE);
        head.setRelationToHead(RelationToHead.HEAD);
        head.setResidenceType(ResidenceType.PERMANENT);
        head.setStatus(ResidentStatus.ACTIVE);

        ResidenceChange foundingRow = new ResidenceChange();
        foundingRow.setId(50L);
        foundingRow.setResident(head);
        foundingRow.setHousehold(household);
        foundingRow.setType(ResidenceChangeType.MOVE_IN);
        foundingRow.setRelationToHead(RelationToHead.HEAD);
        foundingRow.setChangeDate(LocalDate.of(2026, 12, 10));

        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(household));
        when(residenceChangeRepository.findFirstByHouseholdIdOrderByIdAsc(10L))
                .thenReturn(Optional.of(foundingRow));
        when(householdRepository.findLatestMoveOutDateByApartmentId(1L))
                .thenReturn(Optional.empty());
        when(residenceChangeRepository.findEarliestChangeDateInHouseholdExcluding(10L, 50L))
                .thenReturn(Optional.of(LocalDate.of(2026, 12, 11)));
        when(residenceChangeRepository.findLatestChangeDateOfResidentBefore(100L, 50L))
                .thenReturn(Optional.empty());
        when(tempResidenceRepository.findByResidentIdAndFromDateGreaterThanEqual(100L, LocalDate.of(2026, 12, 10)))
                .thenReturn(List.of());
        when(residentRepository.findByHouseholdIdAndStatus(10L, ResidentStatus.ACTIVE))
                .thenReturn(List.of(head));

        HouseholdDetailResponse response = service.updateMoveInDate(
                10L,
                new UpdateHouseholdRequest(LocalDate.of(2026, 12, 8))
        );

        assertEquals(LocalDate.of(2026, 12, 8), response.moveInDate());
        assertEquals(LocalDate.of(2026, 12, 8), foundingRow.getChangeDate());
        assertEquals(LocalDate.of(2026, 12, 10), foundingRow.getOriginalChangeDate());
        assertNotNull(foundingRow.getCorrectedAt());
        assertEquals(0, foundingRow.getCorrectedAt().getNano());
        assertEquals(1L, foundingRow.getCorrectedBy());

        InOrder inOrder = inOrder(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository
        );
        inOrder.verify(householdRepository).findWithLockById(10L);
        inOrder.verify(residenceChangeRepository).findFirstByHouseholdIdOrderByIdAsc(10L);
        inOrder.verify(householdRepository).findLatestMoveOutDateByApartmentId(1L);
        inOrder.verify(residenceChangeRepository).findEarliestChangeDateInHouseholdExcluding(10L, 50L);
        inOrder.verify(residenceChangeRepository).findLatestChangeDateOfResidentBefore(100L, 50L);
        inOrder.verify(tempResidenceRepository)
                .findByResidentIdAndFromDateGreaterThanEqual(100L, LocalDate.of(2026, 12, 10));
        inOrder.verify(residentRepository).flush();
        inOrder.verify(residentRepository).findByHouseholdIdAndStatus(10L, ResidentStatus.ACTIVE);
        verify(householdRepository, never()).findById(any());
        verify(residentRepository, never()).findById(any());
        verifyNoInteractions(apartmentRepository);
        verifyNoMoreInteractions(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository
        );
    }

    @Test
    void createWithNewHeadBeforePreviousHouseholdMoveOutRejectsBeforeSavingHousehold() {
        HouseholdRepository householdRepository = mock(HouseholdRepository.class);
        ResidentRepository residentRepository = mock(ResidentRepository.class);
        ResidenceChangeRepository residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        ApartmentRepository apartmentRepository = mock(ApartmentRepository.class);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

        ResidenceEventWriter eventWriter = new ResidenceEventWriter(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                fixedClock
        );
        HouseholdService service = new HouseholdService(
                householdRepository,
                residentRepository,
                apartmentRepository,
                eventWriter
        );

        Apartment apartment = new Apartment();
        apartment.setId(1L);
        apartment.setCode("1203");
        apartment.setStatus(ApartmentStatus.VACANT);

        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apartment));
        when(householdRepository.existsByApartmentIdAndMoveOutDateIsNull(1L)).thenReturn(false);
        when(householdRepository.findLatestMoveOutDateByApartmentId(1L))
                .thenReturn(Optional.of(LocalDate.of(2026, 12, 5)));

        CreateHouseholdRequest request = new CreateHouseholdRequest(
                1L,
                LocalDate.of(2026, 12, 4),
                null,
                new HeadRequest(
                        null,
                        "Trần Văn A",
                        LocalDate.of(1985, 3, 2),
                        Gender.MALE,
                        "001085000001",
                        ResidenceType.PERMANENT,
                        null,
                        null
                )
        );

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.create(request));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        assertEquals("INVALID_DATE_RANGE", ex.getCode());
        assertEquals("Ngày không hợp lệ so với các biến đổi trước đó", ex.getMessage());

        verify(householdRepository, never()).saveAndFlush(any());
        verify(residentRepository, never()).saveAndFlush(any());
        verifyNoInteractions(residenceChangeRepository, tempResidenceRepository);
        assertEquals(ApartmentStatus.VACANT, apartment.getStatus());
    }

    @Test
    void createWithExistingActiveHeadBeforePreviousHouseholdMoveOutRejectsBeforeSavingHousehold() {
        HouseholdRepository householdRepository = mock(HouseholdRepository.class);
        ResidentRepository residentRepository = mock(ResidentRepository.class);
        ResidenceChangeRepository residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        ApartmentRepository apartmentRepository = mock(ApartmentRepository.class);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

        ResidenceEventWriter eventWriter = new ResidenceEventWriter(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                fixedClock
        );
        HouseholdService service = new HouseholdService(
                householdRepository,
                residentRepository,
                apartmentRepository,
                eventWriter
        );

        Apartment oldApartment = new Apartment();
        oldApartment.setId(1L);
        oldApartment.setCode("601");
        oldApartment.setStatus(ApartmentStatus.OCCUPIED);

        Household oldHousehold = new Household();
        oldHousehold.setId(10L);
        oldHousehold.setApartment(oldApartment);
        oldHousehold.setMoveInDate(LocalDate.of(2026, 1, 1));

        Resident child = new Resident();
        child.setId(100L);
        child.setHousehold(oldHousehold);
        child.setFullName("Nguyễn Văn C");
        child.setDateOfBirth(LocalDate.of(2000, 6, 15));
        child.setGender(Gender.MALE);
        child.setRelationToHead(RelationToHead.CHILD);
        child.setResidenceType(ResidenceType.PERMANENT);
        child.setStatus(ResidentStatus.ACTIVE);

        Apartment newApartment = new Apartment();
        newApartment.setId(2L);
        newApartment.setCode("702");
        newApartment.setStatus(ApartmentStatus.VACANT);

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(oldHousehold));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(child));
        when(apartmentRepository.findById(2L)).thenReturn(Optional.of(newApartment));
        when(householdRepository.existsByApartmentIdAndMoveOutDateIsNull(2L)).thenReturn(false);
        when(residenceChangeRepository.findLatestChangeDateOfResident(100L))
                .thenReturn(Optional.of(LocalDate.of(2026, 1, 1)));
        when(householdRepository.findLatestMoveOutDateByApartmentId(2L))
                .thenReturn(Optional.of(LocalDate.of(2026, 12, 5)));

        CreateHouseholdRequest request = new CreateHouseholdRequest(
                2L,
                LocalDate.of(2026, 12, 4),
                null,
                new HeadRequest(100L, null, null, null, null, null, null, null)
        );

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.create(request));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        assertEquals("INVALID_DATE_RANGE", ex.getCode());
        assertEquals("Ngày không hợp lệ so với các biến đổi trước đó", ex.getMessage());

        verify(householdRepository, never()).saveAndFlush(any());
        verify(residentRepository, never()).flush();
        verify(residenceChangeRepository, never()).save(any());
        assertEquals(ApartmentStatus.VACANT, newApartment.getStatus());
    }

    @Test
    void createWithExistingMovedOutHeadBeforePreviousHouseholdMoveOutRejectsBeforeSavingHousehold() {
        HouseholdRepository householdRepository = mock(HouseholdRepository.class);
        ResidentRepository residentRepository = mock(ResidentRepository.class);
        ResidenceChangeRepository residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        ApartmentRepository apartmentRepository = mock(ApartmentRepository.class);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

        ResidenceEventWriter eventWriter = new ResidenceEventWriter(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                fixedClock
        );
        HouseholdService service = new HouseholdService(
                householdRepository,
                residentRepository,
                apartmentRepository,
                eventWriter
        );

        Household endedHousehold = new Household();
        endedHousehold.setId(10L);
        endedHousehold.setMoveInDate(LocalDate.of(2025, 1, 1));
        endedHousehold.setMoveOutDate(LocalDate.of(2026, 6, 1));

        Resident former = new Resident();
        former.setId(100L);
        former.setHousehold(endedHousehold);
        former.setFullName("Hoàng Văn Q");
        former.setDateOfBirth(LocalDate.of(1988, 8, 8));
        former.setGender(Gender.MALE);
        former.setRelationToHead(RelationToHead.HEAD);
        former.setResidenceType(ResidenceType.PERMANENT);
        former.setStatus(ResidentStatus.MOVED_OUT);

        Apartment newApartment = new Apartment();
        newApartment.setId(2L);
        newApartment.setCode("702");
        newApartment.setStatus(ApartmentStatus.VACANT);

        when(residentRepository.findHouseholdIdById(100L)).thenReturn(Optional.of(10L));
        when(householdRepository.findWithLockById(10L)).thenReturn(Optional.of(endedHousehold));
        when(residentRepository.findWithLockById(100L)).thenReturn(Optional.of(former));
        when(apartmentRepository.findById(2L)).thenReturn(Optional.of(newApartment));
        when(householdRepository.existsByApartmentIdAndMoveOutDateIsNull(2L)).thenReturn(false);
        when(residenceChangeRepository.findLatestChangeDateOfResident(100L))
                .thenReturn(Optional.of(LocalDate.of(2026, 6, 1)));
        when(householdRepository.findLatestMoveOutDateByApartmentId(2L))
                .thenReturn(Optional.of(LocalDate.of(2026, 12, 5)));

        CreateHouseholdRequest request = new CreateHouseholdRequest(
                2L,
                LocalDate.of(2026, 12, 4),
                null,
                new HeadRequest(100L, null, null, null, null, ResidenceType.PERMANENT, null, null)
        );

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.create(request));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        assertEquals("INVALID_DATE_RANGE", ex.getCode());
        assertEquals("Ngày không hợp lệ so với các biến đổi trước đó", ex.getMessage());

        verify(householdRepository, never()).saveAndFlush(any());
        verify(residentRepository, never()).flush();
        verify(residenceChangeRepository, never()).save(any());
        assertEquals(ResidentStatus.MOVED_OUT, former.getStatus());
        assertEquals(ApartmentStatus.VACANT, newApartment.getStatus());
    }
}
