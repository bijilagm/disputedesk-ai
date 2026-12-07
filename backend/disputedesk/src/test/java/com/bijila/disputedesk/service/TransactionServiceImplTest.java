package com.bijila.disputedesk.service;

import com.bijila.disputedesk.dto.TransactionResponse;
import com.bijila.disputedesk.entity.Transaction;
import com.bijila.disputedesk.repository.TransactionRepository;
import com.bijila.disputedesk.service.impl.TransactionServiceImpl;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TransactionServiceImplTest {

    @Test
    void returnsCustomerTransactionsAsResponsesInRepositoryOrder() {
        TransactionRepository repository = mock(TransactionRepository.class);
        Transaction older = new Transaction("C001", "Cafe", new BigDecimal("12.50"),
                LocalDate.of(2026, 10, 1), "COMPLETED");
        older.setId(1L);
        Transaction newer = new Transaction("C001", "Market", new BigDecimal("30.00"),
                LocalDate.of(2026, 11, 1), "PENDING");
        newer.setId(2L);
        when(repository.findByCustomerIdOrderByTransactionDateDesc("C001"))
                .thenReturn(List.of(newer, older));

        List<TransactionResponse> result = new TransactionServiceImpl(repository).getTransactions("C001");

        assertEquals(List.of(
                new TransactionResponse(2L, "Market", new BigDecimal("30.00"),
                        LocalDate.of(2026, 11, 1), "PENDING"),
                new TransactionResponse(1L, "Cafe", new BigDecimal("12.50"),
                        LocalDate.of(2026, 10, 1), "COMPLETED")), result);
        verify(repository).findByCustomerIdOrderByTransactionDateDesc("C001");
    }
}
