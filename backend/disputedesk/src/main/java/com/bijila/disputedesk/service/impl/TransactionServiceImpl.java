package com.bijila.disputedesk.service.impl;

import com.bijila.disputedesk.dto.TransactionResponse;
import com.bijila.disputedesk.repository.TransactionRepository;
import com.bijila.disputedesk.service.TransactionService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TransactionServiceImpl implements TransactionService {

    private final TransactionRepository transactionRepository;

    public TransactionServiceImpl(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Override
    public List<TransactionResponse> getTransactions(String customerId) {
        return transactionRepository.findByCustomerIdOrderByTransactionDateDesc(customerId).stream()
                .map(transaction -> new TransactionResponse(
                        transaction.getId(),
                        transaction.getMerchant(),
                        transaction.getAmount(),
                        transaction.getTransactionDate(),
                        transaction.getStatus()))
                .toList();
    }
}
