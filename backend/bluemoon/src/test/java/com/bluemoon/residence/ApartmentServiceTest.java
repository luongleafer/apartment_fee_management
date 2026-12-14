package com.bluemoon.residence;

import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentOwner;
import com.bluemoon.residence.repository.ApartmentOwnerRepository;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.service.ApartmentService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApartmentServiceTest {

    @Test
    void deleteOptimisticLockingFailureBecomes409() {
        ApartmentRepository apartmentRepository = mock(ApartmentRepository.class);
        ApartmentOwnerRepository apartmentOwnerRepository = mock(ApartmentOwnerRepository.class);
        HouseholdRepository householdRepository = mock(HouseholdRepository.class);
        ApartmentService service = new ApartmentService(
                apartmentRepository,
                apartmentOwnerRepository,
                householdRepository
        );

        Apartment apartment = new Apartment();
        apartment.setId(1L);

        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apartment));
        when(householdRepository.existsByApartmentId(1L)).thenReturn(false);
        when(apartmentOwnerRepository.existsByApartmentIdAndToDateIsNotNull(1L)).thenReturn(false);
        doThrow(new ObjectOptimisticLockingFailureException(ApartmentOwner.class, 10L))
                .when(apartmentOwnerRepository).flush();

        ConflictException ex = assertThrows(ConflictException.class, () -> service.delete(1L));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("CONFLICT", ex.getCode());
        assertEquals("Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại", ex.getMessage());
        verify(apartmentOwnerRepository).deleteByApartmentId(1L);
        verify(apartmentOwnerRepository).flush();
    }
}
