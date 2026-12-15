/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * Copyright (C) 2021-2026 the original authors
 *                         - Florian Reuth <git@florianreuth.de>
 *                         - RK_01/RaphiMC
 * Copyright (C) 2023-2026 ViaVersion and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.viaversion.viafabricplus.screen.impl.bedrock;

import com.viaversion.viafabricplus.ViaFabricPlusImpl;
import com.viaversion.viafabricplus.save.SaveManager;
import com.viaversion.viafabricplus.screen.VFPList;
import com.viaversion.viafabricplus.screen.VFPListEntry;
import com.viaversion.viafabricplus.screen.VFPScreen;
import com.viaversion.viafabricplus.util.bedrock.BedrockProtocolCompatibility;
import com.viaversion.viafabricplus.util.bedrock.BedrockWorld;
import com.viaversion.viafabricplus.util.bedrock.BedrockWorldDiscovery;
import com.viaversion.viafabricplus.util.bedrock.NetherNetInetSocketAddress;
import com.viaversion.viafabricplus.util.bedrock.NetherNetJsonRpcAddress;
import com.viaversion.viafabricplus.util.network.ConnectionUtil;
import dev.kastle.netty.channel.nethernet.config.NetherNetAddress;
import java.awt.*;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.raphimc.minecraftauth.bedrock.BedrockAuthManager;
import net.raphimc.viabedrock.api.BedrockProtocolVersion;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.PlayStatus;
import org.apache.logging.log4j.Level;
import org.jspecify.annotations.NonNull;

public final class BedrockWorldsScreen extends VFPScreen {

    public static final BedrockWorldsScreen INSTANCE = new BedrockWorldsScreen();

    private List<BedrockWorld> worlds;
    private boolean loading;
    private boolean loadFailed;
    private volatile int scanId;
    private boolean lanPending;
    private WeakReference<BedrockAuthManager> friendsAccount = new WeakReference<>(null);
    private CompletableFuture<List<BedrockWorld>> friendsRequest;
    private long nextFriendsRequest;
    private int pendingSources;

    private SlotList slotList;
    private Button joinButton;

    private final Set<Integer> attemptedProtocols = new HashSet<>();
    private BedrockWorld connectingWorld;
    private int connectingProtocol = BedrockProtocolCompatibility.UNKNOWN_PROTOCOL;

    public BedrockWorldsScreen() {
        super(Component.translatable("screen.viafabricplus.bedrock_worlds"), true);
    }

    @Override
    public void open(final Screen prevScreen) {
        this.resetDiscovery();
        super.open(prevScreen);
    }

    private void resetDiscovery() {
        this.scanId++;
        this.worlds = null;
        this.loading = false;
        this.loadFailed = false;
        this.slotList = null;
        this.joinButton = null;
        SlotList.scrollAmount = 0;
    }

    @Override
    protected void init() {
        super.init();
        if (this.worlds == null) {
            this.setupSubtitle(Component.translatable("bedrock_worlds.viafabricplus.loading"));
            if (!this.loading) {
                this.loadWorlds();
            }
            return;
        }
        this.createView();
    }

    private void loadWorlds() {
        this.loading = true;
        final int scan = this.scanId;
        final BedrockAuthManager account = SaveManager.INSTANCE.getAccountsSave().getBedrockAccount();
        this.pendingSources = account == null ? 1 : 2;
        this.lanPending = true;
        CompletableFuture.runAsync(() -> {
            try {
                BedrockWorldDiscovery.refreshLan(null, () -> scan == this.scanId, world ->
                    this.minecraft.execute(() -> {
                        if (scan == this.scanId && this.lanPending) {
                            this.showWorlds(List.of(world));
                        }
                    }));
            } catch (final InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new CompletionException(interrupted);
            }
        }, Thread::startVirtualThread).whenCompleteAsync((ignored, error) ->
            this.receiveWorlds(scan, BedrockWorld.Source.LAN, List.of(), error), this.minecraft);
        if (account != null) {
            // LAN refreshes must not queue Xbox lookups or repeatedly hit a rate-limited endpoint.
            if (this.friendsAccount.get() != account || this.friendsRequest == null
                || this.friendsRequest.isDone() && Util.getMillis() >= this.nextFriendsRequest) {
                this.friendsAccount = new WeakReference<>(account);
                this.nextFriendsRequest = Util.getMillis() + 15_000L;
                this.friendsRequest = CompletableFuture.supplyAsync(() -> {
                    try {
                        return BedrockWorldDiscovery.discoverXboxFriends(account);
                    } catch (final IOException | InterruptedException exception) {
                        throw new CompletionException(exception);
                    }
                }, Util.nonCriticalIoPool());
                final var request = this.friendsRequest;
                request.whenCompleteAsync((ignored, error) -> {
                    if (error != null && request == this.friendsRequest) {
                        this.nextFriendsRequest = Util.getMillis() + 60_000L;
                    }
                }, this.minecraft);
            }
            this.friendsRequest.whenCompleteAsync((friends, error) ->
                this.receiveWorlds(scan, BedrockWorld.Source.XBOX_FRIEND, friends, error), this.minecraft);
        }
    }

