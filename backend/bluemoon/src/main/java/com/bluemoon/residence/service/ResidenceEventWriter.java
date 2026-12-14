package com.bluemoon.residence.service;

import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.FieldErrorItem;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.exception.RequestValidationException;
import com.bluemoon.common.security.SecurityUtils;
import com.bluemoon.residence.dto.NewHeadRequest;
import com.bluemoon.residence.dto.TemporaryResidenceInput;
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
import com.bluemoon.residence.entity.TempResidence;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidenceChangeRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import com.bluemoon.residence.repository.TempResidenceRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared internal write helper for residence state transitions, change logging, and temporary residence rows.
 * All methods are intended to run inside the caller service's transaction.
 */
@Component
public class ResidenceEventWriter {

    static final String CONCURRENT_MODIFICATION_MESSAGE =
            "Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại";
    static final String FIELD_NOT_APPLICABLE_MESSAGE =
            "Trường này không dùng cho trường hợp này";

    private final HouseholdRepository householdRepository;
    private final ResidentRepository residentRepository;
    private final ResidenceChangeRepository residenceChangeRepository;
    private final TempResidenceRepository tempResidenceRepository;
    private final Clock clock;

    public ResidenceEventWriter(
            HouseholdRepository householdRepository,
            ResidentRepository residentRepository,
            ResidenceChangeRepository residenceChangeRepository,
            TempResidenceRepository tempResidenceRepository,
            Clock clock
    ) {
        this.householdRepository = householdRepository;
        this.residentRepository = residentRepository;
        this.residenceChangeRepository = residenceChangeRepository;
        this.tempResidenceRepository = tempResidenceRepository;
        this.clock = clock;
    }

    /**
     * Personal fields required to create a new {@link Resident} row.
     */
    public record PersonFields(
            String fullName,
            LocalDate dateOfBirth,
            Gender gender,
            String idNumber
    ) {
    }

