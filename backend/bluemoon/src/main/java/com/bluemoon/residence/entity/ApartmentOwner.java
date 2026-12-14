package com.bluemoon.residence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * One ownership period of a person for an apartment (table {@code apartment_owner}, ADR 0008).
 * Does not map the generated column {@code primary_owner_apartment_id} or declare {@code @ToString}
 * so personal data (id number, phone) cannot leak into logs.
 */
@Entity
@Table(name = "apartment_owner")
@Getter
@Setter
@NoArgsConstructor
public class ApartmentOwner {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "apartment_id", nullable = false)
    private Apartment apartment;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "id_number", length = 12)
    private String idNumber;

    @Column(length = 15)
    private String phone;

    @Column(name = "resident_id")
    private Long residentId;

    @Column(name = "is_primary", nullable = false)
    private boolean primary;

    @Column(name = "from_date", nullable = false)
    private LocalDate fromDate;

    @Column(name = "to_date")
    private LocalDate toDate;

    @Version
    @Column(name = "version", nullable = false)
    @Setter(AccessLevel.NONE)
    private Long version;
}
