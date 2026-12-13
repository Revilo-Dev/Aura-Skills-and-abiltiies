package net.revilodev.aura.client.skills;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.revilodev.aura.CodexMod;
import net.revilodev.aura.client.GuiMouse;
import net.revilodev.aura.client.GuiText;
import net.revilodev.aura.abilities.AbilitiesAttachments;
import net.revilodev.aura.abilities.AbilityElement;
import net.revilodev.aura.abilities.AbilityDefinition;
import net.revilodev.aura.abilities.AbilityConfig;
import net.revilodev.aura.abilities.AbilityId;
import net.revilodev.aura.abilities.AbilityRegistry;
import net.revilodev.aura.abilities.PlayerAbilities;
import net.revilodev.aura.attributes.CodexAttributes;
import net.revilodev.aura.client.AuraBookSettingsModel;
import net.revilodev.aura.client.AuraSettingsView;
import net.revilodev.aura.client.AuraClientConfig;
import net.revilodev.aura.client.BottomPullTabButton;
import net.revilodev.aura.client.GuiTexture;
import net.revilodev.aura.client.PanelTab;
import net.revilodev.aura.client.PanelTabButton;
import net.revilodev.aura.client.PlayerStatsRenderer;
import net.revilodev.aura.client.SettingsBackTabButton;
import net.revilodev.aura.client.SkillsToggleButton;
import net.revilodev.aura.api.PanelStateChangedEvent;
import net.revilodev.aura.client.abilities.AbilityKeybinds;
import net.revilodev.aura.client.abilities.AbilityDetailsPanel;
import net.revilodev.aura.client.abilities.AbilityListWidget;
import net.revilodev.aura.skills.SkillBalance;
import net.revilodev.aura.skills.SkillDefinition;
import net.revilodev.aura.skills.SkillId;
import net.revilodev.aura.skills.SkillRegistry;
import net.revilodev.aura.skills.SkillsAttachments;
import com.revilo.levelup.api.LevelUpApi;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

// manages the skills panel
public final class SkillsPanelClient {
    private static final int LEVEL_BAR_WIDTH = 95;
    private static final int LEVEL_BAR_TEXTURE_WIDTH = 95;
    private static final int LEVEL_BAR_HEIGHT = 5;
    private static final Identifier BTN_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skills_button.png");
    private static final Identifier BTN_TEX_HOVER =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/sprites/skills_button_hovered.png");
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
    private static final Identifier SKILL_ORB_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/icon/skill_orb.png");
    private static final Identifier ABILITY_ORB_TEX =
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/icon/ability_orb.png");

    private static final int PANEL_W = 147;
    private static final int PANEL_H = 166;
    private static final int INNER_PAD_X = 6;
    private static final int INNER_PAD_TOP = 5;
    private static final int INNER_PAD_BOTTOM = 6;
    private static final int HEADER_OFFSET_X = 5;
    private static final int HEADER_OFFSET_Y = 3;
    private static final int INVENTORY_BUTTON_X = 125;
    private static final int INVENTORY_BUTTON_X_WITH_BOUNDLESS = 145;
    private static final int INVENTORY_BUTTON_Y = 61;

    private static final Map<Screen, State> STATES = new WeakHashMap<>();
    private static Field LEFT_FIELD;
    private static boolean lastOpen = false;
    private static PanelTab lastTab = PanelTab.SKILLS;

