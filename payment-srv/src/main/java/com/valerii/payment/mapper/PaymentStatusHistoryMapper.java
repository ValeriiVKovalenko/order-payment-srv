package com.valerii.payment.mapper;

import com.valerii.payment.model.domain.PaymentStatusHistory;
import com.valerii.payment.model.entity.PaymentStatusHistoryEntity;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface PaymentStatusHistoryMapper {

    PaymentStatusHistory toDomain(PaymentStatusHistoryEntity paymentStatusHistoryEntity);

    List<PaymentStatusHistory> toDomainList(List<PaymentStatusHistoryEntity> paymentStatusHistoryEntities);
}