    private void receiveWorlds(final int scan, final BedrockWorld.Source source, final List<BedrockWorld> found, final Throwable error) {
        if (scan != this.scanId) {
            return;
        }
        this.loading = --this.pendingSources > 0;
        if (source == BedrockWorld.Source.LAN) {
            this.lanPending = false;
        }
        if (error != null) {
            this.loadFailed = true;
            ViaFabricPlusImpl.impl().logger().log(Level.ERROR, "Failed to discover " + source + " worlds", error);
        }
        if (this.lanPending && (found == null || found.isEmpty())) {
            return;
        }
        this.showWorlds(found);
    }

    private void showWorlds(final List<BedrockWorld> found) {
        if (this.worlds == null) {
            this.worlds = new ArrayList<>();
        }
        if (found != null) {
            this.worlds.addAll(found);
            this.worlds.sort(Comparator.comparing(BedrockWorld::source).thenComparing(BedrockWorld::name, String.CASE_INSENSITIVE_ORDER));
        }
        if (this.minecraft.gui.screen() == this) {
            this.rebuildWidgets();
        }
    }

    private void createView() {
        final boolean missingAccount = SaveManager.INSTANCE.getAccountsSave().getBedrockAccount() == null;
        if (this.loading) {
            this.setupSubtitle(Component.translatable("bedrock_worlds.viafabricplus.loading"));
        } else if (!this.worlds.isEmpty()) {
            if (missingAccount) {
                this.setupSubtitle(Component.translatable("bedrock_worlds.viafabricplus.account_warning"));
            } else {
                this.setupDefaultSubtitle();
            }
        } else if (this.loadFailed) {
            this.setupSubtitle(Component.translatable("bedrock_worlds.viafabricplus.error"));
        } else if (missingAccount) {
            this.setupSubtitle(Component.translatable("bedrock_worlds.viafabricplus.no_worlds_account"));
        } else {
            this.setupSubtitle(Component.translatable("bedrock_worlds.viafabricplus.no_worlds"));
        }

        this.addRenderableWidget(this.slotList = new SlotList(this.minecraft, this.width, this.height, 3 + 3 + (this.font.lineHeight + 2) * 3, 30, (this.font.lineHeight + 2) * 4));
        final Button refresh = this.addRenderableWidget(Button.builder(Component.translatable("base.viafabricplus.refresh"), _ -> {
            if (this.lanPending) {
                return;
            }
            this.resetDiscovery();
            this.rebuildWidgets();
        }).bounds(this.width - 65, 5, 60, 20).build());
        refresh.active = !this.lanPending;
        this.addRenderableWidget(Button.builder(Component.translatable("bedrock_worlds.viafabricplus.device_ip"), _ -> new LanDeviceScreen().open(this))
            .bounds(5, this.height - 25, 100, 20).build());
        final int joinWidth = Math.min(200, this.width - 115);
        this.addRenderableWidget(this.joinButton = Button.builder(Component.translatable("bedrock_worlds.viafabricplus.join"), _ -> this.joinSelected())
            .bounds(Math.max(110, (this.width - joinWidth) / 2), this.height - 25, joinWidth, 20)
            .build());
        this.joinButton.active = false;
    }

    private final class LanDeviceScreen extends VFPScreen {

        private String input = "";
        private boolean searching;

        private LanDeviceScreen() {
            super(Component.translatable("bedrock_worlds.viafabricplus.device_ip"), true);
        }

        @Override
        protected void init() {
            super.init();
            final int x = this.width / 2 - 100;
            final int y = this.height / 2 - 10;
            final EditBox field = this.addRenderableWidget(new EditBox(this.font, x, y, 200, 20, this.getTitle()));
            field.setHint(Component.literal("192.168.1.42"));
            field.setValue(this.input);
            field.setEditable(!this.searching);
            final Button search = this.addRenderableWidget(Button.builder(Component.translatable("bedrock_worlds.viafabricplus.find"), _ -> this.search())
                .bounds(x, y + 25, 200, 20).build());
            search.active = !this.searching && BedrockWorldDiscovery.parseLanDeviceIp(this.input) != null;
            field.setResponder(value -> {
                this.input = value;
                search.active = !this.searching && BedrockWorldDiscovery.parseLanDeviceIp(value) != null;
            });
            this.setInitialFocus(field);
            this.setupSubtitle(Component.translatable(this.searching ? "bedrock_worlds.viafabricplus.loading" : "bedrock_worlds.viafabricplus.enter_ip"));
        }

