package com.bluemoon.residence;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.repository.ApartmentOwnerRepository;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.support.ResidenceTestData;
import com.bluemoon.support.TestUsers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.aop.MethodBeforeAdvice;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end deterministic integration test proving {@code PUT /api/apartment-owners/{id}}
 * maps Hibernate's flush-time optimistic locking failure ({@code UPDATE ... WHERE version = ?}
 * matching 0 rows) to HTTP 409 CONFLICT and preserves the concurrent transaction's commit.
 * Isolated in its own class so the repository hook does not alter the shared Spring test
 * context used by other controller tests.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ApartmentOwnerOptimisticLockingIntegrationTest.BeforeSaveHookConfig.class)
class ApartmentOwnerOptimisticLockingIntegrationTest {

    private static final AtomicReference<Runnable> BEFORE_OWNER_SAVE_HOOK = new AtomicReference<>();

    @TestConfiguration
    static class BeforeSaveHookConfig {

        @Bean
        static BeanPostProcessor apartmentOwnerBeforeSaveHook() {
            return new BeanPostProcessor() {
                @Override
                public Object postProcessAfterInitialization(Object bean, String beanName) {
                    if (bean instanceof ApartmentOwnerRepository) {
                        ProxyFactory factory = new ProxyFactory(bean);
                        factory.setInterfaces(ApartmentOwnerRepository.class);
                        factory.addAdvice((MethodBeforeAdvice) (method, args, target) -> {
                            if ("save".equals(method.getName())) {
                                Runnable hook = BEFORE_OWNER_SAVE_HOOK.getAndSet(null);
                                if (hook != null) {
                                    hook.run();
                                }
                            }
                        });
                        return factory.getProxy();
                    }
                    return bean;
                }
            };
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApartmentRepository apartmentRepository;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private ResidenceTestData residenceTestData;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String staffToken;

    @BeforeEach
    void setUp() {
        BEFORE_OWNER_SAVE_HOOK.set(null);
        residenceTestData.clean();
        userAccountRepository.deleteAll();
        UserAccount staff = testUsers.create("staff_optlock", Role.STAFF, AccountStatus.ACTIVE, false);
        staffToken = testUsers.tokenFor(staff);
    }

    @AfterEach
    void tearDown() {
        BEFORE_OWNER_SAVE_HOOK.set(null);
        residenceTestData.clean();
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void concurrentUpdateBetweenLoadAndFlushReturns409AndKeepsCommittedRow() throws Exception {
        Apartment apartment = saveApartment("1299");
        Long primaryAId = insertOwner(
                apartment.getId(), "Chủ Chính A", "0900000001", true, LocalDate.of(2020, 1, 1)
        );
        Long coOwnerBId = insertOwner(
                apartment.getId(), "Đồng Sở Hữu B", "0900000002", false, LocalDate.of(2021, 1, 1)
        );

        TransactionTemplate requiresNewTx = new TransactionTemplate(transactionManager);
        requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        AtomicBoolean concurrentUpdateExecuted = new AtomicBoolean(false);
        BEFORE_OWNER_SAVE_HOOK.set(() -> {
            requiresNewTx.executeWithoutResult(status -> {
                jdbcTemplate.update(
                        "UPDATE apartment_owner SET is_primary = FALSE, version = version + 1 WHERE id = ?",
                        primaryAId
                );
                jdbcTemplate.update(
                        "UPDATE apartment_owner SET is_primary = TRUE, phone = ?, version = version + 1 WHERE id = ?",
                        "0988888888",
                        coOwnerBId
                );
            });
            concurrentUpdateExecuted.set(true);
        });

        String staleEditBody = """
                {
                  "fullName": "Đồng Sở Hữu B",
                  "idNumber": null,
                  "phone": "0999999999",
                  "isPrimary": false,
                  "fromDate": "2021-01-01",
                  "toDate": null
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", coOwnerBId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(staleEditBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message")
                        .value("Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại"));

        assertTrue(concurrentUpdateExecuted.get());

        Map<String, Object> rowA = jdbcTemplate.queryForMap(
                "SELECT is_primary, version FROM apartment_owner WHERE id = ?",
                primaryAId
        );
        Map<String, Object> rowB = jdbcTemplate.queryForMap(
                "SELECT is_primary, phone, version FROM apartment_owner WHERE id = ?",
                coOwnerBId
        );

        assertFalse((Boolean) rowA.get("is_primary"));
        assertEquals(1L, ((Number) rowA.get("version")).longValue());
        assertTrue((Boolean) rowB.get("is_primary"));
        assertEquals("0988888888", rowB.get("phone"));
        assertEquals(1L, ((Number) rowB.get("version")).longValue());
    }

    private Apartment saveApartment(String code) {
        Apartment apartment = new Apartment();
        apartment.setCode(code);
        apartment.setFloor(12);
        apartment.setAreaM2(new BigDecimal("75.00"));
        apartment.setType(ApartmentType.STANDARD);
        apartment.setStatus(ApartmentStatus.VACANT);
        return apartmentRepository.save(apartment);
    }

    private Long insertOwner(
            Long apartmentId,
            String fullName,
            String phone,
            boolean primary,
            LocalDate fromDate
    ) {
        jdbcTemplate.update(
                """
                INSERT INTO apartment_owner (apartment_id, full_name, phone, is_primary, from_date)
                VALUES (?, ?, ?, ?, ?)
                """,
                apartmentId,
                fullName,
                phone,
                primary,
                fromDate
        );
        return jdbcTemplate.queryForObject(
                "SELECT id FROM apartment_owner WHERE apartment_id = ? AND full_name = ?",
                Long.class,
                apartmentId,
                fullName
        );
    }
}
