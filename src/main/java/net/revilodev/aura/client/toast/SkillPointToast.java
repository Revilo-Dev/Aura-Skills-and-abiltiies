package net.revilodev.aura.client.toast;

import net.revilodev.aura.client.GuiTexture;
import net.revilodev.aura.client.GuiText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.revilodev.aura.skills.SkillCategory;

public final class SkillPointToast implements Toast {
    private static final Object GLOBAL_TOKEN = new Object();
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("aura", "textures/gui/sprites/skill_toast.png");
    private static final long DISPLAY_TIME_MS = 5000L;
    private static final int TITLE_COLOR = 0x000000;
    private static final int SUBTITLE_COLOR = 0x1F4E8C;
    private final SkillCategory category;
    private final Object token;
    private final Component title;
    private Component subtitle;
    private final Item icon;
    private long lastChanged;
    private boolean changed;
    private Visibility wantedVisibility = Visibility.SHOW;

    public SkillPointToast(SkillCategory category, int points, Component title, Component subtitle, Item icon) {
        this(category, category, points, title, subtitle, icon);
    }

    private SkillPointToast(Object token, SkillCategory category, int points, Component title, Component subtitle, Item icon) {
        this.token = token;
        this.category = category;
        this.title = title;
        this.subtitle = subtitle;
        this.icon = icon;
    }

    public static void show(SkillCategory category, int delta, int total) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        ToastManager toasts = mc.gui.toastManager();
        SkillPointToast existing = toasts.getToast(SkillPointToast.class, category);
        if (existing != null) {
            existing.addPoints(delta);
            return;
        }

        String deltaText = delta == 1 ? "+1" : ("+" + delta);
        toasts.addToast(new SkillPointToast(
                category,
                delta,
                Component.translatable("toast.aura.skill_point_earned"),
                Component.translatable("toast.aura.skill_point_category_delta", category.title(), deltaText),
                category.icon()
        ));
    }

    public static void showGlobal(int delta, int total) {
        showGlobal(delta, total, Component.translatable("toast.aura.skill_point_earned"));
    }

    public static void showGlobal(int delta, int total, Component title) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        ToastManager toasts = mc.gui.toastManager();
        SkillPointToast existing = toasts.getToast(SkillPointToast.class, GLOBAL_TOKEN);
        if (existing != null) {
            existing.addPoints(delta);
            return;
        }

        String deltaText = delta == 1 ? "+1" : ("+" + delta);
        toasts.addToast(new SkillPointToast(
                GLOBAL_TOKEN,
                SkillCategory.STRENGTH,
                delta,
                title,
                Component.translatable("toast.aura.skill_point_delta", deltaText),
                SkillCategory.STRENGTH.icon()
        ));
    }

    @Override
    public Visibility getWantedVisibility() {
        return wantedVisibility;
    }

    @Override
    public void update(ToastManager manager, long time) {
        if (changed) {
            lastChanged = time;
            changed = false;
        }
        wantedVisibility = time - lastChanged >= DISPLAY_TIME_MS ? Visibility.HIDE : Visibility.SHOW;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long time) {
        GuiTexture.blit(graphics, TEXTURE, 0, 0, width(), height(), 0.0F, 0.0F, 1.0F, 1.0F);
        if (icon != null) graphics.item(new ItemStack(icon), 6, 6);
        GuiText.text(graphics, font, title, 30, 7, TITLE_COLOR, false);
        GuiText.text(graphics, font, subtitle, 30, 18, SUBTITLE_COLOR, false);
    }

    @Override
    public int width() {
        return 160;
    }

    @Override
    public int height() {
        return 32;
    }

    @Override
    public Object getToken() {
        return token;
    }

    private void addPoints(int delta) {
        if (delta <= 0) return;
        String deltaText = delta == 1 ? "+1" : ("+" + delta);
        subtitle = token == GLOBAL_TOKEN
                ? Component.translatable("toast.aura.skill_point_delta", deltaText)
                : Component.translatable("toast.aura.skill_point_category_delta", category.title(), deltaText);
        changed = true;
    }
}
