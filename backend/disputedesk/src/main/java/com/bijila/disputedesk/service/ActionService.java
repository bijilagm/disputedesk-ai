package com.bijila.disputedesk.service;

import com.bijila.disputedesk.dto.DisputeAnalysis;
import com.bijila.disputedesk.enums.RecommendedAction;

public interface ActionService {
    RecommendedAction decide(DisputeAnalysis analysis);
}
