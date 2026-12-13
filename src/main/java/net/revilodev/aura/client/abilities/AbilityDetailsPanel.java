package net.revilodev.aura.client.abilities;

import net.revilodev.aura.client.GuiTexture;
import net.revilodev.aura.client.GuiText;
import net.revilodev.aura.client.GuiMouse;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import net.revilodev.aura.CodexMod;
import net.revilodev.aura.client.AuraClientConfig;
import net.revilodev.aura.abilities.AbilitiesAttachments;
import net.revilodev.aura.abilities.AbilitiesNetwork;
import net.revilodev.aura.abilities.AbilityDefinition;
import net.revilodev.aura.abilities.AbilityId;
import net.revilodev.aura.abilities.AbilityConfig;
import net.revilodev.aura.abilities.AbilitySpecialization;
import net.revilodev.aura.abilities.PlayerAbilities;
import net.revilodev.aura.attributes.CodexAttributes;
import net.revilodev.aura.abilities.logic.AbilityScaling;
import net.revilodev.aura.skills.PlayerSkills;
import net.revilodev.aura.skills.SkillsAttachments;

import java.util.ArrayList;
import java.util.List;

// ability details panel
public final class AbilityDetailsPanel extends AbstractWidget {
    private static final float SMALL_TEXT_SCALE = 0.62F;
    private static final float HEADER_TEXT_SCALE = 0.62F;
    private static final int CONTENT_TOP = 23;
    private static final int CONTENT_BOTTOM_PADDING = 24;
    private static final int HEADER_ICON_SIZE = 12;
    private static final int SMALL_LINE_STEP = 5;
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
    private final UpgradeButton upgrade = new UpgradeButton(0, 0);
    private final DowngradeButton downgrade = new DowngradeButton(0, 0);
    private final SelectButton select = new SelectButton(0, 0);
    private AbilityDefinition ability;
    private float scrollY;
    private int contentHeight;
    private int keybindLeft;
    private int keybindTop;
    private int keybindRight;
    private int keybindBottom;
    private int contentTopOffset = 0;

    public AbilityDetailsPanel(int x, int y, int w, int h) {
        super(x, y, w, h, Component.empty());
        setBounds(x, y, w, h);
    }

    public AbstractButton upgradeButton() { return upgrade; }
    public AbstractButton downgradeButton() { return downgrade; }
    public AbstractButton selectButton() { return select; }
    public boolean hasAbility() { return ability != null; }

    public void setBounds(int x, int y, int w, int h) {
        setX(x);
        setY(y);
        width = w;
        height = h;
        int bottomY = y + h - 20;
        int total = upgrade.getWidth() + 2 + downgrade.getWidth();
        int start = x + (w - total) / 2;
        upgrade.setPosition(start, bottomY);
        downgrade.setPosition(start + upgrade.getWidth() + 2, bottomY);
        select.setPosition(x + (w - select.getWidth()) / 2, bottomY);
    }

    public void setAbility(AbilityDefinition ability) {
        this.ability = ability;
        this.scrollY = 0.0F;
        if (ability == null) {
            upgrade.visible = false;
            downgrade.visible = false;
            select.visible = false;
            select.active = false;
        }
    }

    public void setContentTopOffset(int contentTopOffset) {
        this.contentTopOffset = contentTopOffset;
    }

    public boolean isOnButtons(double mx, double my) {
        return (upgrade.visible && upgrade.isMouseOver(mx, my))
                || (downgrade.visible && downgrade.isMouseOver(mx, my))
                || (select.visible && select.isMouseOver(mx, my));
    }

    public boolean containsPoint(double mx, double my) {
        return mx >= getX() && mx <= getX() + width && my >= getY() && my <= getY() + height;
    }


    protected void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
        if (!visible || mc.player == null || ability == null) {
            upgrade.visible = false;
            downgrade.visible = false;
            select.visible = false;
            select.active = false;
            return;
        }

        int x = getX();
        int y = getY();
        int w = width;

        gg.fill(x, y, x + w, y + height, 0xFF373737);
        gg.horizontalLine(x, x + w, y, 0xAA5A5A5A);

