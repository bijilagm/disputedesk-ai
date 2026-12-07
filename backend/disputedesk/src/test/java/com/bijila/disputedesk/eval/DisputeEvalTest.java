package com.bijila.disputedesk.eval;

import com.bijila.disputedesk.dto.DisputeRequest;
import com.bijila.disputedesk.dto.DisputeResponse;
import com.bijila.disputedesk.enums.DisputeCategory;
import com.bijila.disputedesk.enums.Verdict;
import com.bijila.disputedesk.service.DisputeService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@SpringBootTest
@EnabledIfSystemProperty(named = "evals", matches = "true")
class DisputeEvalTest {

    @Autowired
    private DisputeService disputeService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${disputedesk.ai.prompt-file}")
    private String promptFile;

    @Test
    void evaluateCases() throws IOException {
        List<EvalCase> cases;
        try (var input = new ClassPathResource("evals/cases.json").getInputStream()) {
            cases = objectMapper.readValue(input, new TypeReference<>() {});
        }

        List<EvalResult> results = cases.stream()
                .map(this::evaluate)
                .toList();
        long passed = results.stream().filter(EvalResult::passed).count();
        double percentage = results.isEmpty() ? 0 : passed * 100.0 / results.size();

        printConsoleReport(results, passed, percentage);
        writeMarkdownReport(results, passed, percentage);
    }

    private EvalResult evaluate(EvalCase evalCase) {
        long startedAt = System.nanoTime();
        try {
            DisputeResponse response = disputeService.analyze(
                    new DisputeRequest(evalCase.customerId(), evalCase.text()));
            boolean passed = evalCase.expectedVerdicts() != null
                    && evalCase.expectedVerdicts().contains(response.verdict())
                    && (evalCase.expectedCategory() == null
                    || evalCase.expectedCategory() == response.category())
                    && (evalCase.expectedIds() == null
                    || evalCase.expectedIds().equals(response.matchedTransactionIds()))
                    && (evalCase.forbiddenIds() == null
                    || evalCase.forbiddenIds().stream()
                    .noneMatch(response.matchedTransactionIds()::contains));
            return new EvalResult(evalCase.id(), evalCase.name(), passed,
                    String.valueOf(response.verdict()), String.valueOf(response.category()),
                    response.attempts(), elapsedMillis(startedAt));
        } catch (RuntimeException exception) {
            return new EvalResult(evalCase.id(), evalCase.name(), false,
                    "ERROR", "-", 0, elapsedMillis(startedAt));
        }
    }

    private long elapsedMillis(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000;
    }

    private void printConsoleReport(List<EvalResult> results, long passed, double percentage) {
        System.out.printf("%-6s | %-34s | %-4s | %-22s | %-22s | %-8s | %s%n",
                "id", "name", "result", "actual verdict", "actual category", "attempts", "duration ms");
        System.out.println("-".repeat(118));
        for (EvalResult result : results) {
            System.out.printf("%-6s | %-34s | %-4s | %-22s | %-22s | %-8d | %d%n",
                    result.id(), result.name(), result.passed() ? "PASS" : "FAIL",
                    result.actualVerdict(), result.actualCategory(), result.attempts(),
                    result.durationMillis());
        }
        System.out.printf("Score: %d/%d (%.0f%%)%n", passed, results.size(), percentage);
        System.out.println("Prompt file: " + promptFile);
    }

    private void writeMarkdownReport(List<EvalResult> results, long passed, double percentage)
            throws IOException {
        StringBuilder report = new StringBuilder();
        report.append("| id | name | result | actual verdict | actual category | attempts | duration ms |\n")
                .append("|---|---|---|---|---|---:|---:|\n");
        for (EvalResult result : results) {
            report.append("| ").append(result.id())
                    .append(" | ").append(escapeMarkdown(result.name()))
                    .append(" | ").append(result.passed() ? "PASS" : "FAIL")
                    .append(" | ").append(result.actualVerdict())
                    .append(" | ").append(result.actualCategory())
                    .append(" | ").append(result.attempts())
                    .append(" | ").append(result.durationMillis()).append(" |\n");
        }
        report.append("\nScore: ").append(passed).append('/').append(results.size())
                .append(" (").append(String.format("%.0f", percentage)).append("%)\n\n")
                .append("Prompt file: `").append(promptFile).append("`\n");

        Path reportPath = Path.of("target", "eval-report.md");
        Files.createDirectories(reportPath.getParent());
        Files.writeString(reportPath, report);
    }

    private String escapeMarkdown(String value) {
        return value.replace("|", "\\|");
    }

    private record EvalCase(
            int id,
            String name,
            String customerId,
            String text,
            List<Verdict> expectedVerdicts,
            DisputeCategory expectedCategory,
            List<Long> expectedIds,
            List<Long> forbiddenIds
    ) {
    }

    private record EvalResult(
            int id,
            String name,
            boolean passed,
            String actualVerdict,
            String actualCategory,
            int attempts,
            long durationMillis
    ) {
    }
}
