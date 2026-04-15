package com.telecom.diameter.protocol;

import com.telecom.diameter.avp.AVP;
import com.telecom.diameter.codec.DiameterCodec;
import com.telecom.diameter.model.DiameterHeader;
import com.telecom.diameter.model.DiameterMessage;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public class DiameterMessageFactory {
    
    private static final AtomicInteger requestCounter = new AtomicInteger(0);
    
    public static DiameterMessage createCER() {
        DiameterHeader header = DiameterHeader.builder()
                .version(DiameterConstants.VERSION)
                .commandFlags(DiameterConstants.FLAG_REQUEST)
                .commandCode(DiameterConstants.CAPABILITIES_EXCHANGE)
                .applicationId(DiameterConstants.APPLICATION_ID_COMMON)
                .hopByHopId(generateHopByHopId())
                .endToEndId(generateEndToEndId())
                .build();
        
        DiameterMessage message = new DiameterMessage();
        message.setHeader(header);
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_ORIGIN_HOST, 
                DiameterConstants.DEFAULT_ORIGIN_HOST, 
                true));
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_ORIGIN_REALM, 
                DiameterConstants.DEFAULT_ORIGIN_REALM, 
                true));
        
        message.addAVP(DiameterCodec.createIntegerAVP(
                DiameterConstants.AVP_VENDOR_ID, 
                DiameterConstants.DEFAULT_VENDOR_ID, 
                true));
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_PRODUCT_NAME, 
                DiameterConstants.DEFAULT_PRODUCT_NAME, 
                false));
        
        message.addAVP(DiameterCodec.createLongAVP(
                DiameterConstants.AVP_AUTH_APPLICATION_ID, 
                DiameterConstants.APPLICATION_ID_CREDIT_CONTROL, 
                true));
        
        message.addAVP(DiameterCodec.createIntegerAVP(
                DiameterConstants.AVP_ORIGIN_STATE_ID, 
                (int) (System.currentTimeMillis() / 1000), 
                true));
        
        return message;
    }
    
    public static DiameterMessage createCEA(DiameterMessage request) {
        DiameterHeader header = DiameterHeader.builder()
                .version(DiameterConstants.VERSION)
                .commandFlags(0x00) // Answer flag
                .commandCode(DiameterConstants.CAPABILITIES_EXCHANGE)
                .applicationId(DiameterConstants.APPLICATION_ID_COMMON)
                .hopByHopId(request.getHeader().getHopByHopId())
                .endToEndId(request.getHeader().getEndToEndId())
                .build();
        
        DiameterMessage message = new DiameterMessage();
        message.setHeader(header);
        
        message.addAVP(DiameterCodec.createIntegerAVP(
                DiameterConstants.AVP_RESULT_CODE, 
                DiameterConstants.RESULT_CODE_SUCCESS, 
                true));
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_ORIGIN_HOST, 
                DiameterConstants.DEFAULT_DESTINATION_HOST, 
                true));
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_ORIGIN_REALM, 
                DiameterConstants.DEFAULT_DESTINATION_REALM, 
                true));
        
        message.addAVP(DiameterCodec.createIntegerAVP(
                DiameterConstants.AVP_VENDOR_ID, 
                DiameterConstants.DEFAULT_VENDOR_ID, 
                true));
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_PRODUCT_NAME, 
                "Diameter-Simulator", 
                false));
        
        message.addAVP(DiameterCodec.createLongAVP(
                DiameterConstants.AVP_AUTH_APPLICATION_ID, 
                DiameterConstants.APPLICATION_ID_CREDIT_CONTROL, 
                true));
        
        return message;
    }
    
    public static DiameterMessage createDWR() {
        DiameterHeader header = DiameterHeader.builder()
                .version(DiameterConstants.VERSION)
                .commandFlags(DiameterConstants.FLAG_REQUEST)
                .commandCode(DiameterConstants.DEVICE_WATCHDOG)
                .applicationId(DiameterConstants.APPLICATION_ID_COMMON)
                .hopByHopId(generateHopByHopId())
                .endToEndId(generateEndToEndId())
                .build();
        
        DiameterMessage message = new DiameterMessage();
        message.setHeader(header);
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_ORIGIN_HOST, 
                DiameterConstants.DEFAULT_ORIGIN_HOST, 
                true));
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_ORIGIN_REALM, 
                DiameterConstants.DEFAULT_ORIGIN_REALM, 
                true));
        
        return message;
    }
    
    public static DiameterMessage createDWA(DiameterMessage request) {
        DiameterHeader header = DiameterHeader.builder()
                .version(DiameterConstants.VERSION)
                .commandFlags(0x00)
                .commandCode(DiameterConstants.DEVICE_WATCHDOG)
                .applicationId(DiameterConstants.APPLICATION_ID_COMMON)
                .hopByHopId(request.getHeader().getHopByHopId())
                .endToEndId(request.getHeader().getEndToEndId())
                .build();
        
        DiameterMessage message = new DiameterMessage();
        message.setHeader(header);
        
        message.addAVP(DiameterCodec.createIntegerAVP(
                DiameterConstants.AVP_RESULT_CODE, 
                DiameterConstants.RESULT_CODE_SUCCESS, 
                true));
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_ORIGIN_HOST, 
                DiameterConstants.DEFAULT_DESTINATION_HOST, 
                true));
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_ORIGIN_REALM, 
                DiameterConstants.DEFAULT_DESTINATION_REALM, 
                true));
        
        return message;
    }
    
    public static DiameterMessage createCCR(String msisdn, int requestNumber) {
        String sessionId = generateSessionId();
        
        DiameterHeader header = DiameterHeader.builder()
                .version(DiameterConstants.VERSION)
                .commandFlags(DiameterConstants.FLAG_REQUEST | DiameterConstants.FLAG_PROXYABLE)
                .commandCode(DiameterConstants.CREDIT_CONTROL)
                .applicationId(DiameterConstants.APPLICATION_ID_CREDIT_CONTROL)
                .hopByHopId(generateHopByHopId())
                .endToEndId(generateEndToEndId())
                .build();
        
        DiameterMessage message = new DiameterMessage();
        message.setHeader(header);
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_SESSION_ID, 
                sessionId, 
                true));
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_ORIGIN_HOST, 
                DiameterConstants.DEFAULT_ORIGIN_HOST, 
                true));
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_ORIGIN_REALM, 
                DiameterConstants.DEFAULT_ORIGIN_REALM, 
                true));
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_DESTINATION_REALM, 
                DiameterConstants.DEFAULT_DESTINATION_REALM, 
                true));
        
        message.addAVP(DiameterCodec.createIntegerAVP(
                DiameterConstants.AVP_CC_REQUEST_TYPE, 
                DiameterConstants.CC_REQUEST_TYPE_INITIAL, 
                true));
        
        message.addAVP(DiameterCodec.createIntegerAVP(
                DiameterConstants.AVP_CC_REQUEST_NUMBER, 
                requestNumber, 
                true));
        
        // Subscription-Id (grouped AVP)
        AVP subscriptionIdType = DiameterCodec.createIntegerAVP(
                DiameterConstants.AVP_SUBSCRIPTION_ID_TYPE,
                DiameterConstants.SUBSCRIPTION_ID_TYPE_END_USER_E164,
                true);
        
        AVP subscriptionIdData = DiameterCodec.createStringAVP(
                DiameterConstants.AVP_SUBSCRIPTION_ID_DATA,
                msisdn,
                true);
        
        AVP subscriptionId = DiameterCodec.createGroupedAVP(
                DiameterConstants.AVP_SUBSCRIPTION_ID,
                subscriptionIdType,
                subscriptionIdData);
        
        message.addAVP(subscriptionId);
        
        return message;
    }
    
    public static DiameterMessage createCCA(DiameterMessage request) {
        DiameterHeader header = DiameterHeader.builder()
                .version(DiameterConstants.VERSION)
                .commandFlags(DiameterConstants.FLAG_PROXYABLE)
                .commandCode(DiameterConstants.CREDIT_CONTROL)
                .applicationId(DiameterConstants.APPLICATION_ID_CREDIT_CONTROL)
                .hopByHopId(request.getHeader().getHopByHopId())
                .endToEndId(request.getHeader().getEndToEndId())
                .build();
        
        DiameterMessage message = new DiameterMessage();
        message.setHeader(header);
        
        AVP sessionIdAvp = request.getAVP(DiameterConstants.AVP_SESSION_ID);
        if (sessionIdAvp != null) {
            message.addAVP(sessionIdAvp);
        }
        
        message.addAVP(DiameterCodec.createIntegerAVP(
                DiameterConstants.AVP_RESULT_CODE, 
                DiameterConstants.RESULT_CODE_SUCCESS, 
                true));
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_ORIGIN_HOST, 
                DiameterConstants.DEFAULT_DESTINATION_HOST, 
                true));
        
        message.addAVP(DiameterCodec.createStringAVP(
                DiameterConstants.AVP_ORIGIN_REALM, 
                DiameterConstants.DEFAULT_DESTINATION_REALM, 
                true));
        
        AVP ccRequestType = request.getAVP(DiameterConstants.AVP_CC_REQUEST_TYPE);
        if (ccRequestType != null) {
            message.addAVP(ccRequestType);
        }
        
        AVP ccRequestNumber = request.getAVP(DiameterConstants.AVP_CC_REQUEST_NUMBER);
        if (ccRequestNumber != null) {
            message.addAVP(ccRequestNumber);
        }
        
        return message;
    }
    
    private static long generateHopByHopId() {
        return System.currentTimeMillis() & 0xFFFFFFFFL;
    }
    
    private static long generateEndToEndId() {
        return requestCounter.incrementAndGet() & 0xFFFFFFFFL;
    }
    
    private static String generateSessionId() {
        return DiameterConstants.DEFAULT_ORIGIN_HOST + ";" + 
               System.currentTimeMillis() + ";" + 
               UUID.randomUUID().toString().substring(0, 8);
    }
}
