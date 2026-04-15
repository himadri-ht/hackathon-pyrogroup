package com.telecom.gateway.controller;

import com.telecom.gateway.dto.ChargeRequest;
import com.telecom.gateway.dto.ChargeResponse;
import com.telecom.gateway.dto.ErrorResponse;
import com.telecom.gateway.service.ChargingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.async.DeferredResult;

import jakarta.validation.Valid;
import java.util.concurrent.TimeoutException;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Validated
public class ChargingController {
    
    private final ChargingService chargingService;
    private static final long DEFERRED_RESULT_TIMEOUT = 15000; // 15 seconds
    
    @PostMapping("/charge")
    public DeferredResult<ResponseEntity<?>> charge(@Valid @RequestBody ChargeRequest request) {
        log.info("Received charge request for MSISDN: {}", request.getMsisdn());
        
        DeferredResult<ResponseEntity<?>> deferredResult = new DeferredResult<>(DEFERRED_RESULT_TIMEOUT);
        
        // Set timeout handler
        deferredResult.onTimeout(() -> {
            log.error("Request timeout for MSISDN: {}", request.getMsisdn());
            deferredResult.setResult(ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT)
                    .body(ErrorResponse.builder()
                            .error("Gateway Timeout")
                            .message("Request processing exceeded timeout limit")
                            .status(HttpStatus.GATEWAY_TIMEOUT.value())
                            .timestamp(System.currentTimeMillis())
                            .build()));
        });
        
        // Check service availability
        if (!chargingService.isServiceAvailable()) {
            log.error("Diameter service unavailable");
            deferredResult.setResult(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ErrorResponse.builder()
                            .error("Service Unavailable")
                            .message("Diameter server is not connected")
                            .status(HttpStatus.SERVICE_UNAVAILABLE.value())
                            .timestamp(System.currentTimeMillis())
                            .build()));
            return deferredResult;
        }
        
        // Process charge asynchronously
        chargingService.processCharge(request)
                .thenAccept(response -> {
                    if (response.getResultCode() == 2001) {
                        deferredResult.setResult(ResponseEntity.ok(response));
                    } else {
                        deferredResult.setResult(ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(response));
                    }
                })
                .exceptionally(throwable -> {
                    log.error("Error processing charge request", throwable);
                    
                    HttpStatus status;
                    String error;
                    
                    if (throwable.getCause() instanceof TimeoutException) {
                        status = HttpStatus.GATEWAY_TIMEOUT;
                        error = "Gateway Timeout";
                    } else {
                        status = HttpStatus.SERVICE_UNAVAILABLE;
                        error = "Service Unavailable";
                    }
                    
                    deferredResult.setResult(ResponseEntity.status(status)
                            .body(ErrorResponse.builder()
                                    .error(error)
                                    .message(throwable.getMessage())
                                    .status(status.value())
                                    .timestamp(System.currentTimeMillis())
                                    .build()));
                    return null;
                });
        
        return deferredResult;
    }
    
    @GetMapping("/health")
    public ResponseEntity<?> health() {
        boolean available = chargingService.isServiceAvailable();
        int pendingRequests = chargingService.getPendingRequests();
        
        return ResponseEntity.ok()
                .body(new HealthResponse(
                        available ? "UP" : "DOWN",
                        available,
                        pendingRequests
                ));
    }
    
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(Exception e) {
        log.error("Unhandled exception", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.builder()
                        .error("Internal Server Error")
                        .message(e.getMessage())
                        .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                        .timestamp(System.currentTimeMillis())
                        .build());
    }
    
    record HealthResponse(String status, boolean diameterConnected, int pendingRequests) {}
}
