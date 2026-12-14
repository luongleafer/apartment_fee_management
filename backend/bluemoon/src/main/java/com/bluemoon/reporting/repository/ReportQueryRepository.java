package com.bluemoon.reporting.repository;

import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.reporting.dto.ObligationFilterStatus;
import com.bluemoon.reporting.dto.ObligationReportResponse;
import com.bluemoon.reporting.dto.ObligationReportRow;
import com.bluemoon.reporting.dto.PaymentReportResponse;
import com.bluemoon.reporting.dto.PaymentReportRow;
import com.bluemoon.reporting.dto.ReportSummaryResponse;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Read-only multi-table SQL queries for {@code reporting}.
 * Per module architecture rules, {@code reporting} queries tables directly without importing entities
 * or repositories from other modules.
 */
@Repository
public class ReportQueryRepository {

    private static final String PERIOD_SUMMARY_SQL = """
            SELECT
                COUNT(*) AS total_count,
                COALESCE(SUM(CASE WHEN status = 'DRAFT' THEN 1 ELSE 0 END), 0) AS draft_count,
                COALESCE(SUM(CASE WHEN status = 'OPEN' THEN 1 ELSE 0 END), 0) AS open_count,
                COALESCE(SUM(CASE WHEN status = 'CLOSED' THEN 1 ELSE 0 END), 0) AS closed_count
            FROM collection_period
            """;

    private static final String PAYMENT_SUMMARY_SQL = """
            SELECT
                COALESCE(SUM(CASE WHEN status = 'VALID' THEN 1 ELSE 0 END), 0) AS valid_count,
                COALESCE(SUM(CASE WHEN status = 'CANCELLED' THEN 1 ELSE 0 END), 0) AS cancelled_count,
                COALESCE(SUM(CASE WHEN status = 'VALID' THEN amount ELSE 0 END), 0) AS total_amount,
                COALESCE(SUM(CASE WHEN status = 'VALID' AND obligation_id IS NOT NULL THEN amount ELSE 0 END), 0) AS mandatory_amount,
                COALESCE(SUM(CASE WHEN status = 'VALID' AND obligation_id IS NULL THEN amount ELSE 0 END), 0) AS voluntary_amount
            FROM payment
            """;

    private static final String TOTAL_APARTMENTS_SQL = "SELECT COUNT(*) FROM apartment";

    private final NamedParameterJdbcTemplate jdbc;

    public ReportQueryRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public ReportSummaryResponse.PeriodSummary queryPeriodSummary() {
        return jdbc.queryForObject(PERIOD_SUMMARY_SQL, new MapSqlParameterSource(), (rs, rowNum) ->
                new ReportSummaryResponse.PeriodSummary(
                        rs.getLong("total_count"),
                        rs.getLong("draft_count"),
                        rs.getLong("open_count"),
                        rs.getLong("closed_count")
                )
        );
    }

    public ReportSummaryResponse.PaymentSummary queryPaymentSummary() {
        return jdbc.queryForObject(PAYMENT_SUMMARY_SQL, new MapSqlParameterSource(), (rs, rowNum) ->
                new ReportSummaryResponse.PaymentSummary(
                        rs.getLong("valid_count"),
                        rs.getLong("cancelled_count"),
                        rs.getLong("total_amount"),
                        rs.getLong("mandatory_amount"),
                        rs.getLong("voluntary_amount")
                )
        );
    }

    public long countAllApartments() {
        Long count = jdbc.queryForObject(TOTAL_APARTMENTS_SQL, new MapSqlParameterSource(), Long.class);
        return count != null ? count : 0L;
    }

