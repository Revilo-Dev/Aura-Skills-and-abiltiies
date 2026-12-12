package net.revilodev.aura.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.revilodev.aura.CodexMod;

@OnlyIn(Dist.CLIENT)
// panel tab button
public final class PanelTabButton extends AbstractButton {
    private static final Identifier TAB =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/tab.png");
    private static final Identifier TAB_SELECTED =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/tab_selected.png");
    private static final int ICON_SIZE = 18;

    private final PanelTab tab;
    private final Runnable onPress;
    private boolean selected;

    public PanelTabButton(int x, int y, PanelTab tab, Runnable onPress) {
        super(x, y, 35, 27, Component.literal(tab.title()));
        this.tab = tab;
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
        Identifier texture = selected ? TAB_SELECTED : TAB;
        gg.blit(texture, getX(), getY(), width, height, ((float)(0) / (width)), ((float)(0) / (height)), ((float)((0) + (width)) / (width)), ((float)((0) + (height)) / (height)));
        gg.blit(tab.iconTexture(), getX() + 8, getY() + 4, ICON_SIZE, ICON_SIZE, ((float)(0) / (ICON_SIZE)), ((float)(0) / (ICON_SIZE)), ((float)((0) + (ICON_SIZE)) / (ICON_SIZE)), ((float)((0) + (ICON_SIZE)) / (ICON_SIZE)));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {}
}