        PlayerAbilities abilities = mc.player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        PlayerSkills skills = mc.player.getData(SkillsAttachments.PLAYER_SKILLS.get());
        boolean editLocked = CodexAttributes.isAbilitySkillEditLocked(mc.player);
        boolean creative = mc.player.isCreative();
        boolean affinityLocked = AbilityConfig.affinityLocked(abilities, ability.id());
        int level = abilities.rank(ability.id());
        int displayLevel = ability.type() == net.revilodev.aura.abilities.AbilityNodeType.SPECIALIZATION
                ? abilities.rank(ability.id().core())
                : level;
        boolean canUp = !editLocked && !affinityLocked && !AuraClientConfig.blockUpgradeDowngrade() && abilities.canUpgrade(ability.id(), creative);
        boolean canDown = !editLocked && !AuraClientConfig.blockUpgradeDowngrade() && abilities.canDowngrade(ability.id());
        boolean specialization = ability.type() == net.revilodev.aura.abilities.AbilityNodeType.SPECIALIZATION;
        boolean finalForm = AbilityConfig.ultimateAbilitiesEnabled() && abilities.rank(ability.id().core()) >= ability.id().core().maxRank();

        GuiTexture.blit(gg, ability.id().iconTexture(finalForm), x + 3, y + 4, HEADER_ICON_SIZE, HEADER_ICON_SIZE, ((float)(0) / (HEADER_ICON_SIZE)), ((float)(0) / (HEADER_ICON_SIZE)), ((float)((0) + (HEADER_ICON_SIZE)) / (HEADER_ICON_SIZE)), ((float)((0) + (HEADER_ICON_SIZE)) / (HEADER_ICON_SIZE)));
        drawScaledText(gg, ability.id().title(finalForm), x + 17, y + 5, 0xFFFFFF, HEADER_TEXT_SCALE);
        drawScaledText(gg, "level: " + displayLevel + "/" + ability.id().core().maxRank(), x + 17, y + 11, 0xD0D0D0, HEADER_TEXT_SCALE);

        List<AbilityId> abilityConflicts = AbilityKeybinds.conflictingAbilities(ability.id());
        List<KeyMapping> keyConflicts = AbilityKeybinds.conflictingNonAbilityMappings(ability.id());
        String keyText = ability.type() == net.revilodev.aura.abilities.AbilityNodeType.CORE ? "" : ("Keybind: " + bindLabel(ability.id()));

        float keyScale = 0.62F;
        int keyWidth = Mth.ceil(mc.font.width(keyText) * keyScale);
        int keyX = x + w - 4 - keyWidth;
        int keyY = y + 5;
        keybindLeft = keyX;
        keybindTop = keyY;
        keybindRight = keyX + keyWidth;
        keybindBottom = keyY + Mth.ceil(mc.font.lineHeight * keyScale);
        boolean keyHovered = !keyText.isEmpty() && isOverKeybind(mouseX, mouseY);

        int keyColor = 0xD0D0D0;
        if (!abilityConflicts.isEmpty()) keyColor = 0xFF6A6A;
        else if (!keyConflicts.isEmpty()) keyColor = 0xF0D15C;
        else if (keyHovered) keyColor = 0xFFFFFF;
        if (!keyText.isEmpty()) {
            drawScaledText(gg, keyText, keyX, keyY, keyColor, keyScale);
        }

        int viewportTop = y + CONTENT_TOP + contentTopOffset;
        int viewportBottom = y + height - CONTENT_BOTTOM_PADDING;
        int viewportHeight = Math.max(0, viewportBottom - viewportTop);
        contentHeight = measureContentHeight(ability, Math.max(1, level), skills, finalForm);
        int maxScroll = Math.max(0, contentHeight - viewportHeight);
        scrollY = Mth.clamp(scrollY, 0.0F, maxScroll);

        gg.enableScissor(x + 2, viewportTop, x + w - 2, viewportBottom);
        int textY = viewportTop - Mth.floor(scrollY);
        textY = drawSmallWrapped(gg, ability.id().description(finalForm), x + 4, textY, w - 8, 0xE2E2E2) + 3;
        int scaledWidth = Math.max(1, Mth.floor((w - 8) / SMALL_TEXT_SCALE));
        if (specialization || ability.id().isCore()) {
            drawAbilityStatLine(gg, x + 4, textY, scaledWidth, ability.id(), Math.max(1, displayLevel), skills, finalForm);
        }
        gg.disableScissor();