        @Override
        public void onClose() {
            // Return to the current results, including any explicit IP match.
            this.minecraft.gui.setScreen(BedrockWorldsScreen.this);
        }

        private void search() {
            final InetAddress device = BedrockWorldDiscovery.parseLanDeviceIp(this.input);
            if (this.searching || device == null) {
                return;
            }
            this.searching = true;
            this.rebuildWidgets();
            CompletableFuture.supplyAsync(() -> {
                try {
                    return BedrockWorldDiscovery.discoverLanWorlds(device);
                } catch (final InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new CompletionException(e);
                }
            }, Util.nonCriticalIoPool()).whenCompleteAsync((found, error) -> {
                this.searching = false;
                if (this.minecraft.gui.screen() != this) {
                    return;
                }
                if (error != null || found.isEmpty()) {
                    this.rebuildWidgets();
                    this.setupSubtitle(Component.translatable(error == null ? "bedrock_worlds.viafabricplus.ip_empty" : "bedrock_worlds.viafabricplus.error"));
                    return;
                }
                final List<BedrockWorld> results = new ArrayList<>(found);
                for (final BedrockWorld world : BedrockWorldsScreen.this.worlds) {
                    final BedrockWorld.Connection route = world.connection();
                    if (world.source() != BedrockWorld.Source.LAN || found.stream().noneMatch(match -> route.discoveryAddress() != null
                        ? route.discoveryAddress().equals(match.connection().discoveryAddress())
                        : route.address().equals(match.connection().address()))) {
                        results.add(world);
                    }
                }
                BedrockWorldsScreen.this.worlds = results;
                SlotList.scrollAmount = 0;
                this.onClose();
            }, this.minecraft);
        }

    }

    private void joinSelected() {
        if (!(this.slotList.getFocused() instanceof SlotEntry entry)) {
            return;
        }
        final BedrockWorld world = entry.world;
        final BedrockAuthManager account = SaveManager.INSTANCE.getAccountsSave().getBedrockAccount();
        if (world.source() == BedrockWorld.Source.XBOX_FRIEND && account != null && world.connection().xboxSessionName() != null) {
            this.joinButton.active = false;
            this.setupSubtitle(Component.literal("Joining Xbox multiplayer session..."));
            CompletableFuture.supplyAsync(() -> {
                try {
                    return BedrockWorldDiscovery.joinXboxSession(account, world.connection().xboxSessionName());
                } catch (final InterruptedException throwable) {
                    Thread.currentThread().interrupt();
                    throw new CompletionException(throwable);
                } catch (final IOException throwable) {
                    throw new CompletionException(throwable);
                }
            }, Util.nonCriticalIoPool()).whenComplete((clientHostedNonce, throwable) -> Minecraft.getInstance().execute(() -> {
                if (throwable != null) {
                    ViaFabricPlusImpl.impl().logger().error("Failed to join Xbox multiplayer session", throwable);
                    this.setupSubtitle(Component.literal("Could not join the Xbox multiplayer session"));
                    this.joinButton.active = true;
                } else {
                    ViaFabricPlusImpl.impl().logger().info("Joined Xbox multiplayer session and received its client-hosted nonce; starting game connection");
                    this.connect(world.withConnection(world.connection().withClientHostedNonce(clientHostedNonce)));
                }
            }));
            return;
        }
        this.connect(world);
    }

    private void connect(final BedrockWorld world) {
        final int protocolVersion = BedrockProtocolCompatibility.initialProtocol(world.protocolVersion());
        synchronized (this.attemptedProtocols) {
            this.connectingWorld = world;
            this.connectingProtocol = protocolVersion;
            this.attemptedProtocols.clear();
            this.attemptedProtocols.add(protocolVersion);
        }
        this.connect(world, protocolVersion);
    }

    private void connect(final BedrockWorld world, final int protocolVersion) {
        ViaFabricPlusImpl.impl().logger().info("Connecting to Bedrock world '{}' with wire protocol {}", world.name(), protocolVersion);
        final BedrockWorld.Connection connection = world.connection();
        switch (connection.type()) {
            case RAKNET -> ConnectionUtil.connect(world.name(), connection.address(), BedrockProtocolVersion.BEDROCK_LATEST, protocolVersion, world.useBedrockAccount(), connection.clientHostedNonce());
            case NETHERNET -> ConnectionUtil.connectNetherNet(world.name(), new NetherNetAddress(connection.address()), protocolVersion, world.useBedrockAccount(), connection.clientHostedNonce());
            case NETHERNET_JSON_RPC -> ConnectionUtil.connectNetherNet(world.name(), new NetherNetJsonRpcAddress(connection.address(), connection.signalingId()), protocolVersion, world.useBedrockAccount(), connection.clientHostedNonce());
            case NETHERNET_DISCOVERY -> ConnectionUtil.connectNetherNet(world.name(),
                new NetherNetInetSocketAddress(connection.discoveryAddress(),
                    BedrockProtocolCompatibility.isSupported(world.protocolVersion()) ? world.owner() : null),
                protocolVersion, world.useBedrockAccount(), connection.clientHostedNonce());
        }
    }

