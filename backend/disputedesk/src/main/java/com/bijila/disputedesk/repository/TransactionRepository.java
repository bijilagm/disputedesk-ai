package com.bijila.disputedesk.repository;

import com.bijila.disputedesk.entity.Transaction;

import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigDecimal;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    List<Transaction> findByCustomerIdAndAmount(String customerId, BigDecimal amount);
    List<Transaction> findByCustomerIdAndMerchantContainingIgnoreCase(String customerId, String merchant);
    List<Transaction> findByCustomerIdOrderByTransactionDateDesc(String customerId);
}
