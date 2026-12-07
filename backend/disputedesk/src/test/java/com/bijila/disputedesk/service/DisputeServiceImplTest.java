package com.bijila.disputedesk.service;

import com.bijila.disputedesk.dto.DisputeAnalysis;
import com.bijila.disputedesk.dto.DisputeRequest;
import com.bijila.disputedesk.dto.DisputeResponse;
import com.bijila.disputedesk.entity.Transaction;
import com.bijila.disputedesk.enums.DisputeCategory;
import com.bijila.disputedesk.enums.RecommendedAction;
import com.bijila.disputedesk.enums.Urgency;
import com.bijila.disputedesk.enums.Verdict;
import com.bijila.disputedesk.service.impl.DisputeServiceImpl;
import com.bijila.disputedesk.service.impl.ActionServiceImpl;
import com.bijila.disputedesk.repository.TransactionRepository;
import com.bijila.disputedesk.validator.DisputeAnalysisValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DisputeServiceImplTest {

    private ChatClient chatClient;
    private ChatClient.ChatClientRequestSpec requestSpec;
    private ChatClient.CallResponseSpec responseSpec;
    private TransactionRepository repository;
    private DisputeAnalysisValidator validator;

    @BeforeEach
    void setUp() {
        chatClient = mock(ChatClient.class);
        requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        responseSpec = mock(ChatClient.CallResponseSpec.class);
        repository = mock(TransactionRepository.class);
        validator = new DisputeAnalysisValidator(repository);

        when(chatClient.prompt(any(Prompt.class))).thenReturn(requestSpec);
        when(requestSpec.tools(any())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(responseSpec);
    }

    private DisputeServiceImpl service(int maxAttempts) {
        return new DisputeServiceImpl(chatClient,
                "prompts/analyze-v2.st", validator, maxAttempts, repository, new ActionServiceImpl());
    }

    private DisputeAnalysis validAnalysis() {
        return new DisputeAnalysis("Amazon", new BigDecimal("89.99"),
                LocalDate.of(2026, 11, 3), DisputeCategory.DUPLICATE_CHARGE,
                Urgency.MEDIUM, Verdict.CONFIRMED_DUPLICATE,
                List.of(1L, 2L), "Duplicate charge confirmed");
    }

    @Test
    void validOnFirstTryUsesOneAttempt() {
        Transaction first = new Transaction("C001", "Amazon", BigDecimal.valueOf(89.99),
                LocalDate.of(2026, 11, 3), "COMPLETED");
        Transaction second = new Transaction("C001", "Amazon", BigDecimal.valueOf(89.99),
                LocalDate.of(2026, 11, 3), "COMPLETED");
        first.setId(1L);
        second.setId(2L);
        when(repository.findById(1L)).thenReturn(Optional.of(first));
        when(repository.findById(2L)).thenReturn(Optional.of(second));
        when(responseSpec.entity(DisputeAnalysis.class)).thenReturn(validAnalysis());

        DisputeResponse result = service(2).analyze(new DisputeRequest("C001", "Amazon charged twice"));

        assertEquals(1, result.attempts());
        assertEquals(Verdict.CONFIRMED_DUPLICATE, result.verdict());
        assertEquals(RecommendedAction.REFUND_DUPLICATE, result.recommendedAction());
        assertEquals("analyze-v2", result.promptVersion());
        assertTrue(result.durationMs() >= 0);
    }

    @Test
    void invalidFirstThenValidUsesTwoAttempts() {
        Transaction first = new Transaction("C001", "Amazon", BigDecimal.valueOf(89.99),
                LocalDate.of(2026, 11, 3), "COMPLETED");
        Transaction second = new Transaction("C001", "Amazon", BigDecimal.valueOf(89.99),
                LocalDate.of(2026, 11, 3), "COMPLETED");
        first.setId(1L);
        second.setId(2L);
        when(repository.findById(1L)).thenReturn(Optional.of(first));
        when(repository.findById(2L)).thenReturn(Optional.of(second));

        DisputeAnalysis invalid = new DisputeAnalysis("Amazon", new BigDecimal("89.99"),
                LocalDate.of(2026, 11, 3), DisputeCategory.DUPLICATE_CHARGE,
                Urgency.MEDIUM, Verdict.CONFIRMED_DUPLICATE, List.of(1L), "Invalid");
        when(responseSpec.entity(DisputeAnalysis.class)).thenReturn(invalid, validAnalysis());

        DisputeResponse result = service(2).analyze(new DisputeRequest("C001", "Amazon charged twice"));

        assertEquals(2, result.attempts());
        assertEquals(Verdict.CONFIRMED_DUPLICATE, result.verdict());
    }

    @Test
    void invalidTwiceReturnsNeedsReview() {
        DisputeAnalysis invalid = new DisputeAnalysis("Amazon", new BigDecimal("-1"),
                LocalDate.of(2026, 11, 3), null, Urgency.MEDIUM,
                null, List.of(), "Bad");
        when(responseSpec.entity(DisputeAnalysis.class)).thenReturn(invalid);

        DisputeResponse result = service(2).analyze(new DisputeRequest("C001", "Invalid complaint"));

        assertEquals(2, result.attempts());
        assertEquals(Verdict.NEEDS_REVIEW, result.verdict());
        assertEquals(RecommendedAction.ESCALATE_TO_HUMAN, result.recommendedAction());
        assertTrue(result.matchedTransactionIds().isEmpty());
        assertEquals("Sent to human review: the AI answer did not pass validation.", result.explanation());
        assertEquals("analyze-v2", result.promptVersion());
        assertTrue(result.durationMs() >= 0);
    }

    @Test
    void llmFailureReturnsGenericExplanation() {
        when(responseSpec.entity(DisputeAnalysis.class))
                .thenThrow(new RuntimeException("secret provider diagnostic"));

        DisputeResponse result = service(2).analyze(new DisputeRequest("C001", "Complaint"));

        assertEquals(2, result.attempts());
        assertEquals("Sent to human review: the AI service could not complete the analysis.",
                result.explanation());
        assertTrue(!result.explanation().contains("secret provider diagnostic"));
        verify(responseSpec, times(2)).entity(DisputeAnalysis.class);
    }

    @Test
    void authenticationFailureDoesNotRetry() {
        when(responseSpec.entity(DisputeAnalysis.class))
                .thenThrow(new HttpClientErrorException(HttpStatus.UNAUTHORIZED, "Unauthorized"));

        DisputeResponse result = service(2).analyze(new DisputeRequest("C001", "Complaint"));

        assertEquals(1, result.attempts());
        assertEquals("Sent to human review: the AI service could not complete the analysis.",
                result.explanation());
        verify(responseSpec, times(1)).entity(DisputeAnalysis.class);
    }

    @Test
    void matchedIdBelongingToAnotherCustomerIsRejected() {
        Transaction other = new Transaction("C002", "Amazon", BigDecimal.valueOf(89.99),
                LocalDate.of(2026, 11, 3), "COMPLETED");
        other.setId(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(other));

        DisputeAnalysis invalid = new DisputeAnalysis("Amazon", new BigDecimal("89.99"),
                LocalDate.of(2026, 11, 3), DisputeCategory.DUPLICATE_CHARGE,
                Urgency.MEDIUM, Verdict.CONFIRMED_DUPLICATE,
                List.of(1L, 1L), "Wrong customer");
        when(responseSpec.entity(DisputeAnalysis.class)).thenReturn(invalid);

        DisputeResponse result = service(1).analyze(new DisputeRequest("C001", "Amazon charged twice"));

        assertEquals(Verdict.NEEDS_REVIEW, result.verdict());
        assertEquals("Sent to human review: the AI answer did not pass validation.", result.explanation());
    }
}
