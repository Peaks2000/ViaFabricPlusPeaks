/* SPDX-License-Identifier: GPL-3.0-or-later */
package com.viaversion.viafabricplus.util.bedrock;

import com.viaversion.viafabricplus.api.settings.base.EnumSetting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public enum BedrockTransport implements EnumSetting.EnumValue {
    AUTO("auto"), RAKNET("raknet"), NETHERNET("nethernet");

    private final String key;

    BedrockTransport(final String key) {
        this.key = key;
    }

    @Override
    public MutableComponent component() {
        return Component.translatable("bedrock_settings.viafabricplus.transport." + this.key);
    }
}
