package com.valerii.payment.model.response;

import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.OffsetDateTime;

@Getter
@Builder
@RequiredArgsConstructor
public class PaymentStatusHistoryResponseDto {
    private final String oldStatus;
    private final String newStatus;
    private final OffsetDateTime changedAt;
}
