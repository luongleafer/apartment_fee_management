package com.bluemoon.residence.service;

import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.FieldErrorItem;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.exception.RequestValidationException;
import com.bluemoon.common.security.SecurityUtils;
import com.bluemoon.residence.dto.NewHeadRequest;
import com.bluemoon.residence.dto.RelationItem;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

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
    static final String INVALID_RELATIONS_MESSAGE =
            "Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ";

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

    public void requireNotAfter(LocalDate date, LocalDate bound) {
        if (bound != null && date.isAfter(bound)) {
            throw new BusinessRuleException(
                    "INVALID_DATE_RANGE",
                    "Ngày không hợp lệ so với các biến đổi trước đó"
            );
        }
    }

    public void correctChangeDate(ResidenceChange row, LocalDate newDate) {
        if (Objects.equals(newDate, row.getChangeDate())) {
            return;
        }
        if (row.getOriginalChangeDate() == null) {
            row.setOriginalChangeDate(row.getChangeDate());
        }
        row.setChangeDate(newDate);
        row.setCorrectedAt(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        row.setCorrectedBy(SecurityUtils.currentUserId());
    }

    void updateMoveInDateLocked(Household household, LocalDate newMoveInDate) {
        LocalDate oldMoveInDate = household.getMoveInDate();
        if (Objects.equals(newMoveInDate, oldMoveInDate)) {
            return;
        }

        ResidenceChange foundingRow = residenceChangeRepository
                .findFirstByHouseholdIdOrderByIdAsc(household.getId())
                .orElse(null);
        if (foundingRow != null && foundingRow.getType() == ResidenceChangeType.TRANSFER) {
            throw new BusinessRuleException(
                    "BUSINESS_RULE_VIOLATION",
                    "Hộ lập bằng chuyển hộ, không sửa được ngày chuyển đến"
            );
        }

        requireNotBeforeLatestMoveOut(household.getApartment().getId(), newMoveInDate);

        if (foundingRow != null) {
            LocalDate earliestOtherChange = residenceChangeRepository
                    .findEarliestChangeDateInHouseholdExcluding(household.getId(), foundingRow.getId())
                    .orElse(null);
            requireNotAfter(newMoveInDate, earliestOtherChange);

            Resident foundingHead = foundingRow.getResident();
            requireNotBefore(newMoveInDate, foundingHead.getDateOfBirth());

            LocalDate latestPriorChange = residenceChangeRepository
                    .findLatestChangeDateOfResidentBefore(foundingHead.getId(), foundingRow.getId())
                    .orElse(null);
            requireNotBefore(newMoveInDate, latestPriorChange);

            List<TempResidence> tempResidences = tempResidenceRepository
                    .findByResidentIdAndFromDateGreaterThanEqual(foundingHead.getId(), oldMoveInDate);
            for (TempResidence tempResidence : tempResidences) {
                requireNotAfter(newMoveInDate, tempResidence.getFromDate());
            }
        }

        household.setMoveInDate(newMoveInDate);
        if (foundingRow != null) {
            correctChangeDate(foundingRow, newMoveInDate);
        }
        flushOrConflict();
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
        return leaveLocked(
                source,
                leaver,
                type,
                date,
                note,
                target,
                targetRelation,
                newHead,
                "newHead"
        );
    }

    List<ResidenceChange> leaveLocked(
            Household source,
            Resident leaver,
            ResidenceChangeType type,
            LocalDate date,
            String note,
            Household target,
            RelationToHead targetRelation,
            NewHeadRequest newHead,
            String newHeadField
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
            if (newHead == null) {
                throw new BusinessRuleException(
                        "NEW_HEAD_REQUIRED",
                        "Hộ còn nhân khẩu, hãy chọn chủ hộ mới"
                );
            }
            List<Resident> activeMembers = residentRepository.findByHouseholdIdAndStatus(
                    source.getId(), ResidentStatus.ACTIVE
            );
            Map<Long, Resident> activeById = indexById(activeMembers);
            if (newHead.residentId() == null
                    || Objects.equals(newHead.residentId(), leaver.getId())
                    || !activeById.containsKey(newHead.residentId())) {
                throw new BusinessRuleException("INVALID_RELATIONS", INVALID_RELATIONS_MESSAGE);
            }
            Resident successor = activeById.get(newHead.residentId());

            Set<Long> expectedResidentIds = new HashSet<>(activeById.keySet());
            expectedResidentIds.remove(leaver.getId());
            expectedResidentIds.remove(successor.getId());
            validateRelations(source, expectedResidentIds, newHead.relations());

            requireNotBeforeLatestChange(leaver.getId(), date);
            requireNotBeforeLatestChange(successor.getId(), date);

            applyDeparture(leaver, type, target, targetRelation);
            flushOrConflict();
            ResidenceChange primary = logDeparture(leaver, type, source, target, targetRelation, date, note);
            ResidenceChange headChange = succeedWithMembers(
                    source,
                    leaver,
                    successor,
                    newHead.relations(),
                    activeById,
                    date,
                    null
            );
            return List.of(primary, headChange);
        }
        if (newHead != null) {
            throw new RequestValidationException(newHeadField, FIELD_NOT_APPLICABLE_MESSAGE);
        }

        requireNotBeforeLatestChange(leaver.getId(), date);

        if (isHead) {
            endHousehold(source, date);
        }

        applyDeparture(leaver, type, target, targetRelation);
        flushOrConflict();
        ResidenceChange primary = logDeparture(leaver, type, source, target, targetRelation, date, note);
        return List.of(primary);
    }

    public void validateRelations(
            Household household,
            Set<Long> expectedResidentIds,
            List<RelationItem> relations
    ) {
        if (relations == null) {
            throw new BusinessRuleException("INVALID_RELATIONS", INVALID_RELATIONS_MESSAGE);
        }
        Set<Long> seenIds = new HashSet<>();
        for (RelationItem item : relations) {
            if (item == null
                    || item.residentId() == null
                    || item.relationToHead() == null
                    || item.relationToHead() == RelationToHead.HEAD
                    || !seenIds.add(item.residentId())) {
                throw new BusinessRuleException("INVALID_RELATIONS", INVALID_RELATIONS_MESSAGE);
            }
        }
        if (!seenIds.equals(expectedResidentIds)) {
            throw new BusinessRuleException("INVALID_RELATIONS", INVALID_RELATIONS_MESSAGE);
        }
    }

    public ResidenceChange succeed(
            Household household,
            Resident previousHead,
            Resident newHead,
            List<RelationItem> relations,
            LocalDate date,
            String note
    ) {
        return succeedWithMembers(household, previousHead, newHead, relations, null, date, note);
    }

    ResidenceChange changeHeadLocked(
            Household household,
            Resident newHead,
            List<RelationItem> relations,
            LocalDate date,
            String note
    ) {
        if (household.getMoveOutDate() != null) {
            throw new BusinessRuleException(
                    "HOUSEHOLD_ENDED",
                    "Hộ đã chuyển đi, không thể thay đổi"
            );
        }
        if (newHead.getRelationToHead() == RelationToHead.HEAD) {
            throw new BusinessRuleException("BUSINESS_RULE_VIOLATION", "Nhân khẩu đã là chủ hộ");
        }

        List<Resident> activeMembers = residentRepository.findByHouseholdIdAndStatus(
                household.getId(), ResidentStatus.ACTIVE
        );
        Map<Long, Resident> activeById = indexById(activeMembers);
        Resident previousHead = activeMembers.stream()
                .filter(member -> member.getRelationToHead() == RelationToHead.HEAD)
                .findFirst()
                .orElseThrow(() -> new ConflictException(CONCURRENT_MODIFICATION_MESSAGE));

        Set<Long> expectedResidentIds = new HashSet<>(activeById.keySet());
        expectedResidentIds.remove(newHead.getId());
        validateRelations(household, expectedResidentIds, relations);

        requireNotBeforeLatestChange(newHead.getId(), date);
        requireNotBeforeLatestChange(previousHead.getId(), date);

        RelationToHead previousHeadNewRelation = relations.stream()
                .filter(item -> Objects.equals(item.residentId(), previousHead.getId()))
                .findFirst()
                .orElseThrow(() -> new BusinessRuleException("INVALID_RELATIONS", INVALID_RELATIONS_MESSAGE))
                .relationToHead();

        previousHead.setRelationToHead(previousHeadNewRelation);
        flushOrConflict();

        return succeedWithMembers(household, previousHead, newHead, relations, activeById, date, note);
    }

    private ResidenceChange succeedWithMembers(
            Household household,
            Resident previousHead,
            Resident newHead,
            List<RelationItem> relations,
            Map<Long, Resident> loadedMembersById,
            LocalDate date,
            String note
    ) {
        newHead.setRelationToHead(RelationToHead.HEAD);
        flushOrConflict();

        if (relations != null && !relations.isEmpty()) {
            Map<Long, Resident> membersById = loadedMembersById != null
                    ? loadedMembersById
                    : indexById(residentRepository.findByHouseholdIdAndStatus(
                            household.getId(), ResidentStatus.ACTIVE));
            for (RelationItem item : relations) {
                Resident member = membersById.get(item.residentId());
                if (member == null) {
                    throw new BusinessRuleException("INVALID_RELATIONS", INVALID_RELATIONS_MESSAGE);
                }
                member.setRelationToHead(item.relationToHead());
            }
            flushOrConflict();
        }

        return log(
                ResidenceChangeType.HEAD_CHANGE,
                newHead,
                household,
                null,
                previousHead,
                null,
                date,
                note
        );
    }

    void requireNotBeforeLatestChange(Long residentId, LocalDate date) {
        LocalDate latestChange = residenceChangeRepository
                .findLatestChangeDateOfResident(residentId)
                .orElse(null);
        requireNotBefore(date, latestChange);
    }

    void requireNotBeforeLatestMoveOut(Long apartmentId, LocalDate moveInDate) {
        LocalDate latestMoveOut = householdRepository
                .findLatestMoveOutDateByApartmentId(apartmentId)
                .orElse(null);
        requireNotBefore(moveInDate, latestMoveOut);
    }

    private Map<Long, Resident> indexById(List<Resident> residents) {
        Map<Long, Resident> byId = new HashMap<>(residents.size());
        for (Resident resident : residents) {
            byId.put(resident.getId(), resident);
        }
        return byId;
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
