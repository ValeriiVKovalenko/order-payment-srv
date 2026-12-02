package com.valerii.payment.model.domain;

import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.OffsetDateTime;

@Getter
@Builder
@RequiredArgsConstructor
public class PaymentStatusHistory {
    private final String oldStatus;
    private final String newStatus;
    private final OffsetDateTime changedAt;
}
