package com.bijila.disputedesk.service.impl;

import com.bijila.disputedesk.dto.DisputeAnalysis;
import com.bijila.disputedesk.dto.DisputeResponse;
import com.bijila.disputedesk.dto.DisputeRequest;
import com.bijila.disputedesk.enums.Verdict;
import com.bijila.disputedesk.repository.TransactionRepository;
import com.bijila.disputedesk.service.DisputeService;
import com.bijila.disputedesk.tools.TransactionTools;
import com.bijila.disputedesk.validator.DisputeAnalysisValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DisputeServiceImpl implements DisputeService {

    private static final Logger log = LoggerFactory.getLogger(DisputeServiceImpl.class);

    private final ChatClient chatClient;
    private final String promptFile;
    private final DisputeAnalysisValidator validator;
    private final int maxAttempts;
    private final TransactionRepository transactionRepository;

    public DisputeServiceImpl(ChatClient chatClient,
                              @Value("${disputedesk.ai.prompt-file}") String promptFile,
                              DisputeAnalysisValidator validator,
                              @Value("${disputedesk.ai.max-attempts:2}") int maxAttempts,
                              TransactionRepository transactionRepository) {
        this.chatClient = chatClient;
        this.promptFile = promptFile;
        this.validator = validator;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.transactionRepository = transactionRepository;
    }

    @Override
    public DisputeResponse analyze(DisputeRequest request) {
        String previousComplaint = request.text();
        String reason = "No valid response received";

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            List<String> errors;

            try {
                log.info("Using prompt file: {}", promptFile);
                PromptTemplate promptTemplate = new PromptTemplate(new ClassPathResource(promptFile));
                var prompt = promptTemplate.create(java.util.Map.of(
                        "complaint", previousComplaint,
                        "today", java.time.LocalDate.now().toString()));
                DisputeAnalysis analysis = chatClient.prompt(prompt)
                        .tools(new TransactionTools(transactionRepository, request.customerId()))
                        .call()
                        .entity(DisputeAnalysis.class);

                errors = validator.validate(request, analysis);
                if (errors.isEmpty()) {
                    List<Long> matchedIds = analysis.matchedTransactionIds() == null
                            ? List.of()
                            : analysis.matchedTransactionIds();
                    return new DisputeResponse(analysis.merchant(), analysis.amount(), analysis.transactionDate(),
                            analysis.category(), analysis.urgency(), analysis.verdict(), matchedIds,
                            analysis.explanation(), attempt);
                }

                reason = String.join("; ", errors);
            } catch (RuntimeException exception) {
                errors = List.of("LLM call or response parsing failed: " + exception.getMessage());
                reason = String.join("; ", errors);
            }

            log.warn("Dispute analysis attempt {} failed: {}", attempt, reason);

            if (attempt < maxAttempts) {
                previousComplaint = request.text()
                        + "\nYour previous answer was invalid because: " + reason
                        + ". Fix these problems.";
            }
        }

        return new DisputeResponse(null, null, null, null, null, Verdict.NEEDS_REVIEW,
                List.of(), "Sent to human review: " + reason, maxAttempts);
    }
}
