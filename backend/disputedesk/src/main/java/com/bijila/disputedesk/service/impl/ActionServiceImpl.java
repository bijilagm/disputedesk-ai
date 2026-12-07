package com.bijila.disputedesk.service.impl;

import com.bijila.disputedesk.dto.DisputeAnalysis;
import com.bijila.disputedesk.enums.DisputeCategory;
import com.bijila.disputedesk.enums.RecommendedAction;
import com.bijila.disputedesk.enums.Verdict;
import com.bijila.disputedesk.service.ActionService;
import org.springframework.stereotype.Service;

@Service
public class ActionServiceImpl implements ActionService {

    @Override
    public RecommendedAction decide(DisputeAnalysis analysis) {
        return switch (analysis.verdict()) {
            case CONFIRMED_DUPLICATE -> RecommendedAction.REFUND_DUPLICATE;
            case MATCH_FOUND -> analysis.category() == DisputeCategory.FRAUD
                    ? RecommendedAction.BLOCK_CARD_AND_INVESTIGATE
                    : RecommendedAction.SEND_TO_AGENT;
            case NO_MATCH -> RecommendedAction.INFORM_CUSTOMER_NO_MATCH;
            case NEEDS_REVIEW -> RecommendedAction.ESCALATE_TO_HUMAN;
        };
    }
}
