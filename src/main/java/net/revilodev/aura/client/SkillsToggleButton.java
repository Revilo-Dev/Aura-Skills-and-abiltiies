package net.revilodev.aura.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

// skills toggle button
public final class SkillsToggleButton extends AbstractButton {
    private Identifier texNormal;
    private Identifier texHover;
    private final Runnable onPress;

    public SkillsToggleButton(int x, int y, Identifier normal, Identifier hover, Runnable onPress) {
        super(x, y, 20, 18, Component.empty());
        this.texNormal = normal;
        this.texHover = hover;
        this.onPress = onPress;
    }

    public void setTextures(Identifier normal, Identifier hover) {
        this.texNormal = normal;
        this.texHover = hover;
    }

    @Override
    public void onPress(net.minecraft.client.input.InputWithModifiers ignored) {
        if (onPress != null) onPress.run();
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!GuiMouse.isLeft(button) || !active || !visible || !isMouseOver(mouseX, mouseY)) return false;
        onPress(null);
        return true;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
        boolean hovered = this.isMouseOver(mouseX, mouseY);
        Identifier tex = hovered ? texHover : texNormal;
        GuiTexture.blit(gg, tex, getX(), getY(), this.width, this.height, ((float)(0) / (this.width)), ((float)(0) / (this.height)), ((float)((0) + (this.width)) / (this.width)), ((float)((0) + (this.height)) / (this.height)));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {}
}
