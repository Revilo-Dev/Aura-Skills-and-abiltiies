package net.revilodev.aura.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
// bottom pull tab button
public final class BottomPullTabButton extends AbstractButton {
    private static final int TAB_WIDTH = 32;
    private static final int NORMAL_HEIGHT = 32;
    private static final int SELECTED_HEIGHT = 35;
    private final Identifier baseTexture;
    private final Identifier pulledTexture;
    private final Identifier selectedTexture;
    private final Runnable onPress;
    private boolean selected;

    public BottomPullTabButton(int x, int y, Component label, Identifier baseTexture, Identifier pulledTexture, Identifier selectedTexture, Runnable onPress) {
        super(x, y, TAB_WIDTH, NORMAL_HEIGHT, label);
        this.baseTexture = baseTexture;
        this.pulledTexture = pulledTexture;
        this.selectedTexture = selectedTexture;
        this.onPress = onPress;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    @Override
    public void onPress(net.minecraft.client.input.InputWithModifiers ignored) {
        if (onPress != null) onPress.run();
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !active || !visible || !isMouseOver(mouseX, mouseY)) return false;
        onPress(null);
        return true;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
        Identifier texture = baseTexture;
        int texH = NORMAL_HEIGHT;
        int drawX = getX();
        if (selected && selectedTexture != null) {
            texture = selectedTexture;
            texH = SELECTED_HEIGHT;
        } else if (isHovered()) {
            texture = pulledTexture != null ? pulledTexture : baseTexture;
        }
        int drawY = getY() - Math.max(0, texH - NORMAL_HEIGHT);
        int drawH = texH;
        gg.blit(texture, drawX, drawY, width, drawH, ((float)(0) / (width)), ((float)(0) / (texH)), ((float)((0) + (width)) / (width)), ((float)((0) + (drawH)) / (texH)));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {}
}
