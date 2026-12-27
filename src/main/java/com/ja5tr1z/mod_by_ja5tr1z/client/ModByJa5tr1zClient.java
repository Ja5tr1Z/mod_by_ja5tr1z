package com.ja5tr1z.mod_by_ja5tr1z.client;

import com.ja5tr1z.mod_by_ja5tr1z.Config;
import com.ja5tr1z.mod_by_ja5tr1z.ModByJa5tr1z;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = ModByJa5tr1z.MODID, dist = Dist.CLIENT)
public class ModByJa5tr1zClient {
    public ModByJa5tr1zClient(ModContainer container) {
        container.getEventBus().addListener(RegisterKeyMappingsEvent.class, ModKeys::register);
        NeoForge.EVENT_BUS.addListener(InputEvent.Key.class, ModKeys::onKey);
        container.registerConfig(ModConfig.Type.CLIENT, Config.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (mod, parent) -> new ConfigurationScreen(mod, parent, ModConfigSectionScreen::new));
    }
}
