package com.telecom.diameter.codec;

import com.telecom.diameter.avp.AVP;
import com.telecom.diameter.model.DiameterHeader;
import com.telecom.diameter.model.DiameterMessage;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import java.nio.charset.StandardCharsets;

public class DiameterCodec {
    
    public static ByteBuf encode(DiameterMessage message) {
        ByteBuf buffer = Unpooled.buffer();
        
        // Calculate total message length
        int avpsTotalLength = message.getAvps().stream()
                .mapToInt(AVP::getPaddedLength)
                .sum();
        int totalLength = 20 + avpsTotalLength; // Header (20) + AVPs
        
        // Encode Header
        buffer.writeByte(message.getHeader().getVersion());
        
        // Write message length (3 bytes)
        buffer.writeByte((totalLength >> 16) & 0xFF);
        buffer.writeByte((totalLength >> 8) & 0xFF);
        buffer.writeByte(totalLength & 0xFF);
        
        // Write command flags and code
        buffer.writeByte(message.getHeader().getCommandFlags());
        buffer.writeMedium(message.getHeader().getCommandCode());
        
        // Write Application ID (4 bytes)
        buffer.writeInt((int) message.getHeader().getApplicationId());
        
        // Write Hop-by-Hop ID (4 bytes)
        buffer.writeInt((int) message.getHeader().getHopByHopId());
        
        // Write End-to-End ID (4 bytes)
        buffer.writeInt((int) message.getHeader().getEndToEndId());
        
        // Encode AVPs
        for (AVP avp : message.getAvps()) {
            encodeAVP(buffer, avp);
        }
        
        return buffer;
    }
    
    private static void encodeAVP(ByteBuf buffer, AVP avp) {
        int startIndex = buffer.writerIndex();
        
        // Write AVP Code (4 bytes)
        buffer.writeInt(avp.getCode());
        
        // Write Flags (1 byte)
        buffer.writeByte(avp.getFlags());
        
        // Calculate AVP length
        int avpLength = 8 + avp.getData().length; // code(4) + flags(1) + length(3) + data
        if (avp.isVendorSpecific()) {
            avpLength += 4; // vendor ID
        }
        
        // Write Length (3 bytes)
        buffer.writeByte((avpLength >> 16) & 0xFF);
        buffer.writeByte((avpLength >> 8) & 0xFF);
        buffer.writeByte(avpLength & 0xFF);
        
        // Write Vendor ID if present
        if (avp.isVendorSpecific()) {
            buffer.writeInt((int) avp.getVendorId());
        }
        
        // Write Data
        buffer.writeBytes(avp.getData());
        
        // Add padding to align to 4-byte boundary
        int currentLength = buffer.writerIndex() - startIndex;
        int padding = (4 - (currentLength % 4)) % 4;
        for (int i = 0; i < padding; i++) {
            buffer.writeByte(0);
        }
    }
    
    public static DiameterMessage decode(ByteBuf buffer) {
        // Decode Header
        DiameterHeader header = decodeHeader(buffer);
        
        // Decode AVPs
        DiameterMessage message = new DiameterMessage();
        message.setHeader(header);
        
        while (buffer.isReadable()) {
            AVP avp = decodeAVP(buffer);
            if (avp != null) {
                message.addAVP(avp);
            }
        }
        
        return message;
    }
    
    private static DiameterHeader decodeHeader(ByteBuf buffer) {
        DiameterHeader header = new DiameterHeader();
        
        // Read version (1 byte)
        header.setVersion(buffer.readUnsignedByte());
        
        // Read message length (3 bytes)
        int length = (buffer.readUnsignedByte() << 16) |
                     (buffer.readUnsignedByte() << 8) |
                     buffer.readUnsignedByte();
        header.setMessageLength(length);
        
        // Read command flags (1 byte)
        header.setCommandFlags(buffer.readUnsignedByte());
        
        // Read command code (3 bytes)
        header.setCommandCode(buffer.readUnsignedMedium());
        
        // Read Application ID (4 bytes)
        header.setApplicationId(buffer.readUnsignedInt());
        
        // Read Hop-by-Hop ID (4 bytes)
        header.setHopByHopId(buffer.readUnsignedInt());
        
        // Read End-to-End ID (4 bytes)
        header.setEndToEndId(buffer.readUnsignedInt());
        
        return header;
    }
    
    private static AVP decodeAVP(ByteBuf buffer) {
        if (buffer.readableBytes() < 8) {
            return null;
        }
        
        AVP avp = new AVP();
        
        // Read AVP Code (4 bytes)
        avp.setCode(buffer.readInt());
        
        // Read Flags (1 byte)
        avp.setFlags(buffer.readUnsignedByte());
        
        // Read Length (3 bytes)
        int length = (buffer.readUnsignedByte() << 16) |
                     (buffer.readUnsignedByte() << 8) |
                     buffer.readUnsignedByte();
        avp.setLength(length);
        
        int dataLength = length - 8; // Subtract header length
        
        // Read Vendor ID if present
        if (avp.isVendorSpecific()) {
            avp.setVendorId(buffer.readUnsignedInt());
            dataLength -= 4;
        }
        
        // Read Data
        byte[] data = new byte[dataLength];
        buffer.readBytes(data);
        avp.setData(data);
        
        // Skip padding
        int padding = (4 - (length % 4)) % 4;
        buffer.skipBytes(padding);
        
        return avp;
    }
    
    // Helper methods for creating AVPs
    public static AVP createStringAVP(int code, String value, boolean mandatory) {
        byte[] data = value.getBytes(StandardCharsets.UTF_8);
        return AVP.builder()
                .code(code)
                .flags(mandatory ? 0x40 : 0x00)
                .data(data)
                .build();
    }
    
    public static AVP createIntegerAVP(int code, int value, boolean mandatory) {
        ByteBuf buf = Unpooled.buffer(4);
        buf.writeInt(value);
        byte[] data = new byte[4];
        buf.readBytes(data);
        buf.release();
        
        return AVP.builder()
                .code(code)
                .flags(mandatory ? 0x40 : 0x00)
                .data(data)
                .build();
    }
    
    public static AVP createLongAVP(int code, long value, boolean mandatory) {
        ByteBuf buf = Unpooled.buffer(4);
        buf.writeInt((int) value);
        byte[] data = new byte[4];
        buf.readBytes(data);
        buf.release();
        
        return AVP.builder()
                .code(code)
                .flags(mandatory ? 0x40 : 0x00)
                .data(data)
                .build();
    }
    
    public static AVP createGroupedAVP(int code, AVP... childAvps) {
        ByteBuf buf = Unpooled.buffer();
        for (AVP child : childAvps) {
            encodeAVP(buf, child);
        }
        byte[] data = new byte[buf.readableBytes()];
        buf.readBytes(data);
        buf.release();
        
        return AVP.builder()
                .code(code)
                .flags(0x40) // Mandatory
                .data(data)
                .build();
    }
    
    public static String getStringValue(AVP avp) {
        if (avp == null || avp.getData() == null) {
            return null;
        }
        return new String(avp.getData(), StandardCharsets.UTF_8);
    }
    
    public static Integer getIntegerValue(AVP avp) {
        if (avp == null || avp.getData() == null || avp.getData().length < 4) {
            return null;
        }
        ByteBuf buf = Unpooled.wrappedBuffer(avp.getData());
        int value = buf.readInt();
        buf.release();
        return value;
    }
}
