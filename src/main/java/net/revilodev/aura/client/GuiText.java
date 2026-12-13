package net.revilodev.aura.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class GuiText {
    private GuiText() {
    }

    public static void text(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color,
                            boolean dropShadow) {
        graphics.text(font, text, x, y, colorWithAlpha(color), dropShadow);
    }

    public static void text(GuiGraphicsExtractor graphics, Font font, FormattedCharSequence text, int x, int y,
                            int color, boolean dropShadow) {
        graphics.text(font, text, x, y, colorWithAlpha(color), dropShadow);
    }

    public static void text(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color,
                            boolean dropShadow) {
        graphics.text(font, text, x, y, colorWithAlpha(color), dropShadow);
    }

    public static int colorWithAlpha(int color) {
        return (color & 0xFF000000) == 0 ? color | 0xFF000000 : color;
    }
}
