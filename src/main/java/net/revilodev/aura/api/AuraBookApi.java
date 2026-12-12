package net.revilodev.aura.api;

import net.revilodev.aura.ClientRuntimeBridge;

public final class AuraBookApi {
    private AuraBookApi() {}

    public static void open() {
        ClientRuntimeBridge.openSkillsBook();
    }
}
