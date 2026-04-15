package com.telecom.diameter.model;

import com.telecom.diameter.avp.AVP;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiameterMessage {
    private DiameterHeader header;
    
    @Builder.Default
    private List<AVP> avps = new ArrayList<>();
    
    public void addAVP(AVP avp) {
        avps.add(avp);
    }
    
    public AVP getAVP(int code) {
        return avps.stream()
                .filter(avp -> avp.getCode() == code)
                .findFirst()
                .orElse(null);
    }
}
