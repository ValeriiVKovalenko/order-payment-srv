package com.valerii.payment.model;

import com.valerii.payment.model.domain.PageData;
import com.valerii.payment.model.domain.Payment;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.valerii.payment.model.PaymentTestData.aPaymentDomain;
import static org.assertj.core.api.Assertions.assertThat;

public class PageDataTest {

    @Test
    void of_shouldReturnEmptyList_WhenResultIsEmpty() {
        int page = 0;
        int size = 20;
        List<Payment> payments = new ArrayList<>();
        PageData<Payment> result = PageData.of(payments, size, page, 0L);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getTotalPages()).isZero();
        assertThat(result.getHasNext()).isFalse();
        assertThat(result.getHasPrevious()).isFalse();
        assertThat(result.getSize()).isEqualTo(size);
        assertThat(result.getPage()).isEqualTo(page);
    }

    @Test
    void of_shouldReturnPaymentList_WhenResultIsLessThanSize() {
        int page = 0;
        int size = 2;
        Payment payment = aPaymentDomain().build();
        PageData<Payment> result = PageData.of(List.of(payment), size, page, 1L);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getTotalPages()).isEqualTo(1);
        assertThat(result.getHasNext()).isFalse();
        assertThat(result.getHasPrevious()).isFalse();
        assertThat(result.getSize()).isEqualTo(size);
        assertThat(result.getPage()).isEqualTo(page);
    }

    @Test
    void of_shouldReturnPaymentList_WhenResultIsExactlyEqualToSize() {
        int page = 0;
        int size = 2;
        Payment firstPayment = aPaymentDomain()
                .id(1L)
                .build();
        Payment secondPayment = aPaymentDomain()
                .id(2L)
                .build();
        PageData<Payment> result = PageData.of(List.of(firstPayment, secondPayment), size, page, 2L);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getTotalPages()).isEqualTo(1);
        assertThat(result.getHasNext()).isFalse();
        assertThat(result.getHasPrevious()).isFalse();
        assertThat(result.getSize()).isEqualTo(size);
        assertThat(result.getPage()).isEqualTo(page);
    }

    @Test
    void of_shouldReturnPaymentList_WhenResultIsGreaterThanSize_FirstPage() {
        int page = 0;
        int size = 1;
        Payment firtstPayment = aPaymentDomain()
                .id(1L)
                .build();
        PageData<Payment> result = PageData.of(List.of(firtstPayment), size, page, 3L);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(3);
        assertThat(result.getHasNext()).isTrue();
        assertThat(result.getHasPrevious()).isFalse();
        assertThat(result.getSize()).isEqualTo(size);
        assertThat(result.getPage()).isEqualTo(page);
    }

    @Test
    void of_shouldReturnPaymentList_WhenResultIsGreaterThanSize_MiddlePage() {
        int page = 1;
        int size = 1;
        Payment secondPayment = aPaymentDomain()
                .id(2L)
                .build();
        PageData<Payment> result = PageData.of(List.of(secondPayment), size, page, 3L);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(3);
        assertThat(result.getHasNext()).isTrue();
        assertThat(result.getHasPrevious()).isTrue();
        assertThat(result.getSize()).isEqualTo(size);
        assertThat(result.getPage()).isEqualTo(page);
    }

    @Test
    void of_shouldReturnPaymentList_WhenResultIsGreaterThanSize_LastPage() {
        int page = 2;
        int size = 1;
        Payment thirdPayment = aPaymentDomain()
                .id(3L)
                .build();
        PageData<Payment> result = PageData.of(List.of(thirdPayment), size, page, 3L);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(3);
        assertThat(result.getHasNext()).isFalse();
        assertThat(result.getHasPrevious()).isTrue();
        assertThat(result.getSize()).isEqualTo(size);
        assertThat(result.getPage()).isEqualTo(page);
    }

    @Test
    void of_shouldReturnPaymentList_WhenOutOfResult() {
        int page = 2;
        int size = 1;
        List<Payment> payments = new ArrayList<>();
        PageData<Payment> result = PageData.of(payments, size, page, 2L);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.getHasNext()).isFalse();
        assertThat(result.getHasPrevious()).isTrue();
        assertThat(result.getSize()).isEqualTo(size);
        assertThat(result.getPage()).isEqualTo(page);
    }
}