        if (keyHovered) {
            drawKeybindTooltip(gg, mouseX, mouseY, abilityConflicts, keyConflicts);
        }

        upgrade.active = canUp;
        downgrade.active = canDown;
        upgrade.visible = !specialization;
        downgrade.visible = !specialization;
        select.visible = specialization;
        select.active = specialization && !editLocked && !affinityLocked
                && (creative || !AbilityConfig.switchCooldownsEnabled() || abilities.switchCooldownTicks(ability.id().core()) <= 0)
                && !AuraClientConfig.blockAbilitySwitching();
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!visible || !active || !GuiMouse.isLeft(button)) return false;
        if (upgrade.visible && upgrade.isMouseOver(mouseX, mouseY)) { upgrade.onPress(null); return true; }
        if (downgrade.visible && downgrade.isMouseOver(mouseX, mouseY)) { downgrade.onPress(null); return true; }
        if (select.visible && select.isMouseOver(mouseX, mouseY)) { select.onPress(null); return true; }
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double deltaY) {
        if (!visible || !active || ability == null) return false;
        int viewportTop = getY() + CONTENT_TOP + contentTopOffset;
        int viewportBottom = getY() + height - CONTENT_BOTTOM_PADDING;
        if (mouseX < getX() || mouseX > getX() + width || mouseY < viewportTop || mouseY > viewportBottom) return false;
        int viewportHeight = Math.max(0, viewportBottom - viewportTop);
        int maxScroll = Math.max(0, contentHeight - viewportHeight);
        if (maxScroll <= 0) return false;
        scrollY = Mth.clamp(scrollY - (float) (deltaY * 10.0D), 0.0F, maxScroll);
        return true;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        return mouseScrolled(mouseX, mouseY, deltaY);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {}

    private int measureContentHeight(AbilityDefinition ability, int level, PlayerSkills skills, boolean finalForm) {
        int scaledWidth = Math.max(1, Mth.floor((width - 8) / SMALL_TEXT_SCALE));
        int lines = mc.font.split(Component.literal(ability.id().description(finalForm)), scaledWidth).size();
        if (ability.type() == net.revilodev.aura.abilities.AbilityNodeType.SPECIALIZATION || ability.id().isCore()) {
            lines += mc.font.split(Component.literal(abilityStatText(ability.id(), level, skills, finalForm)), scaledWidth).size();
        }
        return lines * SMALL_LINE_STEP;
    }

    private void drawAbilityStatLine(GuiGraphicsExtractor gg, int x, int y, int scaledWidth, AbilityId id, int level, PlayerSkills skills, boolean finalForm) {
        List<StatPart> parts = statParts(id, level, skills, finalForm);
        gg.pose().pushMatrix();
        gg.pose().translate(x, y);
        gg.pose().scale(SMALL_TEXT_SCALE, SMALL_TEXT_SCALE);
        int xx = 0;
        for (int i = 0; i < parts.size(); i++) {
            StatPart part = parts.get(i);
            GuiText.text(gg, mc.font, part.text(), xx, 0, part.color(), false);
            xx += mc.font.width(part.text());
            if (i < parts.size() - 1) {
                GuiText.text(gg, mc.font, " | ", xx, 0, 0xD0D0D0, false);
                xx += mc.font.width(" | ");
            }
        }
        gg.pose().popMatrix();
    }

    private String abilityStatText(AbilityId id, int level, PlayerSkills skills, boolean finalForm) {
        List<StatPart> parts = statParts(id, level, skills, finalForm);
        return parts.stream().map(StatPart::text).reduce((a, b) -> a + " | " + b).orElse("");
    }

    private List<StatPart> statParts(AbilityId id, int level, PlayerSkills skills, boolean finalForm) {
        List<StatPart> out = new ArrayList<>();
        if (id.isCore()) {
            String stat = id.element() == net.revilodev.aura.abilities.AbilityElement.WIND ? "Power" : "Damage";
            out.add(new StatPart(stat + " +" + fmt(AbilityScaling.masteryDamageBonus(level) * 100.0D) + "%", 0xFF6A6A));
            out.add(new StatPart("Resistance +" + fmt(AbilityScaling.masteryResistance(id.core(), level) * 100.0D) + "%", 0x6AB2FF));
            return out;
        }
        int cooldownTicks = AbilityScaling.cooldownTicks(id, level, skills, mc.player);
        out.add(new StatPart("Cooldown " + formatSeconds(cooldownTicks), 0xF0D15C));
        if (AbilityConfig.soulbarEnabled() && mc.player != null) {
            out.add(new StatPart("Souls " + AbilityScaling.soulCost(id, Math.max(1, level), CodexAttributes.abilityPower(mc.player, id)), 0xD48CFF));
        }

        int effectDuration = AbilityScaling.durationTicks(id, level, 1.0D);
        float directDamage = AbilityScaling.inflictedDamage(id, level, finalForm, 1.0F);
        String durationText = "Effect " + formatSeconds(effectDuration);
        String thirdText = "Damage " + fmt(directDamage) + elementalDamageText(id, effectDuration, finalForm);

        if (id == AbilityId.WIND_DASH) {
            durationText = null;
            thirdText = "Forward boost " + fmt(1.0D + (level * 0.2D));
        } else if (id == AbilityId.WIND_LEAP) {
            durationText = null;
            thirdText = level >= id.core().maxRank() ? "Extra jumps 2" : "Extra jumps 1";
        } else if (id == AbilityId.WIND_LUNGE) {
            durationText = "Distance " + fmt(AbilityScaling.radius(id, level, 1.0D) + 4.0D);
            thirdText = "Hit " + fmt(AbilityScaling.inflictedDamage(id, level, finalForm, finalForm ? 1.75F : 1.25F))
                    + " | Landing " + fmt(AbilityScaling.inflictedDamage(id, level, finalForm, finalForm ? 1.15F : 0.7F));
        } else if (id == AbilityId.BLOOD_HEAL) {
            durationText = null;
            thirdText = "Health " + fmt(AbilityScaling.damage(id, level, 1.0D) * 0.6D);
        } else if (id == AbilityId.BLOOD_CLEANSE) {
            durationText = null;
            thirdText = "Health " + fmt(Math.max(1.0F, AbilityScaling.damage(id, level, 1.0D) * 0.35F));
        } else if (id == AbilityId.BLOOD_BURST) {
            double cost = AbilityScaling.damage(id, level, 1.0D);
            durationText = "Health Cost " + fmt(cost);
            thirdText = "Damage " + fmt(AbilityScaling.inflictedDamage(id, level, finalForm, 1.0F))
                    + " x" + AbilityScaling.burstProjectiles(id, level, finalForm);
        } else if (id == AbilityId.BLOOD_DRAIN) {
            durationText = "Duration " + formatSeconds(AbilityScaling.durationTicks(id, level, 1.0D));
            thirdText = "Drain " + fmt(Math.max(1.0F, AbilityScaling.damage(id, level, 1.0D) * 0.35F)
                    * (1.0D + AbilityScaling.masteryDamageBonus(level))) + "/0.5s";
        } else if (id == AbilityId.FORCE_RAMPAGE) {
            int coreRank = Math.max(1, level);
            int strengthAmp = Math.min(4, coreRank / 2);
            thirdText = "Damage +" + fmt(3.0D * (strengthAmp + 1));
        } else if (id == AbilityId.FORCE_AEGIS) {
            durationText = "Charges " + AbilityScaling.aegisCharges(level);
            thirdText = "Reduction " + fmt(AbilityScaling.aegisDamageReduction(level) * 100.0D) + "% | Cooldown "
                    + formatSeconds(AbilityScaling.aegisCooldownTicks(level));
        } else if (id == AbilityId.FORCE_SHOCKWAVE) {
            durationText = "Waves " + Math.max(1, level) + " | Duration " + formatSeconds(AbilityScaling.shockwaveDurationTicks(level, finalForm));
            thirdText = "Damage " + fmt(AbilityScaling.inflictedDamage(id, level, finalForm, finalForm ? 1.5F : 1.0F))
                    + " (falloff) | Distance " + fmt(AbilityScaling.shockwaveDistance(level, 1.0D, finalForm));
        } else if (id == AbilityId.LIGHTNING_STRIKE) {
            thirdText = "Damage " + fmt(AbilityScaling.inflictedDamage(id, level, finalForm, 1.2F));
        } else if (id == AbilityId.LIGHTNING_ZAP) {
            durationText = "Targets " + (2 + Math.max(0, level) * 2);
            thirdText = "Damage " + fmt(AbilityScaling.inflictedDamage(id, level, finalForm, 0.5F));
        } else if (id.specialization() == AbilitySpecialization.NOVA) {
            durationText = "Duration " + formatSeconds(AbilityScaling.auraDurationTicks(level, finalForm));
            thirdText = "Damage " + fmt(directDamage * 0.45F) + "/s";
        } else if (id.specialization() == AbilitySpecialization.STORM) {
            float tickDamage = id == AbilityId.LIGHTNING_STORM
                    ? 2.5F * (float) (1.0D + AbilityScaling.masteryDamageBonus(level)) * (finalForm ? 1.5F : 1.0F)
                    : directDamage * 0.6F;
            thirdText = "Damage " + fmt(tickDamage * 2.0F) + "/s";
        }

        if (id.specialization() == AbilitySpecialization.IMPLODE) {
            durationText = "Radius " + fmt(AbilityScaling.radius(id, level, 1.0D) + 1.0D);
            thirdText = "Damage " + fmt(directDamage * (id.element() == net.revilodev.aura.abilities.AbilityElement.FORCE ? 0.75F : 1.0F))
                    + elementalDamageText(id, effectDuration, finalForm);
        } else if (id.specialization() == AbilitySpecialization.BURST && id != AbilityId.BLOOD_BURST) {
            if (id == AbilityId.FIRE_BURST || id == AbilityId.ICE_BURST || id == AbilityId.POISON_BURST) {
                int projectiles = AbilityScaling.burstProjectiles(id, level, finalForm);
                durationText = "Projectiles " + projectiles;
                thirdText = "Damage " + fmt(AbilityScaling.inflictedDamage(id, level, finalForm,
                        id == AbilityId.FIRE_BURST && finalForm ? 1.5F : 1.0F)) + " x" + projectiles
                        + elementalDamageText(id, effectDuration, finalForm);
            } else if (id == AbilityId.FORCE_BURST) {
                durationText = "Projectiles 1";
                thirdText = "Damage " + fmt(AbilityScaling.inflictedDamage(id, level, finalForm, finalForm ? 1.6F : 1.25F));
            }
        }

        if (id == AbilityId.ICE_PIERCE) {
            durationText = "Projectiles " + AbilityScaling.pierceProjectiles(level);
            thirdText = "Damage " + fmt(directDamage) + " x" + AbilityScaling.pierceProjectiles(level);
        }

        if (durationText != null && !durationText.isEmpty()) {
            out.add(new StatPart(durationText, 0x6AB2FF));
        }
        if (thirdText != null && !thirdText.isEmpty()) {
            out.add(new StatPart(thirdText, 0xFF6A6A));
        }
        return out;
    }

    private int drawSmallWrapped(GuiGraphicsExtractor gg, String text, int x, int y, int width, int color) {
        int scaledWidth = Math.max(1, Mth.floor(width / SMALL_TEXT_SCALE));
        int yy = y;
        for (var line : mc.font.split(Component.literal(text), scaledWidth)) {
            gg.pose().pushMatrix();
            gg.pose().translate(x, yy);
            gg.pose().scale(SMALL_TEXT_SCALE, SMALL_TEXT_SCALE);
            GuiText.text(gg, mc.font, line, 0, 0, color, false);
            gg.pose().popMatrix();
            yy += SMALL_LINE_STEP;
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

    private static String formatSeconds(int ticks) {
        return String.format(java.util.Locale.ROOT, "%.1fs", ticks / 20.0D);
    }

    private static String formatDps(float damage, int durationTicks) {
        double seconds = Math.max(0.05D, durationTicks / 20.0D);
        double dps = damage / seconds;
        return String.format(java.util.Locale.ROOT, "%.1fhp", dps);
    }

    private static String elementalDamageText(AbilityId id, int durationTicks, boolean finalForm) {
        return switch (id.element()) {
            case FIRE -> " + Burn " + fmt(AbilityScaling.fireDamage(durationTicks, finalForm));
            case POISON -> " + " + (finalForm ? "Toxin " : "Poison ") + fmt(AbilityScaling.poisonDamage(durationTicks, finalForm));
            default -> "";
        };
    }

    private static String fmt(double value) {
        String out = String.format(java.util.Locale.ROOT, "%.2f", value);
        while (out.contains(".") && (out.endsWith("0") || out.endsWith("."))) out = out.substring(0, out.length() - 1);
        return out;
    }

    private static String bindLabel(AbilityId id) {
        return AbilityKeybinds.keyName(id);
    }

    private boolean isOverKeybind(double mouseX, double mouseY) {
        return mouseX >= keybindLeft && mouseX <= keybindRight && mouseY >= keybindTop && mouseY <= keybindBottom;
    }

    private void drawKeybindTooltip(GuiGraphicsExtractor gg, int mouseX, int mouseY, List<AbilityId> abilityConflicts, List<KeyMapping> keyConflicts) {
        List<Component> lines = new ArrayList<>();
        for (AbilityId id : abilityConflicts) {
            lines.add(Component.literal("Conflicts with ability: " + id.title()));
        }
        for (KeyMapping mapping : keyConflicts) {
            lines.add(Component.literal("Conflicts with: " + Component.translatable(mapping.getName()).getString()));
        }
        if (lines.isEmpty()) return;
        gg.setTooltipForNextFrame(mc.font, lines, java.util.Optional.empty(), mouseX, mouseY);
    }

    private record StatPart(String text, int color) {}

    private final class UpgradeButton extends AbstractButton {
        UpgradeButton(int x, int y) { super(x, y, 58, 18, Component.literal("Upgrade")); }

        @Override
        public void onPress(net.minecraft.client.input.InputWithModifiers ignored) {
            if (!active || ability == null || AuraClientConfig.blockUpgradeDowngrade()) return;
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new AbilitiesNetwork.AbilityActionPayload(0, ability.id().ordinal()));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ENCHANTMENT_TABLE_USE, 0.8F));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
            Identifier tex = !active ? TEX_UP_DISABLED : (isMouseOver(mouseX, mouseY) ? TEX_UP_HOVER : TEX_UP);
            GuiTexture.blit(gg, tex, getX(), getY(), width, height, ((float)(0) / (width)), ((float)(0) / (height)), ((float)((0) + (width)) / (width)), ((float)((0) + (height)) / (height)));
            drawScaledText(gg, getMessage().getString(), getX() + 14, getY() + 6, active ? 0xFFFFFF : 0x808080, 0.62F);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {}
    }

    private final class DowngradeButton extends AbstractButton {
        DowngradeButton(int x, int y) { super(x, y, 58, 18, Component.literal("Downgrade")); }

        @Override
        public void onPress(net.minecraft.client.input.InputWithModifiers ignored) {
            if (!active || ability == null || AuraClientConfig.blockUpgradeDowngrade()) return;
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new AbilitiesNetwork.AbilityActionPayload(1, ability.id().ordinal()));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
            Identifier tex = !active ? TEX_DOWN_DISABLED : (isMouseOver(mouseX, mouseY) ? TEX_DOWN_HOVER : TEX_DOWN);
            GuiTexture.blit(gg, tex, getX(), getY(), width, height, ((float)(0) / (width)), ((float)(0) / (height)), ((float)((0) + (width)) / (width)), ((float)((0) + (height)) / (height)));
            drawScaledText(gg, getMessage().getString(), getX() + 13, getY() + 6, active ? 0xFFFFFF : 0x808080, 0.62F);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {}
    }

    private final class SelectButton extends AbstractButton {
        SelectButton(int x, int y) { super(x, y, 58, 18, Component.literal("Select")); }

        @Override
        public void onPress(net.minecraft.client.input.InputWithModifiers ignored) {
            if (!active || ability == null || AuraClientConfig.blockAbilitySwitching()) return;
            PlayerAbilities abilities = mc.player == null ? null : mc.player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
            if (abilities == null || abilities.selectedSpecialization(ability.id().element()) == ability.id()) return;
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new AbilitiesNetwork.AbilityActionPayload(2, ability.id().ordinal()));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
            Identifier tex = !active ? TEX_UP_DISABLED : (isMouseOver(mouseX, mouseY) ? TEX_UP_HOVER : TEX_UP);
            GuiTexture.blit(gg, tex, getX(), getY(), width, height, ((float)(0) / (width)), ((float)(0) / (height)), ((float)((0) + (width)) / (width)), ((float)((0) + (height)) / (height)));
            drawScaledText(gg, getMessage().getString(), getX() + 17, getY() + 6, active ? 0xFFFFFF : 0x808080, 0.62F);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {}
    }
}
