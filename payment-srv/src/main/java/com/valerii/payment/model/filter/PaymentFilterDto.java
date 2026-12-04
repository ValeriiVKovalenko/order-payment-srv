package com.valerii.payment.model.filter;

import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;

@Data
@Builder
@RequiredArgsConstructor
public class PaymentFilterDto {

    private final Long orderId;
    private final String status;
}
