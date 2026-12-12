package net.revilodev.aura.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.revilodev.aura.client.screen.StandaloneSkillsBookScreen;
import net.revilodev.aura.client.toast.LevelUpToast;
import net.revilodev.aura.client.particle.FireAuraEmberParticle;
import net.revilodev.aura.particle.FireAuraEffectSettings;

@OnlyIn(Dist.CLIENT)
// client runtime bridge impl
public final class ClientRuntimeBridgeImpl {
    private ClientRuntimeBridgeImpl() {}

    public static Player getClientPlayer() {
        Minecraft mc = Minecraft.getInstance();
        return mc == null ? null : mc.player;
    }

    public static void openSkillsBook() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return;
        }

        mc.gui.setScreen(new StandaloneSkillsBookScreen());
    }

    public static void afterSkillsSync() {
    }

    public static void showLevelUpToast(int oldLevel, int newLevel, int skillPointsGained, int abilityPointsGained) {
        if (newLevel <= oldLevel) {
            return;
        }
        LevelUpToast.show(oldLevel, newLevel, skillPointsGained, abilityPointsGained);
    }

    public static void applyFireAuraEffectSettings(FireAuraEffectSettings settings) {
        FireAuraEmberParticle.applySettings(settings);
    }
}
