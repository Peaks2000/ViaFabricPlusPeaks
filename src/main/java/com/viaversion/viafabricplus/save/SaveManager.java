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

package com.viaversion.viafabricplus.save;

import com.viaversion.viafabricplus.ViaFabricPlusImpl;
import com.viaversion.viafabricplus.save.impl.AccountsSave;
import com.viaversion.viafabricplus.save.impl.ClassiCubeServerSave;
import com.viaversion.viafabricplus.util.bedrock.BedrockRealmPacks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class SaveManager {

    public static final SaveManager INSTANCE = new SaveManager();

    private final List<AbstractSave> saves = new ArrayList<>();

    private BedrockRealmPacks realmPacks;
    private AccountsSave accountsSave;
    private ClassiCubeServerSave classiCubeServerSave;

    public void init() {
        realmPacks = new BedrockRealmPacks(ViaFabricPlusImpl.impl().path());
        add(accountsSave = new AccountsSave(), classiCubeServerSave = new ClassiCubeServerSave());
        for (AbstractSave save : saves) {
            save.init();
        }

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            for (AbstractSave save : saves) {
                save.save();
            }
        }));
    }

    public void postInit() {
        for (AbstractSave save : saves) {
            save.postInit();
        }
    }

    public void add(final AbstractSave... saves) {
        this.saves.addAll(Arrays.asList(saves));
    }

    public BedrockRealmPacks realmPacks() {
        return realmPacks;
    }

    public AccountsSave getAccountsSave() {
        return accountsSave;
    }

    public ClassiCubeServerSave getClassiCubeServerSave() {
        return classiCubeServerSave;
    }

}
