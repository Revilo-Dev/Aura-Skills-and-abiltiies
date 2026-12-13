package net.revilodev.aura.client.abilities;

import net.revilodev.aura.client.GuiTexture;
import net.revilodev.aura.client.GuiText;
import net.revilodev.aura.client.GuiMouse;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;
import net.revilodev.aura.CodexMod;
import net.revilodev.aura.abilities.AbilitiesAttachments;
import net.revilodev.aura.abilities.AbilitiesNetwork;
import net.revilodev.aura.abilities.AbilityElement;
import net.revilodev.aura.abilities.AbilityDefinition;
import net.revilodev.aura.abilities.AbilityConfig;
import net.revilodev.aura.abilities.AbilityId;
import net.revilodev.aura.abilities.AbilityRegistry;
import net.revilodev.aura.abilities.AbilitySpecialization;
import net.revilodev.aura.abilities.PlayerAbilities;
import net.revilodev.aura.attributes.CodexAttributes;
import net.revilodev.aura.abilities.logic.AbilityScaling;
import net.revilodev.aura.client.AuraClientConfig;
import net.revilodev.aura.skills.PlayerSkills;
import net.revilodev.aura.skills.SkillsAttachments;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class AbilityListWidget extends AbstractWidget {
    private static final Identifier WIDGET_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_widget.png");
    private static final Identifier WIDGET_HOVER_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_widget-hovered.png");
    private static final Identifier WIDGET_DISABLED_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_widget-disabled.png");
    private static final Identifier WIDGET_DISABLED_HOVER_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_widget-disabled-hovered.png");
    private static final Identifier WIDGET_PRIMARY_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/ability-primary.png");
    private static final Identifier WIDGET_PRIMARY_DISABLED_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/ability-primary-disabled.png");
    private static final Identifier WIDGET_PRIMARY_HOVER_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/ability-primary-hovered.png");
    private static final Identifier LINK_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/link.png");
    private static final Identifier LINK_DISABLED_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/link-disabled.png");
    private static final Identifier ABILITY_ORB_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/icon/ability_orb.png");
    private static final Identifier LOCKED_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/icon/locked.png");

    private static final int HEADER_HEIGHT = 11;
    private static final int CELL_SIZE = 23;
    private static final int GAP = 1;
    private static final int VIEWPORT_W = 130;
    private static final int VIEWPORT_H = 150;
    private static final int LINK_WIDTH = 10;
    private static final int LINK_HEIGHT = 20;
    private static final int VIEWPORT_OFFSET_X = 18;
    private static final int VIEWPORT_OFFSET_Y = -8;
    private static final List<AbilityElement> COLUMN_ORDER = List.of(
            AbilityElement.FIRE,
            AbilityElement.ICE,
            AbilityElement.LIGHTNING,
            AbilityElement.POISON,
            AbilityElement.FORCE,
            AbilityElement.BLOOD,
            AbilityElement.WIND
    );

    private final Minecraft mc = Minecraft.getInstance();
    private final Consumer<AbilityDefinition> onClick;
    private final List<Node> nodes = new ArrayList<>();
    private AbilityId selected;
    private AbilityId hoveredAbility;
    private AbilityId rejectedAbility;
    private int unavailableClickShakeUntil;
    private boolean headerVisible = true;
    private boolean showLocked = true;
    private int offsetX = 0;
    private int offsetY = 0;
    private boolean dragging = false;
    private int viewportExtraOffsetX = 0;
    private int viewportExtraWidth = 0;
    private int viewportExtraOffsetY = 0;
    private int headerTextOffsetX = 0;

    public AbilityListWidget(int x, int y, int w, int h, Consumer<AbilityDefinition> onClick) {
        super(x, y, w, h, Component.empty());
        this.onClick = onClick;
        reloadAbilities();
    }

    public void reloadAbilities() {
        nodes.clear();
        List<AbilityDefinition> all = AbilityRegistry.all();
        PlayerAbilities abilities = mc.player == null ? null : mc.player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());

        // one column per element
        int visibleCol = 0;
        for (AbilityElement element : COLUMN_ORDER) {
            AbilityDefinition core = all.stream().filter(def -> def.element() == element && def.type() == net.revilodev.aura.abilities.AbilityNodeType.CORE).findFirst().orElse(null);
            if (core == null) continue;
            if (!AuraClientConfig.abilityEnabled(core.id())) continue;
            if (!showLocked && abilities != null && !abilities.unlocked(core.id())) continue;
            nodes.add(new Node(core, visibleCol, 0));

            AbilityId cursor = core.id();
            int row = 1;
            while (true) {
                AbilityDefinition next = null;
                for (AbilityDefinition def : all) {
                    if (def.required() == cursor) {
                        next = def;
                        break;
                    }
                }
                if (next == null) break;
                if (!AuraClientConfig.abilityEnabled(next.id())) break;
                if (showLocked || abilities == null || abilities.unlocked(next.id())) {
                    nodes.add(new Node(next, visibleCol, row));
                }
                cursor = next.id();
                row++;
            }
            visibleCol++;
        }

        if (!showLocked && selected != null && nodes.stream().noneMatch(n -> n.def.id() == selected)) {
            selected = null;
            if (onClick != null) onClick.accept(null);
        }
        if (showLocked && selected != null && nodes.stream().noneMatch(n -> n.def.id() == selected)) {
            selected = null;
            if (onClick != null) onClick.accept(null);
        }
    }

    public void setBounds(int x, int y, int w, int h) {
        setX(x);
        setY(y);
        width = w;
        height = h;
    }

    public void setSelected(AbilityId selected) {
        this.selected = selected;
    }

    public void setHeaderVisible(boolean headerVisible) {
        this.headerVisible = headerVisible;
    }

    public void setShowLocked(boolean showLocked) {
        this.showLocked = showLocked;
        reloadAbilities();
    }

    public void setViewportTweaks(int extraOffsetX, int extraWidth, int extraOffsetY) {
        this.viewportExtraOffsetX = extraOffsetX;
        this.viewportExtraWidth = extraWidth;
        this.viewportExtraOffsetY = extraOffsetY;
    }

    public void setHeaderTextOffsetX(int offset) {
        this.headerTextOffsetX = offset;
    }

    public boolean isOnAbilityNode(double mx, double my) {
        return nodeAt(mx, my) != null;
    }

    public static int gridWidth() {
        return 7 * CELL_SIZE + 6 * GAP;
    }

    public static int gridHeight() {
        int rows = 1;
        for (AbilityElement element : COLUMN_ORDER) {
            int count = 0;
            for (AbilityDefinition def : AbilityRegistry.all()) {
                if (def.element() == element) count++;
            }
            rows = Math.max(rows, count);
        }
        return rows * CELL_SIZE + Math.max(0, rows - 1) * GAP;
    }

    public static int preferredHeight() {
        return 166;
    }


    protected void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
        if (!visible || mc.player == null) return;
        reloadAbilities();
        PlayerAbilities abilities = mc.player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        PlayerSkills skills = mc.player.getData(SkillsAttachments.PLAYER_SKILLS.get());
        boolean editLocked = CodexAttributes.isAbilitySkillEditLocked(mc.player);
        boolean creative = mc.player.isCreative();
        List<Component> hoveredTooltip = null;

        // header points
        if (headerVisible) {
            int textX = getX() + VIEWPORT_OFFSET_X + 10 + headerTextOffsetX;
            int textY = getY() + 4;
            drawScaledIcon(gg, ABILITY_ORB_TEX, textX - 10, textY - 1, 8);
            drawScaledText(gg, "+", textX, textY, 0xFFFFFFFF, 0.85F);
            drawScaledText(gg, Integer.toString(abilities.points()), textX + (int) (mc.font.width("+") * 0.85F) + 2, textY, 0xC78CFF, 0.85F);
        }

        int viewportX = getX() + VIEWPORT_OFFSET_X + viewportExtraOffsetX;
        int viewportY = getY() + HEADER_HEIGHT + VIEWPORT_OFFSET_Y + viewportExtraOffsetY;
        int viewportW = Math.min(width, VIEWPORT_W + viewportExtraWidth);
        int viewportH = Math.min(height - HEADER_HEIGHT, VIEWPORT_H);
        int maxOffsetX = Math.max(0, gridWidth() - viewportW);
        int maxOffsetY = Math.max(0, gridHeight() - viewportH);
        offsetX = Math.max(0, Math.min(offsetX, maxOffsetX));
        offsetY = Math.max(0, Math.min(offsetY, maxOffsetY));

        int top = viewportY;

        gg.enableScissor(viewportX, viewportY, viewportX + viewportW, viewportY + viewportH);

        // dependency links
        for (Node node : nodes) {
            if (node.row <= 0 || node.def.required() == null) continue;
            int x = viewportX + node.col * (CELL_SIZE + GAP) - offsetX;
            int y = top + node.row * (CELL_SIZE + GAP) - offsetY;
            Identifier tex = abilities.canUpgrade(node.def.id(), creative) || abilities.unlocked(node.def.id()) ? LINK_TEX : LINK_DISABLED_TEX;
            int linkX = x + (CELL_SIZE - LINK_WIDTH) / 2;
            int linkY = y - ((LINK_HEIGHT - GAP) / 2);
            GuiTexture.blit(gg, tex, linkX, linkY, LINK_WIDTH, LINK_HEIGHT, ((float)(0) / (LINK_WIDTH)), ((float)(0) / (LINK_HEIGHT)), ((float)((0) + (LINK_WIDTH)) / (LINK_WIDTH)), ((float)((0) + (LINK_HEIGHT)) / (LINK_HEIGHT)));
        }

        for (Node node : nodes) {
            int x = viewportX + node.col * (CELL_SIZE + GAP) - offsetX;
            int y = top + node.row * (CELL_SIZE + GAP) - offsetY;
            AbilityDefinition def = node.def;

            // node state
            boolean hovered = isNodeVisible(x, y, viewportX, viewportY, viewportW, viewportH)
                    && mouseX >= x && mouseX <= x + CELL_SIZE && mouseY >= y && mouseY <= y + CELL_SIZE;
            int rank = abilities.rank(def.id());
            boolean finalForm = AbilityConfig.ultimateAbilitiesEnabled() && abilities.rank(def.id().core()) >= def.id().core().maxRank();
            boolean unlocked = rank > 0;
            boolean maxed = rank >= def.maxRank();
            boolean primary = def.type() == net.revilodev.aura.abilities.AbilityNodeType.CORE;
            AbilityId selectedSpec = abilities.selectedSpecialization(def.element());
            boolean specialization = def.type() == net.revilodev.aura.abilities.AbilityNodeType.SPECIALIZATION;
            boolean isSelectedSpecialization = specialization && def.id() == selectedSpec;
            boolean configEnabled = AuraClientConfig.abilityEnabled(def.id());
            boolean affinityLocked = AbilityConfig.affinityLocked(abilities, def.id());
            int switchCooldown = abilities.switchCooldownTicks(def.id().core());

            Identifier tex;
            if (!configEnabled || affinityLocked) {
                tex = hovered ? WIDGET_DISABLED_HOVER_TEX : WIDGET_DISABLED_TEX;
            } else if (primary && !unlocked) {
                tex = WIDGET_PRIMARY_DISABLED_TEX;
            } else if (specialization && selectedSpec != null && !isSelectedSpecialization) {
                tex = hovered ? WIDGET_DISABLED_HOVER_TEX : WIDGET_DISABLED_TEX;
            } else if (!primary && !abilities.canUpgrade(def.id(), creative) && !unlocked && !(specialization && isSelectedSpecialization)) {
                tex = hovered ? WIDGET_DISABLED_HOVER_TEX : WIDGET_DISABLED_TEX;
            } else if (primary) {
                tex = (selected == def.id() || hovered) ? WIDGET_PRIMARY_HOVER_TEX : WIDGET_PRIMARY_TEX;
            } else {
                tex = (selected == def.id() || hovered) ? WIDGET_HOVER_TEX : WIDGET_TEX;
            }
            if (maxed && !primary) {
                tex = (selected == def.id() || hovered) ? WIDGET_PRIMARY_HOVER_TEX : WIDGET_PRIMARY_TEX;
            }
            int shakeX = hovered && def.id() == rejectedAbility && mc.player.tickCount < unavailableClickShakeUntil
                    ? (int) Math.round(Math.sin(mc.player.tickCount * 1.8D)) : 0;
            float hoverScale = hovered ? 1.05F : 1.0F;
            gg.pose().pushMatrix();
            gg.pose().translate(x + CELL_SIZE / 2.0F + shakeX, y + CELL_SIZE / 2.0F);
            gg.pose().scale(hoverScale, hoverScale);
            drawScaledTile(gg, tex, -CELL_SIZE / 2, -CELL_SIZE / 2, CELL_SIZE, CELL_SIZE);
            GuiTexture.blit(gg, def.id().iconTexture(finalForm), -CELL_SIZE / 2 + 3, -CELL_SIZE / 2 + 3, 16, 16, ((float)(0) / (16)), ((float)(0) / (16)), ((float)((0) + (16)) / (16)), ((float)((0) + (16)) / (16)));
            if (affinityLocked) {
                GuiTexture.blit(gg, LOCKED_TEX, -CELL_SIZE / 2 + 3, -CELL_SIZE / 2 + 3, 16, 16, ((float)(0) / (16)), ((float)(0) / (16)), ((float)((0) + (16)) / (16)), ((float)((0) + (16)) / (16)));
            }
            gg.pose().popMatrix();
            if (!creative && primary && AbilityConfig.switchCooldownsEnabled() && switchCooldown > 0) {
                gg.fill(x + shakeX + 2, y + 2, x + shakeX + CELL_SIZE - 2, y + CELL_SIZE - 2, 0xA0000000);
                String remaining = ((switchCooldown + 19) / 20) + "s";
                int textX = x + shakeX + (CELL_SIZE - mc.font.width(remaining)) / 2;
                int textY = y + (CELL_SIZE - mc.font.lineHeight) / 2;
                GuiText.text(gg, mc.font, remaining, textX, textY, 0xFFFFFFFF, true);
            }
            if (hovered) {
                hoveredAbility = def.id();
                int lvl = abilities.rank(def.id().core());
                Component name = Component.literal(def.id().title(finalForm)).withStyle(def.type() == net.revilodev.aura.abilities.AbilityNodeType.CORE ? ChatFormatting.GOLD : ChatFormatting.WHITE);
                List<Component> tooltip = new ArrayList<>();
                tooltip.add(Component.empty()
                        .append(name)
                        .append(Component.literal(" "))
                        .append(Component.translatable("gui.aura.level.short", lvl).withStyle(ChatFormatting.LIGHT_PURPLE)));
                tooltip.add(Component.literal(def.id().description(finalForm)).withStyle(ChatFormatting.GRAY));
                if (affinityLocked) {
                    tooltip.add(Component.literal("Requires " + def.id().core().title() + " mastery level " + AbilityConfig.requiredAffinityLevel(def.id())).withStyle(ChatFormatting.RED));
                }
                if (def.type() == net.revilodev.aura.abilities.AbilityNodeType.CORE) {
                    int cost = abilities.upgradeCost(def.id());
                    int refund = abilities.rank(def.id());
                    tooltip.add(styledStatLine(statParts(def.id(), Math.max(1, lvl), skills, finalForm)));
                    tooltip.add(Component.literal(creative ? "| Free" : "| " + pointText(cost)).withStyle(ChatFormatting.GREEN));
                    if (!creative && refund > 0) tooltip.add(Component.literal("| " + pointText(refund)).withStyle(ChatFormatting.RED));
                } else {
                    tooltip.add(styledStatLine(statParts(def.id(), Math.max(1, lvl), skills, finalForm)));
                    if (AbilityConfig.soulbarEnabled() && mc.player != null) {
                        int soulCost = AbilityScaling.soulCost(def.id(), Math.max(1, lvl), CodexAttributes.abilityPower(mc.player, def.id()));
                        tooltip.add(Component.literal("Soul Cost " + soulCost).withStyle(ChatFormatting.LIGHT_PURPLE));
                    }
                    tooltip.add(Component.translatable("gui.aura.hint.click_select").withStyle(ChatFormatting.GREEN));
                }
                hoveredTooltip = tooltip;
            }
        }
        if (hoveredTooltip == null) hoveredAbility = null;
        gg.disableScissor();
        if (hoveredTooltip != null) {
            gg.pose().pushMatrix();
            gg.pose().translate(0.0F, 0.0F);
            gg.setTooltipForNextFrame(mc.font, hoveredTooltip, java.util.Optional.empty(), mouseX,
                    raisedTooltipY(hoveredTooltip, mouseY - 4, viewportY + viewportH));
            gg.pose().popMatrix();
        }
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (!visible || !active || (!GuiMouse.isLeft(button) && !GuiMouse.isRight(button)) || !isMouseOver(mx, my) || mc.player == null) return false;
        Node node = nodeAt(mx, my);
        if (node == null) {
            selected = null;
            if (onClick != null) onClick.accept(null);
            return true;
        }
        PlayerAbilities abilities = mc.player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        boolean editLocked = CodexAttributes.isAbilitySkillEditLocked(mc.player);

        // select first then send action
        selected = node.def.id();
        if (onClick != null) onClick.accept(node.def);
        if (!AuraClientConfig.abilityEnabled(node.def.id()) || AbilityConfig.affinityLocked(abilities, node.def.id())) {
            reject(node.def.id());
            return true;
        }
        boolean isCore = node.def.type() == net.revilodev.aura.abilities.AbilityNodeType.CORE;
        boolean isSpecialization = node.def.type() == net.revilodev.aura.abilities.AbilityNodeType.SPECIALIZATION;
        if (editLocked) {
            reject(node.def.id());
            return true;
        }
        if (isCore) {
            if (GuiMouse.isLeft(button) && !abilities.canUpgrade(node.def.id(), mc.player.isCreative())) {
                reject(node.def.id());
                return true;
            }
            if (GuiMouse.isRight(button) && !abilities.canDowngrade(node.def.id())) {
                reject(node.def.id());
                return true;
            }
            if (GuiMouse.isLeft(button)) {
                net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new AbilitiesNetwork.AbilityActionPayload(0, node.def.id().ordinal()));
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ENCHANTMENT_TABLE_USE, 0.8F));
            } else if (GuiMouse.isRight(button)) {
                net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new AbilitiesNetwork.AbilityActionPayload(1, node.def.id().ordinal()));
            }
        } else if (isSpecialization && GuiMouse.isLeft(button)) {
            AbilityId current = abilities.selectedSpecialization(node.def.id().element());
            boolean cooldownActive = !mc.player.isCreative()
                    && ((AbilityConfig.switchCooldownsEnabled() && abilities.switchCooldownTicks(node.def.id().core()) > 0)
                    || abilities.cooldownTicks(node.def.id()) > 0
                    || (current != null && abilities.cooldownTicks(current) > 0));
            if (AuraClientConfig.blockAbilitySwitching() || abilities.rank(node.def.id().core()) <= 0 || cooldownActive) {
                reject(node.def.id());
                return true;
            }
            if (current != node.def.id()) {
                net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new AbilitiesNetwork.AbilityActionPayload(2, node.def.id().ordinal()));
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            }
        }
        return true;
    }

    private void reject(AbilityId id) {
        rejectedAbility = id;
        unavailableClickShakeUntil = mc.player.tickCount + 8;
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_PICKUP, 0.002F, 1.15F));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {}

    private Node nodeAt(double mx, double my) {
        int viewportX = getX() + VIEWPORT_OFFSET_X + viewportExtraOffsetX;
        int viewportY = getY() + HEADER_HEIGHT + VIEWPORT_OFFSET_Y + viewportExtraOffsetY;
        int viewportW = Math.min(width, VIEWPORT_W + viewportExtraWidth);
        int viewportH = Math.min(height - HEADER_HEIGHT, VIEWPORT_H);
        for (Node node : nodes) {
            int x = viewportX + node.col * (CELL_SIZE + GAP) - offsetX;
            int y = viewportY + node.row * (CELL_SIZE + GAP) - offsetY;
            if (isNodeVisible(x, y, viewportX, viewportY, viewportW, viewportH)
                    && mx >= x && mx <= x + CELL_SIZE && my >= y && my <= y + CELL_SIZE) {
                return node;
            }
        }
        return null;
    }

    private boolean isNodeVisible(int x, int y, int viewportX, int viewportY, int viewportW, int viewportH) {
        return x + CELL_SIZE > viewportX
                && x < viewportX + viewportW
                && y + CELL_SIZE > viewportY
                && y < viewportY + viewportH;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double deltaY) {
        if (!visible || !active) return false;
        if (!isMouseOver(mouseX, mouseY)) return false;
        offsetY = Math.max(0, offsetY - (int) Math.round(deltaY * 12.0D));
        return true;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!visible || !active || !GuiMouse.isLeft(button)) return false;
        if (!dragging && !isMouseOver(mouseX, mouseY)) return false;
        dragging = true;

        // drag moves viewport
        offsetX = Math.max(0, offsetX - (int) Math.round(dragX));
        offsetY = Math.max(0, offsetY - (int) Math.round(dragY));
        return true;
    }

    public void endDrag() {
        dragging = false;
    }

    private void drawScaledTile(GuiGraphicsExtractor gg, Identifier tex, int x, int y, int w, int h) {
        gg.pose().pushMatrix();
        gg.pose().translate(x, y);
        gg.pose().scale(w / 26.0F, h / 26.0F);
        GuiTexture.blit(gg, tex, 0, 0, 26, 26, ((float)(0) / (26)), ((float)(0) / (26)), ((float)((0) + (26)) / (26)), ((float)((0) + (26)) / (26)));
        gg.pose().popMatrix();
    }

    private void drawScaledIcon(GuiGraphicsExtractor gg, Identifier tex, int x, int y, int size) {
        gg.pose().pushMatrix();
        gg.pose().translate(x, y);
        gg.pose().scale(size / 16.0F, size / 16.0F);
        GuiTexture.blit(gg, tex, 0, 0, 16, 16, ((float)(0) / (16)), ((float)(0) / (16)), ((float)((0) + (16)) / (16)), ((float)((0) + (16)) / (16)));
        gg.pose().popMatrix();
    }

    private void drawScaledText(GuiGraphicsExtractor gg, String text, int x, int y, int color, float scale) {
        gg.pose().pushMatrix();
        gg.pose().translate(x, y);
        gg.pose().scale(scale, scale);
        GuiText.text(gg, mc.font, text, 0, 0, color, false);
        gg.pose().popMatrix();
    }

    private record Node(AbilityDefinition def, int col, int row) {}

    private static String formatSeconds(int ticks) {
        return String.format(java.util.Locale.ROOT, "%.2fs", ticks / 20.0D);
    }

    private static String formatDps(float damage, int durationTicks) {
        double seconds = Math.max(0.05D, durationTicks / 20.0D);
        return String.format(java.util.Locale.ROOT, "%.1fhp", damage / seconds);
    }

    private static String elementalDamageText(AbilityId id, int durationTicks, boolean finalForm) {
        return switch (id.element()) {
            case FIRE -> " + Burn " + fmt(AbilityScaling.fireDamage(durationTicks, finalForm));
            case POISON -> " + " + (finalForm ? "Toxin " : "Poison ") + fmt(AbilityScaling.poisonDamage(durationTicks, finalForm));
            default -> "";
        };
    }

    private List<StatPart> statParts(AbilityId id, int level, PlayerSkills skills, boolean finalForm) {
        List<StatPart> out = new ArrayList<>();
        if (id.isCore()) {
            String stat = id.element() == AbilityElement.WIND ? "Power" : "Damage";
            out.add(new StatPart(stat + " +" + fmt(AbilityScaling.masteryDamageBonus(level) * 100.0D) + "%", ChatFormatting.RED));
            out.add(new StatPart("Resistance +" + fmt(AbilityScaling.masteryResistance(id.core(), level) * 100.0D) + "%", ChatFormatting.BLUE));
            return out;
        }
        int cooldownTicks = AbilityScaling.cooldownTicks(id, level, skills, mc.player);
        out.add(new StatPart("Cooldown " + formatSeconds(cooldownTicks), ChatFormatting.YELLOW));

        // default stat triplet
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
            thirdText = "Damage " + fmt(directDamage * (id.element() == AbilityElement.FORCE ? 0.75F : 1.0F))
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
            out.add(new StatPart(durationText, ChatFormatting.BLUE));
        }
        if (thirdText != null && !thirdText.isEmpty()) {
            out.add(new StatPart(thirdText, ChatFormatting.RED));
        }
        return out;
    }

    private static Component styledStatLine(List<StatPart> stats) {
        MutableComponent line = Component.empty();
        for (int i = 0; i < stats.size(); i++) {
            StatPart stat = stats.get(i);
            line = line.append(Component.literal(stat.text()).withStyle(stat.style()));
            if (i < stats.size() - 1) {
                line = line.append(Component.literal(" | ").withStyle(ChatFormatting.GRAY));
            }
        }
        return line;
    }

    private static String fmt(double value) {
        String out = String.format(java.util.Locale.ROOT, "%.2f", value);
        while (out.contains(".") && (out.endsWith("0") || out.endsWith("."))) out = out.substring(0, out.length() - 1);
        return out;
    }

    private static String pointText(int points) {
        return points + " Point" + (points == 1 ? "" : "s");
    }

    private int raisedTooltipY(List<Component> lines, int requestedY, int cutoffBottom) {
        int lineCount = 0;
        for (Component line : lines) lineCount += Math.max(1, mc.font.split(line, 220).size());
        int height = lineCount * mc.font.lineHeight + 8;
        return Math.max(4, Math.min(requestedY, cutoffBottom - height - 4));
    }

    private record StatPart(String text, ChatFormatting style) {}
}
