package com.telecom.gateway.service;

import com.telecom.diameter.avp.AVP;
import com.telecom.diameter.codec.DiameterCodec;
import com.telecom.diameter.model.DiameterMessage;
import com.telecom.diameter.protocol.DiameterConstants;
import com.telecom.gateway.client.AsyncDiameterClient;
import com.telecom.gateway.dto.ChargeRequest;
import com.telecom.gateway.dto.ChargeResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChargingService {
    
    private final AsyncDiameterClient diameterClient;
    
    public CompletableFuture<ChargeResponse> processCharge(ChargeRequest request) {
        long startTime = System.currentTimeMillis();
        
        log.info("Processing charge request for MSISDN: {}", request.getMsisdn());
        
        if (!diameterClient.isConnected()) {
            log.error("Diameter client is not connected");
            CompletableFuture<ChargeResponse> failedFuture = new CompletableFuture<>();
            failedFuture.completeExceptionally(
                new RuntimeException("Diameter server unavailable"));
            return failedFuture;
        }
        
        return diameterClient.sendCreditControlRequest(request.getMsisdn())
                .thenApply(diameterResponse -> {
                    long processingTime = System.currentTimeMillis() - startTime;
                    return convertToChargeResponse(diameterResponse, processingTime);
                })
                .exceptionally(throwable -> {
                    long processingTime = System.currentTimeMillis() - startTime;
                    log.error("Failed to process charge request", throwable);
                    
                    return ChargeResponse.builder()
                            .resultCode(5012) // DIAMETER_UNABLE_TO_DELIVER
                            .resultMessage("Failed to process charge: " + throwable.getMessage())
                            .processingTimeMs(processingTime)
                            .build();
                });
    }
    
    private ChargeResponse convertToChargeResponse(DiameterMessage diameterResponse, long processingTime) {
        AVP sessionIdAvp = diameterResponse.getAVP(DiameterConstants.AVP_SESSION_ID);
        String sessionId = sessionIdAvp != null ? DiameterCodec.getStringValue(sessionIdAvp) : null;
        
        AVP resultCodeAvp = diameterResponse.getAVP(DiameterConstants.AVP_RESULT_CODE);
        Integer resultCode = resultCodeAvp != null ? DiameterCodec.getIntegerValue(resultCodeAvp) : null;
        
        String resultMessage = getResultMessage(resultCode);
        
        log.info("Received CCA - Session: {}, Result Code: {}, Processing Time: {}ms", 
                sessionId, resultCode, processingTime);
        
        return ChargeResponse.builder()
                .sessionId(sessionId)
                .resultCode(resultCode != null ? resultCode : 0)
                .resultMessage(resultMessage)
                .processingTimeMs(processingTime)
                .hopByHopId(String.valueOf(diameterResponse.getHeader().getHopByHopId()))
                .build();
    }
    
    private String getResultMessage(Integer resultCode) {
        if (resultCode == null) {
            return "Unknown";
        }
        
        return switch (resultCode) {
            case DiameterConstants.RESULT_CODE_SUCCESS -> "Success";
            case DiameterConstants.RESULT_CODE_COMMAND_UNSUPPORTED -> "Command Unsupported";
            case DiameterConstants.RESULT_CODE_UNABLE_TO_DELIVER -> "Unable to Deliver";
            case DiameterConstants.RESULT_CODE_TOO_BUSY -> "Too Busy";
            default -> "Result Code: " + resultCode;
        };
    }
    
    public boolean isServiceAvailable() {
        return diameterClient.isConnected();
    }
    
    public int getPendingRequests() {
        return diameterClient.getPendingRequestsCount();
    }
}
