package net.revilodev.aura.client.toast;

import net.revilodev.aura.client.GuiTexture;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.util.List;

// level up toast
public final class LevelUpToast {
    private static final long DISPLAY_TIME_MS = 5000L;
    private static final long SLIDE_TIME_MS = 350L;
    private static final int BOX_WIDTH = 190;
    private static final int BOX_HEIGHT = 44;
    private static final int TOP_MARGIN = 12;
    private static final int TITLE_COLOR = 0xFFFFFF55;
    private static final int REWARD_COLOR = 0xFFFFFFFF;
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath("aura", "textures/gui/9-slice-bg.png");
    private static final int BACKGROUND_TEXTURE_WIDTH = 147;
    private static final int BACKGROUND_TEXTURE_HEIGHT = 166;

    private static Component title = Component.empty();
    private static Component rewardLine = Component.empty();
    private static long shownAt = -1L;

    private LevelUpToast() {}

    public static void show(int oldLevel, int newLevel, int skillPointsGained, int abilityPointsGained) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;

        title = Component.translatable("toast.aura.level_up_levels", oldLevel, newLevel);
        rewardLine = abilityPointsGained > 0
                ? Component.translatable("toast.aura.level_up_skill_points", Math.max(0, skillPointsGained))
                .append(Component.translatable("toast.aura.level_up_ability_points", abilityPointsGained))
                : Component.translatable("toast.aura.level_up_skill_points", Math.max(0, skillPointsGained));
        if (mc.player != null) {
            mc.player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 1.0F);
        }
        shownAt = Util.getMillis();
    }

    public static void render(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui.hud.isHidden() || shownAt < 0L) return;

        long elapsed = Util.getMillis() - shownAt;
        if (elapsed >= DISPLAY_TIME_MS) {
            shownAt = -1L;
            return;
        }

        GuiGraphicsExtractor gg = event.getGuiGraphics();
        Font font = mc.font;
        long visibleFor = DISPLAY_TIME_MS;
        float slide = toastSlide(elapsed, visibleFor);
        int x = (gg.guiWidth() - BOX_WIDTH) / 2;
        boolean top = levelBarAtTop();
        int targetY = top ? 36 : gg.guiHeight() - BOX_HEIGHT - 12;
        int hiddenY = top ? -BOX_HEIGHT : gg.guiHeight();
        int y = Math.round(hiddenY + (targetY - hiddenY) * slide);

        gg.pose().pushMatrix();
        gg.pose().translate(0.0F, 0.0F);
        drawNineSlice(gg, x, y, BOX_WIDTH, BOX_HEIGHT);
        gg.fill(x + 3, y + 21, x + BOX_WIDTH - 3, y + 22, 0xFF8E6B25);
        gg.centeredText(font, title, x + BOX_WIDTH / 2, y + 7, TITLE_COLOR);
        gg.centeredText(font, rewardLine, x + BOX_WIDTH / 2, y + 28, REWARD_COLOR);
        gg.pose().popMatrix();
    }

    private static void drawNineSlice(GuiGraphicsExtractor gg, int x, int y, int width, int height) {
        int textureSize = 16;
        int slice = 3;
        int middleSourceSize = textureSize - slice * 2;
        int middleWidth = width - slice * 2;
        int middleHeight = height - slice * 2;

        drawNineSlicePart(gg, x, y, slice, slice, 0, 0, slice, slice);
        drawNineSlicePart(gg, x + slice, y, middleWidth, slice, slice, 0, middleSourceSize, slice);
        drawNineSlicePart(gg, x + width - slice, y, slice, slice, textureSize - slice, 0, slice, slice);
        drawNineSlicePart(gg, x, y + slice, slice, middleHeight, 0, slice, slice, middleSourceSize);
        drawNineSlicePart(gg, x + slice, y + slice, middleWidth, middleHeight, slice, slice, middleSourceSize, middleSourceSize);
        drawNineSlicePart(gg, x + width - slice, y + slice, slice, middleHeight, textureSize - slice, slice, slice, middleSourceSize);
        drawNineSlicePart(gg, x, y + height - slice, slice, slice, 0, textureSize - slice, slice, slice);
        drawNineSlicePart(gg, x + slice, y + height - slice, middleWidth, slice, slice, textureSize - slice, middleSourceSize, slice);
        drawNineSlicePart(gg, x + width - slice, y + height - slice, slice, slice, textureSize - slice, textureSize - slice, slice, slice);
    }

    private static void drawNineSlicePart(
            GuiGraphicsExtractor gg,
            int x,
            int y,
            int width,
            int height,
            int sourceX,
            int sourceY,
            int sourceWidth,
            int sourceHeight
    ) {
        GuiTexture.blit(gg, BACKGROUND, x, y, width, height, (float) sourceX / BACKGROUND_TEXTURE_WIDTH,
                (float) sourceY / BACKGROUND_TEXTURE_HEIGHT, (float) sourceWidth / BACKGROUND_TEXTURE_WIDTH,
                (float) sourceHeight / BACKGROUND_TEXTURE_HEIGHT);
    }

    private static boolean levelBarAtTop() {
        try {
            List<String> lines = Files.readAllLines(FMLPaths.CONFIGDIR.get().resolve("levelup-client.toml"));
            return lines.stream().noneMatch(line -> line.replace(" ", "").equalsIgnoreCase("levelHudPosition=\"bottom\""));
        } catch (Exception ignored) {
            return true;
        }
    }

    private static float toastSlide(long elapsed, long visibleFor) {
        if (elapsed <= SLIDE_TIME_MS) {
            return easeOut(elapsed / (float) SLIDE_TIME_MS);
        }
        if (elapsed >= visibleFor - SLIDE_TIME_MS) {
            return easeOut(Math.max(0.0F, (visibleFor - elapsed) / (float) SLIDE_TIME_MS));
        }
        return 1.0F;
    }

    private static float easeOut(float value) {
        float clamped = Math.max(0.0F, Math.min(1.0F, value));
        float inv = 1.0F - clamped;
        return 1.0F - inv * inv * inv;
    }
}
