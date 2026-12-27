package com.ja5tr1z.mod_by_ja5tr1z;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(ModByJa5tr1z.MODID)
public class ModByJa5tr1z {
    public static final String MODID = "mod_by_ja5tr1z";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ModByJa5tr1z(IEventBus modEventBus, ModContainer modContainer) {
        // Точка входа мода
    }
}
