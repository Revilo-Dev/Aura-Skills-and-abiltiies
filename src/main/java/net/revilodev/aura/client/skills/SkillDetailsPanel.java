package net.revilodev.aura.client.skills;

import net.revilodev.aura.client.GuiTexture;
import net.revilodev.aura.client.GuiText;
import net.revilodev.aura.client.GuiMouse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import net.revilodev.aura.CodexMod;
import net.revilodev.aura.attributes.CodexAttributes;
import net.revilodev.aura.client.AuraClientConfig;
import net.revilodev.aura.skills.PlayerSkills;
import net.revilodev.aura.skills.SkillBalance;
import net.revilodev.aura.skills.SkillDefinition;
import net.revilodev.aura.skills.SkillsAttachments;
import net.revilodev.aura.skills.SkillsNetwork;
import net.revilodev.aura.skills.logic.SkillLogic;

import java.util.Locale;

// skill details panel
public final class SkillDetailsPanel extends AbstractWidget {
    private static final float SMALL_TEXT_SCALE = 0.62F;
    private static final float HEADER_TEXT_SCALE = 0.62F;
    private static final int BOTTOM_TEXT_PADDING = 8;
    private static final int CONTENT_TOP = 20;
    private static final int HEADER_ICON_SIZE = 12;

    private static final Identifier TEX_UP =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_upgrade_button.png");
    private static final Identifier TEX_UP_HOVER =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_upgrade_button_hover.png");
    private static final Identifier TEX_UP_DISABLED =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_upgrade_button_disabled.png");

    private static final Identifier TEX_DOWN =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_downgrade.png");
    private static final Identifier TEX_DOWN_HOVER =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_downgrade_hover.png");
    private static final Identifier TEX_DOWN_DISABLED =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_downgrade_disabled.png");

    private final Minecraft mc = Minecraft.getInstance();
    private SkillDefinition skill;
    private final UpgradeButton upgrade;
    private final DowngradeButton downgrade;
    private float scrollY = 0f;
    private int contentHeight = 0;

    public SkillDetailsPanel(int x, int y, int w, int h) {
        super(x, y, w, h, Component.empty());
        this.upgrade = new UpgradeButton(0, 0);
        this.downgrade = new DowngradeButton(0, 0);
        setBounds(x, y, w, h);
    }

    public AbstractButton upgradeButton() { return upgrade; }
    public AbstractButton downgradeButton() { return downgrade; }
    public boolean hasSkill() { return skill != null; }

    public void setBounds(int x, int y, int w, int h) {
        setX(x);
        setY(y);
        width = w;
        height = h;
        int by = y + h - 20;
        int total = upgrade.getWidth() + 2 + downgrade.getWidth();
        int start = x + (w - total) / 2;
        upgrade.setPosition(start, by);
        downgrade.setPosition(start + upgrade.getWidth() + 2, by);
    }

    public void setSkill(SkillDefinition s) {
        skill = s;
        scrollY = 0f;
    }

    public boolean isOnButtons(double mx, double my) {
        return (upgrade.visible && upgrade.isMouseOver(mx, my)) || (downgrade.visible && downgrade.isMouseOver(mx, my));
    }

