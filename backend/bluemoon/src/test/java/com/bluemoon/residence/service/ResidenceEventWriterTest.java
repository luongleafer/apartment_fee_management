package com.bluemoon.residence.service;

import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.security.CurrentUser;
import com.bluemoon.residence.dto.RelationItem;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResidenceEventWriterTest {

    private HouseholdRepository householdRepository;
    private ResidentRepository residentRepository;
    private ResidenceChangeRepository residenceChangeRepository;
    private ResidenceEventWriter writer;

    @BeforeEach
    void setUp() {
        householdRepository = mock(HouseholdRepository.class);
        residentRepository = mock(ResidentRepository.class);
        residenceChangeRepository = mock(ResidenceChangeRepository.class);
        TempResidenceRepository tempResidenceRepository = mock(TempResidenceRepository.class);
        Clock fixedClock = Clock.fixed(
                Instant.parse("2026-12-14T03:00:00.987654321Z"),
                ZoneId.of("Asia/Ho_Chi_Minh")
        );

        writer = new ResidenceEventWriter(
                householdRepository,
                residentRepository,
                residenceChangeRepository,
                tempResidenceRepository,
                fixedClock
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

    @Test
    void uniqueViolationOnHeadPromotionReturnsConflict() {
        Apartment apartment = new Apartment();
        apartment.setId(1L);
        apartment.setCode("701");
        apartment.setStatus(ApartmentStatus.OCCUPIED);

        Household household = new Household();
        household.setId(10L);
        household.setApartment(apartment);
        household.setMoveInDate(LocalDate.of(2026, 1, 1));

        Resident previousHead = resident(100L, household, RelationToHead.HEAD);
        Resident newHead = resident(101L, household, RelationToHead.SPOUSE);

        when(residentRepository.findByHouseholdIdAndStatus(10L, ResidentStatus.ACTIVE))
                .thenReturn(List.of(previousHead, newHead));
        when(residenceChangeRepository.findLatestChangeDateOfResident(anyLong()))
                .thenReturn(Optional.empty());
        // Flush #1 demotes previousHead; flush #2 promotes newHead and hits UNIQUE conflict.
        doNothing()
                .doThrow(new DataIntegrityViolationException("uk_resident_one_head"))
                .when(residentRepository).flush();

        ConflictException ex = assertThrows(ConflictException.class, () -> writer.changeHeadLocked(
                household,
                newHead,
                List.of(new RelationItem(100L, RelationToHead.PARENT)),
                LocalDate.of(2026, 12, 10),
                "Đổi chủ hộ"
        ));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("CONFLICT", ex.getCode());
        assertEquals("Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại", ex.getMessage());
        assertEquals(RelationToHead.PARENT, previousHead.getRelationToHead());
        assertEquals(RelationToHead.HEAD, newHead.getRelationToHead());
        verify(residentRepository, times(2)).flush();
        verify(residenceChangeRepository, never()).save(any());
    }

    @Test
    void uniqueViolationOnRelationsFlushReturnsConflict() {
        Apartment apartment = new Apartment();
        apartment.setId(1L);
        apartment.setCode("701");
        apartment.setStatus(ApartmentStatus.OCCUPIED);

        Household household = new Household();
        household.setId(10L);
        household.setApartment(apartment);
        household.setMoveInDate(LocalDate.of(2026, 1, 1));

        Resident previousHead = resident(100L, household, RelationToHead.HEAD);
        Resident newHead = resident(101L, household, RelationToHead.SPOUSE);
        Resident child = resident(102L, household, RelationToHead.CHILD);

        when(residentRepository.findByHouseholdIdAndStatus(10L, ResidentStatus.ACTIVE))
                .thenReturn(List.of(previousHead, newHead, child));
        when(residenceChangeRepository.findLatestChangeDateOfResident(anyLong()))
                .thenReturn(Optional.empty());
        // Flush #1 demotes previousHead; flush #2 promotes newHead; flush #3 updates relations and hits UNIQUE conflict.
        doNothing()
                .doNothing()
                .doThrow(new DataIntegrityViolationException("uk_resident_one_head"))
                .when(residentRepository).flush();

        ConflictException ex = assertThrows(ConflictException.class, () -> writer.changeHeadLocked(
                household,
                newHead,
                List.of(
                        new RelationItem(100L, RelationToHead.PARENT),
                        new RelationItem(102L, RelationToHead.SIBLING)
                ),
                LocalDate.of(2026, 12, 10),
                "Đổi chủ hộ"
        ));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("CONFLICT", ex.getCode());
        assertEquals("Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại", ex.getMessage());
        assertEquals(RelationToHead.HEAD, newHead.getRelationToHead());
        assertEquals(RelationToHead.SIBLING, child.getRelationToHead());
        verify(residentRepository, times(3)).flush();
        verify(residenceChangeRepository, never()).save(any());
    }

    @Test
    void correctChangeDateTruncatesCorrectedAtToSecondsAndPreservesOriginalDate() {
        ResidenceChange row = new ResidenceChange();
        row.setId(1L);
        row.setType(ResidenceChangeType.MOVE_IN);
        row.setChangeDate(LocalDate.of(2026, 12, 10));

        // Same date writes no trace
        writer.correctChangeDate(row, LocalDate.of(2026, 12, 10));
        assertNull(row.getOriginalChangeDate());
        assertNull(row.getCorrectedAt());
        assertNull(row.getCorrectedBy());

        // First change records originalChangeDate and truncates correctedAt to seconds
        writer.correctChangeDate(row, LocalDate.of(2026, 12, 8));
        assertEquals(LocalDate.of(2026, 12, 8), row.getChangeDate());
        assertEquals(LocalDate.of(2026, 12, 10), row.getOriginalChangeDate());
        assertNotNull(row.getCorrectedAt());
        assertEquals(LocalDateTime.of(2026, 12, 14, 10, 0, 0), row.getCorrectedAt());
        assertEquals(0, row.getCorrectedAt().getNano());
        assertEquals(1L, row.getCorrectedBy());

        // Second change preserves originalChangeDate
        writer.correctChangeDate(row, LocalDate.of(2026, 12, 7));
        assertEquals(LocalDate.of(2026, 12, 7), row.getChangeDate());
        assertEquals(LocalDate.of(2026, 12, 10), row.getOriginalChangeDate());
        assertEquals(0, row.getCorrectedAt().getNano());
    }

    private Resident resident(long id, Household household, RelationToHead relation) {
        Resident resident = new Resident();
        resident.setId(id);
        resident.setHousehold(household);
        resident.setFullName("Nhân Khẩu " + id);
        resident.setDateOfBirth(LocalDate.of(1985, 1, 1));
        resident.setGender(Gender.MALE);
        resident.setRelationToHead(relation);
        resident.setResidenceType(ResidenceType.PERMANENT);
        resident.setStatus(ResidentStatus.ACTIVE);
        return resident;
    }
}