    public ObligationReportResponse queryObligationStats(
            Long periodId,
            Long feeTypeId,
            Long apartmentId,
            ObligationFilterStatus status,
            boolean unpaidOnly,
            boolean overdue,
            LocalDate today
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource("today", today);
        String whereClause = buildObligationWhere(
                periodId, feeTypeId, apartmentId, status, unpaidOnly, overdue, params
        );

        String sql = """
                SELECT
                    COUNT(*) AS total_count,
                    COALESCE(SUM(CASE WHEN fo.amount_paid = fo.amount_due THEN 1 ELSE 0 END), 0) AS paid_count,
                    COALESCE(SUM(CASE WHEN fo.amount_paid > 0 AND fo.amount_paid < fo.amount_due THEN 1 ELSE 0 END), 0) AS partial_count,
                    COALESCE(SUM(CASE WHEN fo.amount_paid = 0 THEN 1 ELSE 0 END), 0) AS unpaid_count,
                    COALESCE(SUM(CASE
                        WHEN fo.amount_paid < fo.amount_due AND cp.payment_due_date < :today AND cp.status <> 'DRAFT'
                        THEN 1 ELSE 0 END), 0) AS overdue_count,
                    COALESCE(SUM(fo.amount_due), 0) AS total_amount_due,
                    COALESCE(SUM(fo.amount_paid), 0) AS total_amount_paid,
                    COALESCE(SUM(fo.amount_due - fo.amount_paid), 0) AS total_amount_remaining,
                    COALESCE(SUM(CASE
                        WHEN fo.amount_paid < fo.amount_due AND cp.payment_due_date < :today AND cp.status <> 'DRAFT'
                        THEN (fo.amount_due - fo.amount_paid) ELSE 0 END), 0) AS overdue_amount_remaining
                FROM fee_obligation fo
                JOIN collection_period cp ON cp.id = fo.period_id
                """ + whereClause;

        return jdbc.queryForObject(sql, params, (rs, rowNum) ->
                new ObligationReportResponse(
                        rs.getLong("total_count"),
                        rs.getLong("paid_count"),
                        rs.getLong("partial_count"),
                        rs.getLong("unpaid_count"),
                        rs.getLong("overdue_count"),
                        rs.getLong("total_amount_due"),
                        rs.getLong("total_amount_paid"),
                        rs.getLong("total_amount_remaining"),
                        rs.getLong("overdue_amount_remaining")
                )
        );
    }

    public List<ObligationReportRow> queryObligationRows(
            Long periodId,
            Long feeTypeId,
            Long apartmentId,
            ObligationFilterStatus status,
            boolean unpaidOnly,
            boolean overdue,
            LocalDate today
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource("today", today);
        String whereClause = buildObligationWhere(
                periodId, feeTypeId, apartmentId, status, unpaidOnly, overdue, params
        );

        String sql = """
                SELECT
                    fo.id,
                    cp.name AS period_name,
                    ft.name AS fee_type_name,
                    a.code AS apartment_code,
                    fo.unit_price,
                    fo.quantity,
                    fo.amount_due,
                    fo.amount_paid,
                    cp.payment_due_date,
                    cp.status AS period_status
                FROM fee_obligation fo
                JOIN collection_period cp ON cp.id = fo.period_id
                JOIN fee_type ft ON ft.id = fo.fee_type_id
                JOIN apartment a ON a.id = fo.apartment_id
                """ + whereClause + """
                ORDER BY fo.period_id ASC, a.code ASC, fo.fee_type_id ASC, fo.id ASC
                """;

        return jdbc.query(sql, params, (rs, rowNum) ->
                new ObligationReportRow(
                        rs.getLong("id"),
                        rs.getString("period_name"),
                        rs.getString("fee_type_name"),
                        rs.getString("apartment_code"),
                        rs.getLong("unit_price"),
                        rs.getBigDecimal("quantity"),
                        rs.getLong("amount_due"),
                        rs.getLong("amount_paid"),
                        rs.getObject("payment_due_date", LocalDate.class),
                        rs.getString("period_status")
                )
        );
    }

    public PaymentReportResponse queryPaymentStats(
            Long periodId,
            PeriodType periodType,
            Long feeTypeId,
            CalcMethod feeTypeCalcMethod,
            LocalDateTime paidFrom,
            LocalDateTime paidTo,
            Long apartmentId,
            long totalApartments
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whereClause = buildValidPaymentWhere(
                periodId, periodType, feeTypeId, feeTypeCalcMethod, paidFrom, paidTo, apartmentId, params
        );

        String sql = """
                SELECT
                    COUNT(*) AS payment_count,
                    COUNT(DISTINCT p.apartment_id) AS paid_apartment_count,
                    COALESCE(SUM(p.amount), 0) AS total_amount
                FROM payment p
                JOIN collection_period cp ON cp.id = p.period_id
                JOIN fee_type ft ON ft.id = p.fee_type_id
                """ + whereClause;

        return jdbc.queryForObject(sql, params, (rs, rowNum) ->
                new PaymentReportResponse(
                        rs.getLong("payment_count"),
                        rs.getLong("paid_apartment_count"),
                        totalApartments,
                        rs.getLong("total_amount")
                )
        );
    }

