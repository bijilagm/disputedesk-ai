package com.bijila.disputedesk.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionResponse(
        Long id,
        String merchant,
        BigDecimal amount,
        LocalDate transactionDate,
        String status
) {
}
