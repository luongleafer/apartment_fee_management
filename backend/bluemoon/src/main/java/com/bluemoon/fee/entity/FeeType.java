package com.bluemoon.fee.entity;

import com.bluemoon.fee.api.CalcMethod;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Configurable fee category managed by the building board (table {@code fee_type}).
 * Fee types are never deleted once referenced by periods; deactivate via {@code active = false}.
 */
@Entity
@Table(name = "fee_type")
@Getter
@Setter
@NoArgsConstructor
public class FeeType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(name = "unit_price", nullable = false)
    private long unitPrice;

    @Enumerated(EnumType.STRING)
    @Column(name = "calc_method", nullable = false, length = 20)
    private CalcMethod calcMethod;

    @Column(nullable = false)
    private boolean active = true;
}
