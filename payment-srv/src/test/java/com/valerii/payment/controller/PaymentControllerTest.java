package com.valerii.payment.controller;

import com.valerii.payment.exception.InvalidPaymentStatusException;
import com.valerii.payment.exception.InvalidPaymentUpdateStatusException;
import com.valerii.payment.exception.PaymentNotFoundException;
import com.valerii.payment.exception.exceptionhandler.GlobalExceptionHandler;
import com.valerii.payment.mapper.PaymentCommandMapper;
import com.valerii.payment.mapper.PaymentResponseMapper;
import com.valerii.payment.mapper.PaymentStatusHistoryResponseMapper;
import com.valerii.payment.model.command.CreatePaymentCommand;
import com.valerii.payment.model.domain.PageData;
import com.valerii.payment.model.domain.Payment;
import com.valerii.payment.model.domain.PaymentStatusHistory;
import com.valerii.payment.model.enums.PaymentStatus;
import com.valerii.payment.model.filter.PaymentFilterDto;
import com.valerii.payment.model.request.CreatePaymentRequestDto;
import com.valerii.payment.model.request.UpdateStatusRequestDto;
import com.valerii.payment.model.response.PaymentResponseDto;
import com.valerii.payment.model.response.PaymentStatusHistoryResponseDto;
import com.valerii.payment.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static com.valerii.payment.model.PaymentTestData.*;
import static java.util.Collections.emptyList;
import static org.hamcrest.Matchers.*;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest
@Import(GlobalExceptionHandler.class)
public class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private PaymentCommandMapper paymentCommandMapper;

    @MockitoBean
    private PaymentResponseMapper paymentResponseMapper;

    @MockitoBean
    private PaymentStatusHistoryResponseMapper paymentStatusHistoryResponseMapper;

    @Test
    void save_shouldReturnPayment_whenRequestIsValid() throws Exception {
        Long orderId = 100L;
        BigDecimal amount = new BigDecimal("250.00");
        CreatePaymentRequestDto request = aCreatePaymentRequest()
                .orderId(orderId)
                .amount(amount)
                .build();
        CreatePaymentCommand createPaymentCommand = aCreatePaymentCommand()
                .orderId(orderId)
                .amount(amount)
                .build();
        when(paymentCommandMapper.toCommand(any(CreatePaymentRequestDto.class))).thenReturn(createPaymentCommand);

        Long paymentId = 1L;
        Payment paymentDomain = aPaymentDomain().
                id(paymentId)
                .orderId(orderId)
                .amount(amount)
                .build();
        when(paymentService.save(createPaymentCommand)).thenReturn(paymentDomain);

        PaymentResponseDto response = aPaymentResponseDto()
                .id(paymentId)
                .orderId(orderId)
                .amount(amount)
                .build();
        when(paymentResponseMapper.toResponseDto(paymentDomain)).thenReturn(response);

        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(header().string("Location", (endsWith("/api/v1/payments/" + response.getId()))))

                .andExpect(jsonPath("$.id").value(paymentId))
                .andExpect(jsonPath("$.orderId").value(orderId))
                .andExpect(jsonPath("$.amount", comparesEqualTo(250.0)))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.status").value(PaymentStatus.PENDING.name()))
                .andExpect(jsonPath("$.createdAt").value("2026-01-01T00:00:00Z"))
                .andExpect(jsonPath("$.updatedAt").value("2026-01-01T00:00:00Z"));
    }

    @Test
    void save_shouldReturnBadRequest_whenOrderIdIsNull() throws Exception {
        CreatePaymentRequestDto request = aCreatePaymentRequest().build();
        String errorMessage = "orderId: must not be null";
        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest(name = "orderId={0} should be rejected")
    @CsvSource({
            "-1",
            "0"
    })
    void save_shouldReturnBadRequest_whenOrderIdIsNotPositive(String orderId) throws Exception {
        CreatePaymentRequestDto request = aCreatePaymentRequest()
                .orderId(Long.valueOf(orderId))
                .build();
        String errorMessage = "orderId: must be more than 0";
        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void save_shouldReturnBadRequest_whenAmountIsNull() throws Exception {
        Long orderId = 100L;
        CreatePaymentRequestDto request = aCreatePaymentRequest()
                .orderId(orderId)
                .amount(null)
                .build();
        String errorMessage = "amount: must not be null";
        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest(name = "amount={0} should be rejected")
    @CsvSource({
            "12345678910121316.99",
            "12312.993",
            "23.9991"
    })
    void save_shouldReturnBadRequest_whenAmountExceedsAllowedPrecision(String amount) throws Exception {
        Long orderId = 100L;

        CreatePaymentRequestDto request = aCreatePaymentRequest()
                .orderId(orderId)
                .amount(new BigDecimal(amount))
                .build();
        String errorMessage = "amount: must fit NUMERIC(15,2): at most 13 integer digits and 2 decimal places";
        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest(name = "amount={0} should be rejected")
    @CsvSource({
            "0",
            "-1"
    })
    void save_shouldReturnBadRequest_whenAmountIsNotPositive(String amount) throws Exception {
        Long orderId = 100L;

        CreatePaymentRequestDto request = aCreatePaymentRequest()
                .orderId(orderId)
                .amount(new BigDecimal(amount))
                .build();
        String errorMessage = "amount: must be more than 0";
        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest(name = "currency={0} should be rejected")
    @ValueSource(strings = {"", "   ", "usd", "USDX", "U$D"})
    void save_shouldReturnBadRequest_whenCurrencyIsInvalid(String currency) throws Exception {
        Long orderId = 100L;

        CreatePaymentRequestDto request = aCreatePaymentRequest()
                .orderId(orderId)
                .currency(currency)
                .build();
        String errorMessage = "currency: must be exactly 3 uppercase letters (e.g., USD)";
        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void save_shouldReturnBadRequest_whenCurrencyIsNull() throws Exception {
        Long orderId = 100L;

        CreatePaymentRequestDto request = aCreatePaymentRequest()
                .orderId(orderId)
                .currency(null)
                .build();
        String errorMessage = "currency: must not be null";
        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest(name = "paymentId={0} should be rejected")
    @ValueSource(longs = {0L, -1L})
    void findById_shouldReturnBadRequest_whenIdIsNotPositive(Long id) throws Exception {
        String errorMessage = "id: must be more than 0";

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments/{id}", id))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments/" + id))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void findById_shouldReturnPayment_whenIdIsValid() throws Exception {
        Long id = 1L;
        Payment domain = aPaymentDomain()
                .id(id)
                .orderId(100L)
                .amount(new BigDecimal("300.00"))
                .status(PaymentStatus.PENDING)
                .currency("USD")
                .createdAt(OffsetDateTime.of(2026, 11, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 11, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .build();
        when(paymentService.findById(id)).thenReturn(domain);

        PaymentResponseDto response = aPaymentResponseDto()
                .id(id)
                .orderId(100L)
                .amount(new BigDecimal("300.00"))
                .status(PaymentStatus.PENDING)
                .currency("USD")
                .createdAt(OffsetDateTime.of(2026, 11, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 11, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .build();
        when(paymentResponseMapper.toResponseDto(domain)).thenReturn(response);

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments/{id}", id))
                .andExpect(status().isOk())

                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.orderId").value(100L))
                .andExpect(jsonPath("$.amount", comparesEqualTo(300.0)))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.status").value(PaymentStatus.PENDING.name()))
                .andExpect(jsonPath("$.createdAt").value("2026-11-25T00:00:00Z"))
                .andExpect(jsonPath("$.updatedAt").value("2026-11-25T00:00:00Z"));
    }

    @Test
    void findById_shouldReturnNotFound_whenIdIsNotExist() throws Exception {
        Long id = 350L;
        when(paymentService.findById(id)).thenThrow(new PaymentNotFoundException(id));
        String errorMessage = "Payment with id `" + id + "` not found";

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments/" + id))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void findAll_shouldReturnPaymentListWithDifferentStatus_whenFilterOnlyByOrderId() throws Exception {
        int page = 0;
        int size = 20;
        Long orderId = 100L;
        PaymentFilterDto filter = PaymentFilterDto.builder()
                .orderId(orderId)
                .build();

        Payment firstPayment = aPaymentDomain()
                .id(1L)
                .orderId(100L)
                .amount(new BigDecimal("300.00"))
                .status(PaymentStatus.PENDING)
                .currency("USD")
                .createdAt(OffsetDateTime.of(2026, 11, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 11, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .build();
        Payment secondPayment = aPaymentDomain()
                .id(2L)
                .orderId(100L)
                .amount(new BigDecimal("500.00"))
                .status(PaymentStatus.FAILED)
                .currency("USD")
                .createdAt(OffsetDateTime.of(2026, 12, 4, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 12, 4, 0, 0, 0, 0, ZoneOffset.UTC))
                .build();
        Payment thirdPayment = aPaymentDomain()
                .id(3L)
                .orderId(100L)
                .amount(new BigDecimal("100.00"))
                .status(PaymentStatus.SUCCEEDED)
                .currency("USD")
                .createdAt(OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, ZoneOffset.UTC))
                .build();
        PageData<Payment> paymentPageData = PageData.<Payment>builder()
                .content(List.of(thirdPayment, secondPayment, firstPayment))
                .page(page)
                .size(size)
                .totalElements(3L)
                .totalPages(1L)
                .hasNext(false)
                .hasPrevious(false)
                .build();
        when(paymentService.findAll(filter, page, size)).thenReturn(paymentPageData);

        PaymentResponseDto firstResponse = aPaymentResponseDto()
                .id(3L)
                .orderId(100L)
                .amount(new BigDecimal("100.00"))
                .status(PaymentStatus.SUCCEEDED)
                .currency("USD")
                .createdAt(OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, ZoneOffset.UTC))
                .build();
        Payment firstPaymentToMap = paymentPageData.getContent().stream()
                .filter(response -> response.getId().equals(3L))
                .findFirst()
                .orElseThrow();
        when(paymentResponseMapper.toResponseDto(firstPaymentToMap)).thenReturn(firstResponse);

        Payment secondPaymentToMap = paymentPageData.getContent().stream()
                .filter(response -> response.getId().equals(2L))
                .findFirst()
                .orElseThrow();
        PaymentResponseDto secondResponse = aPaymentResponseDto()
                .id(2L)
                .orderId(100L)
                .amount(new BigDecimal("500.00"))
                .status(PaymentStatus.FAILED)
                .currency("USD")
                .createdAt(OffsetDateTime.of(2026, 12, 4, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 12, 4, 0, 0, 0, 0, ZoneOffset.UTC))
                .build();
        when(paymentResponseMapper.toResponseDto(secondPaymentToMap)).thenReturn(secondResponse);

        PaymentResponseDto thirdResponse = aPaymentResponseDto()
                .id(1L)
                .orderId(100L)
                .amount(new BigDecimal("300.00"))
                .status(PaymentStatus.PENDING)
                .currency("USD")
                .createdAt(OffsetDateTime.of(2026, 11, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 11, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .build();
        Payment thirdPaymentToMap = paymentPageData.getContent().stream()
                .filter(response -> response.getId().equals(1L))
                .findFirst()
                .orElseThrow();
        when(paymentResponseMapper.toResponseDto(thirdPaymentToMap)).thenReturn(thirdResponse);

        when(paymentResponseMapper.toResponseDtoList(List.of(firstPayment)))
                .thenReturn(List.of(thirdResponse));

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", "100")
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())

                .andExpect(jsonPath("$.content[0].id").value(3))
                .andExpect(jsonPath("$.content[0].orderId").value(100L))
                .andExpect(jsonPath("$.content[0].amount", comparesEqualTo(100.0)))
                .andExpect(jsonPath("$.content[0].currency").value("USD"))
                .andExpect(jsonPath("$.content[0].status").value(PaymentStatus.SUCCEEDED.name()))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-12-01T00:00:00Z"))
                .andExpect(jsonPath("$.content[0].updatedAt").value("2026-12-01T00:00:00Z"))

                .andExpect(jsonPath("$.content[1].id").value(2))
                .andExpect(jsonPath("$.content[1].orderId").value(100L))
                .andExpect(jsonPath("$.content[1].amount", comparesEqualTo(500.0)))
                .andExpect(jsonPath("$.content[1].currency").value("USD"))
                .andExpect(jsonPath("$.content[1].status").value(PaymentStatus.FAILED.name()))
                .andExpect(jsonPath("$.content[1].createdAt").value("2026-12-04T00:00:00Z"))
                .andExpect(jsonPath("$.content[1].updatedAt").value("2026-12-04T00:00:00Z"))

                .andExpect(jsonPath("$.content[2].id").value(1))
                .andExpect(jsonPath("$.content[2].orderId").value(100L))
                .andExpect(jsonPath("$.content[2].amount", comparesEqualTo(300.0)))
                .andExpect(jsonPath("$.content[2].currency").value("USD"))
                .andExpect(jsonPath("$.content[2].status").value(PaymentStatus.PENDING.name()))
                .andExpect(jsonPath("$.content[2].createdAt").value("2026-11-25T00:00:00Z"))
                .andExpect(jsonPath("$.content[2].updatedAt").value("2026-11-25T00:00:00Z"))

                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(false));
    }


    @Test
    void findAll_shouldReturnPaymentList_whenFilterByOrderIdAndStatus() throws Exception {
        int page = 0;
        int size = 20;
        Long orderId = 100L;
        String status = PaymentStatus.PENDING.name();
        PaymentFilterDto filter = PaymentFilterDto.builder()
                .orderId(orderId)
                .status(status)
                .build();

        Payment firstPayment = aPaymentDomain()
                .id(1L)
                .orderId(100L)
                .amount(new BigDecimal("300.00"))
                .status(PaymentStatus.PENDING)
                .currency("USD")
                .createdAt(OffsetDateTime.of(2026, 12, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 12, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .build();
        Payment secondPayment = aPaymentDomain()
                .id(2L)
                .orderId(100L)
                .amount(new BigDecimal("500.00"))
                .status(PaymentStatus.PENDING)
                .currency("USD")
                .createdAt(OffsetDateTime.of(2026, 11, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 11, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .build();
        PageData<Payment> paymentPageData = PageData.<Payment>builder()
                .content(List.of(firstPayment, secondPayment))
                .page(page)
                .size(size)
                .totalElements(2L)
                .totalPages(1L)
                .hasNext(false)
                .hasPrevious(false)
                .build();
        when(paymentService.findAll(filter, page, size)).thenReturn(paymentPageData);

        PaymentResponseDto firstResponse = aPaymentResponseDto()
                .id(1L)
                .orderId(100L)
                .amount(new BigDecimal("300.00"))
                .status(PaymentStatus.PENDING)
                .currency("USD")
                .createdAt(OffsetDateTime.of(2026, 12, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 12, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .build();
        Payment firstPaymentToMap = paymentPageData.getContent().stream()
                .filter(payment -> payment.getId().equals(1L))
                .findFirst()
                .orElseThrow();
        when(paymentResponseMapper.toResponseDto(firstPaymentToMap)).thenReturn(firstResponse);

        PaymentResponseDto secondResponse = aPaymentResponseDto()
                .id(2L)
                .orderId(100L)
                .amount(new BigDecimal("500.00"))
                .status(PaymentStatus.PENDING)
                .currency("USD")
                .createdAt(OffsetDateTime.of(2026, 11, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .updatedAt(OffsetDateTime.of(2026, 11, 25, 0, 0, 0, 0, ZoneOffset.UTC))
                .build();
        Payment secondPaymentToMap = paymentPageData.getContent().stream()
                .filter(payment -> payment.getId().equals(2L))
                .findFirst()
                .orElseThrow();
        when(paymentResponseMapper.toResponseDto(secondPaymentToMap)).thenReturn(secondResponse);

        when(paymentResponseMapper.toResponseDtoList(List.of(firstPayment, secondPayment)))
                .thenReturn(List.of(firstResponse, secondResponse));

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", "100")
                        .param("status", "PENDING")
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())

                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].orderId").value(100L))
                .andExpect(jsonPath("$.content[0].amount", comparesEqualTo(300.0)))
                .andExpect(jsonPath("$.content[0].currency").value("USD"))
                .andExpect(jsonPath("$.content[0].status").value(PaymentStatus.PENDING.name()))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-12-25T00:00:00Z"))
                .andExpect(jsonPath("$.content[0].updatedAt").value("2026-12-25T00:00:00Z"))

                .andExpect(jsonPath("$.content[1].id").value(2))
                .andExpect(jsonPath("$.content[1].orderId").value(100L))
                .andExpect(jsonPath("$.content[1].amount", comparesEqualTo(500.0)))
                .andExpect(jsonPath("$.content[1].currency").value("USD"))
                .andExpect(jsonPath("$.content[1].status").value(PaymentStatus.PENDING.name()))
                .andExpect(jsonPath("$.content[1].createdAt").value("2026-11-25T00:00:00Z"))
                .andExpect(jsonPath("$.content[1].updatedAt").value("2026-11-25T00:00:00Z"))

                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(false));
    }

    @Test
    void findAll_shouldReturnBadRequest_whenParamMiss() throws Exception {
        String errorMessage = "Required parameter 'orderId' is missing";

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest(name = "page={0} should be rejected")
    @ValueSource(ints = {-100, -1, -1000})
    void findAll_shouldReturnBadRequest_whenPageIsNegative(int page) throws Exception {
        String errorMessage = "page: must be non negative";

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", "100")
                        .param("status", "PENDING")
                        .param("page", String.valueOf(page))
                        .param("size", "20"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest(name = "size={0} should be rejected")
    @ValueSource(ints = {-100, -1, -1000, 0})
    void findAll_shouldReturnBadRequest_whenSizeIsNegative(int size) throws Exception {
        String errorMessage = "size: must be more than 0";

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", "100")
                        .param("status", "PENDING")
                        .param("page", "0")
                        .param("size", String.valueOf(size)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }


    @ParameterizedTest(name = "size={0} should be rejected")
    @ValueSource(ints = {101, 120, 1000})
    void findAll_shouldReturnBadRequest_whenSizeIsExceeds(int size) throws Exception {
        String errorMessage = "size: must be less than 101";

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", "100")
                        .param("status", "PENDING")
                        .param("page", "0")
                        .param("size", String.valueOf(size)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void findAll_shouldReturnEmptyPaymentList_whenResultIsEmpty() throws Exception {
        int page = 0;
        int size = 20;
        Long orderId = 100L;
        PaymentFilterDto filter = PaymentFilterDto.builder()
                .orderId(orderId)
                .build();
        PageData<Payment> paymentPageData = aPaymentPageData(emptyList()).build();
        when(paymentService.findAll(filter, page, size)).thenReturn(paymentPageData);

        when(paymentResponseMapper.toResponseDtoList(emptyList())).thenReturn(emptyList());

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", "100")
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(false));
    }

    @ParameterizedTest(name = "orderId={0} should be rejected")
    @ValueSource(longs = {-1L, 0L})
    void findAll_shouldReturnBadRequest_whenOrderIdIsNotPositive(Long orderId) throws Exception {
        String errorMessage = "orderId: must be more than 0";

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", orderId.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest(name = "orderId={0} should be rejected")
    @ValueSource(strings = {"abc", "parameter"})
    void findAll_shouldReturnBadRequest_whenOrderIdIsInvalid(String orderId) throws Exception {
        String errorMessage = "Invalid value `%s` for parameter `%s`".formatted(orderId, "orderId");

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/payments")
                        .param("orderId", orderId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest(name = "status={0} should be rejected")
    @ValueSource(strings = {"PENDING", "SUCCEEDED", "FAILED", "pending", "PENding", "PENDINg"})
    void updateStatus_shouldReturnNoContentStatus(String status) throws Exception {
        Long id = 10L;
        UpdateStatusRequestDto request = UpdateStatusRequestDto.builder()
                .status(status)
                .build();
        mockMvc.perform(patch("/api/v1/payments/{id}/status", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNoContent());
    }

    @ParameterizedTest(name = "id={0} should be rejected")
    @ValueSource(strings = {"abc", "ABC", "12A"})
    void updateStatus_shouldReturnBadRequest_whenPaymentIdIsNotValid(String id) throws Exception {
        UpdateStatusRequestDto request = UpdateStatusRequestDto.builder()
                .status("PENDING")
                .build();
        String errorMessage = "Invalid value `%s` for parameter `%s`".formatted(id, "id");

        mockMvc.perform(patch("/api/v1/payments/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments/" + id + "/status"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest(name = "status={0} should be rejected")
    @ValueSource(strings = {"", " "})
    @NullSource
    void updateStatus_shouldReturnBadRequest_whenStatusIsNotValid(String status) throws Exception {
        Long id = 20L;
        UpdateStatusRequestDto request = UpdateStatusRequestDto.builder()
                .status(status)
                .build();
        String errorMessage = "status: must be not an empty line";

        mockMvc.perform(patch("/api/v1/payments/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments/" + id + "/status"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest(name = "id={0} should be rejected")
    @ValueSource(strings = {"0", "-1"})
    void updateStatus_shouldReturnBadRequest_whenIdIsNotPositive(String id) throws Exception {
        UpdateStatusRequestDto request = UpdateStatusRequestDto.builder()
                .status("PENDING")
                .build();
        String errorMessage = "id: must be more than 0";

        mockMvc.perform(patch("/api/v1/payments/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments/" + id + "/status"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void updateStatus_shouldReturnNotFound_whenIdIsNotExist() throws Exception {
        Long id = 20L;
        UpdateStatusRequestDto request = UpdateStatusRequestDto.builder()
                .status("PENDING")
                .build();

        doThrow(new PaymentNotFoundException(id))
                .when(paymentService)
                .updateStatus(id, request);

        String errorMessage = "Payment with id `" + id + "` not found";
        mockMvc.perform(patch("/api/v1/payments/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments/" + id + "/status"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest(name = "status={0} should be rejected")
    @ValueSource(strings = {"Pendingg", "Unknown", "SUCCEDED", "FAIL", "ABC"})
    void updateStatus_shouldReturnBadRequest_whenStatusIsUnknown(String status) throws Exception {
        Long id = 20L;
        UpdateStatusRequestDto request = UpdateStatusRequestDto.builder()
                .status(status)
                .build();

        doThrow(new InvalidPaymentStatusException(status))
                .when(paymentService)
                .updateStatus(id, request);

        String errorMessage = "Status '" + status + "' is unknown";
        mockMvc.perform(patch("/api/v1/payments/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments/" + id + "/status"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void updateStatus_shouldReturnBadRequest_whenStatusCanNotBeTransition() throws Exception {
        Long id = 20L;
        UpdateStatusRequestDto request = UpdateStatusRequestDto.builder()
                .status("PENDING")
                .build();

        PaymentStatus oldStatus = PaymentStatus.FAILED;
        PaymentStatus newStatus = PaymentStatus.PENDING;
        doThrow(new InvalidPaymentUpdateStatusException(oldStatus, newStatus))
                .when(paymentService)
                .updateStatus(id, request);

        String errorMessage = "Can not update status from '" + oldStatus + "' to '" + newStatus + "'";
        mockMvc.perform(patch("/api/v1/payments/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments/" + id + "/status"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void findStatusHistoryById_shouldReturnListOfStatusHistory() throws Exception {
        Long id = 20L;
        PaymentStatusHistory statusHistory = aPaymentStatusHistoryDomain()
                .oldStatus(PaymentStatus.PENDING.name())
                .newStatus(PaymentStatus.SUCCEEDED.name())
                .changedAt(OffsetDateTime.of(2026, 11, 30, 0, 0, 0, 0, ZoneOffset.UTC))
                .build();
        when(paymentService.findStatusHistoryById(id)).thenReturn(List.of(statusHistory));

        PaymentStatusHistoryResponseDto response = aPaymentStatusHistoryResponseDto()
                .oldStatus(PaymentStatus.PENDING.name())
                .newStatus(PaymentStatus.SUCCEEDED.name())
                .changedAt(OffsetDateTime.of(2026, 11, 30, 0, 0, 0, 0, ZoneOffset.UTC))
                .build();
        when(paymentStatusHistoryResponseMapper.toResponseList(List.of(statusHistory))).thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/payments/{id}/status-history", id))
                .andExpect(status().isOk())

                .andExpect(jsonPath("$.[0].oldStatus").value(PaymentStatus.PENDING.name()))
                .andExpect(jsonPath("$.[0].newStatus").value(PaymentStatus.SUCCEEDED.name()))
                .andExpect(jsonPath("$.[0].changedAt").exists());
    }

    @Test
    void findStatusHistoryById_shouldReturnEmptyList() throws Exception {
        Long id = 20L;
        when(paymentService.findStatusHistoryById(id)).thenReturn(emptyList());

        when(paymentStatusHistoryResponseMapper.toResponseList(emptyList())).thenReturn(emptyList());

        mockMvc.perform(get("/api/v1/payments/{id}/status-history", id))
                .andExpect(status().isOk())

                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void updateStatus_shouldReturnNotFound_whenPaymentIdDoesNotExists() throws Exception {
        Long id = 20L;
        doThrow(new PaymentNotFoundException(id))
                .when(paymentService)
                .findStatusHistoryById(id);
        String errorMessage = "Payment with id `" + id + "` not found";

        mockMvc.perform(get("/api/v1/payments/{id}/status-history", id))
                .andExpect(status().isNotFound())

                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments/" + id + "/status-history"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest(name = "id={0} should be rejected")
    @ValueSource(longs = {-1L, 0L})
    void updateStatus_shouldReturnBadRequest_whenPaymentIdIsNotPositive(Long id) throws Exception {
        String errorMessage = "id: must be more than 0";

        mockMvc.perform(get("/api/v1/payments/{id}/status-history", id))
                .andExpect(status().isBadRequest())

                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(errorMessage))
                .andExpect(jsonPath("$.path").value("/api/v1/payments/" + id + "/status-history"))
                .andExpect(jsonPath("$.timestamp").exists());
    }
}
