package com.valerii.payment.repository;

import com.valerii.payment.config.TestcontainersConfiguration;
import com.valerii.payment.model.domain.Payment;
import com.valerii.payment.model.entity.PaymentEntity;
import com.valerii.payment.model.entity.PaymentStatusHistoryEntity;
import com.valerii.payment.model.enums.PaymentStatus;
import com.valerii.payment.model.filter.PaymentFilterDto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static com.valerii.payment.model.PaymentTestData.aPaymentDomain;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
public class PaymentIntegrationRepositoryTest {

    @Autowired
    PaymentRepository paymentRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        jdbc.execute("TRUNCATE TABLE payment_status_history, payments RESTART IDENTITY;");
    }

    @Test
    void save_shouldGenerateId() {
        //given
        Long orderId = 100L;
        Payment payment = aPaymentDomain().orderId(orderId).build();

        //when
        PaymentEntity saved = paymentRepository.save(payment);

        //then
        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isNotNull();
    }

    @Test
    void save_shouldSaveAndReturnPaymentEntity() {
        //given
        Long orderId = 100L;
        String expectedStatus = PaymentStatus.PENDING.name();
        Payment payment = aPaymentDomain().orderId(orderId).build();

        //when
        PaymentEntity saved = paymentRepository.save(payment);

        //then
        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();

        assertEquals(payment.getOrderId(), saved.getOrderId());
        assertEquals(0, payment.getAmount().compareTo(saved.getAmount()));
        assertEquals(payment.getCurrency(), saved.getCurrency());
        assertEquals(expectedStatus, saved.getStatus());
    }

    @Test
    void findById_shouldReturnPayment_whenExists() {
        //given
        Long orderId = 100L;
        String expectedStatus = PaymentStatus.PENDING.name();
        Payment payment = aPaymentDomain().orderId(orderId).build();
        PaymentEntity saved = paymentRepository.save(payment);
        Long paymentId = saved.getId();

        //when
        PaymentEntity result = paymentRepository.findById(paymentId).orElseThrow();

        //then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isNotNull();
        assertThat(result.getCreatedAt()).isNotNull();
        assertThat(result.getUpdatedAt()).isNotNull();

        assertEquals(paymentId, result.getId());
        assertEquals(payment.getOrderId(), result.getOrderId());
        assertEquals(0, payment.getAmount().compareTo(result.getAmount()));
        assertEquals(payment.getCurrency(), result.getCurrency());
        assertEquals(expectedStatus, result.getStatus());
    }

    @Test
    void findById_shouldReturnEmptyPayment_whenNotExists() {
        //given
        Long invalidPaymentId = -1L;

        //when
        Optional<PaymentEntity> result = paymentRepository.findById(invalidPaymentId);

        //then
        assertThat(result).isEmpty();
    }

    @Test
    void findAllByOrderId_shouldReturnAllPayments_whenMultiplePaymentsExist() {
        //given
        Long orderId = 1L;
        Integer size = 20;
        Long offset = 0L;
        PaymentFilterDto filter = PaymentFilterDto.builder()
                .orderId(orderId)
                .status(PaymentStatus.PENDING.name())
                .build();

        Payment first = aPaymentDomain().orderId(orderId).amount(new BigDecimal("200.00")).build();
        PaymentEntity firstPayment = paymentRepository.save(first);
        Payment second = aPaymentDomain().orderId(orderId).amount(new BigDecimal("50.00")).build();
        PaymentEntity secondPayment = paymentRepository.save(second);

        //when
        List<PaymentEntity> resultList = paymentRepository.findAll(filter, size, offset);

        //then
        assertThat(resultList).hasSize(2);
        assertThat(resultList).extracting(
                        PaymentEntity::getId,
                        PaymentEntity::getOrderId,
                        PaymentEntity::getStatus,
                        PaymentEntity::getAmount,
                        PaymentEntity::getCurrency)
                .containsExactly(
                        tuple(secondPayment.getId(), orderId, PaymentStatus.PENDING.name(), new BigDecimal("50.00"), "USD"),
                        tuple(firstPayment.getId(), orderId, PaymentStatus.PENDING.name(), new BigDecimal("200.00"), "USD")
                );
    }

    @Test
    void findAllByOrderId_shouldReturnEmptyList_whenMultiplePaymentsNotExist() {
        //given
        Long orderId = 1L;
        Integer size = 20;
        Long offset = 0L;
        PaymentFilterDto filter = PaymentFilterDto.builder()
                .orderId(orderId)
                .status(PaymentStatus.PENDING.name())
                .build();

        //when
        List<PaymentEntity> resultList = paymentRepository.findAll(filter, size, offset);

        //then
        assertThat(resultList).isEmpty();
    }

    @Test
    @Sql("/sql/payments/payments-50.sql")
    void findStatusById_shouldReturnStatus_whenPaymentExists() {
        Long id = 20L;

        String status = paymentRepository.findStatusById(id).orElseThrow();

        assertThat(status).isEqualTo(PaymentStatus.PENDING.name());
    }

    @Test
    @Sql("/sql/payments/payments-50.sql")
    void updateStatusById_shouldUpdateStatus_whenPaymentExists() {
        Long id = 6L;
        PaymentEntity before = paymentRepository.findById(id).orElseThrow();
        OffsetDateTime updatedAtBefore = before.getUpdatedAt();

        String newStatus = PaymentStatus.SUCCEEDED.name();
        paymentRepository.updateStatusById(id, newStatus);

        PaymentEntity after = paymentRepository.findById(id).orElseThrow();

        assertThat(after.getStatus()).isEqualTo(newStatus);
        assertThat(after.getUpdatedAt()).isAfter(updatedAtBefore);
    }

    @ParameterizedTest(name = "newStatus={0} should be accepted")
    @ValueSource(strings = {"SUCCEEDED", "FAILED"})
    void saveStatusHistory_shouldSaveStatusHistory_whenPaymentExistsAndStatusValid(String status) {
        Payment domain = aPaymentDomain()
                .orderId(1L)
                .amount(new BigDecimal("200.00"))
                .currency("USD")
                .build();
        PaymentEntity entity = paymentRepository.save(domain);
        Long id = entity.getId();
        String oldStatus = entity.getStatus();
        paymentRepository.saveStatusHistory(id, oldStatus, status);

        List<PaymentStatusHistoryEntity> resultList = paymentRepository.findStatusHistoryById(id);

        assertThat(resultList).hasSize(1);
        PaymentStatusHistoryEntity result = resultList.getFirst();

        assertThat(result).isNotNull();
        assertThat(result.getOldStatus()).isEqualTo(oldStatus);
        assertThat(result.getNewStatus()).isEqualTo(status);
        assertThat(result.getChangedAt()).isNotNull();
    }

    @ParameterizedTest(name = "status={0} should be rejected")
    @CsvSource({
            "PENDING, PENDING, status_history_no_same_status_chk",
            "UNKNOWN, SUCCEEDED, status_history_old_status_valid_chk",
            "PENDING, UNKNOWN, status_history_new_status_valid_chk"
    })
    void saveStatusHistory_shouldThrowException_whenCheckOldStatusFailed(String oldStatus, String newStatus, String constraint) {
        Payment domain = aPaymentDomain()
                .orderId(1L)
                .amount(new BigDecimal("200.00"))
                .currency("USD")
                .build();
        PaymentEntity entity = paymentRepository.save(domain);
        Long id = entity.getId();

        DataIntegrityViolationException ex = assertThrows(DataIntegrityViolationException.class,
                () -> paymentRepository.saveStatusHistory(id, oldStatus, newStatus));

        assertThat(ex.getMostSpecificCause().getMessage()).contains(constraint);
    }

    @Test
    void saveStatusHistory_shouldThrowException_whenPaymentIdNotExists() {
        Long invalidPaymentId = -100L;
        String oldStatus = PaymentStatus.PENDING.name();
        String newStatus = PaymentStatus.SUCCEEDED.name();
        String errorMessage = "fk_payments_payment_status_history";

        DataIntegrityViolationException ex = assertThrows(DataIntegrityViolationException.class,
                () -> paymentRepository.saveStatusHistory(invalidPaymentId, oldStatus, newStatus));

        assertThat(ex.getMostSpecificCause().getMessage()).contains(errorMessage);
    }

    @Test
    void findStatusHistoryById_shouldReturnEmptyList_whenPaymentExists() {
        Payment domain = aPaymentDomain()
                .orderId(1L)
                .amount(new BigDecimal("200.00"))
                .currency("USD")
                .build();
        PaymentEntity entity = paymentRepository.save(domain);
        Long id = entity.getId();

        List<PaymentStatusHistoryEntity> resultList = paymentRepository.findStatusHistoryById(id);

        assertThat(resultList).isEmpty();
    }
}
