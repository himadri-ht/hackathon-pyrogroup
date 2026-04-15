package com.telecom.gateway.client;

import com.telecom.diameter.codec.DiameterCodec;
import com.telecom.diameter.model.DiameterMessage;
import com.telecom.diameter.protocol.DiameterConstants;
import com.telecom.diameter.protocol.DiameterMessageFactory;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Component
public class AsyncDiameterClient {
    
    @Value("${diameter.server.host:localhost}")
    private String serverHost;
    
    @Value("${diameter.server.port:3868}")
    private int serverPort;
    
    @Value("${diameter.connection.timeout:5000}")
    private int connectionTimeout;
    
    @Value("${diameter.watchdog.interval:30000}")
    private int watchdogInterval;
    
    @Value("${diameter.request.timeout:10000}")
    private int requestTimeout;
    
    private EventLoopGroup workerGroup;
    private Channel channel;
    private volatile boolean connected = false;
    private final ConcurrentHashMap<Long, CompletableFuture<DiameterMessage>> pendingRequests = new ConcurrentHashMap<>();
    private final AtomicInteger requestCounter = new AtomicInteger(0);
    private ScheduledExecutorService watchdogExecutor;
    
    @PostConstruct
    public void connect() throws Exception {
        log.info("Initializing Diameter client connection to {}:{}", serverHost, serverPort);
        
        workerGroup = new NioEventLoopGroup();
        watchdogExecutor = Executors.newSingleThreadScheduledExecutor();
        
        Bootstrap bootstrap = new Bootstrap();
        bootstrap.group(workerGroup)
                .channel(NioSocketChannel.class)
                .option(ChannelOption.SO_KEEPALIVE, true)
                .option(ChannelOption.TCP_NODELAY, true)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, connectionTimeout)
                .handler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel ch) {
                        ch.pipeline().addLast(
                                new LengthFieldBasedFrameDecoder(65536, 1, 3, -4, 0),
                                new DiameterClientHandler()
                        );
                    }
                });
        
        try {
            ChannelFuture future = bootstrap.connect(serverHost, serverPort).sync();
            channel = future.channel();
            
            if (future.isSuccess()) {
                log.info("Connected to Diameter server successfully");
                performCapabilitiesExchange();
                startWatchdog();
            }
        } catch (Exception e) {
            log.error("Failed to connect to Diameter server", e);
            throw e;
        }
    }
    
    private void performCapabilitiesExchange() throws Exception {
        log.info("Performing Capabilities Exchange (CER/CEA)");
        DiameterMessage cer = DiameterMessageFactory.createCER();
        
        CompletableFuture<DiameterMessage> future = sendRequest(cer);
        DiameterMessage cea = future.get(5, TimeUnit.SECONDS);
        
        if (cea != null && cea.getHeader().getCommandCode() == DiameterConstants.CAPABILITIES_EXCHANGE) {
            connected = true;
            log.info("Capabilities Exchange completed successfully");
        } else {
            throw new RuntimeException("Capabilities Exchange failed");
        }
    }
    
    private void startWatchdog() {
        watchdogExecutor.scheduleAtFixedRate(() -> {
            try {
                if (connected && channel != null && channel.isActive()) {
                    log.debug("Sending Device Watchdog Request (DWR)");
                    DiameterMessage dwr = DiameterMessageFactory.createDWR();
                    sendRequest(dwr).get(5, TimeUnit.SECONDS);
                    log.debug("Device Watchdog completed successfully");
                }
            } catch (Exception e) {
                log.error("Device Watchdog failed", e);
                connected = false;
            }
        }, watchdogInterval, watchdogInterval, TimeUnit.MILLISECONDS);
    }
    
    public CompletableFuture<DiameterMessage> sendCreditControlRequest(String msisdn) {
        if (!connected || channel == null || !channel.isActive()) {
            CompletableFuture<DiameterMessage> failedFuture = new CompletableFuture<>();
            failedFuture.completeExceptionally(new RuntimeException("Diameter client not connected"));
            return failedFuture;
        }
        
        int requestNumber = requestCounter.incrementAndGet();
        DiameterMessage ccr = DiameterMessageFactory.createCCR(msisdn, requestNumber);
        
        log.info("Sending CCR for MSISDN: {}, Request#: {}, Hop-by-Hop: {}", 
                msisdn, requestNumber, ccr.getHeader().getHopByHopId());
        
        return sendRequest(ccr);
    }
    
    private CompletableFuture<DiameterMessage> sendRequest(DiameterMessage request) {
        long hopByHopId = request.getHeader().getHopByHopId();
        CompletableFuture<DiameterMessage> future = new CompletableFuture<>();
        
        pendingRequests.put(hopByHopId, future);
        
        // Set timeout for request
        CompletableFuture.delayedExecutor(requestTimeout, TimeUnit.MILLISECONDS).execute(() -> {
            CompletableFuture<DiameterMessage> removed = pendingRequests.remove(hopByHopId);
            if (removed != null && !removed.isDone()) {
                removed.completeExceptionally(new TimeoutException("Request timeout for Hop-by-Hop: " + hopByHopId));
            }
        });
        
        ByteBuf buffer = DiameterCodec.encode(request);
        channel.writeAndFlush(buffer).addListener((ChannelFutureListener) channelFuture -> {
            if (!channelFuture.isSuccess()) {
                CompletableFuture<DiameterMessage> removed = pendingRequests.remove(hopByHopId);
                if (removed != null) {
                    removed.completeExceptionally(channelFuture.cause());
                }
            }
        });
        
        return future;
    }
    
    @PreDestroy
    public void disconnect() {
        log.info("Shutting down Diameter client");
        connected = false;
        
        if (watchdogExecutor != null) {
            watchdogExecutor.shutdown();
        }
        
        if (channel != null) {
            channel.close();
        }
        
        if (workerGroup != null) {
            workerGroup.shutdownGracefully();
        }
        
        pendingRequests.forEach((key, future) -> 
            future.completeExceptionally(new RuntimeException("Client shutting down")));
        pendingRequests.clear();
    }
    
    public boolean isConnected() {
        return connected && channel != null && channel.isActive();
    }
    
    public int getPendingRequestsCount() {
        return pendingRequests.size();
    }
    
    private class DiameterClientHandler extends ChannelInboundHandlerAdapter {
        
        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) {
            ByteBuf buffer = (ByteBuf) msg;
            
            try {
                DiameterMessage response = DiameterCodec.decode(buffer);
                long hopByHopId = response.getHeader().getHopByHopId();
                
                log.debug("Received Diameter response - Command Code: {}, Hop-by-Hop: {}", 
                        response.getHeader().getCommandCode(), hopByHopId);
                
                CompletableFuture<DiameterMessage> future = pendingRequests.remove(hopByHopId);
                if (future != null) {
                    future.complete(response);
                } else {
                    log.warn("Received response for unknown Hop-by-Hop ID: {}", hopByHopId);
                }
            } catch (Exception e) {
                log.error("Error processing response", e);
            } finally {
                buffer.release();
            }
        }
        
        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            log.error("Exception in Diameter client handler", cause);
            connected = false;
            ctx.close();
        }
        
        @Override
        public void channelInactive(ChannelHandlerContext ctx) {
            log.warn("Diameter connection closed");
            connected = false;
        }
    }
}
