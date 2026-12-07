package com.valerii.payment.model;

import com.valerii.payment.model.command.CreatePaymentCommand;
import com.valerii.payment.model.domain.PageData;
import com.valerii.payment.model.domain.Payment;
import com.valerii.payment.model.domain.PaymentStatusHistory;
import com.valerii.payment.model.entity.PaymentEntity;
import com.valerii.payment.model.enums.PaymentStatus;
import com.valerii.payment.model.request.CreatePaymentRequestDto;
import com.valerii.payment.model.response.PaymentResponseDto;
import com.valerii.payment.model.response.PaymentStatusHistoryResponseDto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

public final class PaymentTestData {

    private PaymentTestData() {
    }

    public static Payment.PaymentBuilder aPaymentDomain() {
        return Payment.builder()
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .status(PaymentStatus.PENDING)
                .createdAt(OffsetDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC));
    }

    public static PaymentEntity.PaymentEntityBuilder aPaymentEntity() {
        return PaymentEntity.builder()
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .status(PaymentStatus.PENDING.name())
                .createdAt(OffsetDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC));
    }

    public static CreatePaymentRequestDto.CreatePaymentRequestDtoBuilder aCreatePaymentRequest() {
        return CreatePaymentRequestDto.builder()
                .amount(new BigDecimal("100.00"))
                .currency("USD");
    }

    public static PaymentResponseDto.PaymentResponseDtoBuilder aPaymentResponseDto() {
        return PaymentResponseDto.builder()
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .status(PaymentStatus.PENDING)
                .createdAt(OffsetDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC));
    }

    public static CreatePaymentCommand.CreatePaymentCommandBuilder aCreatePaymentCommand() {
        return CreatePaymentCommand.builder()
                .amount(new BigDecimal("100.00"))
                .currency("USD");
    }

    public static PaymentStatusHistory.PaymentStatusHistoryBuilder aPaymentStatusHistoryDomain() {
        return PaymentStatusHistory.builder();
    }

    public static PaymentStatusHistoryResponseDto.PaymentStatusHistoryResponseDtoBuilder aPaymentStatusHistoryResponseDto() {
        return PaymentStatusHistoryResponseDto.builder();
    }

    public static PageData.PageDataBuilder<Payment> aPaymentPageData(List<Payment> payments) {
        return PageData.<Payment>builder()
                .content(payments)
                .page(0)
                .size(20)
                .totalElements(0L)
                .totalPages(0L)
                .hasPrevious(false)
                .hasNext(false);
    }
}