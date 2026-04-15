package com.telecom.diameter.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiameterHeader {
    private int version;
    private int messageLength;
    private int commandFlags;
    private int commandCode;
    private long applicationId;
    private long hopByHopId;
    private long endToEndId;
    
    public boolean isRequest() {
        return (commandFlags & 0x80) != 0;
    }
    
    public boolean isProxyable() {
        return (commandFlags & 0x40) != 0;
    }
    
    public boolean isError() {
        return (commandFlags & 0x20) != 0;
    }
}