    public static boolean retryVersionMismatch(final PlayStatus status) {
        final boolean serverIsNewer;
        if (status == PlayStatus.LoginFailed_ClientOld) {
            serverIsNewer = true;
        } else if (status == PlayStatus.LoginFailed_ServerOld) {
            serverIsNewer = false;
        } else {
            return false;
        }
        return INSTANCE.scheduleProtocolRetry(serverIsNewer);
    }

    private boolean scheduleProtocolRetry(final boolean serverIsNewer) {
        final BedrockWorld world;
        final int previousProtocol;
        final int nextProtocol;
        synchronized (this.attemptedProtocols) {
            world = this.connectingWorld;
            previousProtocol = this.connectingProtocol;
            nextProtocol = BedrockProtocolCompatibility.adjacentProtocol(previousProtocol, serverIsNewer);
            if (world == null || nextProtocol == BedrockProtocolCompatibility.UNKNOWN_PROTOCOL || !this.attemptedProtocols.add(nextProtocol)) {
                return false;
            }
            this.connectingProtocol = nextProtocol;
        }

        ViaFabricPlusImpl.impl().logger().info(
            "Bedrock host rejected protocol {} as {}; retrying '{}' with protocol {}",
            previousProtocol, serverIsNewer ? "client-old" : "server-old", world.name(), nextProtocol
        );
        // Let the rejected connection finish closing before replacing its
        // ConnectScreen. Otherwise its disconnect callback can race and cover
        // the retry screen with the old version error.
        CompletableFuture.delayedExecutor(250, TimeUnit.MILLISECONDS).execute(
            () -> Minecraft.getInstance().execute(() -> this.connect(world, nextProtocol))
        );
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.slotList != null && this.joinButton != null) {
            this.joinButton.active = this.slotList.getFocused() instanceof SlotEntry;
        }
    }

    @Override
    protected boolean subtitleCentered() {
        return this.worlds == null;
    }

    public final class SlotList extends VFPList {

        private static double scrollAmount;

        public SlotList(final Minecraft minecraft, final int width, final int height, final int top, final int bottom, final int entryHeight) {
            super(minecraft, width, height, top, bottom, entryHeight);
            for (final BedrockWorld world : BedrockWorldsScreen.this.worlds) {
                this.addEntry(new SlotEntry(this, world));
            }
            this.initScrollY(scrollAmount);
        }

        @Override
        protected void updateSlotAmount(final double amount) {
            scrollAmount = amount;
        }

        @Override
        public int getRowWidth() {
            return super.getRowWidth() + 140;
        }
    }

    public final class SlotEntry extends VFPListEntry {

        private final SlotList slotList;
        private final BedrockWorld world;

        public SlotEntry(final SlotList slotList, final BedrockWorld world) {
            this.slotList = slotList;
            this.world = world;
        }

        @Override
        public @NonNull Component getNarration() {
            return Component.nullToEmpty(this.world.name());
        }

        @Override
        public void mappedRender(final GuiGraphicsExtractor context, final int x, final int y, final int entryWidth, final int entryHeight, final int mouseX, final int mouseY, final boolean hovered, final float tickDelta) {
            final Font font = Minecraft.getInstance().font;
            final String source = Component.translatable(this.world.source() == BedrockWorld.Source.LAN
                ? "bedrock_worlds.viafabricplus.source_lan"
                : "bedrock_worlds.viafabricplus.source_xbox").getString();
            final String owner = this.world.owner().isBlank() ? "" : this.world.owner() + " - ";
            context.text(font, owner + this.world.name(), 3, 3, this.slotList.getFocused() == this ? Color.ORANGE.getRGB() : -1);
            context.text(font, source, entryWidth - font.width(source) - 3, 3, -1);

            final String players = this.world.playerCount() >= 0
                ? this.world.playerCount() + (this.world.maxPlayerCount() >= 0 ? "/" + this.world.maxPlayerCount() : "") + " players"
                : "";
            final String details = List.of(this.world.gameMode(), this.world.version(), players).stream()
                .filter(value -> value != null && !value.isBlank())
                .reduce((left, right) -> left + " - " + right)
                .orElse("");
            this.renderScrollableText(Component.nullToEmpty(details), entryHeight - font.lineHeight - 3, 0);
        }
    }

}
