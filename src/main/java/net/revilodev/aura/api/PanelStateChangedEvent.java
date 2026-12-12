package net.revilodev.aura.api;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.Event;

/** Client panel state signal for optional UI integrations. */
public final class PanelStateChangedEvent extends Event {
    private final Identifier panelId;
    private final boolean open;

    public PanelStateChangedEvent(Identifier panelId, boolean open) {
        this.panelId = panelId;
        this.open = open;
    }

    public Identifier panelId() {
        return panelId;
    }

    public boolean open() {
        return open;
    }
}
