package com.bluemoon.residence;

import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.residence.dto.CreateHouseholdRequest;
import com.bluemoon.residence.dto.HeadRequest;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidenceChangeRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import com.bluemoon.residence.repository.TempResidenceRepository;
import com.bluemoon.residence.service.HouseholdService;
import com.bluemoon.residence.service.ResidenceEventWriter;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HouseholdServiceTest {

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
    }
}
