/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * Copyright (C) 2021-2026 the original authors
 * Copyright (C) 2023-2026 ViaVersion and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.viaversion.viafabricplus.util.bedrock;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import net.raphimc.viabedrock.netty.nethernet.NetworkSettingsHandshake;
import org.junit.jupiter.api.Test;

import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

final class NetworkSettingsHandshakeTest {
    private static final InetSocketAddress ADDRESS = InetSocketAddress.createUnresolved("example.invalid", 25575);

    @Test
    void onlyRetriesAClosedStreamBeforeAnyReply() {
        final var channel = new EmbeddedChannel(new NetworkSettingsHandshake());
        final var pending = channel.connect(ADDRESS);
        assertFalse(pending.isDone());
        channel.close();
        assertInstanceOf(NetworkSettingsHandshake.EarlyClose.class, pending.cause());
        channel.finishAndReleaseAll();
    }

    @Test
    void deliversRealRepliesInOrderWithoutSendingADuplicateRequest() {
        final var channel = new EmbeddedChannel(new NetworkSettingsHandshake());
        final var pending = channel.connect(ADDRESS);
        final ByteBuf request = channel.readOutbound();
        final ByteBuf reply = Unpooled.wrappedBuffer(new byte[]{1, 5}); // A server disconnect is authoritative too.
        final ByteBuf extra = Unpooled.wrappedBuffer(new byte[]{1, 6});
        assertFalse(channel.writeInbound(reply, extra));
        assertTrue(pending.isSuccess());
        assertFalse(channel.writeOutbound(request));
        channel.runPendingTasks();
        assertSame(reply, channel.readInbound());
        assertSame(extra, channel.readInbound());
        reply.release();
        extra.release();
        assertEquals(0, request.refCnt());
        assertFalse(channel.finishAndReleaseAll());
    }

    @Test
    void cancellationTimeoutAndSignalingFailureNeverSelectAnotherTransport() {
        final var error = new ConnectException("Offer rejected");
        final var failed = new EmbeddedChannel(new ChannelOutboundHandlerAdapter() {
            @Override
            public void connect(ChannelHandlerContext ctx, SocketAddress remote, SocketAddress local, ChannelPromise promise) {
                promise.setFailure(error);
            }
        }, new NetworkSettingsHandshake());
        assertSame(error, failed.connect(ADDRESS).cause());
        failed.finishAndReleaseAll();

        final var cancelled = new EmbeddedChannel(new NetworkSettingsHandshake());
        final var cancel = cancelled.connect(ADDRESS);
        cancel.cancel(false);
        cancelled.finishAndReleaseAll();
        assertTrue(cancel.isCancelled());

        final var silent = new EmbeddedChannel(new NetworkSettingsHandshake());
        final var pending = silent.connect(ADDRESS);
        for (int i = 0; i < 101; i++) {
            silent.advanceTimeBy(50, TimeUnit.MILLISECONDS);
            silent.runScheduledPendingTasks();
        }
        assertEquals(ConnectException.class, pending.cause().getClass());
        silent.finishAndReleaseAll();
    }
}
