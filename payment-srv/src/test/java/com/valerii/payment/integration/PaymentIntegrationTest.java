package com.valerii.payment.integration;

import com.valerii.payment.config.TestcontainersConfiguration;
import com.valerii.payment.model.domain.Payment;
import com.valerii.payment.model.entity.PaymentEntity;
import com.valerii.payment.model.entity.PaymentStatusHistoryEntity;
import com.valerii.payment.model.enums.PaymentStatus;
import com.valerii.payment.model.request.CreatePaymentRequestDto;
import com.valerii.payment.model.request.UpdateStatusRequestDto;
import com.valerii.payment.repository.PaymentRepository;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static com.valerii.payment.model.PaymentTestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public class PaymentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PaymentRepository paymentRepository;

    @AfterEach
    void cleanUp() {
        jdbcTemplate.execute("TRUNCATE TABLE payment_status_history, payments RESTART IDENTITY;");
    }

    @Test
    void save_shouldReturnPaymentResponse_whenRequestIsValid() throws Exception {
        Long orderId = 100L;
        BigDecimal amount = new BigDecimal("250.00");
        CreatePaymentRequestDto request = aCreatePaymentRequest()
                .orderId(orderId)
                .amount(amount)
                .build();

        String sqlCount = "SELECT count(*) FROM payments WHERE order_id = ?";
        Long before = jdbcTemplate.queryForObject(sqlCount, Long.class, orderId);
        assertThat(before).isZero();

        MvcResult result = mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))

                .andExpect(jsonPath("$.orderId").value(orderId))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.status").value(PaymentStatus.PENDING.name()))
                .andExpect(jsonPath("$.amount", comparesEqualTo(250.0)))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        long idFromResponse = objectMapper.readTree(body).get("id").asLong();
        String location = result.getResponse().getHeader("Location");

        assertThat(location).endsWith("/api/v1/payments/" + idFromResponse);

        PaymentEntity paymentEntity = paymentRepository.findById(idFromResponse)
                .orElseThrow();

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT id, order_id, amount, currency, status, created_at, updated_at FROM payments");
        assertThat(row)
                .containsEntry("id", paymentEntity.getId())
                .containsEntry("status", PaymentStatus.PENDING.name())
                .containsEntry("order_id", orderId)
                .containsEntry("currency", "USD");
        assertThat((BigDecimal) row.get("amount")).isEqualByComparingTo(amount);
        assertThat(row.get("created_at")).isNotNull();
        assertThat(row.get("updated_at")).isNotNull();
    }

    @Test
    void findById_shouldReturnPaymentResponse_IdIsValid() throws Exception {
        Payment paymentDomain = aPaymentDomain()
                .orderId(100L)
                .amount(new BigDecimal("300.00"))
                .build();
        PaymentEntity save = paymentRepository.save(paymentDomain);
        Long id = save.getId();

        String sqlCount = "SELECT count(*) FROM payments WHERE id = ?";
        Long before = jdbcTemplate.queryForObject(sqlCount, Long.class, id);
        assertThat(before).isOne();

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments/{id}", id))
                .andExpect(status().isOk())

                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.orderId").value(100L))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.status").value(PaymentStatus.PENDING.name()))
                .andExpect(jsonPath("$.amount", comparesEqualTo(300.0)))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists())
                .andReturn();
    }

    @Test
    @Sql("/sql/payments/payments-50.sql")
    void findAll_shouldReturnPaymentListResponse_whenFilterByOrderIdAndStatusFailed() throws Exception {
        int page = 0;
        int size = 20;
        Long orderId = 30L;
        String status = "FAILED";
        String sqlCount = "SELECT count(*) FROM payments WHERE order_id = ? AND status = ?";
        Long totalPayments = jdbcTemplate.queryForObject(sqlCount, Long.class, orderId, status);
        assertThat(totalPayments).isEqualTo(2);

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", String.valueOf(orderId))
                        .param("status", status)
                        .param("page", String.valueOf(page))
                        .param("size", String.valueOf(size)))
                .andExpect(status().isOk())

                .andExpect(jsonPath("$.content[0].id").value(48))
                .andExpect(jsonPath("$.content[0].orderId").value(orderId))
                .andExpect(jsonPath("$.content[0].currency").value("USD"))
                .andExpect(jsonPath("$.content[0].status").value(PaymentStatus.FAILED.name()))
                .andExpect(jsonPath("$.content[0].amount", comparesEqualTo(376.10)))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-01-02T08:40:00Z"))
                .andExpect(jsonPath("$.content[0].updatedAt").value("2026-01-02T08:40:05Z"))

                .andExpect(jsonPath("$.content[1].id").value(47))
                .andExpect(jsonPath("$.content[1].orderId").value(orderId))
                .andExpect(jsonPath("$.content[1].currency").value("USD"))
                .andExpect(jsonPath("$.content[1].status").value(PaymentStatus.FAILED.name()))
                .andExpect(jsonPath("$.content[1].amount", comparesEqualTo(376.10)))
                .andExpect(jsonPath("$.content[1].createdAt").value("2026-01-02T08:30:00Z"))
                .andExpect(jsonPath("$.content[1].updatedAt").value("2026-01-02T08:30:05Z"))

                .andExpect(jsonPath("$.page").value(page))
                .andExpect(jsonPath("$.size").value(size))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(false));
    }

    @Test
    @Sql("/sql/payments/payments-50.sql")
    void findAll_shouldReturnPaymentListResponse_whenFilterByOrderIdAndStatusPending() throws Exception {
        int page = 0;
        int size = 20;
        Long orderId = 4L;
        String status = "PENDING";
        String sqlCount = "SELECT count(*) FROM payments WHERE order_id = ? AND status = ?";
        Long totalPayments = jdbcTemplate.queryForObject(sqlCount, Long.class, orderId, status);
        assertThat(totalPayments).isEqualTo(1);

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", String.valueOf(orderId))
                        .param("status", status)
                        .param("page", String.valueOf(page))
                        .param("size", String.valueOf(size)))
                .andExpect(status().isOk())

                .andExpect(jsonPath("$.content[0].id").value(6))
                .andExpect(jsonPath("$.content[0].orderId").value(orderId))
                .andExpect(jsonPath("$.content[0].currency").value("EUR"))
                .andExpect(jsonPath("$.content[0].status").value(PaymentStatus.PENDING.name()))
                .andExpect(jsonPath("$.content[0].amount", comparesEqualTo(54.48)))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-01-01T12:08:00Z"))
                .andExpect(jsonPath("$.content[0].updatedAt").value("2026-01-01T12:08:00Z"))

                .andExpect(jsonPath("$.page").value(page))
                .andExpect(jsonPath("$.size").value(size))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(false));
    }

    @Test
    @Sql("/sql/payments/payments-50.sql")
    void findAll_shouldReturnPaymentListResponse_whenFilterByOrderIdAndStatusSucceeded() throws Exception {
        int page = 0;
        int size = 20;
        Long orderId = 1L;
        String status = "SUCCEEDED";
        String sqlCount = "SELECT count(*) FROM payments WHERE order_id = ? AND status = ?";
        Long totalPayments = jdbcTemplate.queryForObject(sqlCount, Long.class, orderId, status);
        assertThat(totalPayments).isEqualTo(1);

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", String.valueOf(orderId))
                        .param("status", status)
                        .param("page", String.valueOf(page))
                        .param("size", String.valueOf(size)))
                .andExpect(status().isOk())

                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].orderId").value(orderId))
                .andExpect(jsonPath("$.content[0].currency").value("USD"))
                .andExpect(jsonPath("$.content[0].status").value(PaymentStatus.SUCCEEDED.name()))
                .andExpect(jsonPath("$.content[0].amount", comparesEqualTo(17.37)))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-01-01T09:47:00Z"))
                .andExpect(jsonPath("$.content[0].updatedAt").value("2026-01-01T09:47:05Z"))

                .andExpect(jsonPath("$.page").value(page))
                .andExpect(jsonPath("$.size").value(size))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(false));
    }

    @Test
    @Sql("/sql/payments/payments-50.sql")
    void findAll_shouldReturnPaymentListResponse_whenSecondPageIsNotEmpty() throws Exception {
        int page = 1;
        int size = 2;
        Long orderId = 30L;
        String sqlCount = "SELECT count(*) FROM payments WHERE order_id = ?";
        Long totalPayments = jdbcTemplate.queryForObject(sqlCount, Long.class, orderId);
        assertThat(totalPayments).isEqualTo(3);

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", String.valueOf(orderId))
                        .param("page", String.valueOf(page))
                        .param("size", String.valueOf(size)))
                .andExpect(status().isOk())

                .andExpect(jsonPath("$.content[0].id").value(47))
                .andExpect(jsonPath("$.content[0].orderId").value(orderId))
                .andExpect(jsonPath("$.content[0].currency").value("USD"))
                .andExpect(jsonPath("$.content[0].status").value(PaymentStatus.FAILED.name()))
                .andExpect(jsonPath("$.content[0].amount", comparesEqualTo(376.10)))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-01-02T08:30:00Z"))
                .andExpect(jsonPath("$.content[0].updatedAt").value("2026-01-02T08:30:05Z"))

                .andExpect(jsonPath("$.page").value(page))
                .andExpect(jsonPath("$.size").value(size))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(true));
    }

    @Test
    @Sql("/sql/payments/payments-50.sql")
    void findAll_shouldReturnEmptyPaymentListResponse_whenPageOutOfResult() throws Exception {
        int page = 1;
        int size = 20;
        Long orderId = 30L;
        String status = "FAILED";
        String sqlCount = "SELECT count(*) FROM payments WHERE order_id = ? AND status = ?";
        Long totalFailedPayments = jdbcTemplate.queryForObject(sqlCount, Long.class, orderId, status);
        assertThat(totalFailedPayments).isEqualTo(2);

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", String.valueOf(orderId))
                        .param("status", status)
                        .param("page", String.valueOf(page))
                        .param("size", String.valueOf(size)))
                .andExpect(status().isOk())

                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page").value(page))
                .andExpect(jsonPath("$.size").value(size))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(true));
    }


    @Test
    @Sql("/sql/payments/payments-50.sql")
    void findAll_shouldReturnPaymentListResponse_whenFilterByOrder() throws Exception {
        int page = 0;
        int size = 20;
        Long orderId = 30L;
        String sqlCount = "SELECT count(*) FROM payments WHERE order_id = ?";
        Long totalPayments = jdbcTemplate.queryForObject(sqlCount, Long.class, orderId);
        assertThat(totalPayments).isEqualTo(3);

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", String.valueOf(orderId))
                        .param("page", String.valueOf(page))
                        .param("size", String.valueOf(size)))
                .andExpect(status().isOk())


                .andExpect(jsonPath("$.content[0].id").value(49))
                .andExpect(jsonPath("$.content[0].orderId").value(orderId))
                .andExpect(jsonPath("$.content[0].currency").value("USD"))
                .andExpect(jsonPath("$.content[0].status").value(PaymentStatus.SUCCEEDED.name()))
                .andExpect(jsonPath("$.content[0].amount", comparesEqualTo(376.10)))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-01-02T08:50:00Z"))
                .andExpect(jsonPath("$.content[0].updatedAt").value("2026-01-02T08:50:05Z"))

                .andExpect(jsonPath("$.content[1].id").value(48))
                .andExpect(jsonPath("$.content[1].orderId").value(orderId))
                .andExpect(jsonPath("$.content[1].currency").value("USD"))
                .andExpect(jsonPath("$.content[1].status").value(PaymentStatus.FAILED.name()))
                .andExpect(jsonPath("$.content[1].amount", comparesEqualTo(376.10)))
                .andExpect(jsonPath("$.content[1].createdAt").value("2026-01-02T08:40:00Z"))
                .andExpect(jsonPath("$.content[1].updatedAt").value("2026-01-02T08:40:05Z"))

                .andExpect(jsonPath("$.content[2].id").value(47))
                .andExpect(jsonPath("$.content[2].orderId").value(orderId))
                .andExpect(jsonPath("$.content[2].currency").value("USD"))
                .andExpect(jsonPath("$.content[2].status").value(PaymentStatus.FAILED.name()))
                .andExpect(jsonPath("$.content[2].amount", comparesEqualTo(376.10)))
                .andExpect(jsonPath("$.content[2].createdAt").value("2026-01-02T08:30:00Z"))
                .andExpect(jsonPath("$.content[2].updatedAt").value("2026-01-02T08:30:05Z"))

                .andExpect(jsonPath("$.page").value(page))
                .andExpect(jsonPath("$.size").value(size))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(false));
    }


    @ParameterizedTest(name = "status={0} should be rejected")
    @ValueSource(strings = {"UNKNOWN", "pending", "succeeded", "failed", "Failed", "PENDING."})
    @Sql("/sql/payments/payments-50.sql")
    void findAll_shouldReturnBadRequest_whenStatusInvalid(String status) throws Exception {
        int page = 0;
        int size = 20;
        Long orderId = 4L;
        String errorMessage = "Status '" + status + "' is unknown";

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", String.valueOf(orderId))
                        .param("status", status)
                        .param("page", String.valueOf(page))
                        .param("size", String.valueOf(size)))
                .andExpect(status().isBadRequest())

                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest(name = "status={0} should be accepted")
    @ValueSource(strings = {"SUCCEEDED", "FAILED"})
    @Sql("/sql/payments/payments-50.sql")
    void updateStatus_shouldReturnNoContent_whenStatusIsValid(String status) throws Exception {
        Long id = 6L;
        UpdateStatusRequestDto request = UpdateStatusRequestDto.builder()
                .status(status)
                .build();

        PaymentEntity paymentEntityBefore = paymentRepository.findById(id).orElseThrow();
        String statusBefore = paymentEntityBefore.getStatus();
        assertThat(statusBefore).isEqualTo(PaymentStatus.PENDING.name());

        mockMvc.perform(patch("/api/v1/payments/{id}/status", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNoContent());

        PaymentEntity paymentEntityAfter = paymentRepository.findById(id).orElseThrow();
        String statusAfter = paymentEntityAfter.getStatus();
        assertThat(statusAfter).isEqualTo(status);

        OffsetDateTime updatedAtBefore = paymentEntityBefore.getUpdatedAt();
        OffsetDateTime updatedAtAfter= paymentEntityAfter.getUpdatedAt();

        assertThat(updatedAtAfter).isAfter(updatedAtBefore);
    }

    @Test
    @Sql("/sql/payments/payments-50.sql")
    void updateStatus_shouldRollbackUpdateStatus_whenSaveStatusHistoryFailed() throws Exception {
        UpdateStatusRequestDto request = UpdateStatusRequestDto.builder()
                .status("SUCCEEDED")
                .build();

        Payment domain = aPaymentDomain()
                .orderId(10L)
                .amount(new BigDecimal("350.00"))
                .status(PaymentStatus.PENDING)
                .currency("USD")
                .build();
        PaymentEntity entity = paymentRepository.save(domain);
        Long id = entity.getId();

        String sql = """
                INSERT INTO payment_status_history(payment_id, old_status, new_status)
                VALUES (?, 'PENDING', 'SUCCEEDED')
                """;
        jdbcTemplate.update(sql, id);
        jdbcTemplate.execute("SELECT setval('public.payment_status_history_id_seq', 49, false);");

        PaymentEntity paymentEntityBefore = paymentRepository.findById(id).orElseThrow();
        String statusBefore = paymentEntityBefore.getStatus();
        assertThat(statusBefore).isEqualTo(PaymentStatus.PENDING.name());

        int historyBefore = paymentRepository.findStatusHistoryById(id).size();

        ServletException ex = assertThrows(ServletException.class, () ->
                mockMvc.perform(patch("/api/v1/payments/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))));

        assertThat(ex.getCause()).isInstanceOf(DuplicateKeyException.class);

        List<PaymentStatusHistoryEntity> after = paymentRepository.findStatusHistoryById(id);
        assertThat(after).hasSize(historyBefore);

        String statusAfter = paymentRepository.findStatusById(id).orElseThrow();
        assertThat(statusAfter).isEqualTo(statusBefore);
    }
}
