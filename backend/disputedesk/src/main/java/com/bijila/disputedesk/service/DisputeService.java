package com.bijila.disputedesk.service;

import com.bijila.disputedesk.dto.DisputeResponse;
import com.bijila.disputedesk.dto.DisputeRequest;

public interface DisputeService {
    DisputeResponse analyze(DisputeRequest request);
}
