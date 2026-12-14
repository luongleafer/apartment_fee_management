package com.bluemoon.residence;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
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
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Deterministic integration test proving {@code @DynamicUpdate} on {@link Apartment} prevents
 * {@code PUT /api/apartments/{id}} from overwriting {@code status} when a concurrent transaction
 * updates {@code apartment.status} between entity load and flush.
 * Isolated in its own class so the repository hook does not alter the shared Spring test context.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ApartmentDynamicUpdateIntegrationTest.BeforeSaveHookConfig.class)
class ApartmentDynamicUpdateIntegrationTest {

    private static final AtomicReference<Runnable> BEFORE_APARTMENT_FLUSH_HOOK = new AtomicReference<>();

    @TestConfiguration
    static class BeforeSaveHookConfig {

        @Bean
        static BeanPostProcessor apartmentBeforeSaveAndFlushHook() {
            return new BeanPostProcessor() {
                @Override
                public Object postProcessAfterInitialization(Object bean, String beanName) {
                    if (bean instanceof ApartmentRepository) {
                        ProxyFactory factory = new ProxyFactory(bean);
                        factory.setInterfaces(ApartmentRepository.class);
                        factory.addAdvice((MethodBeforeAdvice) (method, args, target) -> {
                            if ("saveAndFlush".equals(method.getName())) {
                                Runnable hook = BEFORE_APARTMENT_FLUSH_HOOK.getAndSet(null);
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
        BEFORE_APARTMENT_FLUSH_HOOK.set(null);
        residenceTestData.clean();
        userAccountRepository.deleteAll();
        UserAccount staff = testUsers.create("staff_dynupd", Role.STAFF, AccountStatus.ACTIVE, false);
        staffToken = testUsers.tokenFor(staff);
    }

    @AfterEach
    void tearDown() {
        BEFORE_APARTMENT_FLUSH_HOOK.set(null);
        residenceTestData.clean();
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void updateApartmentDoesNotOverwriteStatusChangedConcurrentlyBetweenLoadAndFlush() throws Exception {
        Apartment apartment = new Apartment();
        apartment.setCode("1201");
        apartment.setFloor(12);
        apartment.setAreaM2(new BigDecimal("75.00"));
        apartment.setType(ApartmentType.STANDARD);
        apartment.setStatus(ApartmentStatus.VACANT);
        Long apartmentId = apartmentRepository.save(apartment).getId();

        TransactionTemplate requiresNewTx = new TransactionTemplate(transactionManager);
        requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        AtomicBoolean concurrentStatusChangeExecuted = new AtomicBoolean(false);
        BEFORE_APARTMENT_FLUSH_HOOK.set(() -> {
            requiresNewTx.executeWithoutResult(status -> jdbcTemplate.update(
                    "UPDATE apartment SET status = ? WHERE id = ?",
                    ApartmentStatus.OCCUPIED.name(),
                    apartmentId
            ));
            concurrentStatusChangeExecuted.set(true);
        });

        String updateBody = """
                {
                  "code": "1201A",
                  "floor": 13,
                  "areaM2": 82.50,
                  "type": "PENTHOUSE"
                }
                """;

        mockMvc.perform(put("/api/apartments/{id}", apartmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1201A"))
                .andExpect(jsonPath("$.floor").value(13))
                .andExpect(jsonPath("$.type").value("PENTHOUSE"));

        assertTrue(concurrentStatusChangeExecuted.get());

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT code, floor, area_m2, type, status FROM apartment WHERE id = ?",
                apartmentId
        );
        assertEquals("1201A", row.get("code"));
        assertEquals(13, ((Number) row.get("floor")).intValue());
        assertEquals(0, new BigDecimal("82.50").compareTo((BigDecimal) row.get("area_m2")));
        assertEquals("PENTHOUSE", row.get("type"));
        assertEquals("OCCUPIED", row.get("status"));
    }
}
