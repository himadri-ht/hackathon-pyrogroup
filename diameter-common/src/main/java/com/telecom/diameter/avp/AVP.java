package com.telecom.diameter.avp;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AVP {
    private int code;
    private int flags;
    private int length;
    private long vendorId;
    private byte[] data;
    
    public boolean isMandatory() {
        return (flags & 0x40) != 0;
    }
    
    public boolean isVendorSpecific() {
        return (flags & 0x80) != 0;
    }
    
    public int getPaddedLength() {
        int avpLength = 8; // code(4) + flags(1) + length(3)
        if (isVendorSpecific()) {
            avpLength += 4; // vendor ID
        }
        avpLength += data.length;
        
        // Pad to 4-byte boundary
        int padding = (4 - (avpLength % 4)) % 4;
        return avpLength + padding;
    }
}
