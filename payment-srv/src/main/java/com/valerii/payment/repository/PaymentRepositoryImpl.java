package com.valerii.payment.repository;

import com.valerii.payment.model.domain.Payment;
import com.valerii.payment.model.entity.PaymentEntity;
import com.valerii.payment.model.entity.PaymentStatusHistoryEntity;
import com.valerii.payment.model.filter.PaymentFilterDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Repository
@RequiredArgsConstructor
public class PaymentRepositoryImpl implements PaymentRepository {

    private static final String PAYMENTS_FROM = "FROM payments";

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private static final RowMapper<PaymentEntity> PAYMENT_ROW_MAPPER = (rs, rowNum) -> {
        return PaymentEntity.builder()
                .id(rs.getLong("id"))
                .orderId(rs.getLong("order_id"))
                .amount(rs.getBigDecimal("amount"))
                .currency(rs.getString("currency"))
                .status(rs.getString("status"))
                .createdAt(rs.getObject("created_at", OffsetDateTime.class))
                .updatedAt(rs.getObject("updated_at", OffsetDateTime.class))
                .build();
    };

    private static final RowMapper<PaymentStatusHistoryEntity> PAYMENT_STATUS_HISTORY_ROW_MAPPER = (rs, rowNum) -> {
        return PaymentStatusHistoryEntity.builder()
                .oldStatus(rs.getString("old_status"))
                .newStatus(rs.getString("new_status"))
                .changedAt(rs.getObject("changed_at", OffsetDateTime.class))
                .build();
    };

    @Override
    public PaymentEntity save(Payment payment) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("orderId", payment.getOrderId())
                .addValue("amount", payment.getAmount())
                .addValue("currency", payment.getCurrency())
                .addValue("status", payment.getStatus().name());
        String sql = """
                INSERT INTO payments(order_id, amount, currency, status)
                VALUES(:orderId, :amount, :currency, :status)
                RETURNING id, order_id, amount, currency, status, created_at, updated_at
                """;
        return jdbcTemplate.queryForObject(sql, params, PAYMENT_ROW_MAPPER);
    }

    @Override
    public Optional<PaymentEntity> findById(Long id) {
        MapSqlParameterSource params = new MapSqlParameterSource("id", id);
        String sql = """
                SELECT id, order_id, amount, currency, status, created_at, updated_at
                FROM payments
                WHERE id = :id
                """;
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(sql, params, PAYMENT_ROW_MAPPER));
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    @Override
    public List<PaymentEntity> findAll(PaymentFilterDto filter, Integer size, Long offset) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("size", size)
                .addValue("offset", offset);
        String sql = "SELECT id, "
                + "order_id, "
                + "amount, "
                + "currency, "
                + "status, "
                + "created_at, "
                + "updated_at "
                + PAYMENTS_FROM + buildWhereClause(filter, params)
                + " ORDER BY created_at DESC, id DESC "
                + "LIMIT :size OFFSET :offset";

        return jdbcTemplate.query(sql, params, PAYMENT_ROW_MAPPER);
    }

    @Override
    public Optional<String> findStatusById(Long id) {
        MapSqlParameterSource params = new MapSqlParameterSource("id", id);
        String sql = """
                SELECT status
                FROM payments
                WHERE id = :id FOR UPDATE
                """;
        try  {
            return Optional.ofNullable(jdbcTemplate.queryForObject(sql, params, String.class));
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    @Override
    public void updateStatusById(Long id, String status) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("status", status)
                .addValue("id", id);
        String sql = """
                UPDATE payments
                SET status = :status,
                updated_at = clock_timestamp()
                WHERE id = :id
                """;
        jdbcTemplate.update(sql, params);
    }

    @Override
    public void saveStatusHistory(Long id, String oldStatus, String newStatus) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("paymentId", id)
                .addValue("oldStatus", oldStatus)
                .addValue("newStatus", newStatus);
        String sql = """
                INSERT INTO payment_status_history(payment_id, old_status, new_status)
                VALUES(:paymentId, :oldStatus, :newStatus)
                """;
        jdbcTemplate.update(sql, params);
    }

    @Override
    public boolean existsById(Long id) {
        MapSqlParameterSource params = new MapSqlParameterSource("id", id);
        String sql = """
                SELECT EXISTS (
                                SELECT 1
                                FROM payments
                                WHERE id = :id
                            )
                """;
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(sql, params, Boolean.class));
    }

    @Override
    public List<PaymentStatusHistoryEntity> findStatusHistoryById(Long id) {
        MapSqlParameterSource params = new MapSqlParameterSource("id", id);
        String sql = """
                SELECT old_status, new_status, changed_at
                FROM payment_status_history
                WHERE payment_id = :id
                ORDER BY changed_at DESC, id DESC
                """;
        return jdbcTemplate.query(sql, params, PAYMENT_STATUS_HISTORY_ROW_MAPPER);
    }

    @Override
    public Long findPaymentTotalElements(PaymentFilterDto filter) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String sql = "SELECT count(*) " + PAYMENTS_FROM + buildWhereClause(filter, params);

        return jdbcTemplate.queryForObject(sql, params, Long.class);
    }

    private String buildWhereClause(PaymentFilterDto filter, MapSqlParameterSource params) {
        List<String> conditions = new ArrayList<>();
        if (filter.getOrderId() != null) {
            conditions.add("order_id = :orderId");
            params.addValue("orderId", filter.getOrderId());
        }

        if (filter.getStatus() != null) {
            conditions.add("status = :status");
            params.addValue("status", filter.getStatus());
        }

        return conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);
    }
}
