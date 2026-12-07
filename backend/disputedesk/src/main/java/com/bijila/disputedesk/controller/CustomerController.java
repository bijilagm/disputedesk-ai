package com.bijila.disputedesk.controller;

import com.bijila.disputedesk.dto.TransactionResponse;
import com.bijila.disputedesk.service.TransactionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final TransactionService transactionService;

    public CustomerController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @GetMapping("/{customerId}/transactions")
    public List<TransactionResponse> getTransactions(@PathVariable String customerId) {
        return transactionService.getTransactions(customerId);
    }
}
