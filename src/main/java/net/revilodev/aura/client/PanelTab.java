package net.revilodev.aura.client;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.revilodev.aura.CodexMod;

// panel tab
public enum PanelTab {
    SKILLS("gui.aura.tab.skills", Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/skills.png")),
    ABILITIES("gui.aura.tab.abilities", Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/abilities.png"));

    private final String titleKey;
    private final Identifier iconTexture;

    PanelTab(String titleKey, Identifier iconTexture) {
        this.titleKey = titleKey;
        this.iconTexture = iconTexture;
    }

    public String title() {
        return Component.translatable(titleKey).getString();
    }

    public Identifier iconTexture() {
        return iconTexture;
    }
}
