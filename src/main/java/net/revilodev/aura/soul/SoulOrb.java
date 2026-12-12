package net.revilodev.aura.soul;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.revilodev.aura.abilities.AbilitiesAttachments;
import net.revilodev.aura.abilities.PlayerAbilities;
import net.revilodev.aura.abilities.logic.AbilitySyncEvents;
import net.revilodev.aura.entity.ModEntities;

public final class SoulOrb extends ExperienceOrb {
    private int soulValue;
    public SoulOrb(EntityType<? extends ExperienceOrb> type, Level level) {
        super(type, level);
    }

    public SoulOrb(Level level, Vec3 pos, Vec3 direction, int value) {
        this(ModEntities.SOUL_ORB.get(), level);
        setPos(pos);
        this.soulValue = Math.max(1, value);
        if (!level.isClientSide()) {
            setDeltaMovement((level.getRandom().nextDouble() - 0.5D) * 0.2D, level.getRandom().nextDouble() * 0.2D, (level.getRandom().nextDouble() - 0.5D) * 0.2D);
        }
    }

    @Override
    public int getValue() {
        return soulValue;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity entity) {
        return new ClientboundAddEntityPacket(this, entity);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
    }

    @Override
    public void playerTouch(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.takeXpDelay != 0) return;
        PlayerAbilities abilities = serverPlayer.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        SoulEnchantmentEvents.updateMaxSouls(serverPlayer);
        int old = abilities.souls();
        abilities.addSouls(getValue());
        serverPlayer.takeXpDelay = 2;
        serverPlayer.take(this, 1);
        discard();
        if (abilities.souls() != old) AbilitySyncEvents.markDirty(serverPlayer);
    }
}