    private SkillsPanelClient() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Init.Post.class, SkillsPanelClient::onScreenInit);
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Closing.class, SkillsPanelClient::onScreenClosing);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ScreenEvent.Render.Pre.class, SkillsPanelClient::onScreenRenderPre);
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Render.Post.class, SkillsPanelClient::onScreenRenderPost);
        NeoForge.EVENT_BUS.addListener(ScreenEvent.MouseScrolled.Pre.class, SkillsPanelClient::onMouseScrolled);
        NeoForge.EVENT_BUS.addListener(ScreenEvent.MouseButtonPressed.Pre.class, SkillsPanelClient::onMousePressed);
        NeoForge.EVENT_BUS.addListener(ScreenEvent.MouseDragged.Pre.class, SkillsPanelClient::onMouseDragged);
        NeoForge.EVENT_BUS.addListener(ScreenEvent.MouseButtonReleased.Pre.class, SkillsPanelClient::onMouseReleased);
        NeoForge.EVENT_BUS.addListener(ScreenEvent.KeyPressed.Pre.class, SkillsPanelClient::onKeyPressed);
        NeoForge.EVENT_BUS.addListener(ScreenEvent.CharacterTyped.Pre.class, SkillsPanelClient::onCharTyped);
    }

    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (AuraClientConfig.disableInventoryCodexBook() || AuraClientConfig.blockOpenSkillsAbilitiesPanel()) return;
        Screen screen = event.getScreen();
        if (!(screen instanceof InventoryScreen inv)) return;

        State st = new State(inv);
        STATES.put(screen, st);

        st.btn = new SkillsToggleButton(inv.getLeftPos() + inventoryButtonX(), inv.getTopPos() + INVENTORY_BUTTON_Y, BTN_TEX, BTN_TEX_HOVER, () -> toggle(st));
        st.bg = new PanelBackground(0, 0, PANEL_W, PANEL_H, () -> st.viewMode == ViewMode.SETTINGS
                ? st.settingsView.title().getString()
                : (st.viewMode == ViewMode.PLAYER ? Component.translatable("gui.aura.player").getString() : st.activeTab.title()));
        st.skillsList = new SkillListWidget(0, 0, SkillListWidget.gridWidth(), SkillListWidget.preferredHeight(), def -> {
            st.skillsDetails.setSkill(def);
            st.skillsList.setSelected(def == null ? null : def.id());
        });
        st.skillsList.setHeaderVisible(false);
        st.skillsList.reloadSkills();
        st.skillsDetails = new SkillDetailsPanel(0, 0, SkillListWidget.gridWidth(), PANEL_H / 3);
        st.abilityList = new AbilityListWidget(0, 0, AbilityListWidget.gridWidth(), AbilityListWidget.preferredHeight(), def -> {
            st.abilityDetails.setAbility(def);
            st.abilityList.setSelected(def == null ? null : def.id());
        });
        st.abilityList.setHeaderVisible(false);
        st.abilityList.setShowLocked(true);
        st.abilityList.setViewportTweaks(0, 0, 7);
        st.abilityDetails = new AbilityDetailsPanel(0, 0, AbilityListWidget.gridWidth(), PANEL_H / 3);
        st.skillsTab = new PanelTabButton(0, 0, PanelTab.SKILLS, () -> setTab(st, PanelTab.SKILLS));
        st.abilitiesTab = new PanelTabButton(0, 0, PanelTab.ABILITIES, () -> setTab(st, PanelTab.ABILITIES));
        st.playerBottomTab = new BottomPullTabButton(0, 0, Component.translatable("gui.aura.player"), PLAYER_TAB_TEX, PLAYER_TAB_TEX_PULLED, PLAYER_TAB_TEX_SELECTED, () -> setViewMode(st, ViewMode.PLAYER));
        st.settingsBottomTab = new BottomPullTabButton(0, 0, Component.translatable("gui.aura.settings"), SETTINGS_TAB_TEX, SETTINGS_TAB_TEX_PULLED, SETTINGS_TAB_TEX_PULLED_ALT, () -> setViewMode(st, ViewMode.SETTINGS));
        st.settingsView = new AuraSettingsView(new AuraBookSettingsModel());
        st.backTab = new SettingsBackTabButton(0, 0, () -> setViewMode(st, ViewMode.MAIN));

        event.addListener(st.btn);

        reposition(inv, st);
        st.recipeBtn = findRecipeButton(inv);
        if (st.recipeBtn != null) {
            st.recipeBtnOffsetX = st.recipeBtn.getX() - inv.getLeftPos();
            st.recipeBtnOffsetY = st.recipeBtn.getY() - inv.getTopPos();
        }

        if (lastOpen) {
            st.open = true;
            st.originalLeft = getLeft(inv);
            setLeft(inv, computeCenteredLeft(inv));
        }
        st.activeTab = lastTab;
        st.viewMode = ViewMode.MAIN;
        updateVisibility(st);
        applySkillsVsRecipePanelRule(inv, st);
    }

    public static void onScreenClosing(ScreenEvent.Closing event) {
        State st = STATES.remove(event.getScreen());
        if (st == null) return;
        if (st.open && st.originalLeft != null) {
            setLeft(st.inv, st.originalLeft);
        }
    }

    public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        if (AuraClientConfig.disableInventoryCodexBook() || AuraClientConfig.blockOpenSkillsAbilitiesPanel()) return;
        Screen screen = event.getScreen();
        State st = STATES.get(screen);
        if (st == null || !(screen instanceof InventoryScreen inv)) return;

        if (st.open) setLeft(inv, computeCenteredLeft(inv));
        reposition(inv, st);
        updateVisibility(st);
        applySkillsVsRecipePanelRule(inv, st);

        if (st.recipeBtn == null) st.recipeBtn = findRecipeButton(inv);
        if (st.recipeBtn != null && (st.recipeBtnOffsetX == null || st.recipeBtnOffsetY == null)) {
            st.recipeBtnOffsetX = st.recipeBtn.getX() - inv.getLeftPos();
            st.recipeBtnOffsetY = st.recipeBtn.getY() - inv.getTopPos();
        }
        updateRecipeButtonPosition(inv, st);
    }

    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        if (AuraClientConfig.disableInventoryCodexBook() || AuraClientConfig.blockOpenSkillsAbilitiesPanel()) return;
        Screen screen = event.getScreen();
        State st = STATES.get(screen);
        if (st == null || !st.open || !(screen instanceof InventoryScreen inv)) return;
        event.getGuiGraphics().pose().pushMatrix();
        event.getGuiGraphics().pose().translate(0.0F, 0.0F);
        st.bg.extractRenderState(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
        st.skillsTab.extractRenderState(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
        st.abilitiesTab.extractRenderState(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
        st.playerBottomTab.extractRenderState(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
        st.settingsBottomTab.extractRenderState(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
        st.backTab.extractRenderState(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
        if (st.activeTab == PanelTab.SKILLS) {
            st.skillsList.extractRenderState(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
        } else {
            st.abilityList.extractRenderState(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
        }
        if (st.viewMode == ViewMode.SETTINGS) {
            st.settingsView.render(event.getGuiGraphics(), st.bg.getX(), st.bg.getY(), event.getMouseX(), event.getMouseY());
        } else if (st.viewMode == ViewMode.PLAYER) {
            renderPlayerView(event.getGuiGraphics(), st, event.getMouseX(), event.getMouseY());
        }
        renderPointsBadge(event.getGuiGraphics(), st, inv);
        if (st.viewMode == ViewMode.SETTINGS) {
            st.settingsView.renderTooltip(event.getGuiGraphics(), event.getMouseX(), event.getMouseY());
        }
        event.getGuiGraphics().pose().popMatrix();
    }

    public static void onMouseScrolled(ScreenEvent.MouseScrolled.Pre event) {
        if (AuraClientConfig.disableInventoryCodexBook() || AuraClientConfig.blockOpenSkillsAbilitiesPanel()) return;
        State st = STATES.get(event.getScreen());
        if (st == null || !st.open) return;
        if (st.viewMode == ViewMode.SETTINGS) {
            if (st.settingsView.mouseScrolled(st.bg.getX(), st.bg.getY(), event.getMouseX(), event.getMouseY(), event.getScrollDeltaY())) event.setCanceled(true);
            return;
        }
        if (st.viewMode == ViewMode.PLAYER) {
            if (PlayerStatsRenderer.contains(st.bg.getX(), st.bg.getY(), PANEL_W, PANEL_H, event.getMouseX(), event.getMouseY())) {
                st.playerStatsScroll = Mth.clamp(st.playerStatsScroll - (int) Math.signum(event.getScrollDeltaY()) * 12, 0, st.playerStatsMaxScroll);
                event.setCanceled(true);
            }
            return;
        }
        if (st.viewMode != ViewMode.MAIN) return;

        double mx = event.getMouseX();
        double my = event.getMouseY();
        double deltaY = event.getScrollDeltaY();
        boolean used = false;

        if (st.activeTab == PanelTab.ABILITIES) {
            used = st.abilityList.mouseScrolled(mx, my, deltaY);
        }

        if (used) event.setCanceled(true);
    }

    public static void onMouseDragged(ScreenEvent.MouseDragged.Pre event) {
        if (AuraClientConfig.disableInventoryCodexBook() || AuraClientConfig.blockOpenSkillsAbilitiesPanel()) return;
        State st = STATES.get(event.getScreen());
        if (st != null && st.open && st.viewMode == ViewMode.SETTINGS
                && st.settingsView.mouseDragged(st.bg.getY(), event.getMouseY(), event.getMouseButton())) {
            event.setCanceled(true);
            return;
        }
        if (st == null || !st.open || st.viewMode != ViewMode.MAIN || st.activeTab != PanelTab.ABILITIES) return;
        if (st.abilityList.mouseDragged(event.getMouseX(), event.getMouseY(), event.getMouseButton(), event.getDragX(), event.getDragY())) {
            event.setCanceled(true);
        }
    }

    public static void onMouseReleased(ScreenEvent.MouseButtonReleased.Pre event) {
        if (AuraClientConfig.disableInventoryCodexBook() || AuraClientConfig.blockOpenSkillsAbilitiesPanel()) return;
        State st = STATES.get(event.getScreen());
        if (st == null || !st.open) return;
        if (st.viewMode == ViewMode.SETTINGS && st.settingsView.mouseReleased(event.getButton())) {
            event.setCanceled(true);
            return;
        }
        st.abilityList.endDrag();
    }

    public static void onMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (AuraClientConfig.disableInventoryCodexBook() || AuraClientConfig.blockOpenSkillsAbilitiesPanel()) return;
        State st = STATES.get(event.getScreen());
        if (st == null) return;
        if (!GuiMouse.isLeft(event.getButton()) && !GuiMouse.isRight(event.getButton())) return;

        double mouseX = event.getMouseX();
        double mouseY = event.getMouseY();
        if (GuiMouse.isLeft(event.getButton()) && st.btn != null && st.btn.visible && st.btn.active && st.btn.isMouseOver(mouseX, mouseY)) {
            toggle(st);
            event.setCanceled(true);
            return;
        }
        if (!st.open) return;
        if (GuiMouse.isLeft(event.getButton()) && st.recipeBtn != null && st.recipeBtn.visible && st.recipeBtn.isMouseOver(mouseX, mouseY) && st.open) {
            closeAuraPanel(st);
            st.recipeBtn.onPress(null);
            event.setCanceled(true);
            return;
        }
        if (GuiMouse.isLeft(event.getButton()) && (st.skillsTab.mouseClicked(mouseX, mouseY, event.getButton()) || st.abilitiesTab.mouseClicked(mouseX, mouseY, event.getButton()))) {
            event.setCanceled(true);
            return;
        }
        if (GuiMouse.isLeft(event.getButton()) && (st.playerBottomTab.mouseClicked(mouseX, mouseY, event.getButton()) || st.settingsBottomTab.mouseClicked(mouseX, mouseY, event.getButton()))) {
            event.setCanceled(true);
            return;
        }
        if (GuiMouse.isLeft(event.getButton()) && st.backTab.visible && st.backTab.active && st.backTab.isMouseOver(mouseX, mouseY)) {
            st.backTab.onPress(null);
            event.setCanceled(true);
            return;
        }
        if (st.viewMode == ViewMode.SETTINGS) {
            if (st.settingsView.mouseClicked(st.bg.getX(), st.bg.getY(), mouseX, mouseY, event.getButton())) event.setCanceled(true);
            if (isInsideOverlay(st, mouseX, mouseY)) event.setCanceled(true);
            return;
        }
        if (st.viewMode == ViewMode.PLAYER) {
            if (GuiMouse.isLeft(event.getButton()) && st.playerStatsAbility != null) {
                AbilityDefinition ability = AbilityRegistry.def(st.playerStatsAbility);
                if (ability != null) {
                    setTab(st, PanelTab.ABILITIES);
                    st.abilityList.setSelected(st.playerStatsAbility);
                    st.abilityDetails.setAbility(ability);
                }
                event.setCanceled(true);
                return;
            }
            if (GuiMouse.isLeft(event.getButton()) && st.playerStatsSkill != null) {
                SkillDefinition skill = SkillRegistry.def(st.playerStatsSkill);
                if (skill != null) {
                    setTab(st, PanelTab.SKILLS);
                    st.skillsList.setSelected(st.playerStatsSkill);
                    st.skillsDetails.setSkill(skill);
                }
                event.setCanceled(true);
                return;
            }
            if (isInsideOverlay(st, mouseX, mouseY)) event.setCanceled(true);
            return;
        }

        boolean used = false;
        if (st.viewMode == ViewMode.MAIN) {
            if (st.activeTab == PanelTab.SKILLS) {
                used = st.skillsList.mouseClicked(mouseX, mouseY, event.getButton());
            } else {
                used = st.abilityList.mouseClicked(mouseX, mouseY, event.getButton());
            }
        }

        if (used || isInsideOverlay(st, mouseX, mouseY)) {
            event.setCanceled(true);
        }
    }

    public static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (AuraClientConfig.disableInventoryCodexBook() || AuraClientConfig.blockOpenSkillsAbilitiesPanel()) return;
        State st = STATES.get(event.getScreen());
        if (st == null || !st.open || st.viewMode != ViewMode.SETTINGS) return;
        if (st.settingsView.keyPressed(event.getKey())) {
            event.setCanceled(true);
        }
    }

    public static void onCharTyped(ScreenEvent.CharacterTyped.Pre event) {
        if (AuraClientConfig.disableInventoryCodexBook() || AuraClientConfig.blockOpenSkillsAbilitiesPanel()) return;
        State st = STATES.get(event.getScreen());
        if (st == null || !st.open || st.viewMode != ViewMode.SETTINGS) return;
        if (st.settingsView.charTyped((char) event.getCodePoint())) {
            event.setCanceled(true);
        }
    }

    private static void toggle(State st) {
        if (!st.open && AuraClientConfig.blockOpenSkillsAbilitiesPanel()) return;
        if (st.open) {
            closeAuraPanel(st);
        } else {
            openAuraPanel(st);
        }
    }

    private static void openAuraPanel(State st) {
        NeoForge.EVENT_BUS.post(new PanelStateChangedEvent(
                Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "inventory_panel"), true
        ));
        closeBoundlessPanelFallback();
        if (st.recipeBtn == null) st.recipeBtn = findRecipeButton(st.inv);
        if (st.recipeBtn != null && isRecipePanelOpen(st.inv)) {
            st.recipeBtn.onPress(null);
        }
        st.open = true;
        lastOpen = true;
        if (st.originalLeft == null) st.originalLeft = getLeft(st.inv);
        setLeft(st.inv, computeCenteredLeft(st.inv));
        reposition(st.inv, st);
        updateVisibility(st);
        applySkillsVsRecipePanelRule(st.inv, st);

        if (st.recipeBtn == null) st.recipeBtn = findRecipeButton(st.inv);
    }

    private static void closeAuraPanel(State st) {
        st.open = false;
        lastOpen = false;
        if (st.originalLeft != null) {
            setLeft(st.inv, st.originalLeft);
        }
        reposition(st.inv, st);
        updateVisibility(st);
        applySkillsVsRecipePanelRule(st.inv, st);
    }

    /** Allows optional inventory-panel integrations to close Aura without accessing its private state. */
    public static void closeAllOpenPanels() {
        for (State st : STATES.values()) {
            if (st != null && st.open) closeAuraPanel(st);
        }
    }

    private static void closeBoundlessPanelFallback() {
        if (!ModList.get().isLoaded("boundless")) return;
        try {
            Class<?> panelClass = Class.forName("net.revilodev.boundless.client.QuestPanelClient");
            panelClass.getMethod("closeAllOpenPanels").invoke(null);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    private static void setTab(State st, PanelTab tab) {
        st.activeTab = tab;
        lastTab = tab;
        st.viewMode = ViewMode.MAIN;
        updateVisibility(st);
    }

    private static void setViewMode(State st, ViewMode viewMode) {
        st.viewMode = viewMode;
        if (viewMode == ViewMode.PLAYER) st.playerStatsScroll = 0;
        st.playerStatsHover = null;
        updateVisibility(st);
    }

    private static void applySkillsVsRecipePanelRule(InventoryScreen inv, State st) {
        if (st.btn != null) st.btn.visible = true;
        toggleRecipeButtonVisibility(inv, true);
    }

    private static void toggleRecipeButtonVisibility(InventoryScreen inv, boolean visible) {
        for (var child : inv.children()) {
            if (child instanceof ImageButton btn && btn.getWidth() == 20 && btn.getHeight() == 18) {
                btn.visible = visible;
            }
        }
    }

    private static ImageButton findRecipeButton(InventoryScreen inv) {
        for (var child : inv.children()) {
            if (child instanceof ImageButton btn && btn.getWidth() == 20 && btn.getHeight() == 18) {
                return btn;
            }
        }
        return null;
    }

    private static void updateRecipeButtonPosition(InventoryScreen inv, State st) {
        if (st.recipeBtn == null || st.recipeBtnOffsetX == null || st.recipeBtnOffsetY == null) return;
        st.recipeBtn.setPosition(inv.getLeftPos() + st.recipeBtnOffsetX, inv.getTopPos() + st.recipeBtnOffsetY);
    }

    private static boolean isRecipePanelOpen(InventoryScreen inv) {
        return false;
    }

    private static int computeCenteredLeft(InventoryScreen inv) {
        int total = PANEL_W + 2 + inv.getImageWidth();
        return (inv.width - total) / 2 + PANEL_W + 2;
    }

    private static int computePanelX(InventoryScreen inv) {
        return inv.getLeftPos() - PANEL_W - 2;
    }

    private static void reposition(InventoryScreen inv, State st) {
        if (st.btn != null) st.btn.setPosition(inv.getLeftPos() + inventoryButtonX(), inv.getTopPos() + INVENTORY_BUTTON_Y);

        int bgx = computePanelX(inv);
        int bgy = inv.getTopPos();
        int innerLeft = bgx + INNER_PAD_X;
        int innerRight = bgx + PANEL_W - INNER_PAD_X;
        int innerTop = bgy + INNER_PAD_TOP;
        int innerBottom = bgy + PANEL_H - INNER_PAD_BOTTOM;

        int listW = SkillListWidget.gridWidth();
        int abilityW = AbilityListWidget.gridWidth();
        int listX = bgx + (PANEL_W - listW) / 2;
        int abilityX = bgx + (PANEL_W - abilityW) / 2;
        int listY = innerTop;
        int detailsH = PANEL_H / 3 + 10;
        int detailsW = Math.max(20, (innerRight - innerLeft) - 5);
        int detailsX = innerLeft + 2;
        int detailsY = innerBottom - detailsH - 5;

        st.bg.setBounds(bgx, bgy, PANEL_W, PANEL_H);
        st.skillsList.setBounds(listX, listY, listW, SkillListWidget.preferredHeight());
        st.skillsDetails.setBounds(detailsX, detailsY, detailsW, detailsH);
        st.abilityList.setBounds(abilityX, listY, abilityW, AbilityListWidget.preferredHeight());
        st.abilityDetails.setBounds(detailsX + 1, detailsY + 3, detailsW, detailsH);
        st.skillsTab.setPosition(bgx - 31, bgy + 6);
        st.abilitiesTab.setPosition(bgx - 31, bgy + 34);
        st.playerBottomTab.setPosition(bgx + 4, bgy + PANEL_H - 3);
        st.settingsBottomTab.setPosition(bgx + 4 + 32 + 2, bgy + PANEL_H - 3);
        st.backTab.setPosition(bgx - 25, bgy + 143);
    }

    private static int inventoryButtonX() {
        return ModList.get().isLoaded("boundless") ? INVENTORY_BUTTON_X_WITH_BOUNDLESS : INVENTORY_BUTTON_X;
    }

    private static Integer getLeft(InventoryScreen inv) {
        try {
            if (LEFT_FIELD == null) LEFT_FIELD = findLeftField(inv.getClass());
            return (Integer) LEFT_FIELD.get(inv);
        } catch (Throwable t) {
            return inv.getLeftPos();
        }
    }

    private static void setLeft(InventoryScreen inv, int v) {
        try {
            if (LEFT_FIELD == null) LEFT_FIELD = findLeftField(inv.getClass());
            LEFT_FIELD.setInt(inv, v);
        } catch (Throwable ignored) {}
    }

    private static Field findLeftField(Class<?> c) throws NoSuchFieldException {
        Class<?> cur = c;
        while (cur != null) {
            try {
                Field f = cur.getDeclaredField("leftPos");
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
                cur = cur.getSuperclass();
            }
        }
        throw new NoSuchFieldException("leftPos");
    }

    private static void updateVisibility(State st) {
        boolean main = st.viewMode == ViewMode.MAIN;
        boolean skillsActive = st.open && main && st.activeTab == PanelTab.SKILLS;
        boolean abilitiesActive = st.open && main && st.activeTab == PanelTab.ABILITIES;

        st.bg.visible = st.open;
        st.bg.active = st.open;
        st.skillsTab.visible = st.open && main;
        st.skillsTab.active = st.open && main;
        st.skillsTab.setSelected(main && st.activeTab == PanelTab.SKILLS);
        st.abilitiesTab.visible = st.open && main;
        st.abilitiesTab.active = st.open && main;
        st.abilitiesTab.setSelected(main && st.activeTab == PanelTab.ABILITIES);
        st.playerBottomTab.visible = st.open && main;
        st.playerBottomTab.active = st.open && main;
        st.playerBottomTab.setSelected(st.viewMode == ViewMode.PLAYER);
        st.settingsBottomTab.visible = st.open && main;
        st.settingsBottomTab.active = st.open && main;
        st.settingsBottomTab.setSelected(st.viewMode == ViewMode.SETTINGS);
        st.backTab.visible = st.open && !main;
        st.backTab.active = st.open && !main;

        st.skillsList.visible = skillsActive;
        st.skillsList.active = skillsActive;
        st.skillsDetails.visible = false;
        st.skillsDetails.active = false;
        st.skillsDetails.upgradeButton().visible = false;
        st.skillsDetails.upgradeButton().active = false;
        st.skillsDetails.downgradeButton().visible = false;
        st.skillsDetails.downgradeButton().active = false;

        st.abilityList.visible = abilitiesActive;
        st.abilityList.active = abilitiesActive;
        st.abilityDetails.visible = false;
        st.abilityDetails.active = false;
        st.abilityDetails.upgradeButton().visible = false;
        st.abilityDetails.upgradeButton().active = false;
        st.abilityDetails.downgradeButton().visible = false;
        st.abilityDetails.downgradeButton().active = false;
        st.abilityDetails.selectButton().visible = false;
        st.abilityDetails.selectButton().active = false;
    }

    private static void renderPointsBadge(GuiGraphicsExtractor gg, State st, InventoryScreen inv) {
        if (st.viewMode != ViewMode.MAIN) return;
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;

        boolean abilitiesTab = st.activeTab == PanelTab.ABILITIES;
        int points = abilitiesTab
                ? mc.player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get()).points()
                : mc.player.getData(SkillsAttachments.PLAYER_SKILLS.get()).points();

        float scale = 0.85F;
        int x = st.skillsList.getX() + 13;
        int y = (abilitiesTab ? st.abilityList.getY() : st.skillsList.getY()) + 4;
        int color = abilitiesTab ? 0xC78CFF : 0x6AB2FF;
        Identifier icon = abilitiesTab ? ABILITY_ORB_TEX : SKILL_ORB_TEX;
        int iconSize = 8;
        drawScaledIcon(gg, icon, x - iconSize - 2, y - 1, iconSize);
        gg.pose().pushMatrix();
        gg.pose().translate(x, y);
        gg.pose().scale(scale, scale);
        GuiText.text(gg, mc.font, "+", 0, 0, 0xFFFFFFFF, false);
        GuiText.text(gg, mc.font, Integer.toString(points), mc.font.width("+") + 2, 0, color, false);
        gg.pose().popMatrix();
    }

    private static void drawScaledIcon(GuiGraphicsExtractor gg, Identifier icon, int x, int y, int size) {
        gg.pose().pushMatrix();
        gg.pose().translate(x, y);
        gg.pose().scale(size / 16.0F, size / 16.0F);
        GuiTexture.blit(gg, icon, 0, 0, 16, 16, ((float)(0) / (16)), ((float)(0) / (16)), ((float)((0) + (16)) / (16)), ((float)((0) + (16)) / (16)));
        gg.pose().popMatrix();
    }

    private static boolean isInsideOverlay(State st, double mouseX, double mouseY) {
        int left = st.bg.getX();
        int top = st.bg.getY();
        int right = left + PANEL_W;
        int bottom = top + PANEL_H;
        int tabLeft = left - 31;
        return mouseX >= tabLeft && mouseX <= right && mouseY >= top && mouseY <= bottom;
    }

    private static void drawScaledText(GuiGraphicsExtractor gg, net.minecraft.client.Minecraft mc, String text, int x, int y, int color, float scale) {
        drawScaledText(gg, mc, text, x, y, color, scale, false);
    }

    private static void drawScaledText(GuiGraphicsExtractor gg, net.minecraft.client.Minecraft mc, String text, int x, int y, int color, float scale, boolean bold) {
        gg.pose().pushMatrix();
        gg.pose().translate(x, y);
        gg.pose().scale(scale, scale);
        GuiText.text(gg, mc.font, text, 0, 0, color, false);
        if (bold) GuiText.text(gg, mc.font, text, 1, 0, color, false);
        gg.pose().popMatrix();
    }

    private static Component drawAttributeRow(GuiGraphicsExtractor gg, Component currentTooltip, net.minecraft.client.Minecraft mc, int mouseX, int mouseY,
                                              int x, int y, int right, String label, String value, int valueColor, String source) {
        boolean hovered = mouseX >= x && mouseX <= right && mouseY >= y && mouseY <= y + 8;
        if (hovered) gg.fill(x, y, right, y + 8, 0x40999999);
        int textY = hovered ? y - 1 : y;
        drawScaledText(gg, mc, label, x + 2, textY + 1, valueColor == 0xFF8D8D8D ? 0xFF707070 : 0xFFC2C2C2, 0.65F);
        int valueX = right - 2 - (int) (mc.font.width(value) * 0.65F);
        drawScaledText(gg, mc, value, valueX, textY + 1, valueColor, 0.65F, hovered);
        return hovered && currentTooltip == null ? Component.literal("Source: " + source) : currentTooltip;
    }

    private static void drawOutlinedLevel(GuiGraphicsExtractor gg, net.minecraft.client.Minecraft mc, String level, int centerX, int y) {
        float scale = 1.65F;
        int width = (int) (mc.font.width(level) * scale);
        int x = centerX - width / 2;
        for (int offsetX = -1; offsetX <= 1; offsetX++) {
            for (int offsetY = -1; offsetY <= 1; offsetY++) {
                if (offsetX != 0 || offsetY != 0) drawScaledText(gg, mc, level, x + offsetX, y + offsetY, 0xFF122C5A, scale, true);
            }
        }
        drawScaledText(gg, mc, level, x, y, 0xFFFFD45E, scale, true);
    }

    private static Component tooltipIfHovered(Component currentTooltip, net.minecraft.client.Minecraft mc, int mouseX, int mouseY, int x, int y, String text, float scale) {
        if (currentTooltip != null) return currentTooltip;
        int w = (int) (mc.font.width(text) * scale);
        int h = Math.max(6, (int) (mc.font.lineHeight * scale));
        if (mouseX >= x && mouseX <= x + w + 2 && mouseY >= y && mouseY <= y + h) return Component.literal(text);
        return null;
    }

    private static void renderPlayerView(GuiGraphicsExtractor gg, State st, int mouseX, int mouseY) {
        PlayerStatsRenderer.Result result = PlayerStatsRenderer.render(gg, st.bg.getX(), st.bg.getY(), PANEL_W, PANEL_H,
                st.playerStatsScroll, mouseX, mouseY);
        st.playerStatsMaxScroll = result.maxScroll();
        st.playerStatsScroll = Mth.clamp(st.playerStatsScroll, 0, result.maxScroll());
        st.playerStatsAbility = result.hoveredAbility();
        st.playerStatsSkill = result.hoveredSkill();
        if (result.hoveredKey() != null && !result.hoveredKey().equals(st.playerStatsHover)) {
            net.minecraft.client.Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_PICKUP, 0.002F, 1.90F));
        }
        st.playerStatsHover = result.hoveredKey();
    }

    private static void renderLegacyPlayerView(GuiGraphicsExtractor gg, State st, int mouseX, int mouseY) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;
        Component hoveredTooltip = null;

        int dollX = st.bg.getX() + 35;
        int dollY = st.bg.getY() + PANEL_H - 22;
        int dollSize = 36;
        gg.pose().pushMatrix();
        gg.pose().translate(0.0F, 0.0F);
        InventoryScreen.extractEntityInInventoryFollowsMouse(gg, dollX, dollY, dollSize, dollX - mouseX, dollY - 26 - mouseY, 30.0F, 0.0F, 0.0F, mc.player);
        gg.pose().popMatrix();

        var player = mc.player;
        var playerAbilities = player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        var skills = player.getData(SkillsAttachments.PLAYER_SKILLS.get());
        double baseDamage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double critPower = 1.5D + SkillBalance.critPowerDamage(skills.level(SkillId.CRIT_POWER));
        double abilityPower = CodexAttributes.baseAbilityPower(player);
        int defence = player.getArmorValue();
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double maxHealth = player.getMaxHealth();
        int luckLevel = skills.level(SkillId.LUCK);
        double leechChance = skills.level(SkillId.HEALTH_BOOST) > 0 ? SkillBalance.lifeLeach(luckLevel) * 100.0D : 0.0D;

        int textX = st.bg.getX() + 9;
        int textY = st.bg.getY() + 42;
        int textRight = st.bg.getX() + PANEL_W - 9;
        int lineH = 9;
        int displayedLevel = LevelUpApi.levelForTotalXp(LevelUpApi.getXp(player));
        drawOutlinedLevel(gg, mc, Integer.toString(displayedLevel), st.bg.getX() + PANEL_W / 2, st.bg.getY() + 16);
        int xpX = st.bg.getX() + (PANEL_W - LEVEL_BAR_WIDTH) / 2;
        int xpY = st.bg.getY() + 34;
        Identifier levelBar = Identifier.fromNamespaceAndPath("aura", "textures/gui/levelbar-small.png");
        Identifier levelBarProgress = Identifier.fromNamespaceAndPath("aura", "textures/gui/levelbar-small-progress.png");
        GuiTexture.blit(gg, levelBar, xpX, xpY, LEVEL_BAR_WIDTH, LEVEL_BAR_HEIGHT, 0.0F, 0.0F, 1.0F, 1.0F);
        float progress = Math.max(0.0F, Math.min(1.0F, LevelUpApi.getProgressToNextLevel(player)));
        int progressWidth = Math.round(LEVEL_BAR_WIDTH * progress);
        int progressSourceWidth = Math.round(LEVEL_BAR_TEXTURE_WIDTH * progress);
        if (progressWidth > 0) GuiTexture.blit(gg, levelBarProgress, xpX, xpY, progressWidth, LEVEL_BAR_HEIGHT, 0.0F, 0.0F,
                (float) progressSourceWidth / LEVEL_BAR_TEXTURE_WIDTH, 1.0F);
        hoveredTooltip = drawAttributeRow(gg, hoveredTooltip, mc, mouseX, mouseY, textX, textY + lineH * 0, textRight, "Attack Damage", fmt(baseDamage), 0xFF8D8D8D, "Player attack-damage attribute");
        hoveredTooltip = drawAttributeRow(gg, hoveredTooltip, mc, mouseX, mouseY, textX, textY + lineH * 1, textRight, "Crit Power", fmt(critPower) + "x", 0xFFD580, "Critical Power skill");
        hoveredTooltip = drawAttributeRow(gg, hoveredTooltip, mc, mouseX, mouseY, textX, textY + lineH * 2, textRight, "Ability Power", fmt(abilityPower), 0xC78CFF, "Ability Power attribute");
        hoveredTooltip = drawAttributeRow(gg, hoveredTooltip, mc, mouseX, mouseY, textX, textY + lineH * 3, textRight, "Defence", Integer.toString(defence), 0x8CD3FF, "Equipped armor");
        hoveredTooltip = drawAttributeRow(gg, hoveredTooltip, mc, mouseX, mouseY, textX, textY + lineH * 4, textRight, "Speed", fmt(speed), 0x99FFB6, "Movement Speed attribute");
        hoveredTooltip = drawAttributeRow(gg, hoveredTooltip, mc, mouseX, mouseY, textX, textY + lineH * 5, textRight, "Leeching", fmt(leechChance) + "%", 0xFF9CC8, "Luck and Health Boost skills");
        hoveredTooltip = drawAttributeRow(gg, hoveredTooltip, mc, mouseX, mouseY, textX, textY + lineH * 6, textRight, "Health", fmt(maxHealth), 0xFFB3B3, "Max Health attribute");

        int listY = st.bg.getY() + 109;
        int leftColX = st.bg.getX() + 11;
        int rightColX = st.bg.getX() + 80;
        String abilitiesHdr = Component.translatable("gui.aura.player.selected_abilities").getString();
        String skillsHdr = Component.translatable("gui.aura.player.skills").getString();
        drawScaledText(gg, mc, abilitiesHdr, leftColX, listY, 0xE0E0E0, 0.65F);
        drawScaledText(gg, mc, skillsHdr, rightColX, listY, 0xE0E0E0, 0.65F);
        hoveredTooltip = tooltipIfHovered(hoveredTooltip, mc, mouseX, mouseY, leftColX, listY, abilitiesHdr, 0.65F);
        hoveredTooltip = tooltipIfHovered(hoveredTooltip, mc, mouseX, mouseY, rightColX, listY, skillsHdr, 0.65F);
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
            drawScaledText(gg, mc, line, leftColX, y + 1, elementColor(def.element()), hovered ? 0.525F : 0.5F);
            hoveredTooltip = tooltipIfHovered(hoveredTooltip, mc, mouseX, mouseY, leftColX, y + 1, line, hovered ? 0.525F : 0.5F);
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
            drawScaledText(gg, mc, line, rightColX, y + 1, skillColor(def.id()), hovered ? 0.525F : 0.5F);
            hoveredTooltip = tooltipIfHovered(hoveredTooltip, mc, mouseX, mouseY, rightColX, y + 1, line, hovered ? 0.525F : 0.5F);
            skillRow++;
            if (skillRow > 6) break;
        }
        if (hoveredTooltip != null) gg.setTooltipForNextFrame(mc.font, hoveredTooltip, mouseX, mouseY - 6);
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

    private static String boolState(boolean value) {
        return Component.translatable(value ? "gui.aura.state.enabled" : "gui.aura.state.disabled").getString();
    }

    private static final class PanelBackground extends AbstractWidget {
        private final Supplier<String> titleSupplier;

        private PanelBackground(int x, int y, int w, int h, Supplier<String> titleSupplier) {
            super(x, y, w, h, Component.empty());
            this.titleSupplier = titleSupplier;
        }

        public void setBounds(int x, int y, int w, int h) {
            setX(x);
            setY(y);
            width = w;
            height = h;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {

            GuiTexture.blit(gg, PANEL_TEX, getX(), getY(), width, height, ((float)(0) / (width)), ((float)(0) / (height)), ((float)((0) + (width)) / (width)), ((float)((0) + (height)) / (height)));
            SkillPanelHeaderRenderer.draw(
                    gg,
                    net.minecraft.client.Minecraft.getInstance().font,
                    getX() + HEADER_OFFSET_X,
                    getY() - SkillPanelHeaderRenderer.height() + HEADER_OFFSET_Y,
                    titleSupplier.get()
            );
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {}
    }

    private static final class State {
        final InventoryScreen inv;
        SkillsToggleButton btn;
        PanelBackground bg;
        SkillListWidget skillsList;
        SkillDetailsPanel skillsDetails;
        AbilityListWidget abilityList;
        AbilityDetailsPanel abilityDetails;
        PanelTabButton skillsTab;
        PanelTabButton abilitiesTab;
        ImageButton recipeBtn;
        Integer recipeBtnOffsetX;
        Integer recipeBtnOffsetY;
        boolean open;
        Integer originalLeft;
        PanelTab activeTab = PanelTab.SKILLS;
        BottomPullTabButton playerBottomTab;
        BottomPullTabButton settingsBottomTab;
        SettingsBackTabButton backTab;
        ViewMode viewMode = ViewMode.MAIN;
        AuraSettingsView settingsView;
        int playerStatsScroll;
        int playerStatsMaxScroll;
        String playerStatsHover;
        AbilityId playerStatsAbility;
        SkillId playerStatsSkill;

        State(InventoryScreen inv) {
            this.inv = inv;
        }
    }

    private enum ViewMode {
        MAIN,
        PLAYER,
        SETTINGS
    }
}
