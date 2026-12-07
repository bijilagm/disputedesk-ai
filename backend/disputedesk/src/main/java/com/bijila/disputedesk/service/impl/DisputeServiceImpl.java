package com.bijila.disputedesk.service.impl;

import com.bijila.disputedesk.dto.DisputeAnalysis;
import com.bijila.disputedesk.dto.DisputeResponse;
import com.bijila.disputedesk.dto.DisputeRequest;
import com.bijila.disputedesk.enums.RecommendedAction;
import com.bijila.disputedesk.enums.Verdict;
import com.bijila.disputedesk.repository.TransactionRepository;
import com.bijila.disputedesk.service.ActionService;
import com.bijila.disputedesk.service.DisputeService;
import com.bijila.disputedesk.tools.TransactionTools;
import com.bijila.disputedesk.validator.DisputeAnalysisValidator;
import com.openai.errors.OpenAIServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.util.List;

@Service
public class DisputeServiceImpl implements DisputeService {

    private static final Logger log = LoggerFactory.getLogger(DisputeServiceImpl.class);

    private final ChatClient chatClient;
    private final String promptFile;
    private final DisputeAnalysisValidator validator;
    private final int maxAttempts;
    private final TransactionRepository transactionRepository;
    private final ActionService actionService;
    private final String promptVersion;

    public DisputeServiceImpl(ChatClient chatClient,
                              @Value("${disputedesk.ai.prompt-file}") String promptFile,
                              DisputeAnalysisValidator validator,
                              @Value("${disputedesk.ai.max-attempts:2}") int maxAttempts,
                              TransactionRepository transactionRepository,
                              ActionService actionService) {
        this.chatClient = chatClient;
        this.promptFile = promptFile;
        this.validator = validator;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.transactionRepository = transactionRepository;
        this.actionService = actionService;
        this.promptVersion = getPromptVersion(promptFile);
    }

    @Override
    public DisputeResponse analyze(DisputeRequest request) {
        long startedAt = System.nanoTime();
        String previousComplaint = request.text();
        String fallbackMessage = "the AI answer did not pass validation.";
        int attempts = 0;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            attempts = attempt;
            DisputeAnalysis analysis;

            try {
                log.info("Using prompt file: {}", promptFile);
                PromptTemplate promptTemplate = new PromptTemplate(new ClassPathResource(promptFile));
                var prompt = promptTemplate.create(java.util.Map.of(
                        "complaint", previousComplaint,
                        "today", java.time.LocalDate.now().toString()));
                analysis = chatClient.prompt(prompt)
                        .tools(new TransactionTools(transactionRepository, request.customerId()))
                        .call()
                        .entity(DisputeAnalysis.class);
            } catch (RuntimeException exception) {
                log.error("LLM call failed for customerId {}", request.customerId(), exception);
                fallbackMessage = "the AI service could not complete the analysis.";
                if (isAuthenticationError(exception)) {
                    break;
                }
                if (attempt < maxAttempts) {
                    previousComplaint = request.text()
                            + "\nYour previous answer could not be processed. Please try again.";
                }
                continue;
            }

            List<String> errors = analysis == null
                    ? List.of("AI response must not be null")
                    : validator.validate(request, analysis);
            if (errors.isEmpty()) {
                List<Long> matchedIds = analysis.matchedTransactionIds() == null
                        ? List.of()
                        : analysis.matchedTransactionIds();
                RecommendedAction recommendedAction = actionService.decide(analysis);
                return new DisputeResponse(analysis.merchant(), analysis.amount(), analysis.transactionDate(),
                        analysis.category(), analysis.urgency(), analysis.verdict(), matchedIds,
                        analysis.explanation(), recommendedAction, attempt, promptVersion,
                        elapsedMillis(startedAt));
            }

            String reason = String.join("; ", errors);
            log.warn("Dispute analysis attempt {} failed validation: {}", attempt, reason);
            fallbackMessage = "the AI answer did not pass validation.";
            if (attempt < maxAttempts) {
                previousComplaint = request.text()
                        + "\nYour previous answer was invalid because: " + reason
                        + ". Fix these problems.";
            }
        }

        DisputeAnalysis fallback = new DisputeAnalysis(null, null, null, null, null,
                Verdict.NEEDS_REVIEW, List.of(), "Sent to human review: " + fallbackMessage);
        RecommendedAction recommendedAction = actionService.decide(fallback);
        return new DisputeResponse(null, null, null, null, null, fallback.verdict(),
                List.of(), fallback.explanation(), recommendedAction, attempts, promptVersion,
                elapsedMillis(startedAt));
    }

    private String getPromptVersion(String promptFile) {
        int separator = Math.max(promptFile.lastIndexOf('/'), promptFile.lastIndexOf('\\'));
        String fileName = promptFile.substring(separator + 1);
        int extension = fileName.lastIndexOf('.');
        return extension < 0 ? fileName : fileName.substring(0, extension);
    }

    private long elapsedMillis(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000;
    }

    private boolean isAuthenticationError(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof OpenAIServiceException openAIException
                    && openAIException.statusCode() == 401) {
                return true;
            }
            if (cause instanceof RestClientResponseException responseException
                    && responseException.getStatusCode().value() == 401) {
                return true;
            }
            if (cause instanceof WebClientResponseException responseException
                    && responseException.getStatusCode().value() == 401) {
                return true;
            }
        }
        return false;
    }
}
