package com.bijila.disputedesk.validator;

import com.bijila.disputedesk.dto.DisputeAnalysis;
import com.bijila.disputedesk.dto.DisputeRequest;
import com.bijila.disputedesk.enums.Verdict;
import com.bijila.disputedesk.repository.TransactionRepository;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class DisputeAnalysisValidator {

    private final TransactionRepository transactionRepository;

    public DisputeAnalysisValidator(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    public List<String> validate(DisputeRequest request, DisputeAnalysis analysis) {
        List<String> errors = new ArrayList<>();

        if (analysis.verdict() == null) {
            errors.add("verdict must not be null");
        }
        if (analysis.category() == null) {
            errors.add("category must not be null");
        }
        if (analysis.amount() != null && analysis.amount().signum() <= 0) {
            errors.add("amount must be positive");
        }

        List<Long> ids = analysis.matchedTransactionIds();
        if (ids != null) {
            for (Long id : ids) {
                if (id == null) {
                    errors.add("matchedTransactionIds contains a null id");
                    continue;
                }

                var transaction = transactionRepository.findById(id);
                if (transaction.isEmpty()) {
                    errors.add("matched transaction id " + id + " does not exist");
                } else if (!request.customerId().equals(transaction.get().getCustomerId())) {
                    errors.add("matched transaction id " + id + " belongs to another customer");
                }
            }
        }

        if (analysis.verdict() == Verdict.CONFIRMED_DUPLICATE
                && (ids == null || ids.size() < 2)) {
            errors.add("CONFIRMED_DUPLICATE requires at least 2 matched transaction ids");
        }

        return errors;
    }
}
