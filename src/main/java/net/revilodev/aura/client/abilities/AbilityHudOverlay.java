package net.revilodev.aura.client.abilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.revilodev.aura.CodexMod;
import net.revilodev.aura.abilities.AbilitiesAttachments;
import net.revilodev.aura.abilities.AbilityConfig;
import net.revilodev.aura.abilities.AbilityDefinition;
import net.revilodev.aura.abilities.AbilityElement;
import net.revilodev.aura.abilities.AbilityId;
import net.revilodev.aura.abilities.AbilityRegistry;
import net.revilodev.aura.abilities.PlayerAbilities;
import net.revilodev.aura.client.AuraClientConfig;
import net.revilodev.aura.abilities.logic.AbilityScaling;
import net.revilodev.aura.skills.PlayerSkills;
import net.revilodev.aura.skills.SkillsAttachments;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@OnlyIn(Dist.CLIENT)
public final class AbilityHudOverlay {
    private static final int SLOT_SIZE = 20;
    private static final int SLOT_STEP = 20;
    private static final int BAR_HEIGHT = 22;
    private static final int BAR_FULL_WIDTH = 82;
    private static final int SELECTOR_WIDTH = 24;
    private static final int SELECTOR_HEIGHT = 23;
    private static final Identifier ABILITY_BAR_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/hud/abilitybar.png");
    private static final Identifier ABILITY_BAR_SELECTOR_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/hud/abilitybar-selector.png");
    private static final Identifier SOUL_BAR_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/hud/abilitybar-souls.png");
    private static final Identifier SOUL_BAR_FILL_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/hud/abilitybar-souls-bar.png");
    private static final Identifier SOUL_BAR_CHANGE_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/levelbar-small-progress-change.png");
    private static final int SOUL_BAR_CHANGE_TEXTURE_WIDTH = 95;
    private static final Identifier JUMP_ICON_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/hud/jump-icon.png");
    private static final int GRID_COLUMNS = 4;
    private static final int GRID_ROWS = 2;
    private static final long FAIL_FLASH_MS = 350L;
    private static final long SOUL_CHANGE_ANIMATION_MS = 350L;
    private static final long SOUL_CHANGE_DELAY_MS = 300L;
    private static final Map<AbilityId, FailureState> FAILURES = new EnumMap<>(AbilityId.class);
    private static UUID soulAnimationPlayer;
    private static int lastSoulValue = -1;
    private static int lastSoulMax = -1;
    private static float soulMainValue = -1.0F;
    private static float soulMainStart;
    private static float soulMainTarget;
    private static long soulMainAnimationStart;
    private static float soulChangeValue = -1.0F;
    private static float soulChangeStartValue;
    private static float soulChangeTarget;
    private static long soulChangeAnimationStart;
    private static long soulChangeDelayUntil;

    private AbilityHudOverlay() {}

