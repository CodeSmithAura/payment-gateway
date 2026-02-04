package com.paymentgateway.service;

import com.paymentgateway.iso8583.AcquirerClient;
import com.paymentgateway.iso8583.ISO8583MessageBuilder;
import com.paymentgateway.model.*;
import com.paymentgateway.repository.AuditLogRepository;
import com.paymentgateway.repository.TransactionRepository;
import com.paymentgateway.util.CardMaskingUtil;
import com.paymentgateway.util.CorrelationIdGenerator;
import org.jpos.iso.ISOMsg;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import org.mockito.quality.Strictness;
import org.mockito.junit.jupiter.MockitoSettings;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)  
class PaymentServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private AuditLogRepository auditLogRepository;

    @Mock
    private ISO8583MessageBuilder messageBuilder;

    @Mock
    private AcquirerClient acquirerClient;

    @Mock
    private CardMaskingUtil cardMaskingUtil;

    @Mock
    private CorrelationIdGenerator correlationIdGenerator;

    @InjectMocks
    private PaymentService paymentService;

    private PaymentAuthorizationRequest authRequest;
    private Transaction transaction;

    @BeforeEach
    void setUp() {
        authRequest = new PaymentAuthorizationRequest();
        authRequest.setCardNumber("4111111111111111");
        authRequest.setCvv("123");
        authRequest.setExpiryDate("1225");
        authRequest.setAmount(new BigDecimal("100.00"));
        authRequest.setCurrency("USD");
        authRequest.setMerchantId("MERCHANT001");
        authRequest.setTerminalId("TERM001");

        transaction = Transaction.builder()
                .correlationId("TEST-123")
                .maskedCardNumber("411111******1111")
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .type(TransactionType.AUTHORIZATION)
                .status(TransactionStatus.PENDING)
                .build();
    }

    @Test
    void authorizePayment_Success() throws Exception {
        // Arrange
        when(correlationIdGenerator.generate()).thenReturn("TEST-123");
        when(cardMaskingUtil.isValidCardNumber(anyString())).thenReturn(true);
        when(cardMaskingUtil.maskCardNumber(anyString())).thenReturn("411111******1111");
        when(transactionRepository.save(any(Transaction.class))).thenReturn(transaction);
        
        ISOMsg isoRequest = mock(ISOMsg.class);
        ISOMsg isoResponse = mock(ISOMsg.class);
        
        when(messageBuilder.buildAuthorizationRequest(anyString(), anyString(), anyString(), 
                anyString(), anyString(), anyString())).thenReturn(isoRequest);
        when(acquirerClient.sendMessage(any(ISOMsg.class), anyString())).thenReturn(isoResponse);
        when(messageBuilder.getResponseCode(isoResponse)).thenReturn("00");
        when(messageBuilder.getAuthorizationCode(isoResponse)).thenReturn("AUTH123");

        // Act
        PaymentResponse response = paymentService.authorizePayment(authRequest);

        // Assert
        assertNotNull(response);
        assertEquals("TEST-123", response.getCorrelationId());
        verify(transactionRepository, atLeastOnce()).save(any(Transaction.class));
        verify(auditLogRepository, atLeastOnce()).save(any(AuditLog.class));
    }

@Test
void authorizePayment_InvalidCard() {
    // Arrange
    when(correlationIdGenerator.generate()).thenReturn("TEST-123");
    when(cardMaskingUtil.isValidCardNumber(anyString())).thenReturn(false);
    when(cardMaskingUtil.maskCardNumber(anyString())).thenReturn("****");
    
    Transaction declinedTx = Transaction.builder()
            .correlationId("TEST-123")
            .maskedCardNumber("****")
            .amount(authRequest.getAmount())
            .currency(authRequest.getCurrency())
            .type(TransactionType.AUTHORIZATION)
            .status(TransactionStatus.DECLINED)
            .responseCode("05")
            .responseMessage("Invalid card number")
            .build();
    
    when(transactionRepository.save(any(Transaction.class))).thenReturn(declinedTx);
    when(auditLogRepository.save(any(AuditLog.class))).thenReturn(new AuditLog());

    // Act
    PaymentResponse response = paymentService.authorizePayment(authRequest);

    // Assert
    assertNotNull(response);
    assertEquals("05", response.getResponseCode());
    assertEquals(TransactionStatus.DECLINED, response.getStatus());
    verify(transactionRepository, times(1)).save(any(Transaction.class));
    verify(auditLogRepository, times(2)).save(any(AuditLog.class));
}

    @Test
    void getTransactionStatus_Found() {
        // Arrange
        when(transactionRepository.findByCorrelationId("TEST-123"))
                .thenReturn(Optional.of(transaction));

        // Act
        PaymentResponse response = paymentService.getTransactionStatus("TEST-123");

        // Assert
        assertNotNull(response);
        assertEquals("TEST-123", response.getCorrelationId());
    }

    @Test
    void getTransactionStatus_NotFound() {
        // Arrange
        when(transactionRepository.findByCorrelationId("INVALID"))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(IllegalArgumentException.class, 
                () -> paymentService.getTransactionStatus("INVALID"));
    }
}
