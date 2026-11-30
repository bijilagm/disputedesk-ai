package com.bijila.disputedesk.tools;

import com.bijila.disputedesk.entity.Transaction;
import com.bijila.disputedesk.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Tools the LLM can call during a dispute analysis.
 * Created per request: the customerId comes from the request, never from the LLM,
 * so the AI can only see the requesting customer's transactions.
 */
public class TransactionTools {

    private static final Logger log = LoggerFactory.getLogger(TransactionTools.class);

    private final TransactionRepository repository;
    private final String customerId;

    public TransactionTools(TransactionRepository repository, String customerId) {
        this.repository = repository;
        this.customerId = customerId;
    }

    /** Only the fields the AI needs to see. */
    public record TransactionInfo(Long id, String merchant, BigDecimal amount,
                                  LocalDate transactionDate, String status) {}

    @Tool(description = "Find the current customer's transactions where the merchant name contains the given text. "
            + "Returns each transaction's id, merchant, amount, date and status.")
    public List<TransactionInfo> findTransactions(
            @ToolParam(description = "Merchant name or part of it, for example 'Amazon'") String merchant) {

        List<TransactionInfo> results = repository
                .findByCustomerIdAndMerchantContainingIgnoreCase(customerId, merchant)
                .stream()
                .map(t -> new TransactionInfo(t.getId(), t.getMerchant(), t.getAmount(),
                        t.getTransactionDate(), t.getStatus()))
                .toList();

        log.info("Tool called: customer={}, merchant={}, results={}", customerId, merchant, results.size());
        return results;
    }
}