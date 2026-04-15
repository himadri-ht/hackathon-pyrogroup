package com.telecom.gateway.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChargeResponse {
    private String sessionId;
    private int resultCode;
    private String resultMessage;
    private Long grantedUnits;
    private long processingTimeMs;
    private String hopByHopId;
}
