package net.revilodev.aura.soul;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;

public final class SoulGainCalculationEvent extends Event {
    private final ServerPlayer player;
    private final LivingEntity source;
    private final int baseSouls;
    private int souls;

    public SoulGainCalculationEvent(ServerPlayer player, LivingEntity source, int baseSouls) {
        this.player = player;
        this.source = source;
        this.baseSouls = Math.max(0, baseSouls);
        this.souls = this.baseSouls;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    public LivingEntity getSource() {
        return source;
    }

    public int getBaseSouls() {
        return baseSouls;
    }

    public int getSouls() {
        return souls;
    }

    public void setSouls(int souls) {
        this.souls = Math.max(0, souls);
    }

    public void addSouls(int amount) {
        setSouls(souls + amount);
    }

    public void multiplySouls(double multiplier) {
        if (Double.isFinite(multiplier)) setSouls((int) Math.round(souls * Math.max(0.0D, multiplier)));
    }
}
