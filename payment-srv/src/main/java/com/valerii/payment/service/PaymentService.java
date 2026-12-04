package com.valerii.payment.service;

import com.valerii.payment.model.command.CreatePaymentCommand;
import com.valerii.payment.model.domain.Payment;
import com.valerii.payment.model.domain.PaymentStatusHistory;
import com.valerii.payment.model.filter.PaymentFilterDto;
import com.valerii.payment.model.request.UpdateStatusRequestDto;
import com.valerii.payment.model.domain.PageData;

import java.util.List;

public interface PaymentService {
    Payment save(CreatePaymentCommand request);

    Payment findById(Long id);

    PageData<Payment> findAll(PaymentFilterDto filter, Integer page, Integer size);

    void updateStatus(Long id, UpdateStatusRequestDto request);

    List<PaymentStatusHistory> findStatusHistoryById(Long id);
}
