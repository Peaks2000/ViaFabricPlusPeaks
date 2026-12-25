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

package com.viaversion.viafabricplus.settings.impl;

import com.google.common.net.HostAndPort;
import com.google.common.net.InetAddresses;
import com.viaversion.viafabricplus.ViaFabricPlusImpl;
import com.viaversion.viafabricplus.api.settings.base.EnumSetting;
import com.viaversion.viafabricplus.api.settings.base.Setting;
import com.viaversion.viafabricplus.settings.SettingGroup;
import com.viaversion.viafabricplus.util.bedrock.BedrockPackCache;
import com.viaversion.viafabricplus.util.bedrock.BedrockTransport;
import com.viaversion.viafabricplus.util.bedrock.CompatibilityViaBedrockRuntime;
import com.viaversion.viafabricplus.settings.type.BooleanSetting;
import com.viaversion.viafabricplus.settings.type.ButtonSetting;
import com.viaversion.viafabricplus.injection.access.core.bedrock.IConfirmScreen;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import com.viaversion.viafabricplus.save.SaveManager;
import com.viaversion.viafabricplus.save.impl.AccountsSave;
import com.viaversion.viafabricplus.screen.VFPScreen;
import com.viaversion.viafabricplus.screen.impl.SettingsScreen;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.raphimc.minecraftauth.MinecraftAuth;
import net.raphimc.minecraftauth.bedrock.BedrockAuthManager;
import net.raphimc.minecraftauth.msa.model.MsaDeviceCode;
import net.raphimc.minecraftauth.msa.service.impl.DeviceCodeMsaAuthService;
import net.raphimc.minecraftauth.util.holder.listener.ChangeListener;
import net.raphimc.viabedrock.protocol.data.ProtocolConstants;

public final class BedrockSettings extends SettingGroup {

    private static final Component TITLE = Component.nullToEmpty("Microsoft Bedrock login");

    public static final BedrockSettings INSTANCE = new BedrockSettings();

    private Thread thread;
    private final ButtonSetting clickToSetBedrockAccount = new ButtonSetting(this, Component.translatable("bedrock_settings.viafabricplus.click_to_set_bedrock_account"), () -> {
        thread = new Thread(this::openBedrockAccountLogin);
        thread.start();
    }) {

        @Override
        public MutableComponent displayValue() {
            final BedrockAuthManager account = SaveManager.INSTANCE.getAccountsSave().getBedrockAccount();
            if (account != null && account.getMinecraftMultiplayerToken().hasValue()) {
                return Component.translatable("click_to_set_bedrock_account.viafabricplus.display", account.getMinecraftMultiplayerToken().getCached().getDisplayName());
            } else {
                return super.displayValue();
            }
        }
    };
    private final ButtonSetting clearServerPacks = new ButtonSetting(this,
        Component.translatable("bedrock_settings.viafabricplus.clear_server_packs"), BedrockSettings::confirmClearPacks);

    private static void confirmClearPacks() {
        final Minecraft client = Minecraft.getInstance();
        final Screen parent = client.gui.screen();
        final Component title = Component.translatable("bedrock_settings.viafabricplus.clear_server_packs");
        VFPScreen.setScreen(new ConfirmScreen(confirmed -> {
            if (!confirmed) {
                client.gui.setScreen(parent);
                return;
            }
            final Screen progress = new GenericMessageScreen(Component.translatable("bedrock_settings.viafabricplus.clearing_packs"));
            client.gui.setScreen(progress);
            SaveManager.INSTANCE.realmPacks().clear();
            BedrockPackCache.clear(client).whenCompleteAsync((result, error) -> {
                final Component message;
                if (error != null) {
                    ViaFabricPlusImpl.impl().logger().warn("Could not clear the Bedrock server resource pack cache", error);
                    message = Component.translatable("bedrock_settings.viafabricplus.clear_packs_error");
                } else if (result.failed() > 0) {
                    message = Component.translatable("bedrock_settings.viafabricplus.packs_partial", result.removed(), result.failed());
                } else {
                    message = Component.translatable("bedrock_settings.viafabricplus.packs_cleared", result.removed());
                }
                if (client.gui.screen() == progress) {
                    client.gui.setScreen(new AlertScreen(() -> client.gui.setScreen(parent), title, message));
                }
            }, client);
        }, title, Component.translatable("bedrock_settings.viafabricplus.clear_packs_confirm"),
            Component.translatable("bedrock_settings.viafabricplus.clear_packs_action"), Component.translatable("gui.cancel")));
    }

