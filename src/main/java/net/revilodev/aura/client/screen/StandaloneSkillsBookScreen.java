package net.revilodev.aura.client.screen;

import com.revilo.levelup.api.LevelUpApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.revilodev.aura.CodexMod;
import net.revilodev.aura.abilities.AbilitiesAttachments;
import net.revilodev.aura.attributes.CodexAttributes;
import net.revilodev.aura.client.AuraClientConfig;
import net.revilodev.aura.client.GuiTexture;
import net.revilodev.aura.client.GuiText;
import net.revilodev.aura.client.GuiMouse;
import net.revilodev.aura.client.BottomPullTabButton;
import net.revilodev.aura.client.PanelTab;
import net.revilodev.aura.client.PanelTabButton;
import net.revilodev.aura.client.PlayerStatsRenderer;
import net.revilodev.aura.client.SettingsBackTabButton;
import net.revilodev.aura.client.abilities.AbilityKeybinds;
import net.revilodev.aura.client.abilities.AbilityDetailsPanel;
import net.revilodev.aura.client.abilities.AbilityListWidget;
import net.revilodev.aura.client.skills.SkillDetailsPanel;
import net.revilodev.aura.client.skills.SkillListWidget;
import net.revilodev.aura.client.skills.SkillPanelHeaderRenderer;
import net.revilodev.aura.abilities.AbilityElement;
import net.revilodev.aura.abilities.AbilityDefinition;
import net.revilodev.aura.abilities.AbilityConfig;
import net.revilodev.aura.abilities.AbilityId;
import net.revilodev.aura.abilities.AbilityRegistry;
import net.revilodev.aura.skills.SkillBalance;
import net.revilodev.aura.client.AuraBookSettingsModel;
import net.revilodev.aura.client.AuraSettingsView;
import net.revilodev.aura.skills.SkillDefinition;
import net.revilodev.aura.skills.SkillId;
import net.revilodev.aura.skills.SkillRegistry;
import net.revilodev.aura.skills.SkillsAttachments;

import java.util.ArrayList;
import java.util.List;

// standalone skills book screen
public final class StandaloneSkillsBookScreen extends Screen {
    private static final Identifier PANEL_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/skills_panel.png");
    private static final Identifier PLAYER_TAB_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/pull-tab-player.png");
    private static final Identifier PLAYER_TAB_TEX_PULLED =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/pull-tab-player-pulled.png");
    private static final Identifier PLAYER_TAB_TEX_SELECTED =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/pull-tab-player-selected.png");
    private static final Identifier SETTINGS_TAB_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/pull-tab-settings.png");
    private static final Identifier SETTINGS_TAB_TEX_PULLED =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/pull-tab-settings-pulled.png");
    private static final Identifier SETTINGS_TAB_TEX_PULLED_ALT =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/pull-tab-settings-selected.png");

    private final int panelWidth = 147;
    private final int panelHeight = 166;
    private int panelX;
    private int panelY;

    private SkillListWidget skillsList;
    private SkillDetailsPanel skillsDetails;
    private AbilityListWidget abilityList;
    private AbilityDetailsPanel abilityDetails;
    private PanelTabButton skillsTab;
    private PanelTabButton abilitiesTab;
    private PanelTab activeTab = PanelTab.SKILLS;

    private BottomPullTabButton playerBottomTab;
    private BottomPullTabButton settingsBottomTab;
    private SettingsBackTabButton backTab;
    private ViewMode viewMode = ViewMode.MAIN;
    private int playerStatsScroll;
    private int playerStatsMaxScroll;
    private String playerStatsHover;
    private AbilityId playerStatsAbility;
    private SkillId playerStatsSkill;

    private final AuraSettingsView settingsView = new AuraSettingsView(new AuraBookSettingsModel());

    private static final int INNER_PAD_X = 6;
    private static final int INNER_PAD_TOP = 5;
    private static final int INNER_PAD_BOTTOM = 6;
    private static final int HEADER_OFFSET_X = 5;
    private static final int HEADER_OFFSET_Y = 3;

    private enum ViewMode {
        MAIN,
        PLAYER,
        SETTINGS
    }

    public StandaloneSkillsBookScreen() {
        super(Component.translatable("gui.aura.book.title"));
    }

