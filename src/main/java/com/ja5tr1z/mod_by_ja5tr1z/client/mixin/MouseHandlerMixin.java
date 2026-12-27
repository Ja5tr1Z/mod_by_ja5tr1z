package com.ja5tr1z.mod_by_ja5tr1z.client.mixin;

import com.ja5tr1z.mod_by_ja5tr1z.client.DragController;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class MouseHandlerMixin {
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow protected int imageWidth;
    @Shadow protected int imageHeight;
    @Shadow protected AbstractContainerMenu menu;
    @Shadow private ItemStack draggingItem;

    @Inject(method = "mouseClicked(DDI)Z", at = @At("HEAD"), cancellable = true)
    private void beginDrag(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        DragController.beginPress(mouseX, mouseY, button, cir, this.leftPos, this.topPos, this.menu);
    }

    @Inject(method = "mouseDragged(DDIDD)Z", at = @At("HEAD"), cancellable = true)
    private void keepDrag(double mouseX, double mouseY, int button, double dragX, double dragY,
            CallbackInfoReturnable<Boolean> cir) {
        DragController.trackDrag(cir);
    }

    @Inject(method = "mouseReleased(DDI)Z", at = @At("HEAD"), cancellable = true)
    private void finishDrag(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        DragController.finishRelease(mouseX, mouseY, button, cir, this.leftPos, this.topPos,
                this.imageWidth, this.imageHeight, this.menu);
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("HEAD"))
    private void trackTabHover(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick,
            CallbackInfo ci) {
        DragController.updateFrame(mouseX, mouseY, this.leftPos, this.topPos, this.menu);
    }

    @Inject(
            method = "renderFloatingItem(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
            at = @At("HEAD"), cancellable = true)
    private void altRenderFloatingItem(GuiGraphics guiGraphics, ItemStack stack, int x, int y,
            String text, CallbackInfo ci) {
        int remainder = DragController.altRemainder();
        ItemStack carried = this.menu.getCarried();
        if (remainder < 0 || stack.isEmpty() || carried.isEmpty()
                || !ItemStack.isSameItemSameComponents(stack, carried)) {
            return;
        }

        ItemStack display = stack.copyWithCount(remainder);
        String label = remainder == 0 ? "§e0" : text;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 232.0F);
        guiGraphics.renderItem(display, x, y);
        guiGraphics.renderItemDecorations(Minecraft.getInstance().font, display, x,
                y - (this.draggingItem.isEmpty() ? 0 : 8), label);
        guiGraphics.pose().popPose();
        ci.cancel();
    }

    @Inject(method = "renderSlot(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/inventory/Slot;)V", at = @At("HEAD"))
    private void highlightAnalogSlots(GuiGraphics guiGraphics, Slot slot, CallbackInfo ci) {
        if (DragController.isAnalogPlaced(slot)) {
            guiGraphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, -2130706433);
        }
    }

    @Inject(method = "renderSlot(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/inventory/Slot;)V", at = @At("TAIL"))
    private void drawAltPreview(GuiGraphics guiGraphics, Slot slot, CallbackInfo ci) {
        var preview = DragController.altPreviewStack(slot);
        if (!preview.isEmpty()) {
            guiGraphics.renderItem(preview, slot.x, slot.y);
            guiGraphics.renderItemDecorations(Minecraft.getInstance().font, preview, slot.x, slot.y);
        }
    }
}
