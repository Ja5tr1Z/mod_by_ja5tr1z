package com.ja5tr1z.mod_by_ja5tr1z;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue MOVEMENT_MODE = BUILDER
            .translation("mod_by_ja5tr1z.config.movement_mode")
            .defineInRange("movement_mode", 1, 0, 1);

    public static final ModConfigSpec.IntValue DELAY_FIRST_TAB = BUILDER
            .translation("mod_by_ja5tr1z.config.delay_first_tab")
            .defineInRange("delay_first_tab", 0, 0, 1);

    public static final ModConfigSpec.IntValue TAB_SWITCH_DELAY = BUILDER
            .translation("mod_by_ja5tr1z.config.tab_switch_delay")
            .defineInRange("tab_switch_delay", 0, 0, 500000);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {
    }

    public static boolean isDragMode() {
        return MOVEMENT_MODE.get() == 1;
    }

    public static boolean isCustomTabDelay() {
        return DELAY_FIRST_TAB.get() == 1;
    }

    public static int tabSwitchDelay() {
        return TAB_SWITCH_DELAY.get();
    }
}
