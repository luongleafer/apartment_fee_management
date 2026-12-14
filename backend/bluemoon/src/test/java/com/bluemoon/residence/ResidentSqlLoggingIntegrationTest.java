package com.bluemoon.residence;

import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import com.bluemoon.residence.service.ResidenceEventWriter;
import com.bluemoon.support.ResidenceTestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class ResidentSqlLoggingIntegrationTest {

    @Autowired
    private ResidenceTestData residenceTestData;

    @Autowired
    private HouseholdRepository householdRepository;

    @Autowired
    private ResidentRepository residentRepository;

    @Autowired
    private ResidenceEventWriter eventWriter;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void setUp() {
        residenceTestData.clean();
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
    }

    @Test
    void duplicateIdNumberOnInsertDoesNotLogIdNumber(CapturedOutput output) {
        String idNumber = "001099777881";
        long apartmentId = residenceTestData.apartment("LOG1");
        long householdId = residenceTestData.household(apartmentId, LocalDate.of(2026, 1, 1), null);
        residenceTestData.resident(
                householdId,
                "Nguyễn Văn A",
                LocalDate.of(1990, 1, 1),
                Gender.MALE,
                idNumber,
                RelationToHead.HEAD,
                ResidenceType.PERMANENT,
                ResidentStatus.ACTIVE
        );

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        ConflictException ex = assertThrows(ConflictException.class, () -> tx.executeWithoutResult(status -> {
            Household household = householdRepository.findById(householdId).orElseThrow();
            Resident duplicate = new Resident();
            duplicate.setHousehold(household);
            duplicate.setFullName("Trần Thị B");
            duplicate.setDateOfBirth(LocalDate.of(1992, 2, 2));
            duplicate.setGender(Gender.FEMALE);
            duplicate.setIdNumber(idNumber);
            duplicate.setRelationToHead(RelationToHead.SPOUSE);
            duplicate.setResidenceType(ResidenceType.PERMANENT);
            duplicate.setStatus(ResidentStatus.ACTIVE);
            eventWriter.saveOrConflict(residentRepository, duplicate);
        }));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        String logs = output.getAll();
        assertTrue(
                logs.toLowerCase(Locale.ROOT).contains("uk_resident_id_number"),
                "Logs should record the violated constraint name"
        );
        assertFalse(logs.contains(idNumber), "Logs must not expose resident ID number");
    }

    @Test
    void duplicateIdNumberOnUpdateFlushDoesNotLogIdNumber(CapturedOutput output) {
        String idNumber = "001099777882";
        long apartmentId = residenceTestData.apartment("LOG2");
        long householdId = residenceTestData.household(apartmentId, LocalDate.of(2026, 1, 1), null);
        residenceTestData.resident(
                householdId,
                "Nguyễn Văn A",
                LocalDate.of(1990, 1, 1),
                Gender.MALE,
                idNumber,
                RelationToHead.HEAD,
                ResidenceType.PERMANENT,
                ResidentStatus.ACTIVE
        );
        long secondResidentId = residenceTestData.resident(
                householdId,
                "Trần Thị B",
                LocalDate.of(1992, 2, 2),
                Gender.FEMALE,
                "001099777883",
                RelationToHead.SPOUSE,
                ResidenceType.PERMANENT,
                ResidentStatus.ACTIVE
        );

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        ConflictException ex = assertThrows(ConflictException.class, () -> tx.executeWithoutResult(status -> {
            Resident second = residentRepository.findById(secondResidentId).orElseThrow();
            second.setIdNumber(idNumber);
            eventWriter.flushOrConflict();
        }));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        String logs = output.getAll();
        assertTrue(
                logs.toLowerCase(Locale.ROOT).contains("uk_resident_id_number"),
                "Logs should record the violated constraint name"
        );
        assertFalse(logs.contains(idNumber), "Logs must not expose resident ID number");
    }
}