    public ResidenceChange log(
            ResidenceChangeType type,
            Resident resident,
            Household household,
            Household fromHousehold,
            Resident previousHead,
            RelationToHead relation,
            LocalDate changeDate,
            String note
    ) {
        ResidenceChange change = new ResidenceChange();
        change.setResident(resident);
        change.setType(type);
        change.setHousehold(household);
        change.setFromHousehold(fromHousehold);
        change.setPreviousHead(previousHead);
        change.setRelationToHead(relation);
        change.setChangeDate(changeDate);
        change.setNote(note);
        change.setRecordedBy(SecurityUtils.currentUserId());
        change.setCreatedAt(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        return residenceChangeRepository.save(change);
    }

    public void addTemporaryResidence(
            Resident resident,
            TemporaryResidenceInput input,
            LocalDate defaultFromDate
    ) {
        validateTemporaryResidenceDates(input, defaultFromDate);
        LocalDate fromDate = input.fromDate() != null ? input.fromDate() : defaultFromDate;
        TempResidence tempResidence = new TempResidence();
        tempResidence.setResident(resident);
        tempResidence.setFromDate(fromDate);
        tempResidence.setToDate(input.toDate());
        tempResidence.setReason(input.reason());
        tempResidenceRepository.save(tempResidence);
    }

    public void checkTemporaryResidenceInput(
            ResidenceType type,
            TemporaryResidenceInput input,
            String fieldPath
    ) {
        List<FieldErrorItem> errors = new ArrayList<>();
        validateTemporaryResidenceInput(type, input, fieldPath, errors);
        if (!errors.isEmpty()) {
            throw new RequestValidationException(errors);
        }
    }

    void validateTemporaryResidenceInput(
            ResidenceType type,
            TemporaryResidenceInput input,
            String fieldPath,
            List<FieldErrorItem> errors
    ) {
        if (type == ResidenceType.TEMPORARY && input == null) {
            errors.add(new FieldErrorItem(fieldPath, "Không được để trống"));
        } else if (type == ResidenceType.PERMANENT && input != null) {
            errors.add(new FieldErrorItem(fieldPath, FIELD_NOT_APPLICABLE_MESSAGE));
        }
    }

    void validateTemporaryResidenceDates(TemporaryResidenceInput input, LocalDate defaultFromDate) {
        LocalDate fromDate = input.fromDate() != null ? input.fromDate() : defaultFromDate;
        if (fromDate.isBefore(defaultFromDate) || input.toDate().isBefore(fromDate)) {
            throw new BusinessRuleException("INVALID_DATE_RANGE", "Thời hạn tạm trú không hợp lệ");
        }
    }

    public void requireNotBefore(LocalDate date, LocalDate bound) {
        if (bound != null && date.isBefore(bound)) {
            throw new BusinessRuleException(
                    "INVALID_DATE_RANGE",
                    "Ngày không hợp lệ so với các biến đổi trước đó"
            );
        }
    }

    public void requireNotFuture(LocalDate date, String field) {
        if (isFuture(date)) {
            throw new RequestValidationException(field, "Ngày không được ở tương lai");
        }
    }

    boolean isFuture(LocalDate date) {
        return date != null && date.isAfter(LocalDate.now(clock));
    }

    public Household requireActiveHousehold(Long householdId) {
        Household household = householdRepository.findWithLockById(householdId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hộ"));
        if (household.getMoveOutDate() != null) {
            throw new BusinessRuleException(
                    "HOUSEHOLD_ENDED",
                    "Hộ đã chuyển đi, không thể thay đổi"
            );
        }
        return household;
    }

    public void occupy(Apartment apartment) {
        apartment.setStatus(ApartmentStatus.OCCUPIED);
    }

    public void vacate(Apartment apartment) {
        apartment.setStatus(ApartmentStatus.VACANT);
    }

    public <T> T saveOrConflict(JpaRepository<T, Long> repository, T entity) {
        try {
            return repository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException(CONCURRENT_MODIFICATION_MESSAGE);
        }
    }

    public void flushOrConflict() {
        try {
            residentRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException(CONCURRENT_MODIFICATION_MESSAGE);
        }
    }

    void requireUniqueIdNumber(String idNumber) {
        if (idNumber != null && residentRepository.existsByIdNumber(idNumber)) {
            throw new ConflictException("CCCD đã tồn tại");
        }
    }

    public Resident newResident(
            Household household,
            PersonFields person,
            RelationToHead relationToHead,
            ResidenceType residenceType
    ) {
        requireUniqueIdNumber(person.idNumber());
        Resident resident = new Resident();
        resident.setHousehold(household);
        resident.setFullName(person.fullName());
        resident.setDateOfBirth(person.dateOfBirth());
        resident.setGender(person.gender());
        resident.setIdNumber(person.idNumber());
        resident.setRelationToHead(relationToHead);
        resident.setResidenceType(residenceType);
        resident.setStatus(ResidentStatus.ACTIVE);
        return saveOrConflict(residentRepository, resident);
    }

    public void endHousehold(Household household, LocalDate date) {
        requireNotBefore(date, household.getMoveInDate());
        LocalDate latestHouseholdChange = residenceChangeRepository
                .findLatestChangeDateTouchingHousehold(household.getId())
                .orElse(null);
        requireNotBefore(date, latestHouseholdChange);
        household.setMoveOutDate(date);
        vacate(household.getApartment());
    }

    public List<ResidenceChange> leave(
            Resident leaver,
            ResidenceChangeType type,
            LocalDate date,
            String note,
            Household target,
            RelationToHead targetRelation,
            NewHeadRequest newHead
    ) {
        Household source = requireActiveHousehold(leaver.getHousehold().getId());
        return leaveLocked(source, leaver, type, date, note, target, targetRelation, newHead);
    }

    List<ResidenceChange> leaveLocked(
            Household source,
            Resident leaver,
            ResidenceChangeType type,
            LocalDate date,
            String note,
            Household target,
            RelationToHead targetRelation,
            NewHeadRequest newHead
    ) {
        if (type != ResidenceChangeType.DEATH
                && type != ResidenceChangeType.MOVE_OUT
                && type != ResidenceChangeType.TRANSFER) {
            throw new IllegalArgumentException("Unsupported departure type: " + type);
        }
        if (source.getMoveOutDate() != null) {
            throw new BusinessRuleException(
                    "HOUSEHOLD_ENDED",
                    "Hộ đã chuyển đi, không thể thay đổi"
            );
        }

        boolean isHead = leaver.getRelationToHead() == RelationToHead.HEAD;
        long activeCount = residentRepository.countByHouseholdIdAndStatus(source.getId(), ResidentStatus.ACTIVE);

        if (isHead && activeCount > 1) {
            throw new UnsupportedOperationException("Head succession on departure is not implemented yet");
        }
        if (newHead != null) {
            throw new RequestValidationException("newHead", FIELD_NOT_APPLICABLE_MESSAGE);
        }

        LocalDate latestResidentChange = residenceChangeRepository
                .findLatestChangeDateOfResident(leaver.getId())
                .orElse(null);
        requireNotBefore(date, latestResidentChange);

        if (isHead) {
            endHousehold(source, date);
        }

        applyDeparture(leaver, type, target, targetRelation);
        flushOrConflict();
        ResidenceChange primary = logDeparture(leaver, type, source, target, targetRelation, date, note);
        return List.of(primary);
    }

    private void applyDeparture(
            Resident leaver,
            ResidenceChangeType type,
            Household target,
            RelationToHead targetRelation
    ) {
        switch (type) {
            case DEATH -> leaver.setStatus(ResidentStatus.DECEASED);
            case MOVE_OUT -> leaver.setStatus(ResidentStatus.MOVED_OUT);
            case TRANSFER -> {
                leaver.setHousehold(target);
                leaver.setRelationToHead(targetRelation);
            }
            default -> throw new IllegalArgumentException("Unsupported departure type: " + type);
        }
    }

    private ResidenceChange logDeparture(
            Resident leaver,
            ResidenceChangeType type,
            Household source,
            Household target,
            RelationToHead targetRelation,
            LocalDate date,
            String note
    ) {
        if (type == ResidenceChangeType.TRANSFER) {
            return log(type, leaver, target, source, null, targetRelation, date, note);
        }
        return log(type, leaver, source, null, null, null, date, note);
    }
}