    private final ButtonSetting serverProtection = new ButtonSetting(this, Component.translatable("bedrock_settings.viafabricplus.server_protection"), () -> {
        final Screen parent = Minecraft.getInstance().gui.screen();
        if (CompatibilityViaBedrockRuntime.serverProtectionEnabled()) {
            confirmDisableProtection(parent, null, () -> Minecraft.getInstance().gui.setScreen(parent));
        } else {
            updateProtection(parent, true);
        }
    }) {
        @Override
        public MutableComponent displayValue() {
            return Component.translatable("bedrock_settings.viafabricplus.server_protection")
                .append(": ").append(Component.translatable(CompatibilityViaBedrockRuntime.serverProtectionEnabled() ? "options.on" : "options.off"));
        }
    };

    private static boolean updateProtection(final Screen parent, final boolean enabled) {
        if (CompatibilityViaBedrockRuntime.setServerProtection(enabled)) return true;
        VFPScreen.setScreen(new AlertScreen(() -> Minecraft.getInstance().gui.setScreen(parent),
            Component.translatable("bedrock_settings.viafabricplus.server_protection"),
            Component.translatable("bedrock_settings.viafabricplus.protection_error")));
        return false;
    }

    public static void confirmDisableProtection(final Screen parent, final String host, final Runnable onDisabled) {
        final Component warning = host == null ? Component.translatable("bedrock_settings.viafabricplus.protection_risk")
            : Component.translatable("bedrock_settings.viafabricplus.protected_host", host);
        final MutableComponent message = warning.copy().append("\n\n").append(Component.translatable("bedrock_settings.viafabricplus.protection_scope"));
        if (host != null) message.append(" ").append(Component.translatable("bedrock_settings.viafabricplus.protection_retry"));
        VFPScreen.setScreen(new ConfirmScreen(confirmed -> {
            if (!confirmed) {
                Minecraft.getInstance().gui.setScreen(parent);
            } else if (updateProtection(parent, false)) {
                onDisabled.run();
            }
        }, Component.translatable("bedrock_settings.viafabricplus.server_protection"), message,
            Component.translatable("bedrock_settings.viafabricplus.disable_protection"), Component.translatable("gui.cancel")));
    }

    public final BooleanSetting replaceDefaultPort = new BooleanSetting(this, Component.translatable("bedrock_settings.viafabricplus.replace_default_port"), true);
    public final BooleanSetting showBedrockRealmsOnMainMenu = new BooleanSetting(this, Component.translatable("bedrock_settings.viafabricplus.show_bedrock_realms_on_main_menu"), false);
    public final BooleanSetting experimentalFeatures = new BooleanSetting(this, Component.translatable("bedrock_settings.viafabricplus.experimental_features"), true);

    public final BooleanSetting advancedMode = new BooleanSetting(this, Component.translatable("bedrock_settings.viafabricplus.advanced_mode"), false);
    private final EnumSetting<BedrockTransport> transport = registerEnum("server_transport", BedrockTransport.AUTO);

    public BedrockSettings() {
        super(Component.translatable("setting_group_name.viafabricplus.bedrock"));
        for (final BedrockTransport option : BedrockTransport.values()) {
            new TransportChoice(option);
        }
    }

    public BedrockTransport serverTransport() {
        return advancedMode.isActive() ? transport.value() : BedrockTransport.AUTO;
    }

    @Override
    public List<Setting> settings() {
        final List<Setting> entries = super.settings();
        entries.removeIf(entry -> entry == transport || (entry instanceof TransportChoice && !advancedMode.isActive()));
        return entries;
    }

    private final class TransportChoice extends ButtonSetting {
        private final BedrockTransport option;

        private TransportChoice(final BedrockTransport option) {
            super(BedrockSettings.this, Component.translatable("bedrock_settings.viafabricplus.transport_choice", option.component()),
                () -> transport.setValue(option));
            this.option = option;
        }

        @Override
        public MutableComponent displayValue() {
            final boolean selected = serverTransport() == option;
            return Component.literal(selected ? "●  " : "○  ").append(name()).withStyle(selected
                ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.GRAY);
        }
    }

