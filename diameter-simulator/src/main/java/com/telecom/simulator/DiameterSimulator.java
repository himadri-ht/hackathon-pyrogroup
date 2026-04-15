package com.telecom.simulator;

import com.telecom.diameter.codec.DiameterCodec;
import com.telecom.diameter.model.DiameterMessage;
import com.telecom.diameter.protocol.DiameterConstants;
import com.telecom.diameter.protocol.DiameterMessageFactory;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.TimeUnit;

@Slf4j
public class DiameterSimulator {
    
    private static final int PORT = 3868;
    private static final int PROCESSING_DELAY_MS = 75; // 50-100ms simulated delay
    
    public static void main(String[] args) throws Exception {
        EventLoopGroup bossGroup = new NioEventLoopGroup(1);
        EventLoopGroup workerGroup = new NioEventLoopGroup();
        
        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap.group(bossGroup, workerGroup)
                    .channel(NioServerSocketChannel.class)
                    .option(ChannelOption.SO_BACKLOG, 1024)
                    .childOption(ChannelOption.SO_KEEPALIVE, true)
                    .childOption(ChannelOption.TCP_NODELAY, true)
                    .childHandler(new ChannelInitializer<SocketChannel>() {
                        @Override
                        protected void initChannel(SocketChannel ch) {
                            ch.pipeline().addLast(
                                    new LengthFieldBasedFrameDecoder(65536, 1, 3, -4, 0),
                                    new DiameterServerHandler()
                            );
                        }
                    });
            
            log.info("Starting Diameter Simulator on port {}", PORT);
            ChannelFuture future = bootstrap.bind(PORT).sync();
            log.info("Diameter Simulator started successfully on port {}", PORT);
            
            future.channel().closeFuture().sync();
        } finally {
            bossGroup.shutdownGracefully();
            workerGroup.shutdownGracefully();
        }
    }
    
    @Slf4j
    static class DiameterServerHandler extends ChannelInboundHandlerAdapter {
        
        @Override
        public void channelActive(ChannelHandlerContext ctx) {
            log.info("Client connected: {}", ctx.channel().remoteAddress());
        }
        
        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) {
            ByteBuf buffer = (ByteBuf) msg;
            
            try {
                DiameterMessage request = DiameterCodec.decode(buffer);
                log.info("Received Diameter message - Command Code: {}, Hop-by-Hop: {}, Application ID: {}",
                        request.getHeader().getCommandCode(),
                        request.getHeader().getHopByHopId(),
                        request.getHeader().getApplicationId());
                
                handleMessage(ctx, request);
            } catch (Exception e) {
                log.error("Error processing message", e);
            } finally {
                buffer.release();
            }
        }
        
        private void handleMessage(ChannelHandlerContext ctx, DiameterMessage request) {
            int commandCode = request.getHeader().getCommandCode();
            
            switch (commandCode) {
                case DiameterConstants.CAPABILITIES_EXCHANGE:
                    handleCER(ctx, request);
                    break;
                case DiameterConstants.DEVICE_WATCHDOG:
                    handleDWR(ctx, request);
                    break;
                case DiameterConstants.CREDIT_CONTROL:
                    handleCCR(ctx, request);
                    break;
                default:
                    log.warn("Unsupported command code: {}", commandCode);
            }
        }
        
        private void handleCER(ChannelHandlerContext ctx, DiameterMessage request) {
            log.info("Processing CER (Capabilities-Exchange-Request)");
            DiameterMessage cea = DiameterMessageFactory.createCEA(request);
            sendResponse(ctx, cea);
        }
        
        private void handleDWR(ChannelHandlerContext ctx, DiameterMessage request) {
            log.debug("Processing DWR (Device-Watchdog-Request)");
            DiameterMessage dwa = DiameterMessageFactory.createDWA(request);
            sendResponse(ctx, dwa);
        }
        
        private void handleCCR(ChannelHandlerContext ctx, DiameterMessage request) {
            log.info("Processing CCR (Credit-Control-Request) - Hop-by-Hop: {}", 
                    request.getHeader().getHopByHopId());
            
            // Simulate processing delay (50-100ms)
            ctx.executor().schedule(() -> {
                DiameterMessage cca = DiameterMessageFactory.createCCA(request);
                sendResponse(ctx, cca);
                log.info("Sent CCA (Credit-Control-Answer) - Hop-by-Hop: {}", 
                        cca.getHeader().getHopByHopId());
            }, PROCESSING_DELAY_MS, TimeUnit.MILLISECONDS);
        }
        
        private void sendResponse(ChannelHandlerContext ctx, DiameterMessage message) {
            ByteBuf buffer = DiameterCodec.encode(message);
            ctx.writeAndFlush(buffer).addListener((ChannelFutureListener) future -> {
                if (future.isSuccess()) {
                    log.debug("Response sent successfully - Command Code: {}", 
                            message.getHeader().getCommandCode());
                } else {
                    log.error("Failed to send response", future.cause());
                }
            });
        }
        
        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            log.error("Exception in handler", cause);
            ctx.close();
        }
        
        @Override
        public void channelInactive(ChannelHandlerContext ctx) {
            log.info("Client disconnected: {}", ctx.channel().remoteAddress());
        }
    }
}
