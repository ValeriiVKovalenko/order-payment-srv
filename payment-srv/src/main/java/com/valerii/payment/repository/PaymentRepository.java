package com.valerii.payment.repository;

import com.valerii.payment.model.domain.Payment;
import com.valerii.payment.model.entity.PaymentEntity;
import com.valerii.payment.model.entity.PaymentStatusHistoryEntity;
import com.valerii.payment.model.filter.PaymentFilterDto;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository {
    PaymentEntity save(Payment payment);

    Optional<PaymentEntity> findById(Long id);

    List<PaymentEntity> findAll(PaymentFilterDto filter, Integer size, Long offset);

    Optional<String> findStatusById(Long id);

    void updateStatusById(Long id, String status);

    void saveStatusHistory(Long id, String oldStatus, String newStatus);

    boolean existsById(Long id);

    List<PaymentStatusHistoryEntity> findStatusHistoryById(Long id);

    Long findPaymentTotalElements(PaymentFilterDto filter);
}