    @Override
    protected void init() {
        panelX = this.width / 2 - panelWidth / 2;
        panelY = this.height / 2 - panelHeight / 2;

        int innerLeft = panelX + INNER_PAD_X;
        int innerRight = panelX + panelWidth - INNER_PAD_X;
        int innerTop = panelY + INNER_PAD_TOP;
        int innerBottom = panelY + panelHeight - INNER_PAD_BOTTOM;
        int detailsH = panelHeight / 3 + 10;
        int detailsW = Math.max(20, (innerRight - innerLeft) - 5);
        int detailsX = innerLeft + 2;
        int detailsY = innerBottom - detailsH - 5;

        skillsList = new SkillListWidget(panelX + (panelWidth - SkillListWidget.gridWidth()) / 2, innerTop, SkillListWidget.gridWidth(), SkillListWidget.preferredHeight(), def -> {
            skillsDetails.setSkill(def);
            skillsList.setSelected(def == null ? null : def.id());
        });
        skillsList.reloadSkills();
        skillsDetails = new SkillDetailsPanel(detailsX, detailsY, detailsW, detailsH);

        abilityList = new AbilityListWidget(panelX + (panelWidth - AbilityListWidget.gridWidth()) / 2, innerTop, AbilityListWidget.gridWidth(), AbilityListWidget.preferredHeight(), def -> {
            abilityDetails.setAbility(def);
            abilityList.setSelected(def == null ? null : def.id());
        });
        abilityList.setViewportTweaks(0, 0, 8);
        abilityList.setShowLocked(true);
        abilityDetails = new AbilityDetailsPanel(detailsX, detailsY + 3, detailsW, detailsH);
        abilityDetails.setContentTopOffset(3);

        skillsTab = new PanelTabButton(panelX - 31, panelY + 6, PanelTab.SKILLS, () -> setTab(PanelTab.SKILLS));
        abilitiesTab = new PanelTabButton(panelX - 31, panelY + 34, PanelTab.ABILITIES, () -> setTab(PanelTab.ABILITIES));

        int bottomY = panelY + panelHeight - 3;
        int bottomX = panelX + 7;
        playerBottomTab = new BottomPullTabButton(bottomX, bottomY, Component.translatable("gui.aura.player"), PLAYER_TAB_TEX, PLAYER_TAB_TEX_PULLED, PLAYER_TAB_TEX_SELECTED, () -> setViewMode(ViewMode.PLAYER));
        settingsBottomTab = new BottomPullTabButton(bottomX + 32 + 2, bottomY, Component.translatable("gui.aura.settings"), SETTINGS_TAB_TEX, SETTINGS_TAB_TEX_PULLED, SETTINGS_TAB_TEX_PULLED_ALT, () -> setViewMode(ViewMode.SETTINGS));
        playerBottomTab.setPosition(bottomX - 3, bottomY);
        settingsBottomTab.setPosition((bottomX - 3) + 32 + 2, bottomY);
        backTab = new SettingsBackTabButton(panelX - 25, panelY + 143, () -> setViewMode(ViewMode.MAIN));

        addRenderableWidget(skillsList);
        addRenderableWidget(skillsDetails);
        addRenderableWidget(skillsDetails.upgradeButton());
        addRenderableWidget(skillsDetails.downgradeButton());
        addRenderableWidget(abilityList);
        addRenderableWidget(abilityDetails);
        addRenderableWidget(abilityDetails.upgradeButton());
        addRenderableWidget(abilityDetails.downgradeButton());
        addRenderableWidget(abilityDetails.selectButton());
        addRenderableWidget(skillsTab);
        addRenderableWidget(abilitiesTab);
        addRenderableWidget(playerBottomTab);
        addRenderableWidget(settingsBottomTab);
        addRenderableWidget(backTab);

        setViewMode(ViewMode.MAIN);
        setTab(activeTab);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
        gg.fill(0, 0, this.width, this.height, 0xA0000000);
        GuiTexture.blit(gg, PANEL_TEX, panelX, panelY, panelWidth, panelHeight, ((float)(0) / (panelWidth)), ((float)(0) / (panelHeight)), ((float)((0) + (panelWidth)) / (panelWidth)), ((float)((0) + (panelHeight)) / (panelHeight)));
        SkillPanelHeaderRenderer.draw(
                gg,
                Minecraft.getInstance().font,
                panelX + HEADER_OFFSET_X,
                panelY - SkillPanelHeaderRenderer.height() + HEADER_OFFSET_Y,
                viewMode == ViewMode.SETTINGS ? settingsView.title().getString() : (viewMode == ViewMode.PLAYER ? Component.translatable("gui.aura.player").getString() : activeTab.title())
        );
        if (viewMode == ViewMode.PLAYER) {
            renderPlayerView(gg, mouseX, mouseY);
        }
        if (viewMode == ViewMode.SETTINGS) {
            settingsView.render(gg, panelX, panelY, mouseX, mouseY);
        }
        super.extractRenderState(gg, mouseX, mouseY, partialTick);
        if (viewMode == ViewMode.SETTINGS) {
            settingsView.renderTooltip(gg, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (viewMode == ViewMode.SETTINGS) {
            if (settingsView.mouseScrolled(panelX, panelY, mouseX, mouseY, scrollY)) return true;
        }
        if (viewMode == ViewMode.PLAYER && PlayerStatsRenderer.contains(panelX, panelY, panelWidth, panelHeight, mouseX, mouseY)) {
            playerStatsScroll = Math.max(0, Math.min(playerStatsMaxScroll, playerStatsScroll - (int) Math.signum(scrollY) * 12));
            return true;
        }
        if (viewMode == ViewMode.MAIN) {
            if (activeTab == PanelTab.SKILLS && skillsDetails != null && skillsDetails.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
                return true;
            }
            if (activeTab == PanelTab.ABILITIES && abilityList != null && abilityList.mouseScrolled(mouseX, mouseY, scrollY)) {
                return true;
            }
            if (activeTab == PanelTab.ABILITIES && abilityDetails != null && abilityDetails.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (GuiMouse.isLeft(button) && (playerBottomTab.mouseClicked(mouseX, mouseY, button) || settingsBottomTab.mouseClicked(mouseX, mouseY, button))) {
            return true;
        }

        if (viewMode == ViewMode.SETTINGS || viewMode == ViewMode.PLAYER) {
            if (viewMode == ViewMode.SETTINGS && settingsView.mouseClicked(panelX, panelY, mouseX, mouseY, button)) return true;
            if (viewMode == ViewMode.PLAYER && GuiMouse.isLeft(button) && playerStatsAbility != null) {
                AbilityDefinition ability = AbilityRegistry.def(playerStatsAbility);
                if (ability != null) {
                    setTab(PanelTab.ABILITIES);
                    abilityList.setSelected(playerStatsAbility);
                    abilityDetails.setAbility(ability);
                }
                return true;
            }
            if (viewMode == ViewMode.PLAYER && GuiMouse.isLeft(button) && playerStatsSkill != null) {
                SkillDefinition skill = SkillRegistry.def(playerStatsSkill);
                if (skill != null) {
                    setTab(PanelTab.SKILLS);
                    skillsList.setSelected(playerStatsSkill);
                    skillsDetails.setSkill(skill);
                }
                return true;
            }
            if (isInsidePanelOrTabs(mouseX, mouseY)) return super.mouseClicked(event, doubleClick);
            return false;
        }

        if (GuiMouse.isRight(button) && activeTab == PanelTab.SKILLS) {
            return skillsList.mouseClicked(mouseX, mouseY, button) || super.mouseClicked(event, doubleClick);
        }
        if (GuiMouse.isLeft(button)) {
            if (skillsTab.mouseClicked(mouseX, mouseY, button) || abilitiesTab.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
            if (isInsidePanelOrTabs(mouseX, mouseY)) {
                if (activeTab == PanelTab.SKILLS && skillsDetails.hasSkill()) {
                    boolean inListNode = skillsList.isOnSkillNode(mouseX, mouseY);
                    boolean onButton = skillsDetails.isOnButtons(mouseX, mouseY);
                    boolean inDetails = skillsDetails.containsPoint(mouseX, mouseY);
                    boolean used = skillsDetails.mouseClicked(mouseX, mouseY, button) || skillsList.mouseClicked(mouseX, mouseY, button);
                    if (!used && !inListNode && !onButton && !inDetails) {
                        skillsDetails.setSkill(null);
                        skillsList.setSelected(null);
                    }
                    return true;
                }
                if (activeTab == PanelTab.ABILITIES && abilityDetails.hasAbility()) {
                    boolean inListNode = abilityList.isOnAbilityNode(mouseX, mouseY);
                    boolean onButton = abilityDetails.isOnButtons(mouseX, mouseY);
                    boolean inDetails = abilityDetails.containsPoint(mouseX, mouseY);
                    boolean used = abilityDetails.mouseClicked(mouseX, mouseY, button) || abilityList.mouseClicked(mouseX, mouseY, button);
                    if (!used && !inListNode && !onButton && !inDetails) {
                        abilityDetails.setAbility(null);
                        abilityList.setSelected(null);
                    }
                    return true;
                }
                if (activeTab == PanelTab.SKILLS) {
                    skillsDetails.mouseClicked(mouseX, mouseY, button);
                    skillsList.mouseClicked(mouseX, mouseY, button);
                    return true;
                }
                abilityDetails.mouseClicked(mouseX, mouseY, button);
                abilityList.mouseClicked(mouseX, mouseY, button);
                return true;
            }

            boolean used = false;
            if (activeTab == PanelTab.SKILLS && skillsDetails.hasSkill()) {
                used = skillsDetails.mouseClicked(mouseX, mouseY, button) || skillsList.mouseClicked(mouseX, mouseY, button);
                boolean inListNode = skillsList.isOnSkillNode(mouseX, mouseY);
                boolean onButton = skillsDetails.isOnButtons(mouseX, mouseY);
                boolean inDetails = skillsDetails.containsPoint(mouseX, mouseY);
                if (!used && !inListNode && !onButton && !inDetails) {
                    skillsDetails.setSkill(null);
                    skillsList.setSelected(null);
                }
                return used;
            } else if (activeTab == PanelTab.ABILITIES && abilityDetails.hasAbility()) {
                used = abilityDetails.mouseClicked(mouseX, mouseY, button) || abilityList.mouseClicked(mouseX, mouseY, button);
                boolean inListNode = abilityList.isOnAbilityNode(mouseX, mouseY);
                boolean onButton = abilityDetails.isOnButtons(mouseX, mouseY);
                boolean inDetails = abilityDetails.containsPoint(mouseX, mouseY);
                if (!used && !inListNode && !onButton && !inDetails) {
                    abilityDetails.setAbility(null);
                    abilityList.setSelected(null);
                }
                return used;
            } else if (activeTab == PanelTab.SKILLS) {
                return skillsList.mouseClicked(mouseX, mouseY, button) || skillsDetails.mouseClicked(mouseX, mouseY, button);
            } else {
                return abilityDetails.mouseClicked(mouseX, mouseY, button) || abilityList.mouseClicked(mouseX, mouseY, button);
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (viewMode == ViewMode.SETTINGS && settingsView.keyPressed(keyCode)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        char codePoint = (char) event.codepoint();
        if (viewMode == ViewMode.SETTINGS && settingsView.charTyped(codePoint)) {
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (viewMode == ViewMode.SETTINGS && settingsView.mouseDragged(panelY, mouseY, button)) return true;
        if (viewMode == ViewMode.MAIN && activeTab == PanelTab.ABILITIES && abilityList != null && abilityList.mouseDragged(mouseX, mouseY, button, dragX, dragY)) {
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        int button = event.button();
        if (viewMode == ViewMode.SETTINGS && settingsView.mouseReleased(button)) return true;
        if (abilityList != null) abilityList.endDrag();
        return super.mouseReleased(event);
    }

    private void setTab(PanelTab tab) {
        activeTab = tab;
        setViewMode(ViewMode.MAIN);
    }

    private void setViewMode(ViewMode mode) {
        viewMode = mode;
        if (mode == ViewMode.PLAYER) playerStatsScroll = 0;
        playerStatsHover = null;
        playerBottomTab.setSelected(mode == ViewMode.PLAYER);
        settingsBottomTab.setSelected(mode == ViewMode.SETTINGS);

        boolean main = mode == ViewMode.MAIN;
        boolean skillsActive = main && activeTab == PanelTab.SKILLS;
        boolean abilitiesActive = main && activeTab == PanelTab.ABILITIES;

        skillsTab.visible = main;
        skillsTab.active = main;
        skillsTab.setSelected(skillsActive);
        abilitiesTab.visible = main;
        abilitiesTab.active = main;
        abilitiesTab.setSelected(abilitiesActive);
        playerBottomTab.visible = main;
        playerBottomTab.active = main;
        settingsBottomTab.visible = main;
        settingsBottomTab.active = main;
        backTab.visible = !main;
        backTab.active = !main;

        skillsList.visible = skillsActive;
        skillsList.active = skillsActive;
        abilityList.visible = abilitiesActive;
        abilityList.active = abilitiesActive;
        skillsDetails.visible = false;
        skillsDetails.active = false;
        skillsDetails.upgradeButton().visible = false;
        skillsDetails.upgradeButton().active = false;
        skillsDetails.downgradeButton().visible = false;
        skillsDetails.downgradeButton().active = false;
        abilityDetails.visible = false;
        abilityDetails.active = false;
        abilityDetails.upgradeButton().visible = false;
        abilityDetails.upgradeButton().active = false;
        abilityDetails.downgradeButton().visible = false;
        abilityDetails.downgradeButton().active = false;
        abilityDetails.selectButton().visible = false;
        abilityDetails.selectButton().active = false;

    }

    private boolean isInsidePanelOrTabs(double mouseX, double mouseY) {
        int left = panelX;
        int top = panelY;
        int right = panelX + panelWidth;
        int bottom = panelY + panelHeight + 35;
        int tabLeft = panelX - 31;
        return mouseX >= tabLeft && mouseX <= right && mouseY >= top && mouseY <= bottom;
    }

    private void drawScaledText(GuiGraphicsExtractor gg, String text, int x, int y, int color, float scale) {
        drawScaledText(gg, text, x, y, color, scale, false);
    }

    private void drawScaledText(GuiGraphicsExtractor gg, String text, int x, int y, int color, float scale, boolean bold) {
        gg.pose().pushMatrix();
        gg.pose().translate(x, y);
        gg.pose().scale(scale, scale);
        GuiText.text(gg, font, text, 0, 0, color, false);
        if (bold) GuiText.text(gg, font, text, 1, 0, color, false);
        gg.pose().popMatrix();
    }

    private Component drawAttributeRow(GuiGraphicsExtractor gg, Component currentTooltip, int mouseX, int mouseY, int x, int y, int right,
                                       String label, String value, int valueColor, String source) {
        boolean hovered = mouseX >= x && mouseX <= right && mouseY >= y && mouseY <= y + 8;
        if (hovered) gg.fill(x, y, right, y + 8, 0x40999999);
        int textY = hovered ? y - 1 : y;
        drawScaledText(gg, label, x + 2, textY + 1, valueColor == 0xFF8D8D8D ? 0xFF707070 : 0xFFC2C2C2, 0.65F);
        int valueX = right - 2 - (int) (font.width(value) * 0.65F);
        drawScaledText(gg, value, valueX, textY + 1, valueColor, 0.65F, hovered);
        return hovered && currentTooltip == null ? Component.literal("Source: " + source) : currentTooltip;
    }

    private void drawOutlinedLevel(GuiGraphicsExtractor gg, String level, int centerX, int y) {
        float scale = 1.65F;
        int width = (int) (font.width(level) * scale);
        int x = centerX - width / 2;
        for (int offsetX = -1; offsetX <= 1; offsetX++) {
            for (int offsetY = -1; offsetY <= 1; offsetY++) {
                if (offsetX != 0 || offsetY != 0) drawScaledText(gg, level, x + offsetX, y + offsetY, 0xFF122C5A, scale, true);
            }
        }
        drawScaledText(gg, level, x, y, 0xFFFFD45E, scale, true);
    }

    private Component tooltipIfHovered(Component currentTooltip, int mouseX, int mouseY, int x, int y, String text, float scale) {
        if (currentTooltip != null) return currentTooltip;
        int w = (int) (font.width(text) * scale);
        int h = Math.max(6, (int) (font.lineHeight * scale));
        if (mouseX >= x && mouseX <= x + w + 2 && mouseY >= y && mouseY <= y + h) return Component.literal(text);
        return null;
    }

    private void renderPlayerView(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
        PlayerStatsRenderer.Result result = PlayerStatsRenderer.render(gg, panelX, panelY, panelWidth, panelHeight,
                playerStatsScroll, mouseX, mouseY);
        playerStatsMaxScroll = result.maxScroll();
        playerStatsScroll = Math.max(0, Math.min(playerStatsScroll, result.maxScroll()));
        playerStatsAbility = result.hoveredAbility();
        playerStatsSkill = result.hoveredSkill();
        if (result.hoveredKey() != null && !result.hoveredKey().equals(playerStatsHover)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_PICKUP, 0.002F, 1.90F));
        }
        playerStatsHover = result.hoveredKey();
    }

    private void renderLegacyPlayerView(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
        if (minecraft == null || minecraft.player == null) return;
        Component hoveredTooltip = null;

        int dollX = panelX + 35;
        int dollY = panelY + panelHeight - 22;
        int dollSize = 36;
        gg.pose().pushMatrix();
        gg.pose().translate(0.0F, 0.0F);
        InventoryScreen.extractEntityInInventoryFollowsMouse(gg, dollX, dollY, dollSize, dollX - mouseX, dollY - 26 - mouseY, 30.0F, 0.0F, 0.0F, minecraft.player);
        gg.pose().popMatrix();

        var player = minecraft.player;
        var playerAbilities = player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        var skills = player.getData(SkillsAttachments.PLAYER_SKILLS.get());
        double baseDamage = PlayerStatsRenderer.attackDamage(player);
        double critPower = 1.5D + SkillBalance.critPowerDamage(skills.level(SkillId.CRIT_POWER));
        double abilityPower = CodexAttributes.baseAbilityPower(player);
        int defence = (int) Math.round(player.getAttributeValue(Attributes.ARMOR));
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double maxHealth = player.getMaxHealth();
        int luckLevel = skills.level(SkillId.LUCK);
        double leechChance = skills.level(SkillId.HEALTH_BOOST) > 0 ? SkillBalance.lifeLeach(luckLevel) * 100.0D : 0.0D;

        int textX = panelX + 9;
        int textY = panelY + 42;
        int textRight = panelX + panelWidth - 9;
        int lineH = 9;
        int displayedLevel = LevelUpApi.levelForTotalXp(LevelUpApi.getXp(player));
        drawOutlinedLevel(gg, Integer.toString(displayedLevel), panelX + panelWidth / 2, panelY + 16);
        int xpX = panelX + 19;
        int xpY = panelY + 34;
        int xpWidth = panelWidth - 38;
        gg.fill(xpX, xpY, xpX + xpWidth, xpY + 3, 0xFF3A3A3A);
        gg.fill(xpX + 1, xpY + 1, xpX + 1 + Math.round((xpWidth - 2) * LevelUpApi.getProgressToNextLevel(player)), xpY + 2, 0xFF76B8FF);
        hoveredTooltip = drawAttributeRow(gg, hoveredTooltip, mouseX, mouseY, textX, textY + lineH * 0, textRight, "Attack Damage", fmt(baseDamage), 0xFF8D8D8D, "Player attack-damage attribute");
        hoveredTooltip = drawAttributeRow(gg, hoveredTooltip, mouseX, mouseY, textX, textY + lineH * 1, textRight, "Crit Power", fmt(critPower) + "x", 0xFFD580, "Critical Power skill");
        hoveredTooltip = drawAttributeRow(gg, hoveredTooltip, mouseX, mouseY, textX, textY + lineH * 2, textRight, "Ability Power", fmt(abilityPower), 0xC78CFF, "Ability Power attribute");
        hoveredTooltip = drawAttributeRow(gg, hoveredTooltip, mouseX, mouseY, textX, textY + lineH * 3, textRight, "Defence", Integer.toString(defence), 0x8CD3FF, "Equipped armor");
        hoveredTooltip = drawAttributeRow(gg, hoveredTooltip, mouseX, mouseY, textX, textY + lineH * 4, textRight, "Speed", fmt(speed), 0x99FFB6, "Movement Speed attribute");
        hoveredTooltip = drawAttributeRow(gg, hoveredTooltip, mouseX, mouseY, textX, textY + lineH * 5, textRight, "Leeching", fmt(leechChance) + "%", 0xFF9CC8, "Luck and Health Boost skills");
        hoveredTooltip = drawAttributeRow(gg, hoveredTooltip, mouseX, mouseY, textX, textY + lineH * 6, textRight, "Health", fmt(maxHealth), 0xFFB3B3, "Max Health attribute");

        int listY = panelY + 109;
        int leftColX = panelX + 11;
        int rightColX = panelX + 80;
        String abilitiesHdr = Component.translatable("gui.aura.player.selected_abilities").getString();
        String skillsHdr = Component.translatable("gui.aura.player.skills").getString();
        drawScaledText(gg, abilitiesHdr, leftColX, listY, 0xE0E0E0, 0.65F);
        drawScaledText(gg, skillsHdr, rightColX, listY, 0xE0E0E0, 0.65F);
        hoveredTooltip = tooltipIfHovered(hoveredTooltip, mouseX, mouseY, leftColX, listY, abilitiesHdr, 0.65F);
        hoveredTooltip = tooltipIfHovered(hoveredTooltip, mouseX, mouseY, rightColX, listY, skillsHdr, 0.65F);
        int row = 0;
        for (AbilityElement element : AbilityElement.values()) {
            AbilityId selected = playerAbilities.selectedSpecialization(element);
            if (selected == null) continue;
            AbilityDefinition def = AbilityRegistry.def(selected);
            if (def == null) continue;
            int y = listY + 8 + (row * 9);
            boolean finalForm = AbilityConfig.ultimateAbilitiesEnabled() && playerAbilities.rank(selected.core()) >= selected.core().maxRank();
            String line = Component.translatable("gui.aura.player.ability_bind", selected.title(finalForm), AbilityKeybinds.keyName(selected)).getString();
            boolean hovered = mouseX >= leftColX && mouseX <= leftColX + 68 && mouseY >= y && mouseY <= y + 8;
            drawScaledText(gg, line, leftColX, y + 1, elementColor(def.element()), hovered ? 0.525F : 0.5F);
            hoveredTooltip = tooltipIfHovered(hoveredTooltip, mouseX, mouseY, leftColX, y + 1, line, hovered ? 0.525F : 0.5F);
            row++;
            if (row > 6) break;
        }

        int skillRow = 0;
        for (SkillDefinition def : SkillRegistry.primarySkills()) {
            int level = skills.level(def.id());
            if (level <= 0) continue;
            int y = listY + 8 + (skillRow * 9);
            boolean hovered = mouseX >= rightColX && mouseX <= rightColX + 58 && mouseY >= y && mouseY <= y + 8;
            String line = Component.translatable("gui.aura.player.skill_level", def.title(), level).getString();
            drawScaledText(gg, line, rightColX, y + 1, skillColor(def.id()), hovered ? 0.525F : 0.5F);
            hoveredTooltip = tooltipIfHovered(hoveredTooltip, mouseX, mouseY, rightColX, y + 1, line, hovered ? 0.525F : 0.5F);
            skillRow++;
            if (skillRow > 6) break;
        }
        if (hoveredTooltip != null) gg.setTooltipForNextFrame(font, hoveredTooltip, mouseX, mouseY - 6);
    }

    private static int elementColor(AbilityElement element) {
        return switch (element) {
            case FIRE -> 0xFF8A66;
            case ICE -> 0x8CD3FF;
            case LIGHTNING -> 0xFFE36B;
            case POISON -> 0x96E07A;
            case FORCE -> 0xC4A5FF;
            case BLOOD -> 0xD94A5C;
            case WIND -> 0xA9FFD8;
        };
    }

    private static int skillColor(SkillId id) {
        return switch (id.category()) {
            case STRENGTH -> 0xFF8E8E;
            case RESISTANCE -> 0x8CC7FF;
            case AGILITY -> 0x99FFB6;
            case VITALITY -> 0xFF9CC8;
            case LUCK -> 0xFFE08A;
        };
    }

    private static String fmt(double value) {
        String out = String.format(java.util.Locale.ROOT, "%.2f", value);
        while (out.contains(".") && (out.endsWith("0") || out.endsWith("."))) out = out.substring(0, out.length() - 1);
        return out;
    }

}