    public boolean containsPoint(double mx, double my) {
        return mx >= getX() && mx <= getX() + width && my >= getY() && my <= getY() + height;
    }


    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!visible || !active || !GuiMouse.isLeft(button)) return false;
        if (upgrade.visible && upgrade.active && upgrade.isMouseOver(mouseX, mouseY)) {
            upgrade.onPress(null);
            return true;
        }
        if (downgrade.visible && downgrade.active && downgrade.isMouseOver(mouseX, mouseY)) {
            downgrade.onPress(null);
            return true;
        }
        return false;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
        if (!visible || mc.player == null || skill == null) {
            upgrade.visible = false;
            downgrade.visible = false;
            return;
        }

        int x = getX();
        int y = getY();
        int w = width;
        int h = height;

        gg.fill(x, y, x + w, y + h, 0xFF373737);
        gg.horizontalLine(x, x + w, y, 0xAA5A5A5A);
        PlayerSkills ps = mc.player.getData(SkillsAttachments.PLAYER_SKILLS.get());
        boolean editLocked = CodexAttributes.isAbilitySkillEditLocked(mc.player);
        boolean creative = mc.player.isCreative();
        int level = ps.level(skill.id());
        boolean unlocked = ps.canUnlock(skill.id());
        boolean canUp = !editLocked && !AuraClientConfig.blockUpgradeDowngrade() && unlocked
                && level < skill.maxLevel()
                && (creative || ps.points() > 0);
        boolean canDown = !editLocked && !AuraClientConfig.blockUpgradeDowngrade() && ps.canDowngrade(skill.id());
        GuiTexture.blit(gg, skill.icon(), x + 4, y + 4, HEADER_ICON_SIZE, HEADER_ICON_SIZE, ((float)(0) / (HEADER_ICON_SIZE)), ((float)(0) / (HEADER_ICON_SIZE)), ((float)((0) + (HEADER_ICON_SIZE)) / (HEADER_ICON_SIZE)), ((float)((0) + (HEADER_ICON_SIZE)) / (HEADER_ICON_SIZE)));
        drawScaledText(gg, skill.title(), x + 18, y + 5, 0xFFFFFF, HEADER_TEXT_SCALE);
        drawScaledText(gg, "level: " + level + "/" + skill.maxLevel(), x + 18, y + 11, 0xD0D0D0, HEADER_TEXT_SCALE);

        int viewportTop = y + CONTENT_TOP;
        int viewportBottom = upgrade.getY() - 10;
        int viewportHeight = Math.max(0, viewportBottom - viewportTop);
        contentHeight = measureContentHeight(skill, unlocked, level);
        int maxScroll = Math.max(0, contentHeight - viewportHeight + BOTTOM_TEXT_PADDING);
        scrollY = Mth.clamp(scrollY, 0f, maxScroll);

        gg.enableScissor(x + 2, viewportTop, x + w - 2, viewportBottom);
        int textY = viewportTop - Mth.floor(scrollY);
        textY = drawSmallWrapped(gg, skill.description(), x + 4, textY, w - 8, 0xE2E2E2) + 4;
        textY = drawSmallWrapped(gg, "effect: " + effectText(skill, level), x + 4, textY, w - 8, 0xA6D9FF) + 4;
        if (!unlocked) {
            drawSmallWrapped(gg, "requires: " + skill.parent().title() + " level 1", x + 4, textY, w - 8, 0xF0AAAA);
        }
        gg.disableScissor();

        upgrade.active = canUp;
        downgrade.active = canDown;
        upgrade.visible = true;
        downgrade.visible = true;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!visible || !active || skill == null) return false;
        int viewportTop = getY() + CONTENT_TOP;
        int viewportBottom = upgrade.getY() - 10;
        if (mouseX < getX() || mouseX > getX() + width) return false;
        if (mouseY < viewportTop || mouseY > viewportBottom) return false;
        int viewportHeight = Math.max(0, viewportBottom - viewportTop);
        int maxScroll = Math.max(0, contentHeight - viewportHeight + BOTTOM_TEXT_PADDING);
        if (maxScroll <= 0) return false;
        scrollY = Mth.clamp(scrollY - (float) (delta * 10), 0f, maxScroll);
        return true;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        return mouseScrolled(mouseX, mouseY, deltaY);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {}

    private int drawSmallWrapped(GuiGraphicsExtractor gg, String text, int x, int y, int width, int color) {
        int scaledWidth = Math.max(1, Mth.floor(width / SMALL_TEXT_SCALE));
        int yy = y;
        for (var line : mc.font.split(Component.literal(text), scaledWidth)) {
            gg.pose().pushMatrix();
            gg.pose().translate(x, yy);
            gg.pose().scale(SMALL_TEXT_SCALE, SMALL_TEXT_SCALE);
            GuiText.text(gg, mc.font, line, 0, 0, color, false);
            gg.pose().popMatrix();
            yy += Math.max(1, Mth.ceil(mc.font.lineHeight * SMALL_TEXT_SCALE));
        }
        return yy;
    }

    private void drawScaledText(GuiGraphicsExtractor gg, String text, int x, int y, int color, float scale) {
        gg.pose().pushMatrix();
        gg.pose().translate(x, y);
        gg.pose().scale(scale, scale);
        GuiText.text(gg, mc.font, text, 0, 0, color, false);
        gg.pose().popMatrix();
    }

    private int measureContentHeight(SkillDefinition def, boolean unlocked, int level) {
        int scaledWidth = Math.max(1, Mth.floor((width - 8) / SMALL_TEXT_SCALE));
        int lines = mc.font.split(Component.literal(def.description()), scaledWidth).size();
        lines += mc.font.split(Component.literal("effect: " + effectText(def, Math.max(1, level))), scaledWidth).size();
        if (!unlocked) lines += mc.font.split(Component.literal("requires: " + def.parent().title() + " level 1"), scaledWidth).size();
        return lines * Math.max(1, Mth.ceil(mc.font.lineHeight * SMALL_TEXT_SCALE));
    }

    private String effectText(SkillDefinition def, int level) {
        if (level <= 0) {
            return def.description();
        }
        int luckLevel = mc.player == null ? 0 : mc.player.getData(SkillsAttachments.PLAYER_SKILLS.get()).level(net.revilodev.aura.skills.SkillId.LUCK);
        return switch (def.id()) {
            case STRENGTH -> "+" + fmt(SkillBalance.strengthDamage(level)) + " damage";
            case POWER -> "+" + fmt(SkillBalance.powerDamage(level)) + " bow damage";
            case CRIT_POWER -> "+" + fmt(SkillBalance.critPowerDamage(level)) + "x crit damage";
            case HASTE -> "+" + fmt(SkillBalance.hasteBreakSpeed(level)) + " blocks/s";
            case BLAST_RESISTANCE -> "+" + fmt(SkillBalance.blastResistance(level) * 100.0D) + "% blast resistance";
            case RESISTANCE -> "+" + fmt(SkillBalance.resistance(level) * 100.0D) + "% resistance";
            case FIRE_RESISTANCE -> "+" + fmt(SkillBalance.fireResistance(level) * 100.0D) + "% fire resistance";
            case PROJECTILE_RESISTANCE -> "+" + fmt(SkillBalance.projectileResistance(level) * 100.0D) + "% projectile resistance";
            case KNOCKBACK_RESISTANCE -> "+" + fmt(SkillBalance.knockbackResistance(level) * 100.0D) + "% knockback resistance";
            case AGILITY -> "+" + fmt(SkillBalance.agilitySpeed(level) * 100.0D) + "% speed";
            case LEAPING -> "+" + fmt(SkillBalance.leapingBonus(level) * 100.0D) + "% jump height";
            case ATTACK_SPEED -> "+" + fmt(SkillBalance.attackSpeed(level) * 100.0D) + "% attack speed";
            case SWIMMING_SPEED -> "+" + fmt(SkillBalance.swimmingSpeed(level) * 100.0D) + "% swimming speed";
            case VITALITY -> "+" + fmt(SkillBalance.vitalityHearts(level)) + " hearts";
            case REGENERATION -> "+" + fmt(SkillBalance.regenHeartsPerSecond(level) * 100.0D) + "% regen";
            case HEALTH_BOOST -> "+" + fmt(SkillBalance.lifeLeach(luckLevel) * 100.0D)
                    + "% chance to steal "
                    + fmt(SkillBalance.lifeLeachAmount() * 100.0D)
                    + "% max health";
            case CLEANSE -> "-" + fmt(SkillBalance.cleanseImmunities(level) * 100.0D) + "% negative effect duration and strength";
            case LUCK -> "+" + fmt(SkillBalance.luck(level)) + " luck";
            case LOOTING -> "+" + fmt(SkillBalance.lootingChance(level) * 100.0D) + "% looting";
            case FORTUNE -> "+" + SkillBalance.fortuneBonus(level) + " fortune";
            case LUCK_OF_THE_SEA -> "+" + fmt(SkillBalance.luckOfTheSea(level)) + " fishing luck";
            case XP_FORTUNE -> "+" + (level * 50) + "% XP gain";
        };
    }

    private String fmt(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-9) return Integer.toString((int) Math.rint(v));
        String s = String.format(Locale.ROOT, "%.2f", v);
        while (s.contains(".") && (s.endsWith("0") || s.endsWith("."))) s = s.substring(0, s.length() - 1);
        return s;
    }

    private final class UpgradeButton extends AbstractButton {
        UpgradeButton(int x, int y) { super(x, y, 58, 18, Component.literal("Upgrade")); }

        @Override
        public void onPress(net.minecraft.client.input.InputWithModifiers ignored) {
            if (!active || skill == null || AuraClientConfig.blockUpgradeDowngrade()) return;
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new SkillsNetwork.SkillActionPayload(skill.id().ordinal(), true));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ENCHANTMENT_TABLE_USE, 0.8F));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
            Identifier tex = !active ? TEX_UP_DISABLED : (isMouseOver(mouseX, mouseY) ? TEX_UP_HOVER : TEX_UP);
            GuiTexture.blit(gg, tex, getX(), getY(), width, height, ((float)(0) / (width)), ((float)(0) / (height)), ((float)((0) + (width)) / (width)), ((float)((0) + (height)) / (height)));
            float scale = 0.70F;
            int sw = Math.max(1, Mth.ceil(mc.font.width(getMessage()) * scale));
            int sh = Math.max(1, Mth.ceil(mc.font.lineHeight * scale));
            int tx = getX() + (width - sw) / 2;
            int ty = getY() + (height - sh) / 2;
            drawScaledText(gg, getMessage().getString(), tx, ty, active ? 0xFFFFFF : 0x808080, scale);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {}
    }

    private final class DowngradeButton extends AbstractButton {
        DowngradeButton(int x, int y) { super(x, y, 58, 18, Component.literal("Downgrade")); }

        @Override
        public void onPress(net.minecraft.client.input.InputWithModifiers ignored) {
            if (!active || skill == null || AuraClientConfig.blockUpgradeDowngrade()) return;
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new SkillsNetwork.SkillActionPayload(skill.id().ordinal(), false));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
            Identifier tex = !active ? TEX_DOWN_DISABLED : (isMouseOver(mouseX, mouseY) ? TEX_DOWN_HOVER : TEX_DOWN);
            GuiTexture.blit(gg, tex, getX(), getY(), width, height, ((float)(0) / (width)), ((float)(0) / (height)), ((float)((0) + (width)) / (width)), ((float)((0) + (height)) / (height)));
            float scale = 0.62F;
            int sw = Math.max(1, Mth.ceil(mc.font.width(getMessage()) * scale));
            int sh = Math.max(1, Mth.ceil(mc.font.lineHeight * scale));
            int tx = getX() + (width - sw) / 2;
            int ty = getY() + (height - sh) / 2;
            drawScaledText(gg, getMessage().getString(), tx, ty, active ? 0xFFFFFF : 0x808080, scale);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {}
    }
}
