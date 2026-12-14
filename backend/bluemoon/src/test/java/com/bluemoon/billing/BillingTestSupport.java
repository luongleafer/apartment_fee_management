package com.bluemoon.billing;

import com.bluemoon.billing.repository.FeeObligationRepository;
import com.bluemoon.billing.repository.PaymentRepository;
import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.fee.entity.CollectionPeriod;
import com.bluemoon.fee.entity.FeeType;
import com.bluemoon.fee.entity.PeriodFee;
import com.bluemoon.fee.repository.CollectionPeriodRepository;
import com.bluemoon.fee.repository.FeeTypeRepository;
import com.bluemoon.fee.repository.PeriodFeeRepository;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.support.ResidenceTestData;
import com.bluemoon.support.TestUsers;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

@Component
@Profile("test")
class BillingTestSupport {

    private final PaymentRepository paymentRepository;
    private final FeeObligationRepository feeObligationRepository;
    private final PeriodFeeRepository periodFeeRepository;
    private final CollectionPeriodRepository collectionPeriodRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final ApartmentRepository apartmentRepository;
    private final HouseholdRepository householdRepository;
    private final ResidenceTestData residenceTestData;
    private final TestUsers testUsers;

    BillingTestSupport(
            PaymentRepository paymentRepository,
            FeeObligationRepository feeObligationRepository,
            PeriodFeeRepository periodFeeRepository,
            CollectionPeriodRepository collectionPeriodRepository,
            FeeTypeRepository feeTypeRepository,
            ApartmentRepository apartmentRepository,
            HouseholdRepository householdRepository,
            ResidenceTestData residenceTestData,
            TestUsers testUsers
    ) {
        this.paymentRepository = paymentRepository;
        this.feeObligationRepository = feeObligationRepository;
        this.periodFeeRepository = periodFeeRepository;
        this.collectionPeriodRepository = collectionPeriodRepository;
        this.feeTypeRepository = feeTypeRepository;
        this.apartmentRepository = apartmentRepository;
        this.householdRepository = householdRepository;
        this.residenceTestData = residenceTestData;
        this.testUsers = testUsers;
    }

    void cleanAll() {
        paymentRepository.deleteAll();
        feeObligationRepository.deleteAll();
        periodFeeRepository.deleteAll();
        collectionPeriodRepository.deleteAll();
        feeTypeRepository.deleteAll();
        residenceTestData.clean();
        testUsers.deleteAll();
    }

    Apartment createApartment(String code, int floor, String areaM2, ApartmentStatus status) {
        Apartment apartment = new Apartment();
        apartment.setCode(code);
        apartment.setFloor(floor);
        apartment.setAreaM2(new BigDecimal(areaM2));
        apartment.setType(ApartmentType.STANDARD);
        apartment.setStatus(status);
        return apartmentRepository.save(apartment);
    }

    Household createHousehold(Apartment apartment, LocalDate moveInDate, LocalDate moveOutDate) {
        Household household = new Household();
        household.setApartment(apartment);
        household.setMoveInDate(moveInDate);
        household.setMoveOutDate(moveOutDate);
        return householdRepository.save(household);
    }

    FeeType createFeeType(String name, long unitPrice, CalcMethod calcMethod, boolean active) {
        FeeType feeType = new FeeType();
        feeType.setName(name);
        feeType.setUnitPrice(unitPrice);
        feeType.setCalcMethod(calcMethod);
        feeType.setActive(active);
        return feeTypeRepository.save(feeType);
    }

    CollectionPeriod createPeriod(
            String name,
            PeriodType type,
            LocalDate startDate,
            LocalDate endDate,
            LocalDate paymentDueDate,
            PeriodStatus status
    ) {
        CollectionPeriod period = new CollectionPeriod();
        period.setName(name);
        period.setType(type);
        period.setStartDate(startDate);
        period.setEndDate(endDate);
        period.setPaymentDueDate(paymentDueDate);
        period.setStatus(status);
        return collectionPeriodRepository.save(period);
    }

    PeriodFee attachFee(CollectionPeriod period, FeeType feeType, long overrideUnitPrice) {
        return periodFeeRepository.save(new PeriodFee(period, feeType, overrideUnitPrice));
    }
}
