/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.protocoltranslator.netty;

import com.viaversion.viaversion.api.type.Types;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.handler.timeout.ReadTimeoutHandler;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.LongConsumer;
import net.raphimc.viabedrock.protocol.ClientboundBedrockPackets;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.DisconnectFailReason;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ResourcePackResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Observe only the dedicated NetherNet join, without retaining buffers or reading player data. */
public final class BedrockJoinProgress extends ChannelDuplexHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("ViaFabricPlus/BedrockJoin");
    private final long started = System.nanoTime();
    private long lastProgress = started;
    private String stage = "transport connected";

    private ScheduledFuture<?> nextSample;
    private long lastBytes = -1;
    private long samplingStarted;

    public interface TransferStats {
        void sampleReceivedBytes(LongConsumer result);
    }

    // NetherNet reassembles a batch before it fires channelRead. A large StartGame
    // can take longer than the entire Java read timeout even on a healthy channel.
    private void sampleTransfer(final ChannelHandlerContext ctx, final TransferStats stats) {
        if (!ctx.channel().isActive() || ctx.isRemoved()
            || System.nanoTime() - samplingStarted >= TimeUnit.MINUTES.toNanos(3)) return;
        try {
            stats.sampleReceivedBytes(bytes -> ctx.executor().execute(() -> {
                if (ctx.isRemoved() || !ctx.channel().isActive()) return;
                if (lastBytes < 0) {
                    lastBytes = bytes;
                } else if (bytes - lastBytes >= 16 * 1024) {
                    // Ignore small control messages and keepalives. Leave the client's
                    // timeout handler and its configured idle interval in place.
                    lastBytes = bytes;
                    final ReadTimeoutHandler timeout = ctx.pipeline().get(ReadTimeoutHandler.class);
                    if (timeout != null) timeout.resetReadTimeout();
                }
                nextSample = ctx.executor().schedule(() -> sampleTransfer(ctx, stats), 2, TimeUnit.SECONDS);
            }));
        } catch (RuntimeException unavailable) {
            LOGGER.debug("NetherNet join statistics unavailable", unavailable);
        }
    }

    @Override
    public void handlerRemoved(final ChannelHandlerContext ctx) {
        if (nextSample != null) nextSample.cancel(false);
    }

    private void progress(final String stage) {
        this.stage = stage;
        this.lastProgress = System.nanoTime();
        LOGGER.info("Bedrock join +{} ms, {}", TimeUnit.NANOSECONDS.toMillis(lastProgress - started), stage);
    }

    @Override
    public void channelRead(final ChannelHandlerContext ctx, final Object msg) throws Exception {
        if (msg instanceof ByteBuf buffer && buffer.isReadable()) {
            final ByteBuf view = buffer.duplicate();
            final int id = readHeader(view);
            if (id == ClientboundBedrockPackets.DISCONNECT.getId()) {
                final int encoded = readHeader(view);
                if (encoded < 0) {
                    progress("received disconnect without a valid reason code");
                } else {
                    final int code = (encoded >>> 1) ^ -(encoded & 1);
                    progress("received disconnect " + code + " (" + DisconnectFailReason.getByValue(code, DisconnectFailReason.Unknown) + ")");
                }
            } else if (id == ClientboundBedrockPackets.RESOURCE_PACKS_INFO.getId()) {
                progress("received pack list");
            } else if (id == ClientboundBedrockPackets.RESOURCE_PACK_STACK.getId()) {
                progress("received pack stack");
                if (samplingStarted == 0 && ctx.channel() instanceof TransferStats stats) {
                    samplingStarted = System.nanoTime();
                    sampleTransfer(ctx, stats);
                }
            } else if (id == ClientboundBedrockPackets.START_GAME.getId()) {
                progress("received StartGame");
                ctx.pipeline().remove(this);
            }
        }
        super.channelRead(ctx, msg);
    }

    @Override
    public void write(final ChannelHandlerContext ctx, final Object msg, final ChannelPromise promise) throws Exception {
        if (msg instanceof ByteBuf buffer && buffer.isReadable()) {
            final ByteBuf view = buffer.duplicate();
            final int id = readHeader(view);
            if (id == ServerboundBedrockPackets.RESOURCE_PACK_CLIENT_RESPONSE.getId()) {
                final int status = readHeader(view);
                // The generated enum's lookup table uses definition IDs, while getValue
                // returns the wire ID used by the encoder.
                for (final ResourcePackResponse response : ResourcePackResponse.values()) {
                    if (response.getValue() == status) {
                        progress("sending pack response " + response);
                        break;
                    }
                }
            } else if (id == ServerboundBedrockPackets.LOGIN.getId()) {
                progress("sending login");
            }
        }
        super.write(ctx, msg, promise);
    }

    // Malformed data remains the normal decoder's responsibility.
    private static int readHeader(final ByteBuf view) {
        try {
            return Types.VAR_INT.readPrimitive(view);
        } catch (RuntimeException malformed) {
            return -1;
        }
    }

    @Override
    public void channelInactive(final ChannelHandlerContext ctx) throws Exception {
        LOGGER.warn("Bedrock connection closed before StartGame, {} ms after {}",
            TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - lastProgress), stage);
        super.channelInactive(ctx);
    }
}
