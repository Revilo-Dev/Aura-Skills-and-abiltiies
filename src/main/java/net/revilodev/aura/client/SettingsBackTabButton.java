package net.revilodev.aura.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.revilodev.aura.CodexMod;

/** Compact back tab used by the player and settings pages. */
public final class SettingsBackTabButton extends AbstractButton {
    private static final Identifier NORMAL = texture("textures/gui/sprites/editor/back_tab.png");
    private static final Identifier HOVERED = texture("textures/gui/sprites/editor/back_tab-hovered.png");

    private final Runnable action;

    public SettingsBackTabButton(int x, int y, Runnable action) {
        super(x, y, 27, 17, Component.translatable("gui.aura.back"));
        this.action = action;
    }

    @Override
    public void onPress(net.minecraft.client.input.InputWithModifiers ignored) {
        action.run();
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!GuiMouse.isLeft(button) || !active || !visible || !isMouseOver(mouseX, mouseY)) return false;
        onPress(null);
        return true;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Identifier texture = isMouseOver(mouseX, mouseY) ? HOVERED : NORMAL;
        GuiTexture.blit(graphics, texture, getX(), getY(), width, height, ((float)(0) / (width)), ((float)(0) / (height)), ((float)((0) + (width)) / (width)), ((float)((0) + (height)) / (height)));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {}

    private static Identifier texture(String path) {
        return Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, path);
    }
}
