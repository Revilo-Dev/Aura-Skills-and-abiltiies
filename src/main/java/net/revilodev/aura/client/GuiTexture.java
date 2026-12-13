package net.revilodev.aura.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public final class GuiTexture {
    private GuiTexture() {
    }

    public static void blit(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int width, int height,
                            float u0, float v0, float u1, float v1) {
        graphics.blit(texture, x, y, x + width, y + height, u0, u1, v0, v1);
    }
}