    public List<PaymentReportRow> queryValidPaymentRows(
            Long periodId,
            PeriodType periodType,
            Long feeTypeId,
            CalcMethod feeTypeCalcMethod,
            LocalDateTime paidFrom,
            LocalDateTime paidTo,
            Long apartmentId
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whereClause = buildValidPaymentWhere(
                periodId, periodType, feeTypeId, feeTypeCalcMethod, paidFrom, paidTo, apartmentId, params
        );

        String sql = """
                SELECT
                    p.id,
                    p.apartment_id,
                    a.code AS apartment_code,
                    cp.name AS period_name,
                    ft.name AS fee_type_name,
                    p.amount,
                    p.method,
                    p.payer_name,
                    p.paid_at,
                    ua.full_name AS collector_name,
                    p.note
                FROM payment p
                JOIN apartment a ON a.id = p.apartment_id
                JOIN collection_period cp ON cp.id = p.period_id
                JOIN fee_type ft ON ft.id = p.fee_type_id
                LEFT JOIN user_account ua ON ua.id = p.collected_by
                """ + whereClause + """
                ORDER BY a.code ASC, p.paid_at ASC, p.id ASC
                """;

        return jdbc.query(sql, params, (rs, rowNum) ->
                new PaymentReportRow(
                        rs.getLong("id"),
                        rs.getLong("apartment_id"),
                        rs.getString("apartment_code"),
                        rs.getString("period_name"),
                        rs.getString("fee_type_name"),
                        rs.getLong("amount"),
                        rs.getString("method"),
                        rs.getString("payer_name"),
                        rs.getObject("paid_at", LocalDateTime.class),
                        rs.getString("collector_name"),
                        rs.getString("note")
                )
        );
    }

    private static String buildObligationWhere(
            Long periodId,
            Long feeTypeId,
            Long apartmentId,
            ObligationFilterStatus status,
            boolean unpaidOnly,
            boolean overdue,
            MapSqlParameterSource params
    ) {
        List<String> conditions = new ArrayList<>();
        if (periodId != null) {
            conditions.add("fo.period_id = :periodId");
            params.addValue("periodId", periodId);
        }
        if (feeTypeId != null) {
            conditions.add("fo.fee_type_id = :feeTypeId");
            params.addValue("feeTypeId", feeTypeId);
        }
        if (apartmentId != null) {
            conditions.add("fo.apartment_id = :apartmentId");
            params.addValue("apartmentId", apartmentId);
        }
        if (status != null) {
            switch (status) {
                case UNPAID -> conditions.add("fo.amount_paid = 0");
                case PARTIAL -> conditions.add("fo.amount_paid > 0 AND fo.amount_paid < fo.amount_due");
                case PAID -> conditions.add("fo.amount_paid = fo.amount_due");
            }
        }
        if (unpaidOnly) {
            conditions.add("fo.amount_paid < fo.amount_due");
        }
        if (overdue) {
            conditions.add("fo.amount_paid < fo.amount_due AND cp.payment_due_date < :today AND cp.status <> 'DRAFT'");
        }
        if (conditions.isEmpty()) {
            return "";
        }
        return "WHERE " + String.join(" AND ", conditions) + "\n";
    }

    private static String buildValidPaymentWhere(
            Long periodId,
            PeriodType periodType,
            Long feeTypeId,
            CalcMethod feeTypeCalcMethod,
            LocalDateTime paidFrom,
            LocalDateTime paidTo,
            Long apartmentId,
            MapSqlParameterSource params
    ) {
        List<String> conditions = new ArrayList<>();
        conditions.add("p.status = 'VALID'");
        if (periodId != null) {
            conditions.add("p.period_id = :periodId");
            params.addValue("periodId", periodId);
        }
        if (periodType != null) {
            conditions.add("cp.type = :periodType");
            params.addValue("periodType", periodType.name());
        }
        if (feeTypeId != null) {
            conditions.add("p.fee_type_id = :feeTypeId");
            params.addValue("feeTypeId", feeTypeId);
        }
        if (feeTypeCalcMethod != null) {
            conditions.add("ft.calc_method = :feeTypeCalcMethod");
            params.addValue("feeTypeCalcMethod", feeTypeCalcMethod.name());
        }
        if (paidFrom != null) {
            conditions.add("p.paid_at >= :paidFrom");
            params.addValue("paidFrom", paidFrom);
        }
        if (paidTo != null) {
            conditions.add("p.paid_at <= :paidTo");
            params.addValue("paidTo", paidTo);
        }
        if (apartmentId != null) {
            conditions.add("p.apartment_id = :apartmentId");
            params.addValue("apartmentId", apartmentId);
        }
        return "WHERE " + String.join(" AND ", conditions) + "\n";
    }
}
