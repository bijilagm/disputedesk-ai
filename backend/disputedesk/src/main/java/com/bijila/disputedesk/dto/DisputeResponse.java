package com.bijila.disputedesk.dto;

import com.bijila.disputedesk.enums.DisputeCategory;
import com.bijila.disputedesk.enums.RecommendedAction;
import com.bijila.disputedesk.enums.Urgency;
import com.bijila.disputedesk.enums.Verdict;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DisputeResponse(
        String merchant,
        BigDecimal amount,
        LocalDate transactionDate,
        DisputeCategory category,
        Urgency urgency,
        Verdict verdict,
        List<Long> matchedTransactionIds,
        String explanation,
        RecommendedAction recommendedAction,
        int attempts,
        String promptVersion,
        long durationMs
) {
}
