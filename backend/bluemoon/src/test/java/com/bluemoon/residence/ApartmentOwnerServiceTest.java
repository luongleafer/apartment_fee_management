package com.bluemoon.residence;

import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.residence.dto.OwnerRequest;
import com.bluemoon.residence.dto.UpdateOwnerRequest;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentOwner;
import com.bluemoon.residence.repository.ApartmentOwnerRepository;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.service.ApartmentOwnerService;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApartmentOwnerServiceTest {

    private static final String EXPECTED_CONFLICT_MESSAGE =
            "Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại";

    @Test
    void uniqueViolationOnFlushBecomes409() {
        // Case 1: add new primary owner hits unique constraint on second flush (after demoting previous primary)
        ApartmentRepository apartmentRepoAdd = mock(ApartmentRepository.class);
        ApartmentOwnerRepository ownerRepoAdd = mock(ApartmentOwnerRepository.class);
        ApartmentOwnerService serviceAdd = new ApartmentOwnerService(apartmentRepoAdd, ownerRepoAdd);

        Apartment apartment = new Apartment();
        apartment.setId(1L);

        ApartmentOwner currentPrimary = new ApartmentOwner();
        currentPrimary.setId(10L);
        currentPrimary.setApartment(apartment);
        currentPrimary.setFullName("Chủ Chính Cũ");
        currentPrimary.setPrimary(true);
        currentPrimary.setFromDate(LocalDate.of(2020, 1, 1));

        when(apartmentRepoAdd.findById(1L)).thenReturn(Optional.of(apartment));
        when(ownerRepoAdd.findCurrentPrimaryOwnerByApartmentId(1L)).thenReturn(Optional.of(currentPrimary));
        when(ownerRepoAdd.save(any(ApartmentOwner.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doNothing()
                .doThrow(new DataIntegrityViolationException("uk_apartment_owner_one_primary"))
                .when(ownerRepoAdd).flush();

        OwnerRequest addRequest = new OwnerRequest(
                "Chủ Chính Mới",
                null,
                null,
                true,
                LocalDate.of(2025, 1, 1)
        );

        ConflictException addConflict = assertThrows(
                ConflictException.class,
                () -> serviceAdd.add(1L, addRequest)
        );
        assertEquals(HttpStatus.CONFLICT, addConflict.getStatus());
        assertEquals("CONFLICT", addConflict.getCode());
        assertEquals(EXPECTED_CONFLICT_MESSAGE, addConflict.getMessage());
        assertFalse(currentPrimary.isPrimary());
        verify(ownerRepoAdd, times(2)).flush();

        // Case 2: update promoting co-owner hits unique constraint on second flush (after demoting previous primary)
        ApartmentRepository apartmentRepoUpdate = mock(ApartmentRepository.class);
        ApartmentOwnerRepository ownerRepoUpdate = mock(ApartmentOwnerRepository.class);
        ApartmentOwnerService serviceUpdate = new ApartmentOwnerService(apartmentRepoUpdate, ownerRepoUpdate);

        ApartmentOwner previousPrimary = new ApartmentOwner();
        previousPrimary.setId(11L);
        previousPrimary.setApartment(apartment);
        previousPrimary.setFullName("Chủ Chính Cũ");
        previousPrimary.setPrimary(true);
        previousPrimary.setFromDate(LocalDate.of(2020, 1, 1));

        ApartmentOwner coOwner = new ApartmentOwner();
        coOwner.setId(20L);
        coOwner.setApartment(apartment);
        coOwner.setFullName("Đồng Sở Hữu");
        coOwner.setPrimary(false);
        coOwner.setFromDate(LocalDate.of(2021, 1, 1));

        when(ownerRepoUpdate.findById(20L)).thenReturn(Optional.of(coOwner));
        when(ownerRepoUpdate.findCurrentPrimaryOwnerByApartmentId(1L)).thenReturn(Optional.of(previousPrimary));
        when(ownerRepoUpdate.save(any(ApartmentOwner.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doNothing()
                .doThrow(new DataIntegrityViolationException("uk_apartment_owner_one_primary"))
                .when(ownerRepoUpdate).flush();

        UpdateOwnerRequest promoteRequest = new UpdateOwnerRequest(
                "Đồng Sở Hữu",
                null,
                null,
                true,
                LocalDate.of(2021, 1, 1),
                null
        );

        ConflictException updateConflict = assertThrows(
                ConflictException.class,
                () -> serviceUpdate.update(20L, promoteRequest)
        );
        assertEquals(HttpStatus.CONFLICT, updateConflict.getStatus());
        assertEquals("CONFLICT", updateConflict.getCode());
        assertEquals(EXPECTED_CONFLICT_MESSAGE, updateConflict.getMessage());
        assertFalse(previousPrimary.isPrimary());
        verify(ownerRepoUpdate, times(2)).flush();

        // Case 3: update promoting co-owner hits DataIntegrityViolationException on first flush (while demoting primary)
        ApartmentRepository apartmentRepoDemote = mock(ApartmentRepository.class);
        ApartmentOwnerRepository ownerRepoDemote = mock(ApartmentOwnerRepository.class);
        ApartmentOwnerService serviceDemote = new ApartmentOwnerService(apartmentRepoDemote, ownerRepoDemote);

        ApartmentOwner demotePrimary = new ApartmentOwner();
        demotePrimary.setId(12L);
        demotePrimary.setApartment(apartment);
        demotePrimary.setFullName("Chủ Chính Cũ");
        demotePrimary.setPrimary(true);
        demotePrimary.setFromDate(LocalDate.of(2020, 1, 1));

        ApartmentOwner demoteCoOwner = new ApartmentOwner();
        demoteCoOwner.setId(21L);
        demoteCoOwner.setApartment(apartment);
        demoteCoOwner.setFullName("Đồng Sở Hữu");
        demoteCoOwner.setPrimary(false);
        demoteCoOwner.setFromDate(LocalDate.of(2021, 1, 1));

        when(ownerRepoDemote.findById(21L)).thenReturn(Optional.of(demoteCoOwner));
        when(ownerRepoDemote.findCurrentPrimaryOwnerByApartmentId(1L)).thenReturn(Optional.of(demotePrimary));
        when(ownerRepoDemote.save(any(ApartmentOwner.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(new DataIntegrityViolationException("uk_apartment_owner_one_primary"))
                .when(ownerRepoDemote).flush();

        ConflictException demoteConflict = assertThrows(
                ConflictException.class,
                () -> serviceDemote.update(21L, promoteRequest)
        );
        assertEquals(HttpStatus.CONFLICT, demoteConflict.getStatus());
        assertEquals("CONFLICT", demoteConflict.getCode());
        assertEquals(EXPECTED_CONFLICT_MESSAGE, demoteConflict.getMessage());
        verify(ownerRepoDemote, times(1)).flush();

        // Case 4: add primary owner hits DataIntegrityViolationException directly on save (IDENTITY insert in production)
        ApartmentRepository apartmentRepoAddSave = mock(ApartmentRepository.class);
        ApartmentOwnerRepository ownerRepoAddSave = mock(ApartmentOwnerRepository.class);
        ApartmentOwnerService serviceAddSave = new ApartmentOwnerService(apartmentRepoAddSave, ownerRepoAddSave);

        ApartmentOwner existingPrimary = new ApartmentOwner();
        existingPrimary.setId(13L);
        existingPrimary.setApartment(apartment);
        existingPrimary.setFullName("Chủ Chính Cũ");
        existingPrimary.setPrimary(true);
        existingPrimary.setFromDate(LocalDate.of(2020, 1, 1));

        when(apartmentRepoAddSave.findById(1L)).thenReturn(Optional.of(apartment));
        when(ownerRepoAddSave.findCurrentPrimaryOwnerByApartmentId(1L)).thenReturn(Optional.of(existingPrimary));
        when(ownerRepoAddSave.save(any(ApartmentOwner.class)))
                .thenAnswer(invocation -> invocation.getArgument(0))
                .thenThrow(new DataIntegrityViolationException("uk_apartment_owner_one_primary"));

        ConflictException addSaveConflict = assertThrows(
                ConflictException.class,
                () -> serviceAddSave.add(1L, addRequest)
        );
        assertEquals(HttpStatus.CONFLICT, addSaveConflict.getStatus());
        assertEquals("CONFLICT", addSaveConflict.getCode());
        assertEquals(EXPECTED_CONFLICT_MESSAGE, addSaveConflict.getMessage());
        verify(ownerRepoAddSave, times(2)).save(any(ApartmentOwner.class));
        verify(ownerRepoAddSave, times(1)).flush();
    }

    @Test
    void optimisticLockingFailureOnFlushBecomes409() {
        Apartment apartment = new Apartment();
        apartment.setId(1L);

        // Case 1: update hits optimistic locking failure on flush
        ApartmentRepository apartmentRepoUpdate = mock(ApartmentRepository.class);
        ApartmentOwnerRepository ownerRepoUpdate = mock(ApartmentOwnerRepository.class);
        ApartmentOwnerService serviceUpdate = new ApartmentOwnerService(apartmentRepoUpdate, ownerRepoUpdate);

        ApartmentOwner coOwner = new ApartmentOwner();
        coOwner.setId(20L);
        coOwner.setApartment(apartment);
        coOwner.setFullName("Đồng Sở Hữu");
        coOwner.setPrimary(false);
        coOwner.setFromDate(LocalDate.of(2021, 1, 1));

        when(ownerRepoUpdate.findById(20L)).thenReturn(Optional.of(coOwner));
        when(ownerRepoUpdate.save(any(ApartmentOwner.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(new ObjectOptimisticLockingFailureException(ApartmentOwner.class, 20L))
                .when(ownerRepoUpdate).flush();

        UpdateOwnerRequest editRequest = new UpdateOwnerRequest(
                "Đồng Sở Hữu",
                null,
                "0999999999",
                false,
                LocalDate.of(2021, 1, 1),
                null
        );

        ConflictException updateConflict = assertThrows(
                ConflictException.class,
                () -> serviceUpdate.update(20L, editRequest)
        );
        assertEquals(HttpStatus.CONFLICT, updateConflict.getStatus());
        assertEquals("CONFLICT", updateConflict.getCode());
        assertEquals(EXPECTED_CONFLICT_MESSAGE, updateConflict.getMessage());
        verify(ownerRepoUpdate, times(1)).flush();

        // Case 2: add primary owner hits optimistic locking failure while demoting previous primary
        ApartmentRepository apartmentRepoAdd = mock(ApartmentRepository.class);
        ApartmentOwnerRepository ownerRepoAdd = mock(ApartmentOwnerRepository.class);
        ApartmentOwnerService serviceAdd = new ApartmentOwnerService(apartmentRepoAdd, ownerRepoAdd);

        ApartmentOwner currentPrimary = new ApartmentOwner();
        currentPrimary.setId(10L);
        currentPrimary.setApartment(apartment);
        currentPrimary.setFullName("Chủ Chính Cũ");
        currentPrimary.setPrimary(true);
        currentPrimary.setFromDate(LocalDate.of(2020, 1, 1));

        when(apartmentRepoAdd.findById(1L)).thenReturn(Optional.of(apartment));
        when(ownerRepoAdd.findCurrentPrimaryOwnerByApartmentId(1L)).thenReturn(Optional.of(currentPrimary));
        when(ownerRepoAdd.save(any(ApartmentOwner.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(new ObjectOptimisticLockingFailureException(ApartmentOwner.class, 10L))
                .when(ownerRepoAdd).flush();

        OwnerRequest addRequest = new OwnerRequest(
                "Chủ Chính Mới",
                null,
                null,
                true,
                LocalDate.of(2025, 1, 1)
        );

        ConflictException addConflict = assertThrows(
                ConflictException.class,
                () -> serviceAdd.add(1L, addRequest)
        );
        assertEquals(HttpStatus.CONFLICT, addConflict.getStatus());
        assertEquals("CONFLICT", addConflict.getCode());
        assertEquals(EXPECTED_CONFLICT_MESSAGE, addConflict.getMessage());
        verify(ownerRepoAdd, times(1)).flush();
    }
}
