package com.valerii.payment.service;

import com.valerii.payment.exception.DataConsistencyException;
import com.valerii.payment.exception.PaymentNotFoundException;
import com.valerii.payment.exception.InvalidPaymentStatusException;
import com.valerii.payment.mapper.PaymentDomainMapper;
import com.valerii.payment.mapper.PaymentStatusHistoryMapper;
import com.valerii.payment.model.command.CreatePaymentCommand;
import com.valerii.payment.model.domain.Payment;
import com.valerii.payment.model.domain.PaymentStatusHistory;
import com.valerii.payment.model.entity.PaymentEntity;
import com.valerii.payment.model.entity.PaymentStatusHistoryEntity;
import com.valerii.payment.model.enums.PaymentStatus;
import com.valerii.payment.model.filter.PaymentFilterDto;
import com.valerii.payment.model.request.PageRequestParamDto;
import com.valerii.payment.model.request.UpdateStatusRequestDto;
import com.valerii.payment.model.domain.PageData;
import com.valerii.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentDomainMapper paymentDomainMapper;
    private final PaymentStatusHistoryMapper paymentStatusHistoryMapper;

    @Override
    public Payment save(CreatePaymentCommand request) {
        Payment payment = Payment.create(request.getOrderId(), request.getAmount(), request.getCurrency());
        PaymentEntity paymentEntity = paymentRepository.save(payment);

        return paymentDomainMapper.toDomain(paymentEntity);
    }

    @Override
    public Payment findById(Long id) {
        PaymentEntity paymentEntity = paymentRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException(id));

        return paymentDomainMapper.toDomain(paymentEntity);
    }

    @Override
    public PageData<Payment> findAll(PaymentFilterDto filter, Integer page, Integer size) {
        PageRequestParamDto pageRequestParam = new PageRequestParamDto(page, size);

        if (filter.getStatus() != null) {
            PaymentStatus.fromString(filter.getStatus())
                    .orElseThrow(() -> new InvalidPaymentStatusException(filter.getStatus()));
        }

        Long totalElements = paymentRepository.findPaymentTotalElements(filter);

        List<PaymentEntity> entities =
                paymentRepository.findAll(filter, pageRequestParam.getSize(), pageRequestParam.getOffset());
        List<Payment> domainList = paymentDomainMapper.toDomainList(entities);

        return PageData.of(domainList, pageRequestParam.getSize(), pageRequestParam.getPage(), totalElements);
    }

    @Override
    @Transactional
    public void updateStatus(Long id, UpdateStatusRequestDto request) {
        PaymentStatus validNewPaymentStatus = PaymentStatus.fromString(request.getStatus())
                .orElseThrow(() -> new InvalidPaymentStatusException(request.getStatus()));

        String oldStatus = paymentRepository.findStatusById(id)
                .orElseThrow(() -> new PaymentNotFoundException(id));
        Optional<PaymentStatus> validOldPaymentStatus = PaymentStatus.fromString(oldStatus);
        if (validOldPaymentStatus.isEmpty()) {
            log.error("Payment with id '{}' has invalid status '{}'", id, oldStatus);
            throw new DataConsistencyException();
        }

        if (validNewPaymentStatus == validOldPaymentStatus.get()) {
            return;
        }
        PaymentStatus.validateTransitionTo(validOldPaymentStatus.get(), validNewPaymentStatus);

        paymentRepository.updateStatusById(id, validNewPaymentStatus.name());
        paymentRepository.saveStatusHistory(id, validOldPaymentStatus.get().name(), validNewPaymentStatus.name());
    }

    @Override
    public List<PaymentStatusHistory> findStatusHistoryById(Long id) {
        boolean isPaymentExists = paymentRepository.existsById(id);
        if (!isPaymentExists) {
            throw new PaymentNotFoundException(id);
        }

        List<PaymentStatusHistoryEntity> paymentStatusHistoryEntities = paymentRepository.findStatusHistoryById(id);
        return paymentStatusHistoryMapper.toDomainList(paymentStatusHistoryEntities);
    }
}
