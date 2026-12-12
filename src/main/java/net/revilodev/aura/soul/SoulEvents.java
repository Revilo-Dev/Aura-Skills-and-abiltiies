package net.revilodev.aura.soul;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ints.ConstantValue;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.revilodev.aura.abilities.AbilityConfig;
import net.revilodev.aura.abilities.logic.AbilitySyncEvents;
import net.revilodev.aura.item.ModItems;

import java.util.Map;

public final class SoulEvents {
    private static final Map<Identifier, Float> SOUL_BOTTLE_TABLES = Map.of(
            Identifier.withDefaultNamespace("chests/ancient_city"), 0.20F,
            Identifier.withDefaultNamespace("chests/pillager_outpost"), 0.60F,
            Identifier.withDefaultNamespace("chests/shipwreck_treasure"), 0.15F
    );

    private SoulEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SoulEvents::onMobDeath);
        NeoForge.EVENT_BUS.addListener(SoulEvents::onLootTableLoad);
        NeoForge.EVENT_BUS.addListener(SoulEvents::onServerAboutToStart);
        NeoForge.EVENT_BUS.addListener(SoulEvents::onPlayerTick);
        SoulEnchantmentEvents.register();
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 5 != 0) return;
        if (SoulEnchantmentEvents.updateMaxSouls(player)) AbilitySyncEvents.markDirty(player);
    }

    private static void onMobDeath(LivingDeathEvent event) {
        if (!AbilityConfig.soulbarEnabled() || !(event.getEntity() instanceof Mob mob)
                || !(event.getEntity().level() instanceof ServerLevel level)
                || !(mob.getKillCredit() instanceof ServerPlayer player) || player.isSpectator()) return;

        int amount = 1 + level.getRandom().nextInt(3);
        SoulGainCalculationEvent calculation = new SoulGainCalculationEvent(player, mob, amount);
        NeoForge.EVENT_BUS.post(calculation);
        amount = Math.max(1, calculation.getSouls());
        mob.skipDropExperience();
        spawnSoulOrbs(level, mob.position().add(0.0D, 0.4D, 0.0D), amount);
    }

    private static void onLootTableLoad(LootTableLoadEvent event) {
        if (!AbilityConfig.soulbarEnabled()) return;
        Float chance = SOUL_BOTTLE_TABLES.get(event.getName());
        if (chance == null) return;

        addSoulBottlePool(event.getTable(), chance);
    }

    private static void onServerAboutToStart(ServerAboutToStartEvent event) {
        if (!AbilityConfig.soulbarEnabled()) return;

        MinecraftServer server = event.getServer();
        for (Map.Entry<Identifier, Float> entry : SOUL_BOTTLE_TABLES.entrySet()) {
            ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, entry.getKey());
            LootTable table = server.reloadableRegistries().getLootTable(key);
            if (table != LootTable.EMPTY) addSoulBottlePool(table, entry.getValue());
        }
    }

    private static void addSoulBottlePool(LootTable table, float chance) {
        table.addPool(LootPool.lootPool()
                .name("aura_soul_bottle")
                .setRolls(Holder.direct(new ConstantValue(1)))
                .add(LootItem.lootTableItem(ModItems.SOUL_BOTTLE.get())
                        .when(LootItemRandomChanceCondition.randomChance(chance)))
                .build());
    }

    public static void spawnSoulOrbs(ServerLevel level, Vec3 pos, int amount) {
        int value = Math.max(0, amount);
        if (value > 0) level.addFreshEntity(new SoulOrb(level, pos, Vec3.ZERO, value));
    }
}
