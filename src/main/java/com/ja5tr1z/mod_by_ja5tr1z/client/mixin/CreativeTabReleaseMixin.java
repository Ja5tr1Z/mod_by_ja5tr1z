package com.ja5tr1z.mod_by_ja5tr1z.client.mixin;

import java.lang.reflect.Field;

import com.ja5tr1z.mod_by_ja5tr1z.client.DragController;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeTabReleaseMixin {
    @Inject(method = "mouseReleased(DDI)Z", at = @At("HEAD"), cancellable = true)
    private void blockTabSwitchWhileDragging(double mouseX, double mouseY, int button,
            CallbackInfoReturnable<Boolean> cir) {
        if (!DragController.dragging) {
            return;
        }

        Object self = this;
        DragController.finishRelease(mouseX, mouseY, button, cir,
                readInt(self, "leftPos"), readInt(self, "topPos"),
                readInt(self, "imageWidth"), readInt(self, "imageHeight"),
                (AbstractContainerMenu) readObject(self, "menu"));
    }

    private static int readInt(Object target, String name) {
        try {
            Field field = findField(target.getClass(), name);
            field.setAccessible(true);
            return field.getInt(target);
        } catch (Exception exception) {
            return 0;
        }
    }

    private static Object readObject(Object target, String name) {
        try {
            Field field = findField(target.getClass(), name);
            field.setAccessible(true);
            return field.get(target);
        } catch (Exception exception) {
            return null;
        }
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        Class<?> current = type;
        while (current != null) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }

        throw new NoSuchFieldException(name);
    }
}
