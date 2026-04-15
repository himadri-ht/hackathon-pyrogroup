package com.telecom.gateway.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChargeRequest {
    
    @NotBlank(message = "MSISDN is required")
    @Pattern(regexp = "^[0-9]{10,15}$", message = "MSISDN must be 10-15 digits")
    private String msisdn;
    
    private Integer serviceIdentifier;
    private Integer ratingGroup;
    private Long requestedUnits;
}
