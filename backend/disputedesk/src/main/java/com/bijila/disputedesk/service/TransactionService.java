package com.bijila.disputedesk.service;

import com.bijila.disputedesk.dto.TransactionResponse;

import java.util.List;

public interface TransactionService {
    List<TransactionResponse> getTransactions(String customerId);
}
