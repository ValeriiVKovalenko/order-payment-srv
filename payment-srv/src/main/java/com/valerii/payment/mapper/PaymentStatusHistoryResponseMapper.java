package com.valerii.payment.mapper;

import com.valerii.payment.model.domain.PaymentStatusHistory;
import com.valerii.payment.model.response.PaymentStatusHistoryResponseDto;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface PaymentStatusHistoryResponseMapper {
    PaymentStatusHistoryResponseDto toResponse(PaymentStatusHistory domain);

    List<PaymentStatusHistoryResponseDto> toResponseList(List<PaymentStatusHistory> domainList);
}