    public static void notifyFailedUse(AbilityId id, AbilityKeybinds.AbilityUseFail reason) {
        if (id == null) return;
        FailureState state = FAILURES.computeIfAbsent(id, ignored -> new FailureState());
        state.reason = reason;
        state.untilMs = System.currentTimeMillis() + FAIL_FLASH_MS;
        if (reason == AbilityKeybinds.AbilityUseFail.SOULS) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_BREAK.value(), 0.8F, 0.7F));
        }
    }

    public static void render(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.hud.isHidden() || !AbilityConfig.hudEnabled() || !AuraClientConfig.hudDisplayEnabled()) return;

        PlayerAbilities abilities = mc.player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        PlayerSkills skills = mc.player.getData(SkillsAttachments.PLAYER_SKILLS.get());
        GuiGraphicsExtractor gg = event.getGuiGraphics();

        // alt shows selection grid
        boolean showGrid = Minecraft.getInstance().hasAltDown();
        List<AbilityId> displayed = showGrid
                ? AbilityKeybinds.altDisplayAbilities()
                : activeSelectionAbilities(abilities);
        drawLeapCharges(gg, abilities.activeTicks(AbilityId.WIND_LEAP));
        boolean soulbar = AbilityConfig.soulbarEnabled() && AbilityConfig.soulbarDisplayEnabled();
        if (displayed.isEmpty() && !soulbar) return;

        int columns = showGrid ? Math.min(GRID_COLUMNS, displayed.size()) : displayed.size();
        int rows = showGrid ? Math.min(GRID_ROWS, (int) Math.ceil(displayed.size() / (double) GRID_COLUMNS)) : 1;
        int contentWidth = soulbar && !showGrid ? BAR_FULL_WIDTH : (showGrid ? (SLOT_SIZE + (Math.max(0, columns - 1) * SLOT_STEP)) : (2 + columns * SLOT_STEP));
        int contentHeight = soulbar && !showGrid ? 30 : (showGrid ? (SLOT_SIZE + (Math.max(0, rows - 1) * SLOT_STEP)) : BAR_HEIGHT);
        Origin origin = resolveOrigin(gg, contentWidth, contentHeight, AuraClientConfig.hudPosition());

        if (showGrid) {
            int max = Math.min(displayed.size(), GRID_COLUMNS * GRID_ROWS);
            for (int i = 0; i < max; i++) {
                int col = i % GRID_COLUMNS;
                int row = i / GRID_COLUMNS;
                drawAbility(gg, mc.font, origin.x + col * SLOT_STEP, origin.y + row * SLOT_STEP, displayed.get(i), abilities, skills, displayed.get(i) == AbilityKeybinds.altSelection(), true);
            }
        } else {
            int barWidth = soulbar ? BAR_FULL_WIDTH : Math.min(BAR_FULL_WIDTH, 2 + displayed.size() * SLOT_STEP);
            if (soulbar) drawSoulbar(gg, origin.x, origin.y, abilities.souls(), abilities.maxSouls());
            else gg.blit(ABILITY_BAR_TEX, origin.x, origin.y, barWidth, BAR_HEIGHT, ((float)(0) / (BAR_FULL_WIDTH)), ((float)(0) / (BAR_HEIGHT)), ((float)((0) + (barWidth)) / (BAR_FULL_WIDTH)), ((float)((0) + (BAR_HEIGHT)) / (BAR_HEIGHT)));
            for (int i = 0; i < displayed.size(); i++) {
                int slotX = origin.x + 1 + i * SLOT_STEP;
                int slotY = origin.y + 1;
                drawAbility(gg, mc.font, slotX, slotY, displayed.get(i), abilities, skills, false, false);
                if (displayed.get(i) == AbilityKeybinds.altSelection()) {
                    gg.blit(ABILITY_BAR_SELECTOR_TEX, slotX - 2, slotY - 2, SELECTOR_WIDTH, SELECTOR_HEIGHT, ((float)(0) / (SELECTOR_WIDTH)), ((float)(0) / (SELECTOR_HEIGHT)), ((float)((0) + (SELECTOR_WIDTH)) / (SELECTOR_WIDTH)), ((float)((0) + (SELECTOR_HEIGHT)) / (SELECTOR_HEIGHT)));
                }
            }
        }
    }

    private static void drawSoulbar(GuiGraphicsExtractor gg, int x, int y, int souls, int maxSouls) {
        gg.blit(SOUL_BAR_TEX, x, y, 82, 30, ((float)(0) / (82)), ((float)(0) / (30)), ((float)((0) + (82)) / (82)), ((float)((0) + (30)) / (30)));
        SoulBarProgress barProgress = updateSoulChangeValue(souls, maxSouls);
        int fillWidth = Math.round(78.0F * barProgress.main());
        int changeWidth = Math.round(78.0F * barProgress.change());
        if (changeWidth > 0) gg.blit(SOUL_BAR_CHANGE_TEX, x + 2, y + 23, changeWidth, 5, ((float)(0) / (SOUL_BAR_CHANGE_TEXTURE_WIDTH)), ((float)(0) / (5)), ((float)((0) + (changeWidth)) / (SOUL_BAR_CHANGE_TEXTURE_WIDTH)), ((float)((0) + (5)) / (5)));
        if (fillWidth > 0) gg.blit(SOUL_BAR_FILL_TEX, x + 2, y + 23, fillWidth, 5, ((float)(2) / (82)), ((float)(23) / (30)), ((float)((2) + (fillWidth)) / (82)), ((float)((23) + (5)) / (30)));
        String soulText = Integer.toString(souls);
        Font font = Minecraft.getInstance().font;
        float textScale = 0.8F;
        gg.pose().pushMatrix();
        gg.pose().scale(textScale, textScale);
        int textX = Math.round((x + 41) / textScale) - font.width(soulText) / 2;
        int textY = Math.round((y + 23) / textScale);
        drawOutlinedText(gg, font, soulText, textX, textY, 0xFFFFFFFF, 0xFF404040);
        gg.pose().popMatrix();
    }

    private static SoulBarProgress updateSoulChangeValue(int souls, int maxSouls) {
        long now = System.currentTimeMillis();
        UUID playerId = Minecraft.getInstance().player == null ? null : Minecraft.getInstance().player.getUUID();
        float target = Math.max(0.0F, Math.min(1.0F, souls / (float) Math.max(1, maxSouls)));
        if (playerId == null || !playerId.equals(soulAnimationPlayer) || lastSoulValue < 0 || lastSoulMax < 0) {
            soulAnimationPlayer = playerId;
            lastSoulValue = souls;
            lastSoulMax = maxSouls;
            soulMainValue = target;
            soulMainStart = target;
            soulMainTarget = target;
            soulMainAnimationStart = now;
            soulChangeValue = target;
            soulChangeStartValue = target;
            soulChangeTarget = target;
            soulChangeAnimationStart = now;
            soulChangeDelayUntil = now;
            return new SoulBarProgress(target, target);
        }
        if (souls != lastSoulValue || maxSouls != lastSoulMax) {
            soulMainValue = interpolate(soulMainStart, soulMainTarget, now - soulMainAnimationStart);
            soulChangeValue = interpolate(soulChangeStartValue, soulChangeTarget, now - soulChangeAnimationStart);
            soulMainStart = soulMainValue;
            soulMainTarget = target;
            soulMainAnimationStart = now;
            soulChangeStartValue = soulChangeValue;
            soulChangeTarget = target;
            soulChangeAnimationStart = now + SOUL_CHANGE_DELAY_MS;
            soulChangeDelayUntil = soulChangeAnimationStart;
            lastSoulValue = souls;
            lastSoulMax = maxSouls;
        }
        soulMainValue = interpolate(soulMainStart, soulMainTarget, now - soulMainAnimationStart);
        if (now >= soulChangeDelayUntil) {
            soulChangeValue = interpolate(soulChangeStartValue, soulChangeTarget, now - soulChangeAnimationStart);
        }
        return new SoulBarProgress(soulMainValue, soulChangeValue);
    }

    private static float interpolate(float start, float target, long elapsed) {
        float progress = Math.min(1.0F, Math.max(0.0F, elapsed / (float) SOUL_CHANGE_ANIMATION_MS));
        float smooth = progress * progress * (3.0F - 2.0F * progress);
        return start + (target - start) * smooth;
    }

    private static void drawLeapCharges(GuiGraphicsExtractor gg, int charges) {
        int count = Math.min(2, Math.max(0, charges));
        int x = gg.guiWidth() / 2 - 3;
        int y = gg.guiHeight() / 2 + 10;
        for (int charge = 0; charge < count; charge++) {
            gg.blit(JUMP_ICON_TEX, x, y + charge * 5, 6, 5, ((float)(0) / (6)), ((float)(0) / (5)), ((float)((0) + (6)) / (6)), ((float)((0) + (5)) / (5)));
        }
    }

    private static List<AbilityId> activeSelectionAbilities(PlayerAbilities abilities) {
        if (abilities == null) return List.of();

        // prefer recent uses
        List<AbilityId> recent = abilities.recentAbilities().stream()
                .filter(id -> id != null && id.isSpecialization())
                .filter(id -> abilities.selectedSpecialization(id.element()) == id)
                .filter(id -> abilities.rank(id.core()) > 0)
                .limit(4)
                .toList();
        if (!recent.isEmpty()) {
            return recent;
        }

        // fallback to active picks
        List<AbilityId> selected = new ArrayList<>();
        for (AbilityElement element : AbilityElement.values()) {
            AbilityId id = abilities.selectedSpecialization(element);
            if (id != null && id.isSpecialization() && abilities.rank(id.core()) > 0) {
                selected.add(id);
            }
        }
        if (!selected.isEmpty()) {
            return List.copyOf(selected.subList(0, Math.min(4, selected.size())));
        }
        return List.of();
    }

    private static Origin resolveOrigin(GuiGraphicsExtractor gg, int contentWidth, int contentHeight, AbilityConfig.HudPosition position) {
        int margin = 8;
        int x = switch (position) {
            case TOP_RIGHT, BOTTOM_RIGHT -> gg.guiWidth() - margin - contentWidth;
            default -> margin;
        };
        int y = switch (position) {
            case TOP_LEFT, TOP_RIGHT -> margin;
            default -> gg.guiHeight() - margin - contentHeight;
        };
        return new Origin(x, y);
    }

    private static void drawAbility(GuiGraphicsExtractor gg, Font font, int x, int y, AbilityId id, PlayerAbilities abilities, PlayerSkills skills, boolean selected, boolean drawFrame) {
        if (id == null) return;

        // fail flash and shake
        FailureState failure = activeFailure(id);
        int shakeX = 0;
        if (failure != null) {
            double progress = (failure.untilMs - System.currentTimeMillis()) / (double) FAIL_FLASH_MS;
            progress = Math.max(0.0D, Math.min(1.0D, progress));
            shakeX = (int) Math.round(Math.sin(progress * Math.PI * 4.0D) * 1.5D * progress);
        }
        int drawX = x + shakeX;
        if (drawFrame) {
            int borderColor = selected ? 0xFFB67CFF : 0x80383838;
            int fillColor = failure != null ? 0xC0321212 : 0xB0101010;
            gg.fill(drawX, y, drawX + SLOT_SIZE, y + SLOT_SIZE, fillColor);
            gg.fill(drawX - 1, y - 1, drawX + SLOT_SIZE + 1, y, borderColor);
            gg.fill(drawX - 1, y + SLOT_SIZE, drawX + SLOT_SIZE + 1, y + SLOT_SIZE + 1, borderColor);
            gg.fill(drawX - 1, y, drawX, y + SLOT_SIZE, borderColor);
            gg.fill(drawX + SLOT_SIZE, y, drawX + SLOT_SIZE + 1, y + SLOT_SIZE, borderColor);
        }

        AbilityDefinition def = AbilityRegistry.def(id);
        if (def != null) {
            boolean finalForm = AbilityConfig.ultimateAbilitiesEnabled() && abilities.rank(id.core()) >= id.core().maxRank();
            gg.blit(id.iconTexture(finalForm), drawX + 2, y + 2, 16, 16, ((float)(0) / (16)), ((float)(0) / (16)), ((float)((0) + (16)) / (16)), ((float)((0) + (16)) / (16)));
        }

        // cooldown fill
        Minecraft minecraft = Minecraft.getInstance();
        int remaining = minecraft.player != null && minecraft.player.isCreative() ? 0 : abilities.cooldownTicks(id);
        if (remaining > 0) {
            int rank = Math.max(1, abilities.rank(id));
            int max = Math.max(1, AbilityScaling.cooldownTicks(id, rank, skills, minecraft.player));
            int overlay = (int) Math.ceil(16.0D * remaining / (double) max);
            gg.fill(drawX + 2, y + 18 - overlay, drawX + 18, y + 18, 0xA0000000);
            if (AbilityConfig.hudTimerText()) {
                String text = remaining > 20 ? Integer.toString((int) Math.ceil(remaining / 20.0D)) : String.format(java.util.Locale.ROOT, "%.1f", remaining / 20.0D);
                gg.centeredText(font, text, drawX + 10, y + 6, 0xFFFFFF);
            }
        }

        String keybind = compactKeybind(AbilityKeybinds.keyName(id));
        int labelWidth = Math.max(1, font.width(keybind));
        int labelX = drawX + SLOT_SIZE - labelWidth - 1;
        int labelY = y + SLOT_SIZE - font.lineHeight + 1;
        int textColor = failure != null ? 0xFF7878 : (abilities.unlocked(id) ? 0xFFF2D2 : 0x909090);
        drawOutlinedText(gg, font, keybind, labelX, labelY, textColor, 0xFF000000);
    }

    private static String compactKeybind(String keybind) {
        if (keybind == null || keybind.isBlank()) return "?";
        String cleaned = keybind.replace("key.keyboard.", "")
                .replace("KEY.", "")
                .replace("NumPad-", "N")
                .replace("NUMPAD", "N")
                .replace("Button ", "M");
        if (cleaned.length() <= 3) return cleaned.toUpperCase(java.util.Locale.ROOT);

        String[] parts = cleaned.split("\\s+");
        if (parts.length > 1) {
            StringBuilder out = new StringBuilder();
            for (String part : parts) {
                if (!part.isEmpty()) out.append(Character.toUpperCase(part.charAt(0)));
            }
            if (!out.isEmpty()) return out.toString();
        }
        return cleaned.substring(0, Math.min(3, cleaned.length())).toUpperCase(java.util.Locale.ROOT);
    }

    private static void drawOutlinedText(GuiGraphicsExtractor gg, Font font, String text, int x, int y, int color, int outlineColor) {
        // simple pixel outline
        gg.text(font, text, x - 1, y, outlineColor, false);
        gg.text(font, text, x + 1, y, outlineColor, false);
        gg.text(font, text, x, y - 1, outlineColor, false);
        gg.text(font, text, x, y + 1, outlineColor, false);
        gg.text(font, text, x, y, color, false);
    }

    private static FailureState activeFailure(AbilityId id) {
        FailureState state = FAILURES.get(id);
        if (state == null) return null;
        if (System.currentTimeMillis() > state.untilMs) {
            FAILURES.remove(id);
            return null;
        }
        return state;
    }

    private static final class FailureState {
        AbilityKeybinds.AbilityUseFail reason;
        long untilMs;
    }

    private record SoulBarProgress(float main, float change) {}

    private record Origin(int x, int y) {}
}
