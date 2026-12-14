package com.bluemoon.residence;

import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.security.CurrentUser;
import com.bluemoon.identity.api.AccountQueryService;
import com.bluemoon.residence.dto.AddResidentRequest;
import com.bluemoon.residence.dto.ResidentResponse;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResidentServiceTest {

    private HouseholdRepository householdRepository;
    private ResidentRepository residentRepository;
    private ResidenceChangeRepository residenceChangeRepository;
    private ResidentService service;

    @BeforeEach
    void setUp() {
        householdRepository = mock(HouseholdRepository.class);
        residentRepository = mock(ResidentRepository.class);
        residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        AccountQueryService accountQueryService = mock(AccountQueryService.class);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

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

        verify(residentRepository, never()).findById(any());
        verify(residentRepository, never()).flush();
        verify(residenceChangeRepository, never()).save(any());
    }
}
