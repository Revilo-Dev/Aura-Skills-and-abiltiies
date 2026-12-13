package net.revilodev.aura.client.skills;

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
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;
import net.revilodev.aura.CodexMod;
import net.revilodev.aura.attributes.CodexAttributes;
import net.revilodev.aura.client.AuraClientConfig;
import net.revilodev.aura.skills.PlayerSkills;
import net.revilodev.aura.skills.SkillDefinition;
import net.revilodev.aura.skills.SkillId;
import net.revilodev.aura.skills.SkillRegistry;
import net.revilodev.aura.skills.SkillsAttachments;
import net.revilodev.aura.skills.SkillsNetwork;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class SkillListWidget extends AbstractWidget {
    private static final Identifier WIDGET_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_widget.png");
    private static final Identifier WIDGET_HOVER_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_widget-hovered.png");
    private static final Identifier WIDGET_DISABLED_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_widget-disabled.png");
    private static final Identifier WIDGET_DISABLED_HOVER_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_widget-disabled-hovered.png");
    private static final Identifier WIDGET_PRIMARY_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_widget-primary.png");
    private static final Identifier WIDGET_PRIMARY_DISABLED_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_widget-primary-disabled.png");
    private static final Identifier WIDGET_PRIMARY_HOVER_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_widget_primary-hovered.png");
    private static final Identifier WIDGET_MAX_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skill_widget-max.png");
    private static final Identifier LINK_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/link.png");
    private static final Identifier LINK_DISABLED_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/link-disabled.png");
    private static final Identifier SKILL_ORB_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/icon/skill_orb.png");

    public static final int HEADER_HEIGHT = 11;
    public static final int CELL_SIZE = 23;
    public static final int GAP = 3;
    private static final int ICON_SIZE = 16;
    private static final int LINK_WIDTH = 10;
    private static final int LINK_HEIGHT = 20;
    private static final float POINTS_TEXT_SCALE = 0.85F;

    private final Minecraft mc = Minecraft.getInstance();
    private final Consumer<SkillDefinition> onClick;
    private final List<Node> nodes = new ArrayList<>();
    private SkillId selected;
    private SkillId hoveredSkill;
    private SkillId rejectedSkill;
    private boolean headerVisible = true;
    private int unavailableClickShakeUntil;

    public SkillListWidget(int x, int y, int w, int h, Consumer<SkillDefinition> onClick) {
        super(x, y, w, h, Component.empty());
        this.onClick = onClick;
    }

    public void reloadSkills() {
        nodes.clear();

        // primary columns with child rows
        List<SkillDefinition> primaries = SkillRegistry.primarySkills();
        int col = 0;
        for (SkillDefinition primary : primaries) {
            if (!AuraClientConfig.skillEnabled(primary.id())) continue;
            nodes.add(new Node(primary, col, 0));
            List<SkillDefinition> children = SkillRegistry.secondarySkillsFor(primary.id());
            for (int row = 0; row < children.size(); row++) {
                SkillDefinition child = children.get(row);
                if (AuraClientConfig.skillEnabled(child.id())) {
                    nodes.add(new Node(child, col, row + 1));
                }
            }
            col++;
        }
        if (selected != null && nodes.stream().noneMatch(n -> n.def.id() == selected)) {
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

    public void setSelected(SkillId selected) {
        this.selected = selected;
    }

    public void setHeaderVisible(boolean headerVisible) {
        this.headerVisible = headerVisible;
    }

    public boolean isOnSkillNode(double mx, double my) {
        return nodeAt(mx, my) != null;
    }

    public static int gridWidth() {
        return 5 * CELL_SIZE + 4 * GAP;
    }

    public static int gridHeight() {
        int rows = 1;
        for (SkillDefinition primary : SkillRegistry.primarySkills()) {
            rows = Math.max(rows, 1 + SkillRegistry.secondarySkillsFor(primary.id()).size());
        }
        return rows * CELL_SIZE + Math.max(0, rows - 1) * GAP;
    }

    public static int preferredHeight() {
        return HEADER_HEIGHT + gridHeight();
    }


    protected void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float pt) {
        if (!visible || mc.player == null) return;
        reloadSkills();
        PlayerSkills ps = mc.player.getData(SkillsAttachments.PLAYER_SKILLS.get());
        boolean editLocked = CodexAttributes.isAbilitySkillEditLocked(mc.player);
        boolean creative = mc.player.isCreative();
        List<Component> hoveredTooltip = null;
        SkillId currentHoveredSkill = null;

        // header points
        if (headerVisible) {
            int textX = getX() + 10;
            int textY = getY() + 4;
            drawScaledIcon(gg, SKILL_ORB_TEX, textX - 10, textY - 1, 8);
            drawScaledText(gg, "+", textX, textY, 0xFFFFFFFF, POINTS_TEXT_SCALE);
            drawScaledText(gg, Integer.toString(ps.points()), textX + (int) (mc.font.width("+") * POINTS_TEXT_SCALE) + 2, textY, 0x6AB2FF, POINTS_TEXT_SCALE);
        }

        int top = getY() + HEADER_HEIGHT;

        gg.enableScissor(getX(), top, getX() + width, getY() + height);

        // parent links
        for (Node node : nodes) {
            if (node.def.primary() || node.row <= 0) continue;

            int x = getX() + node.col * (CELL_SIZE + GAP);
            int y = top + node.row * (CELL_SIZE + GAP);
            Identifier tex = ps.canUnlock(node.def.id()) ? LINK_TEX : LINK_DISABLED_TEX;
            int linkX = x + (CELL_SIZE - LINK_WIDTH) / 2;
            int linkY = y - ((LINK_HEIGHT - GAP) / 2);
            GuiTexture.blit(gg, tex, linkX, linkY, LINK_WIDTH, LINK_HEIGHT, ((float)(0) / (LINK_WIDTH)), ((float)(0) / (LINK_HEIGHT)), ((float)((0) + (LINK_WIDTH)) / (LINK_WIDTH)), ((float)((0) + (LINK_HEIGHT)) / (LINK_HEIGHT)));
        }

        for (Node node : nodes) {
            int x = getX() + node.col * (CELL_SIZE + GAP);
            int y = top + node.row * (CELL_SIZE + GAP);
            SkillDefinition def = node.def;

            // node state
            boolean hovered = isNodeVisible(x, y)
                    && mouseX >= x && mouseX <= x + CELL_SIZE && mouseY >= y && mouseY <= y + CELL_SIZE;
            boolean learned = ps.level(def.id()) > 0;

            boolean unlocked = def.primary() || ps.canUnlock(def.id());
            boolean configEnabled = AuraClientConfig.skillEnabled(def.id());
            Identifier tex;
            if (!configEnabled) {
                tex = hovered ? WIDGET_DISABLED_HOVER_TEX : WIDGET_DISABLED_TEX;
            } else if (def.primary() && !learned) {
                tex = WIDGET_PRIMARY_DISABLED_TEX;
            } else if (editLocked || !unlocked) {
                tex = hovered ? WIDGET_DISABLED_HOVER_TEX : WIDGET_DISABLED_TEX;
            } else if (!def.primary() && learned && ps.level(def.id()) >= def.maxLevel()) {
                tex = WIDGET_MAX_TEX;
            } else if (def.primary()) {
                tex = (selected == def.id() || hovered) ? WIDGET_PRIMARY_HOVER_TEX : WIDGET_PRIMARY_TEX;
            } else {
                tex = (selected == def.id() || hovered) ? WIDGET_HOVER_TEX : WIDGET_TEX;
            }
            int shakeX = hovered && def.id() == rejectedSkill && mc.player.tickCount < unavailableClickShakeUntil
                    ? (int) Math.round(Math.sin(mc.player.tickCount * 1.8D)) : 0;
            float hoverScale = hovered ? 1.05F : 1.0F;
            gg.pose().pushMatrix();
            gg.pose().translate(x + CELL_SIZE / 2.0F + shakeX, y + CELL_SIZE / 2.0F);
            gg.pose().scale(hoverScale, hoverScale);
            drawScaledTile(gg, tex, -CELL_SIZE / 2, -CELL_SIZE / 2, CELL_SIZE, CELL_SIZE);
            int iconX = -ICON_SIZE / 2;
            int iconY = -ICON_SIZE / 2;
            GuiTexture.blit(gg, def.icon(), iconX, iconY, ICON_SIZE, ICON_SIZE, ((float)(0) / (ICON_SIZE)), ((float)(0) / (ICON_SIZE)), ((float)((0) + (ICON_SIZE)) / (ICON_SIZE)), ((float)((0) + (ICON_SIZE)) / (ICON_SIZE)));
            gg.pose().popMatrix();
            if (hovered) {
                currentHoveredSkill = def.id();
                Component name = Component.literal(def.title()).withStyle(def.primary() ? ChatFormatting.GOLD : ChatFormatting.WHITE);
                hoveredTooltip = List.of(
                        Component.empty()
                                .append(name)
                                .append(Component.literal(" "))
                                .append(Component.translatable("gui.aura.level.short", ps.level(def.id())).withStyle(ChatFormatting.AQUA)),
                        Component.literal(def.description()).withStyle(ChatFormatting.GRAY),
                        Component.literal(creative ? "| Free" : "| " + pointText(1)).withStyle(ChatFormatting.GREEN)
                );
            }
        }
        hoveredSkill = currentHoveredSkill;
        gg.disableScissor();
        if (hoveredTooltip != null) {
            gg.pose().pushMatrix();
            gg.pose().translate(0.0F, 0.0F);
            gg.setTooltipForNextFrame(mc.font, hoveredTooltip, java.util.Optional.empty(), mouseX,
                    raisedTooltipY(hoveredTooltip, mouseY, getY() + height));
            gg.pose().popMatrix();
        }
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

    public boolean mouseClicked(double mx, double my, int button) {
        if (!visible || !active || (!GuiMouse.isLeft(button) && !GuiMouse.isRight(button)) || !isMouseOver(mx, my) || mc.player == null) return false;
        Node node = nodeAt(mx, my);
        if (node == null) {
            selected = null;
            if (onClick != null) onClick.accept(null);
            return true;
        }

        if (!AuraClientConfig.skillEnabled(node.def.id()) || CodexAttributes.isAbilitySkillEditLocked(mc.player)
                || (!node.def.primary() && !mc.player.getData(SkillsAttachments.PLAYER_SKILLS.get()).canUnlock(node.def.id()))) {
            reject(node.def.id());
            return true;
        }

        // select first then send action
        selected = node.def.id();
        if (onClick != null) onClick.accept(node.def);
        if (!AuraClientConfig.skillEnabled(node.def.id())) return true;
        if (CodexAttributes.isAbilitySkillEditLocked(mc.player)) return true;
        if (GuiMouse.isLeft(button)) {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new SkillsNetwork.SkillActionPayload(node.def.id().ordinal(), true));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ENCHANTMENT_TABLE_USE, 0.8F));
        } else if (GuiMouse.isRight(button)) {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new SkillsNetwork.SkillActionPayload(node.def.id().ordinal(), false));
        }
        return true;
    }

    private void reject(SkillId id) {
        rejectedSkill = id;
        unavailableClickShakeUntil = mc.player.tickCount + 8;
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_PICKUP, 0.002F, 1.15F));
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {}

    private Node nodeAt(double mx, double my) {
        int top = getY() + HEADER_HEIGHT;
        for (Node node : nodes) {
            int x = getX() + node.col * (CELL_SIZE + GAP);
            int y = top + node.row * (CELL_SIZE + GAP);
            if (isNodeVisible(x, y) && mx >= x && mx <= x + CELL_SIZE && my >= y && my <= y + CELL_SIZE) {
                return node;
            }
        }
        return null;
    }

    private boolean isNodeVisible(int x, int y) {
        int top = getY() + HEADER_HEIGHT;
        int bottom = getY() + height;
        int left = getX();
        int right = getX() + width;
        return x + CELL_SIZE > left && x < right && y + CELL_SIZE > top && y < bottom;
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

    private record Node(SkillDefinition def, int col, int row) {}
}
