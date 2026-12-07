package com.bijila.disputedesk.service;

import com.bijila.disputedesk.dto.DisputeAnalysis;
import com.bijila.disputedesk.enums.DisputeCategory;
import com.bijila.disputedesk.enums.RecommendedAction;
import com.bijila.disputedesk.enums.Verdict;
import com.bijila.disputedesk.service.impl.ActionServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ActionServiceImplTest {

    private final ActionServiceImpl service = new ActionServiceImpl();

    @Test
    void decidesActionForEachVerdict() {
        assertEquals(RecommendedAction.REFUND_DUPLICATE,
                service.decide(analysis(Verdict.CONFIRMED_DUPLICATE, DisputeCategory.DUPLICATE_CHARGE)));
        assertEquals(RecommendedAction.BLOCK_CARD_AND_INVESTIGATE,
                service.decide(analysis(Verdict.MATCH_FOUND, DisputeCategory.FRAUD)));
        assertEquals(RecommendedAction.SEND_TO_AGENT,
                service.decide(analysis(Verdict.MATCH_FOUND, DisputeCategory.OTHER)));
        assertEquals(RecommendedAction.INFORM_CUSTOMER_NO_MATCH,
                service.decide(analysis(Verdict.NO_MATCH, DisputeCategory.OTHER)));
        assertEquals(RecommendedAction.ESCALATE_TO_HUMAN,
                service.decide(analysis(Verdict.NEEDS_REVIEW, DisputeCategory.OTHER)));
    }

    private DisputeAnalysis analysis(Verdict verdict, DisputeCategory category) {
        return new DisputeAnalysis(null, null, null, category, null, verdict, List.of(), null);
    }
}
