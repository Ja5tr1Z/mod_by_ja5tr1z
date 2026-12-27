package com.ja5tr1z.mod_by_ja5tr1z.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.ja5tr1z.mod_by_ja5tr1z.Config;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public final class DragController {
    public static boolean dragging = false;
    public static ItemStack draggedStack = ItemStack.EMPTY;
    public static Slot draggedSlot = null;
    public static int dragButton = 0;
    public static Slot lastReleaseSlot = null;
    public static long lastReleaseTime = 0L;
    public static int lastReleaseButton = -1;
    private static long lastLogTime = System.nanoTime();
    private static CreativeModeTab hoveredTab = null;
    private static long tabHoverStart = 0L;
    private static int tabSwitchCount = 0;
    private static double lastMouseX = 0.0;
    private static double lastMouseY = 0.0;
    private static int lastLeftPos = 0;
    private static int lastTopPos = 0;
    private static AbstractContainerMenu lastMenu = null;
    private static boolean analogHeld = false;
    private static Slot analogLastSlot = null;
    private static boolean analogUsed = false;
    private static final Set<Slot> analogPlacedSlots = new HashSet<>();
    private static boolean doubleCollect = false;
    private static boolean altHeld = false;
    private static final Set<Slot> altSlots = new LinkedHashSet<>();
    private static final IdentityHashMap<Slot, ItemStack> altOriginal = new IdentityHashMap<>();
    private static ItemStack altBaseStack = ItemStack.EMPTY;
    private static int altInitialCount = 0;
    private static Slot altLastSlot = null;

    private DragController() {
    }

    private static String describe(ItemStack stack) {
        if (stack.isEmpty()) {
            return "empty";
        }

        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem())
                + " count=" + stack.getCount() + "/" + stack.getMaxStackSize();
    }

    private static String screenName() {
        Screen screen = Minecraft.getInstance().screen;
        return screen == null ? "none" : screen.getClass().getSimpleName();
    }

    private static void log(String message) {
        try {
            long now = System.nanoTime();
            long delta = (now - lastLogTime) / 1_000_000L;
            lastLogTime = now;
            String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss.SSS"));
            Path path = Minecraft.getInstance().gameDirectory.toPath().resolve("mbjf").resolve("log.txt");
            Files.createDirectories(path.getParent());
            Files.writeString(path, "[" + time + "] +" + delta + "ms " + message + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) {
        }
    }

    public static void beginPress(double mouseX, double mouseY, int button,
            CallbackInfoReturnable<Boolean> cir, int leftPos, int topPos, AbstractContainerMenu menu) {
        log("PRESS start button=" + button + " x=" + mouseX + " y=" + mouseY
                + " left=" + leftPos + " top=" + topPos + " screen=" + screenName()
                + " dragMode=" + Config.isDragMode() + " dragging=" + dragging
                + " carried=" + describe(menu.getCarried()));

        if (!Config.isDragMode() || dragging) {
            log("PRESS reject disabled-or-dragging");
            return;
        }

        altHeld = false;
        altSlots.clear();
        altOriginal.clear();
        altLastSlot = null;

        if (Screen.hasShiftDown()) {
            log("PRESS reject shift - vanilla handling");
            return;
        }

        if (button != 0 && button != 1 && !(button == 2 && isCreativeScreen())) {
            log("PRESS reject button");
            return;
        }

        Slot slot = findSlot(mouseX, mouseY, leftPos, topPos, menu);
        if (slot == null || !slot.hasItem()) {
            log("PRESS reject no-slot slot=" + (slot == null ? "null" : slot.index));
            return;
        }

        log("PRESS slot index=" + slot.index + " containerSlot=" + slot.getContainerSlot()
                + " item=" + describe(slot.getItem()) + " creativeTab=" + isCreativeTabSlot(slot));

        if (isCreativeScreen() && isDestroySlot(slot)) {
            log("PRESS reject destroy slot");
            return;
        }

        if (button != 2 && !slot.mayPickup(Minecraft.getInstance().player)) {
            log("PRESS reject mayPickup");
            return;
        }

        long now = Util.getMillis();
        boolean doublePress = slot == lastReleaseSlot && now - lastReleaseTime < 200L
                && lastReleaseButton == button;
        if (doublePress && button == 0 && !isCreativeScreen()) {
            dragging = true;
            draggedStack = slot.getItem().copy();
            draggedSlot = slot;
            dragButton = button;
            doubleCollect = true;
            resetTabHover();
            analogHeld = false;
            analogLastSlot = null;
            analogUsed = false;
            analogPlacedSlots.clear();
            log("PRESS double-collect slot=" + slot.index + " item=" + describe(slot.getItem()));
            sendClick(slot.index, 0, ClickType.PICKUP, menu);
            sendClick(slot.index, 0, ClickType.PICKUP_ALL, menu);
            cir.setReturnValue(true);
            return;
        }

        if (doublePress && button == 0 && isCreativeScreen()) {
            dragging = true;
            draggedSlot = slot;
            dragButton = button;
            doubleCollect = true;
            resetTabHover();
            analogHeld = false;
            analogLastSlot = null;
            analogUsed = false;
            analogPlacedSlots.clear();

            ItemStack base = slot.getItem().copy();
            int max = base.getMaxStackSize();
            int collected = 0;
            for (Slot other : menu.slots) {
                if (!other.isActive() || !other.hasItem()
                        || !ItemStack.isSameItemSameComponents(other.getItem(), base)) {
                    continue;
                }
                if (collected >= max) {
                    break;
                }
                int added = Math.min(other.getItem().getCount(), max - collected);
                net.minecraft.client.Minecraft.getInstance().gameMode
                        .handleCreativeModeItemAdd(ItemStack.EMPTY, creativeServerIndex(other));
                other.set(ItemStack.EMPTY);
                collected += added;
            }

            ItemStack result = base.copyWithCount(collected);
            draggedStack = result;
            menu.setCarried(result);
            log("PRESS double-collect creative result=" + describe(result));
            cir.setReturnValue(true);
            return;
        }

        doubleCollect = false;
        dragging = true;
        draggedStack = button == 2
                ? slot.getItem().copyWithCount(slot.getItem().getMaxStackSize())
                : slot.getItem().copy();
        draggedSlot = slot;
        dragButton = button;
        resetTabHover();
        analogHeld = false;
        analogLastSlot = null;
        analogUsed = false;

        log("PRESS accept dragging=" + dragging + " snapshot=" + describe(draggedStack)
                + " dragButton=" + dragButton + " cancelVanilla=" + (button != 2 && !isCreativeScreen()));

        if (button != 2 && !isCreativeScreen()) {
            sendClick(slot.index, button, ClickType.PICKUP, menu);
            cir.setReturnValue(true);
        }
    }

    public static void trackDrag(CallbackInfoReturnable<Boolean> cir) {
        if (!dragging) {
            return;
        }

        cir.setReturnValue(true);
    }

    public static void updateTabHover(double mouseX, double mouseY, int leftPos, int topPos) {
        if (!Config.isDragMode() || !dragging
                || !(Minecraft.getInstance().screen instanceof CreativeModeInventoryScreen)) {
            return;
        }

        CreativeModeTab tab = findCreativeTab(mouseX, mouseY, leftPos, topPos);
        if (tab == null) {
            if (hoveredTab != null) {
                log("TAB leave tab=" + tabName(hoveredTab) + " held="
                        + (Util.getMillis() - tabHoverStart) + "ms");
                hoveredTab = null;
                tabHoverStart = 0L;
            }
            return;
        }

        long now = Util.getMillis();
        long threshold = tabThreshold();
        if (tab != hoveredTab) {
            hoveredTab = tab;
            tabHoverStart = now;
            log("TAB hover tab=" + tabName(tab) + " threshold=" + threshold
                    + "ms switches=" + tabSwitchCount + " button=" + dragButton);
            if (threshold > 0L) {
                return;
            }
        }

        if (isSelectedTab(tab)) {
            return;
        }

        long elapsed = now - tabHoverStart;
        if (elapsed < threshold) {
            return;
        }

        log("TAB switch tab=" + tabName(tab) + " held=" + elapsed + "ms threshold=" + threshold
                + "ms switches=" + tabSwitchCount + " button=" + dragButton);
        if (selectTab(tab)) {
            tabSwitchCount++;
        }
        tabHoverStart = now;
    }

    public static void updateFrame(double mouseX, double mouseY, int leftPos, int topPos,
            AbstractContainerMenu menu) {
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        lastLeftPos = leftPos;
        lastTopPos = topPos;
        lastMenu = menu;
        updateTabHover(mouseX, mouseY, leftPos, topPos);
        updateAnalogHover();
        updateAltHover();
    }

    public static void analogKeyState(boolean down) {
        if (down) {
            if (analogHeld) {
                return;
            }
            analogHeld = true;
            analogPlacedSlots.clear();
            if (!dragging || lastMenu == null) {
                return;
            }
            Slot pressed = findSlot(lastMouseX, lastMouseY, lastLeftPos, lastTopPos, lastMenu);
            analogLastSlot = pressed;
            log("ANALOG press key=" + ModKeys.RIGHT_CLICK_ANALOG.getKey().getName()
                    + " carried=" + describe(draggedStack));
            analogClick(pressed, true);
            return;
        }

        if (analogHeld) {
            log("ANALOG release key=" + ModKeys.RIGHT_CLICK_ANALOG.getKey().getName());
        }
        analogHeld = false;
        analogLastSlot = null;
        analogPlacedSlots.clear();
    }

    public static boolean isAnalogPlaced(Slot slot) {
        return (analogHeld && analogPlacedSlots.contains(slot))
                || (altHeld && altSlots.contains(slot));
    }

    private static void updateAnalogHover() {
        if (!dragging || !analogHeld || altHeld || lastMenu == null) {
            return;
        }

        Slot slot = findSlot(lastMouseX, lastMouseY, lastLeftPos, lastTopPos, lastMenu);
        if (slot == null || analogPlacedSlots.contains(slot)) {
            return;
        }

        analogLastSlot = slot;
        analogClick(slot, false);
    }

    private static void analogClick(Slot slot, boolean initialPress) {
        if (slot == null || draggedStack.isEmpty() || lastMenu == null
                || analogPlacedSlots.contains(slot)) {
            return;
        }

        if (!initialPress && isDestroySlot(slot)) {
            return;
        }

        ItemStack carried = draggedStack;
        ItemStack target = slot.getItem();
        boolean same = ItemStack.isSameItemSameComponents(target, carried);
        ItemStack next = carried.copy();

        if (target.isEmpty()) {
            if (!slot.mayPlace(carried)) {
                return;
            }
            next.shrink(1);
        } else if (same) {
            int limit = Math.min(slot.getMaxStackSize(carried), carried.getMaxStackSize());
            if (!slot.mayPlace(carried) || target.getCount() >= limit) {
                return;
            }
            next.shrink(1);
        } else if (initialPress && slot.mayPlace(carried)
                && carried.getCount() <= slot.getMaxStackSize(carried)) {
            next = target.copy();
        } else {
            return;
        }

        log("ANALOG slot=" + slot.index + " target=" + describe(target) + " before=" + describe(carried)
                + " after=" + describe(next));
        if (isCreativeScreen()) {
            clickCreative(slot, 1);
        } else {
            sendClick(slot.index, 1, ClickType.PICKUP, lastMenu);
        }
        draggedStack = next;
        analogUsed = true;
        analogPlacedSlots.add(slot);
        if (next.isEmpty()) {
            clear();
        }
    }

    public static void altKeyState(boolean down) {
        if (down) {
            if (altHeld || analogHeld || !Config.isDragMode() || !dragging
                    || draggedStack.isEmpty() || lastMenu == null) {
                return;
            }

            altHeld = true;
            altSlots.clear();
            altOriginal.clear();
            altBaseStack = draggedStack.copy();
            altInitialCount = draggedStack.getCount();
            altLastSlot = null;
            log("ALT press key=" + ModKeys.LEFT_CLICK_ANALOG.getKey().getName()
                    + " carried=" + describe(altBaseStack));
            if (!isCreativeScreen()) {
                sendQuickCraft(0, 0);
            }
            Slot pressed = findSlot(lastMouseX, lastMouseY, lastLeftPos, lastTopPos, lastMenu);
            altLastSlot = pressed;
            if (pressed != null && canAltSlot(pressed)) {
                addAltSlot(pressed);
            }
            return;
        }

        if (!altHeld) {
            return;
        }

        log("ALT release key=" + ModKeys.LEFT_CLICK_ANALOG.getKey().getName()
                + " slots=" + altSlots.size());
        if (isCreativeScreen()) {
            recomputeAltCreative();
        } else {
            sendQuickCraft(2, 0);
        }
        analogUsed = true;
        draggedStack = lastMenu == null ? ItemStack.EMPTY : lastMenu.getCarried().copy();
        altHeld = false;
        altSlots.clear();
        altOriginal.clear();
        altLastSlot = null;
    }

    private static void sendQuickCraft(int header, int slotId) {
        if (lastMenu == null || Minecraft.getInstance().gameMode == null) {
            return;
        }

        Minecraft.getInstance().gameMode.handleInventoryMouseClick(
                lastMenu.containerId, slotId, header, ClickType.QUICK_CRAFT, Minecraft.getInstance().player);
    }

    public static int altRemainder() {
        if (!altHeld || altSlots.isEmpty() || altBaseStack.isEmpty()) {
            return -1;
        }

        int count = altSlots.size();
        return altInitialCount - (altInitialCount / count) * count;
    }

    public static ItemStack altPreviewStack(Slot slot) {
        if (!altHeld || altSlots.isEmpty() || !altSlots.contains(slot)) {
            return ItemStack.EMPTY;
        }

        int perSlot = altInitialCount / altSlots.size();
        ItemStack original = altOriginal.get(slot);
        if (original == null) {
            return ItemStack.EMPTY;
        }

        int limit = Math.min(slot.getMaxStackSize(altBaseStack), altBaseStack.getMaxStackSize());
        ItemStack base = original.isEmpty() ? altBaseStack : original;
        return base.copyWithCount(Math.min(original.getCount() + perSlot, limit));
    }

    private static void updateAltHover() {
        if (!dragging || !altHeld || lastMenu == null) {
            return;
        }

        Slot slot = findSlot(lastMouseX, lastMouseY, lastLeftPos, lastTopPos, lastMenu);
        if (slot == altLastSlot) {
            return;
        }

        altLastSlot = slot;
        if (slot != null && !altSlots.contains(slot) && canAltSlot(slot)) {
            addAltSlot(slot);
        }
    }

    private static boolean canAltSlot(Slot slot) {
        if (!slot.isActive() || isDestroySlot(slot) || isCreativeTabSlot(slot)
                || !slot.mayPlace(altBaseStack)) {
            return false;
        }

        int index = slot.getContainerSlot();
        if (isCreativeScreen() && (index < 9 || index > 44)) {
            return false;
        }

        ItemStack current = slot.getItem();
        if (current.isEmpty()) {
            return true;
        }

        if (!ItemStack.isSameItemSameComponents(current, altBaseStack)) {
            return false;
        }

        int limit = Math.min(slot.getMaxStackSize(altBaseStack), altBaseStack.getMaxStackSize());
        return current.getCount() < limit;
    }

    private static void addAltSlot(Slot slot) {
        altSlots.add(slot);
        altOriginal.putIfAbsent(slot, slot.getItem().copy());
        if (!isCreativeScreen()) {
            sendQuickCraft(1, slot.index);
        }
        int perSlot = altInitialCount / altSlots.size();
        log("ALT add slot=" + slot.getContainerSlot() + " index=" + slot.index
                + " count=" + altSlots.size() + " per="
                + (altSlots.isEmpty() ? 0 : altInitialCount / altSlots.size()));
    }

    private static void recomputeAltCreative() {
        while (!altSlots.isEmpty()) {
            int count = altSlots.size();
            int perSlot = altInitialCount / count;
            if (perSlot <= 0) {
                Slot last = new ArrayList<>(altSlots).get(count - 1);
                altSlots.remove(last);
                altOriginal.remove(last);
                continue;
            }

            List<Slot> tooSmall = new ArrayList<>();
            for (Slot slot : altSlots) {
                int limit = Math.min(slot.getMaxStackSize(altBaseStack), altBaseStack.getMaxStackSize());
                if (limit - altOriginal.get(slot).getCount() < perSlot) {
                    tooSmall.add(slot);
                }
            }

            if (tooSmall.isEmpty()) {
                applyAltCreative(perSlot, altInitialCount % count);
                return;
            }

            altSlots.removeAll(tooSmall);
            for (Slot slot : tooSmall) {
                altOriginal.remove(slot);
            }
        }
    }

    private static void applyAltCreative(int perSlot, int remainder) {
        Minecraft minecraft = Minecraft.getInstance();
        for (Slot slot : altSlots) {
            ItemStack original = altOriginal.get(slot);
            ItemStack base = original.isEmpty() ? altBaseStack : original;
            ItemStack result = base.copyWithCount(original.getCount() + perSlot);
            minecraft.gameMode.handleCreativeModeItemAdd(result, creativeServerIndex(slot));
            slot.set(result);
            for (Slot inventorySlot : minecraft.player.inventoryMenu.slots) {
                if (inventorySlot.index == slot.getContainerSlot()) {
                    inventorySlot.set(result);
                    break;
                }
            }
        }
        minecraft.player.inventoryMenu.broadcastChanges();

        ItemStack carried = altBaseStack.copyWithCount(remainder);
        lastMenu.setCarried(carried);
        minecraft.player.inventoryMenu.setCarried(carried);
        draggedStack = carried.copy();
        log("ALT distribute creative slots=" + altSlots.size() + " per=" + perSlot
                + " carried=" + describe(carried));
    }

    private static long tabThreshold() {
        if (Config.isCustomTabDelay()) {
            return Math.max(0L, Config.tabSwitchDelay());
        }

        return tabSwitchCount == 0 ? 250L : 0L;
    }

    private static String tabName(CreativeModeTab tab) {
        try {
            return tab.getDisplayName().getString();
        } catch (Exception exception) {
            return String.valueOf(tab);
        }
    }

    private static boolean isSelectedTab(CreativeModeTab tab) {
        try {
            Field field = findField(CreativeModeInventoryScreen.class, "selectedTab");
            field.setAccessible(true);
            return field.get(null) == tab;
        } catch (Exception exception) {
            return false;
        }
    }

    private static boolean selectTab(CreativeModeTab tab) {
        Screen screen = Minecraft.getInstance().screen;
        if (!(screen instanceof CreativeModeInventoryScreen)) {
            return false;
        }

        try {
            Method method = findMethod(screen.getClass(), "selectTab");
            method.setAccessible(true);
            method.invoke(screen, tab);
            return true;
        } catch (Exception exception) {
            log("TAB switch failed tab=" + tabName(tab) + " error=" + exception);
            return false;
        }
    }

    private static void resetTabHover() {
        hoveredTab = null;
        tabHoverStart = 0L;
        tabSwitchCount = 0;
    }

    public static void finishRelease(double mouseX, double mouseY, int button,
            CallbackInfoReturnable<Boolean> cir, int leftPos, int topPos, int imageWidth, int imageHeight,
            AbstractContainerMenu menu) {
        log("RELEASE start button=" + button + " x=" + mouseX + " y=" + mouseY
                + " dragging=" + dragging + " snapshot=" + describe(draggedStack)
                + " carried=" + describe(menu.getCarried()) + " screen=" + screenName());

        if (!Config.isDragMode()) {
            log("RELEASE reject disabled");
            clear();
            return;
        }

        if (!dragging || (button != 0 && button != 1 && button != 2)) {
            log("RELEASE reject no-drag-or-button");
            return;
        }

        long now = Util.getMillis();
        boolean doubleRelease = lastReleaseSlot == draggedSlot
                && now - lastReleaseTime < 200L
                && lastReleaseButton == button;
        log("RELEASE double=" + doubleRelease + " since=" + (now - lastReleaseTime) + "ms"
                + " lastButton=" + lastReleaseButton + " lastSlot="
                + (lastReleaseSlot == null ? "null" : lastReleaseSlot.index)
                + " currentSlot=" + (draggedSlot == null ? "null" : draggedSlot.index));
        lastReleaseSlot = draggedSlot;
        lastReleaseTime = now;
        lastReleaseButton = button;

        Slot target = findSlot(mouseX, mouseY, leftPos, topPos, menu);
        boolean creative = isCreativeScreen();
        ItemStack carried = (analogUsed || doubleCollect ? menu.getCarried() : draggedStack).copy();
        log("RELEASE target=" + (target == null ? "null" : "index=" + target.index
                + " containerSlot=" + target.getContainerSlot() + " item=" + describe(target.getItem())
                + " mayPlace=" + target.mayPlace(carried)) + " creative=" + creative);

        if (button != 2 && creative && target != null && isCreativeTabSlot(target)) {
            menu.setCarried(ItemStack.EMPTY);
            clear();
            cir.setReturnValue(true);
            return;
        }

        if (button == 2) {
            if (creative) {
                if (target != null && isCreativeTabSlot(target)) {
                    menu.setCarried(ItemStack.EMPTY);
                } else if (target != null && canAccept(target, carried)) {
                    putCreative(target, carried, menu);
                } else if (target != null) {
                    storeCarriedCreative(carried, null, menu);
                } else {
                    boolean outsideInventory = mouseX < leftPos || mouseY < topPos
                            || mouseX >= leftPos + imageWidth || mouseY >= topPos + imageHeight;
                    boolean overTab = isOverCreativeTab(mouseX, mouseY, leftPos, topPos);
                    log("MIDDLE release outsideInventory=" + outsideInventory + " overTab=" + overTab);
                    if (outsideInventory && !overTab) {
                        dropCarriedCreative(carried, menu);
                    } else {
                        storeCarriedCreative(carried, draggedSlot, menu);
                    }
                }
            }

            clear();
            cir.setReturnValue(true);
            return;
        }

        int takeCount = dragButton == 2
                ? carried.getCount()
                : dragButton == 1
                        ? (carried.getCount() + 1) / 2
                        : carried.getCount();
        carried = carried.copyWithCount(takeCount);

        if (doubleRelease && button == 0 && creative && !doubleCollect) {
            ItemStack clicked = draggedStack.copy();
            int max = clicked.getMaxStackSize();
            int collected = carried.getCount();
            log("DOUBLE collect creative carried=" + collected + "/" + max);

            for (Slot other : menu.slots) {
                if (other == draggedSlot || !other.isActive() || !other.hasItem()) {
                    continue;
                }

                if (!other.mayPickup(Minecraft.getInstance().player)
                        || !ItemStack.isSameItemSameComponents(other.getItem(), clicked)) {
                    continue;
                }

                if (collected >= max) {
                    break;
                }

                int available = other.getItem().getCount();
                int added = Math.min(available, max - collected);
                net.minecraft.client.Minecraft.getInstance().gameMode
                        .handleCreativeModeItemAdd(ItemStack.EMPTY, creativeServerIndex(other));
                other.set(ItemStack.EMPTY);
                collected += added;
                log("DOUBLE collect slot=" + other.index + " took=" + added + " total=" + collected);
            }

            carried = clicked.copyWithCount(collected);
            menu.setCarried(carried);
            log("DOUBLE collect done result=" + describe(carried));
        }

        if (target != null && target != draggedSlot) {
            ItemStack targetStack = target.getItem();

            if (!target.mayPlace(carried)) {
                if (creative) {
                    storeCarriedCreative(carried, draggedSlot, menu);
                } else {
                    storeCarried(carried, draggedSlot, menu);
                }

                clear();
                cir.setReturnValue(true);
                return;
            }

            if (!targetStack.isEmpty()
                    && !ItemStack.isSameItemSameComponents(targetStack, carried)
                    && !draggedSlot.mayPlace(targetStack)) {
                if (creative) {
                    storeCarriedCreative(carried, draggedSlot, menu);
                } else {
                    storeCarried(carried, draggedSlot, menu);
                }

                clear();
                cir.setReturnValue(true);
                return;
            }

            ItemStack afterTarget;

            if (targetStack.isEmpty()) {
                afterTarget = ItemStack.EMPTY;
            } else if (ItemStack.isSameItemSameComponents(targetStack, carried)) {
                int limit = Math.min(target.getMaxStackSize(carried), carried.getMaxStackSize());
                int space = Math.max(0, limit - targetStack.getCount());
                int moved = Math.min(carried.getCount(), space);
                afterTarget = carried.copyWithCount(carried.getCount() - moved);
            } else {
                afterTarget = targetStack.copy();
            }

            if (creative) {
                clickCreative(target, 0);
                storeCarriedCreative(afterTarget, draggedSlot, menu);
            } else {
                sendClick(target.index, 0, ClickType.PICKUP, menu);
                storeCarried(afterTarget, draggedSlot, menu);
            }
        } else if (target == null) {
            boolean outsideInventory = mouseX < leftPos || mouseY < topPos
                    || mouseX >= leftPos + imageWidth || mouseY >= topPos + imageHeight;
            boolean overTab = isOverCreativeTab(mouseX, mouseY, leftPos, topPos);
            boolean outsideGui = outsideInventory && !overTab;
            log("RELEASE outsideInventory=" + outsideInventory + " overTab=" + overTab
                    + " outsideGui=" + outsideGui);
            if (outsideGui) {
                if (creative) {
                    dropCarriedCreative(carried, menu);
                } else {
                    sendClick(-999, 0, ClickType.PICKUP, menu);
                }
            } else if (creative) {
                storeCarriedCreative(carried, draggedSlot, menu);
            } else {
                storeCarried(carried, draggedSlot, menu);
            }
        } else if (creative) {
            storeCarriedCreative(carried, draggedSlot, menu);
        } else {
            storeCarried(carried, draggedSlot, menu);
        }

        clear();
        cir.setReturnValue(true);
    }

    private static void storeCarried(ItemStack stack, Slot preferred, AbstractContainerMenu menu) {
        if (stack.isEmpty()) {
            return;
        }

        if (preferred != null && canAccept(preferred, stack)) {
            sendClick(preferred.index, 0, ClickType.PICKUP, menu);
            return;
        }

        for (Slot slot : menu.slots) {
            if (slot == preferred || !slot.isActive()) {
                continue;
            }

            if (slot.getItem().isEmpty() && slot.mayPlace(stack)) {
                sendClick(slot.index, 0, ClickType.PICKUP, menu);
                return;
            }
        }

        sendClick(-999, 0, ClickType.PICKUP, menu);
    }

    private static void sendClick(int slotId, int button, ClickType type, AbstractContainerMenu menu) {
        log("CLICK send slot=" + slotId + " button=" + button + " type=" + type
                + " containerId=" + menu.containerId + " carriedBefore=" + describe(menu.getCarried()));
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gameMode == null) {
            return;
        }

        minecraft.gameMode.handleInventoryMouseClick(menu.containerId, slotId, button, type, minecraft.player);
    }

    private static boolean canAccept(Slot slot, ItemStack stack) {
        if (!slot.mayPlace(stack)) {
            return false;
        }

        ItemStack current = slot.getItem();
        if (current.isEmpty()) {
            return true;
        }

        if (!ItemStack.isSameItemSameComponents(current, stack)) {
            return false;
        }

        return current.getCount() < Math.min(slot.getMaxStackSize(stack), stack.getMaxStackSize());
    }

    private static Slot findSlot(double mouseX, double mouseY, int leftPos, int topPos, AbstractContainerMenu menu) {
        for (Slot slot : menu.slots) {
            if (!slot.isActive()) {
                continue;
            }

            if (mouseX >= leftPos + slot.x - 1 && mouseX < leftPos + slot.x + 17
                    && mouseY >= topPos + slot.y - 1 && mouseY < topPos + slot.y + 17) {
                return slot;
            }
        }

        return null;
    }

    private static void clickCreative(Slot slot, int button) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen == null) {
            return;
        }

        Class<?> type = minecraft.screen.getClass();
        while (type != null) {
            try {
                Method method = type.getDeclaredMethod("slotClicked", Slot.class, int.class, int.class, ClickType.class);
                method.setAccessible(true);
                method.invoke(minecraft.screen, slot, slot == null ? -1 : slot.index, button, ClickType.PICKUP);
                return;
            } catch (NoSuchMethodException ignored) {
                type = type.getSuperclass();
            } catch (Exception exception) {
                return;
            }
        }
    }

    private static void storeCarriedCreative(ItemStack stack, Slot preferred, AbstractContainerMenu menu) {
        if (stack.isEmpty()) {
            return;
        }

        if (preferred != null && canAccept(preferred, stack)) {
            putCreative(preferred, stack, menu);
            return;
        }

        Inventory inventory = Minecraft.getInstance().player.getInventory();

        for (Slot slot : menu.slots) {
            int index = slot.getContainerSlot();
            if (slot.container == inventory && index >= 9 && index <= 35 && canAccept(slot, stack)) {
                putCreative(slot, stack, menu);
                return;
            }
        }

        for (Slot slot : menu.slots) {
            int index = slot.getContainerSlot();
            if (slot.container == inventory && index >= 36 && index <= 44 && canAccept(slot, stack)) {
                putCreative(slot, stack, menu);
                return;
            }
        }

        dropCarriedCreative(stack, menu);
    }

    private static void putCreative(Slot slot, ItemStack stack, AbstractContainerMenu menu) {
        log("CREATIVE put slot=" + slot.index + " containerSlot=" + slot.getContainerSlot()
                + " stack=" + describe(stack) + " current=" + describe(slot.getItem()));
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gameMode == null) {
            return;
        }

        ItemStack current = slot.getItem();
        ItemStack result;
        int moved;
        if (current.isEmpty()) {
            result = stack.copy();
            moved = stack.getCount();
        } else {
            result = current.copy();
            int limit = Math.min(slot.getMaxStackSize(stack), stack.getMaxStackSize());
            moved = Math.min(stack.getCount(), Math.max(0, limit - current.getCount()));
            result.grow(moved);
        }

        int index = creativeServerIndex(slot);

        log("CREATIVE put result=" + describe(result) + " serverSlot=" + index + " moved=" + moved);
        minecraft.gameMode.handleCreativeModeItemAdd(result, index);
        slot.set(result);
        minecraft.player.inventoryMenu.broadcastChanges();

        ItemStack remainder = stack.copyWithCount(stack.getCount() - moved);
        if (remainder.isEmpty()) {
            menu.setCarried(ItemStack.EMPTY);
        } else {
            storeCarriedCreative(remainder, null, menu);
        }
    }

    private static int creativeServerIndex(Slot slot) {
        return slot.getContainerSlot();
    }

    private static void dropCarriedCreative(ItemStack stack, AbstractContainerMenu menu) {
        log("CREATIVE drop stack=" + describe(stack));
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.player.drop(stack, true);
        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleCreativeModeItemDrop(stack);
        }
        menu.setCarried(ItemStack.EMPTY);
    }

    private static boolean isOverCreativeTab(double mouseX, double mouseY, int leftPos, int topPos) {
        return findCreativeTab(mouseX, mouseY, leftPos, topPos) != null;
    }

    private static CreativeModeTab findCreativeTab(double mouseX, double mouseY, int leftPos, int topPos) {
        Screen screen = Minecraft.getInstance().screen;
        if (!(screen instanceof CreativeModeInventoryScreen)) {
            return null;
        }

        try {
            Method check = findMethod(screen.getClass(), "checkTabClicked");
            check.setAccessible(true);
            double relativeX = mouseX - leftPos;
            double relativeY = mouseY - topPos;
            for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
                if (Boolean.TRUE.equals(check.invoke(screen, tab, relativeX, relativeY))) {
                    return tab;
                }
            }
        } catch (Exception ignored) {
        }

        return null;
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

    private static Method findMethod(Class<?> type, String name) throws NoSuchMethodException {
        Class<?> current = type;
        while (current != null) {
            for (Method method : current.getDeclaredMethods()) {
                if (method.getName().equals(name)) {
                    return method;
                }
            }
            current = current.getSuperclass();
        }

        throw new NoSuchMethodException(name);
    }

    private static boolean isDestroySlot(Slot slot) {
        try {
            Field field = findField(CreativeModeInventoryScreen.class, "destroyItemSlot");
            field.setAccessible(true);
            return field.get(Minecraft.getInstance().screen) == slot;
        } catch (Exception exception) {
            return false;
        }
    }

    private static boolean isCreativeTabSlot(Slot slot) {
        try {
            Field field = CreativeModeInventoryScreen.class.getDeclaredField("CONTAINER");
            field.setAccessible(true);
            return slot.container == field.get(null);
        } catch (Exception exception) {
            return false;
        }
    }

    private static boolean isCreativeScreen() {
        return Minecraft.getInstance().screen instanceof CreativeModeInventoryScreen;
    }

    private static void clear() {
        dragging = false;
        draggedStack = ItemStack.EMPTY;
        draggedSlot = null;
        dragButton = 0;
        resetTabHover();
        analogHeld = false;
        analogLastSlot = null;
        analogUsed = false;
        analogPlacedSlots.clear();
        doubleCollect = false;
        altHeld = false;
        altSlots.clear();
        altOriginal.clear();
        altLastSlot = null;
    }
}
