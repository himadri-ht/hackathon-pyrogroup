package com.telecom.diameter.protocol;

public final class DiameterConstants {
    
    // Diameter Header
    public static final int HEADER_LENGTH = 20;
    public static final int VERSION = 1;
    
    // Command Codes (RFC 6733 & RFC 4006)
    public static final int CAPABILITIES_EXCHANGE = 257;
    public static final int DEVICE_WATCHDOG = 280;
    public static final int CREDIT_CONTROL = 272;
    
    // Application IDs
    public static final long APPLICATION_ID_COMMON = 0;
    public static final long APPLICATION_ID_CREDIT_CONTROL = 4;
    
    // Command Flags
    public static final int FLAG_REQUEST = 0x80;
    public static final int FLAG_PROXYABLE = 0x40;
    public static final int FLAG_ERROR = 0x20;
    public static final int FLAG_RETRANSMIT = 0x10;
    
    // AVP Codes (RFC 6733)
    public static final int AVP_SESSION_ID = 263;
    public static final int AVP_ORIGIN_HOST = 264;
    public static final int AVP_ORIGIN_REALM = 296;
    public static final int AVP_DESTINATION_HOST = 293;
    public static final int AVP_DESTINATION_REALM = 283;
    public static final int AVP_VENDOR_ID = 266;
    public static final int AVP_PRODUCT_NAME = 269;
    public static final int AVP_RESULT_CODE = 268;
    public static final int AVP_AUTH_APPLICATION_ID = 258;
    public static final int AVP_ORIGIN_STATE_ID = 278;
    
    // AVP Codes (RFC 4006 - Credit Control)
    public static final int AVP_CC_REQUEST_TYPE = 416;
    public static final int AVP_CC_REQUEST_NUMBER = 415;
    public static final int AVP_SUBSCRIPTION_ID = 443;
    public static final int AVP_SUBSCRIPTION_ID_TYPE = 450;
    public static final int AVP_SUBSCRIPTION_ID_DATA = 444;
    public static final int AVP_REQUESTED_SERVICE_UNIT = 437;
    public static final int AVP_GRANTED_SERVICE_UNIT = 431;
    public static final int AVP_CC_TIME = 420;
    public static final int AVP_CC_TOTAL_OCTETS = 421;
    public static final int AVP_SERVICE_IDENTIFIER = 439;
    public static final int AVP_RATING_GROUP = 432;
    
    // AVP Flags
    public static final int AVP_FLAG_VENDOR = 0x80;
    public static final int AVP_FLAG_MANDATORY = 0x40;
    public static final int AVP_FLAG_PROTECTED = 0x20;
    
    // Result Codes
    public static final int RESULT_CODE_SUCCESS = 2001;
    public static final int RESULT_CODE_COMMAND_UNSUPPORTED = 3001;
    public static final int RESULT_CODE_UNABLE_TO_DELIVER = 3002;
    public static final int RESULT_CODE_TOO_BUSY = 3004;
    
    // CC Request Types
    public static final int CC_REQUEST_TYPE_INITIAL = 1;
    public static final int CC_REQUEST_TYPE_UPDATE = 2;
    public static final int CC_REQUEST_TYPE_TERMINATION = 3;
    public static final int CC_REQUEST_TYPE_EVENT = 4;
    
    // Subscription ID Types
    public static final int SUBSCRIPTION_ID_TYPE_END_USER_E164 = 0;
    public static final int SUBSCRIPTION_ID_TYPE_END_USER_IMSI = 1;
    public static final int SUBSCRIPTION_ID_TYPE_END_USER_SIP_URI = 2;
    public static final int SUBSCRIPTION_ID_TYPE_END_USER_NAI = 3;
    
    // Default Values
    public static final String DEFAULT_ORIGIN_HOST = "gateway.telecom.com";
    public static final String DEFAULT_ORIGIN_REALM = "telecom.com";
    public static final String DEFAULT_DESTINATION_HOST = "simulator.telecom.com";
    public static final String DEFAULT_DESTINATION_REALM = "telecom.com";
    public static final String DEFAULT_PRODUCT_NAME = "Telecom-Bridge-Gateway";
    public static final int DEFAULT_VENDOR_ID = 10415; // 3GPP
    
    private DiameterConstants() {}
}
