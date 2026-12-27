package com.ja5tr1z.mod_by_ja5tr1z.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.common.ModConfigSpec.ValueSpec;

public class ModConfigSectionScreen extends ConfigurationScreen.ConfigurationSectionScreen {
    private final List<CycleButton<?>> cycleButtons = new ArrayList<>();
    private AbstractWidget textField;

    public ModConfigSectionScreen(Screen parent, ModConfig.Type type, ModConfig modConfig, Component title) {
        super(parent, type, modConfig, title);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (CycleButton<?> cycleButton : this.cycleButtons) {
                if (cycleButton.isMouseOver(mouseX, mouseY)) {
                    cycleButton.onPress();
                    return true;
                }
            }

            if (this.textField != null && this.textField.isMouseOver(mouseX, mouseY)) {
                this.setFocused(this.textField);
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected Element createIntegerValue(String key, ValueSpec spec, Supplier<Integer> source, Consumer<Integer> target) {
        if (key.equals("movement_mode") || key.equals("delay_first_tab")) {
            boolean first = key.equals("movement_mode");
            OptionInstance<Integer> option = new OptionInstance<>(getTranslationKey(key), OptionInstance.noTooltip(),
                    (caption, value) -> value == 1
                            ? Component.translatable(first
                                    ? "mod_by_ja5tr1z.config.movement_mode.drag"
                                    : "mod_by_ja5tr1z.config.delay_first_tab.custom")
                            : Component.translatable(first
                                    ? "mod_by_ja5tr1z.config.movement_mode.vanilla"
                                    : "mod_by_ja5tr1z.config.delay_first_tab.default"),
                    new Custom<>(List.of(0, 1)), source.get(), newValue -> {
                        if (!newValue.equals(source.get())) {
                            undoManager.add(v -> {
                                target.accept(v);
                                onChanged(key);
                            }, newValue, v -> {
                                target.accept(v);
                                onChanged(key);
                            }, source.get());
                        }
                    });

            AbstractWidget widget = option.createButton(Minecraft.getInstance().options);
            StringWidget label = createLabel(key, widget);
            if (widget instanceof CycleButton<?> cycleButton) {
                this.cycleButtons.add(cycleButton);
            }
            return new Element(null, Component.empty(), new WideRowWidget(label, widget));
        }

        if (key.equals("tab_switch_delay")) {
            EditBox box = new EditBox(font, Button.DEFAULT_WIDTH, Button.DEFAULT_HEIGHT, getTranslationComponent(key));
            box.setEditable(true);
            box.setMaxLength(6);
            box.setValue(String.valueOf(source.get()));
            box.setFilter(value -> value.matches("\\d{0,6}"));
            box.setResponder(value -> {
                boolean valid = value.matches("\\d{1,6}");
                if (valid) {
                    valid = Long.parseLong(value) <= 500000L;
                }
                box.setTextColor(valid ? EditBox.DEFAULT_TEXT_COLOR : 0xFFFF0000);
                this.doneButton.active = valid;
                if (valid) {
                    int newValue = Integer.parseInt(value);
                    if (newValue != source.get()) {
                        undoManager.add(v -> {
                            target.accept(v);
                            onChanged(key);
                        }, newValue, v -> {
                            target.accept(v);
                            onChanged(key);
                        }, source.get());
                    }
                }
            });
            this.textField = box;
            Component hint = Component.translatable("mod_by_ja5tr1z.config.tab_switch_delay.tooltip")
                    .append(Component.literal("\n"))
                    .append(Component.translatable("mod_by_ja5tr1z.config.tab_switch_delay.range"));
            box.setTooltip(Tooltip.create(hint));
            StringWidget label = createLabel(key, box);
            return new Element(null, Component.empty(), new WideRowWidget(label, box));
        }

        return super.createIntegerValue(key, spec, source, target);
    }

    private StringWidget createLabel(String key, AbstractWidget widget) {
        int width = Math.max(20, Minecraft.getInstance().screen.width - 10 - widget.getWidth());
        return new StringWidget(width, 20, getTranslationComponent(key), font).alignLeft();
    }

    private static class WideRowWidget extends AbstractWidget {
        private final StringWidget label;
        private final AbstractWidget button;

        WideRowWidget(StringWidget label, AbstractWidget button) {
            super(0, 0, Minecraft.getInstance().screen.width, 20, Component.empty());
            this.label = label;
            this.button = button;
        }

        @Override
        public void setPosition(int x, int y) {
            super.setPosition(x, y);
            int screenWidth = Minecraft.getInstance().screen.width;
            this.label.setPosition(5, y);
            this.button.setPosition(screenWidth - 5 - this.button.getWidth(), y);
        }

        @Override
        protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
            this.label.render(guiGraphics, mouseX, mouseY, partialTick);
            this.button.render(guiGraphics, mouseX, mouseY, partialTick);
        }

        @Override
        protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput narrationElementOutput) {
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !this.button.isMouseOver(mouseX, mouseY)) {
                return false;
            }

            if (this.button instanceof CycleButton<?> cycleButton) {
                cycleButton.onPress();
                return true;
            }

            this.button.mouseClicked(mouseX, mouseY, button);
            this.button.setFocused(true);
            return true;
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            return this.button.mouseReleased(mouseX, mouseY, button);
        }

        @Override
        public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
            return this.button.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }

        @Override
        public void mouseMoved(double mouseX, double mouseY) {
            this.button.mouseMoved(mouseX, mouseY);
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            return this.button.keyPressed(keyCode, scanCode, modifiers);
        }

        @Override
        public boolean charTyped(char codePoint, int modifiers) {
            return this.button.charTyped(codePoint, modifiers);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            return this.button.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }

        @Override
        public void setFocused(boolean focused) {
            super.setFocused(focused);
            this.button.setFocused(focused);
        }

        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            return this.button.isMouseOver(mouseX, mouseY);
        }
    }
}