    private void openBedrockAccountLogin() {
        final AccountsSave accountsSave = SaveManager.INSTANCE.getAccountsSave();

        final Minecraft client = Minecraft.getInstance();
        final Screen prevScreen = client.gui.screen();
        try {
            final BedrockAuthManager bedrockAccount = BedrockAuthManager
                .create(MinecraftAuth.createHttpClient(), ProtocolConstants.BEDROCK_VERSION_NAME)
                .login(DeviceCodeMsaAuthService::new, (Consumer<MsaDeviceCode>) msaDeviceCode -> {
                    VFPScreen.setScreen(new ConfirmScreen(copyUrl -> {
                        if (copyUrl) {
                            client.keyboardHandler.setClipboard(msaDeviceCode.getDirectVerificationUri());
                        } else {
                            client.gui.setScreen(prevScreen);
                            this.thread.interrupt();
                        }
                    }, TITLE, Component.translatable("click_to_set_bedrock_account.viafabricplus.notice"), Component.translatable("base.viafabricplus.copy_link"), Component.translatable("base.viafabricplus.cancel")));
                    com.mojang.blaze3d.Blaze3D.openUri(java.net.URI.create(msaDeviceCode.getDirectVerificationUri()));
                });
            bedrockAccount.getChangeListeners().add(new ChangeListener() {
                @Override
                public <T> void onChange(final T oldValue, final T newValue) {
                    if (newValue == bedrockAccount.getMsaToken().getCached()) {
                        updateLoginStatusMessage("msatoken");
                    } else if (newValue == bedrockAccount.getXblDeviceToken().getCached()) {
                        updateLoginStatusMessage("xbldevicetoken");
                    } else if (newValue == bedrockAccount.getXblUserToken().getCached()) {
                        updateLoginStatusMessage("xblusertoken");
                    } else if (newValue == bedrockAccount.getXblTitleToken().getCached()) {
                        updateLoginStatusMessage("xbltitletoken");
                    } else if (newValue == bedrockAccount.getBedrockXstsToken().getCached()) {
                        updateLoginStatusMessage("bedrockxststoken");
                    } else if (newValue == bedrockAccount.getPlayFabXstsToken().getCached()) {
                        updateLoginStatusMessage("playfabxststoken");
                    } else if (newValue == bedrockAccount.getRealmsXstsToken().getCached()) {
                        updateLoginStatusMessage("realmsxststoken");
                    } else if (newValue == bedrockAccount.getPlayFabToken().getCached()) {
                        updateLoginStatusMessage("playfabtoken");
                    } else if (newValue == bedrockAccount.getMinecraftSession().getCached()) {
                        updateLoginStatusMessage("minecraftsession");
                    } else if (newValue == bedrockAccount.getMinecraftMultiplayerToken().getCached()) {
                        updateLoginStatusMessage("minecraftmultiplayertoken");
                    } else if (newValue == bedrockAccount.getMinecraftCertificateChain().getCached()) {
                        updateLoginStatusMessage("minecraftcertificatechain");
                    }
                }
            });
            bedrockAccount.getMinecraftMultiplayerToken().refreshIfExpired();
            bedrockAccount.getMinecraftCertificateChain().refreshIfExpired();
            accountsSave.setBedrockAccount(bedrockAccount);

            VFPScreen.setScreen(prevScreen);
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                return;
            }

            this.thread.interrupt();
            if (client.gui.screen() instanceof SettingsScreen) { // The user might have already left the screen and joined a server
                VFPScreen.showErrorScreen(TITLE, e, prevScreen);
            }
        }
    }

    /**
     * Uses the Bedrock default for an address whose omitted port would default to Java port 25565.
     *
     * @param address The original address of the server
     * @param version The protocol version
     * @return The server address with the replaced default port
     */
    public static String replaceDefaultPort(final String address, final ProtocolVersion version) {
        if (!ProtocolTranslator.isBedrock(version) || !INSTANCE.replaceDefaultPort.getValue()) return address;

        // Match ServerAddress.parseString's [id@]host[:port][?properties] split before vanilla defaults to 25565.
        final int query = address.lastIndexOf('?');
        final int end = query < 0 ? address.length() : query;
        final int at = address.indexOf('@');
        final int start = at >= 0 && at < end ? at + 1 : 0;
        final String host = address.substring(start, end);
        if (host.isBlank()) return address;

        try {
            final HostAndPort parsed = HostAndPort.fromString(host);
            final String hostname = parsed.getHost();
            if (parsed.hasPort() || hostname.isEmpty()) return address;
            // Guava treats an empty port after a colon as absent. Only an omitted port qualifies.
            if (host.endsWith(":") && !host.equals(hostname)) return address;
            if (hostname.contains(":") && !InetAddresses.isInetAddress(hostname)) return address;
            return address.substring(0, start) + parsed.withDefaultPort(ProtocolConstants.BEDROCK_DEFAULT_PORT) + address.substring(end);
        } catch (final IllegalArgumentException ignored) {
            // Leave invalid ports and malformed brackets to the vanilla parser.
            return address;
        }
    }

    private static void updateLoginStatusMessage(final String stepName) {
        Minecraft.getInstance().execute(() -> {
            if (Minecraft.getInstance().gui.screen() instanceof ConfirmScreen confirmScreen) {
                ((IConfirmScreen) confirmScreen).viaFabricPlus$updateMessage(Component.translatable("minecraftauth_library.viafabricplus." + stepName));
            }
        });
    }

}
