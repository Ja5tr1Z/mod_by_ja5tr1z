package com.ja5tr1z.mod_by_ja5tr1z.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

public final class ModKeys {
    public static final KeyMapping RIGHT_CLICK_ANALOG = new KeyMapping(
            "key.mod_by_ja5tr1z.right_click_analog", InputConstants.KEY_SPACE,
            "category.mod_by_ja5tr1z");

    public static final KeyMapping LEFT_CLICK_ANALOG = new KeyMapping(
            "key.mod_by_ja5tr1z.left_click_analog", InputConstants.KEY_LALT,
            "category.mod_by_ja5tr1z");

    private ModKeys() {
    }

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(RIGHT_CLICK_ANALOG);
        event.register(LEFT_CLICK_ANALOG);
    }

    public static void onKey(InputEvent.Key event) {
        boolean down = event.getAction() == InputConstants.PRESS
                || event.getAction() == InputConstants.REPEAT;
        boolean up = event.getAction() == InputConstants.RELEASE;

        if (RIGHT_CLICK_ANALOG.matches(event.getKey(), event.getScanCode())) {
            if (down) {
                DragController.analogKeyState(true);
            } else if (up) {
                DragController.analogKeyState(false);
            }
        }

        if (LEFT_CLICK_ANALOG.matches(event.getKey(), event.getScanCode())) {
            DragController.altKeyState(down);
        }
    }
}
