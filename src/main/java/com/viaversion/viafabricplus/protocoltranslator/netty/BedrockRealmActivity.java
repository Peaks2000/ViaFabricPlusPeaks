/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.protocoltranslator.netty;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import net.raphimc.viabedrock.protocol.ClientboundBedrockPackets;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Beta diagnostic. Count packet types only, without retaining buffers or inspecting payloads. */
public final class BedrockRealmActivity extends ChannelDuplexHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("ViaFabricPlus/RealmActivity");
    private ScheduledFuture<?> timer;
    private int samples, received, initialized, inputs, transactions, actions, opened;

    @Override
    public void channelRead(final ChannelHandlerContext ctx, final Object msg) throws Exception {
        if (msg instanceof ByteBuf buffer && buffer.isReadable()) {
            final int id = BedrockJoinProgress.readHeader(buffer.duplicate());
            if (timer == null && id == ClientboundBedrockPackets.START_GAME.getId()) {
                timer = ctx.executor().scheduleAtFixedRate(() -> sample(ctx), 10, 10, TimeUnit.SECONDS);
            }
            if (timer != null) {
                received++;
                if (id == ClientboundBedrockPackets.CONTAINER_OPEN.getId()) opened++;
            }
        }
        super.channelRead(ctx, msg);
    }

    @Override
    public void write(final ChannelHandlerContext ctx, final Object msg, final ChannelPromise promise) throws Exception {
        if (timer != null && msg instanceof ByteBuf buffer && buffer.isReadable()) {
            final int id = BedrockJoinProgress.readHeader(buffer.duplicate());
            if (id == ServerboundBedrockPackets.SET_LOCAL_PLAYER_AS_INITIALIZED.getId()) initialized++;
            else if (id == ServerboundBedrockPackets.PLAYER_AUTH_INPUT.getId()) inputs++;
            else if (id == ServerboundBedrockPackets.INVENTORY_TRANSACTION.getId()) transactions++;
            else if (id == ServerboundBedrockPackets.PLAYER_ACTION.getId()) actions++;
        }
        super.write(ctx, msg, promise);
    }

    private void sample(final ChannelHandlerContext ctx) {
        samples++;
        LOGGER.info("Realm activity +{}s totals received={} initialized={} inputs={} transactions={} actions={} containers={}",
            samples * 10, received, initialized, inputs, transactions, actions, opened);
        if (samples == 3) ctx.pipeline().remove(this);
    }

    @Override
    public void handlerRemoved(final ChannelHandlerContext ctx) {
        if (timer != null) timer.cancel(false);
    }
}
