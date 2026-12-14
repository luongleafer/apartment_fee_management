package com.bluemoon.residence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Historical event log for resident lifecycle and household changes (table {@code residence_change},
 * ADR 0007, migrations {@code V20261213_1} and {@code V20261214_1}).
 */
@Entity
@Table(name = "residence_change")
@Getter
@Setter
@NoArgsConstructor
public class ResidenceChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resident_id", nullable = false)
    private Resident resident;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ResidenceChangeType type;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "household_id", nullable = false)
    private Household household;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "from_household_id")
    private Household fromHousehold;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "previous_head_id")
    private Resident previousHead;

    @Enumerated(EnumType.STRING)
    @Column(name = "relation_to_head", length = 20)
    private RelationToHead relationToHead;

    @Column(name = "change_date", nullable = false)
    private LocalDate changeDate;

    @Column(length = 255)
    private String note;

    @Column(name = "recorded_by", nullable = false)
    private Long recordedBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "original_change_date")
    private LocalDate originalChangeDate;

    @Column(name = "corrected_at")
    private LocalDateTime correctedAt;

    @Column(name = "corrected_by")
    private Long correctedBy;
}
