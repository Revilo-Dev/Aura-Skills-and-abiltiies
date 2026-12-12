package net.revilodev.aura.soul;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.revilodev.aura.CodexMod;
import net.revilodev.aura.abilities.AbilityConfig;
import net.revilodev.aura.abilities.AbilitiesAttachments;
import net.revilodev.aura.abilities.PlayerAbilities;

public final class SoulEnchantmentEvents {
    public static final ResourceKey<Enchantment> SOUL_BOOST_ENCHANTMENT = key("soul_boost");
    public static final ResourceKey<Enchantment> SOUL_STEAL_ENCHANTMENT = key("soul_steal");
    private static boolean registered;

    private SoulEnchantmentEvents() {}

    public static void register() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener(SoulEnchantmentEvents::onSoulGain);
    }

    private static void onSoulGain(SoulGainCalculationEvent event) {
        if (!AbilityConfig.soulbarEnabled()) return;

        int level = soulStealLevel(event.getPlayer());
        if (level > 0) event.multiplySouls(1.0D + level * 0.20D);
    }

    public static boolean updateMaxSouls(net.minecraft.server.level.ServerPlayer player) {
        if (player == null) return false;
        int armorLevel = AbilityConfig.soulbarEnabled()
                ? armorLevel(player, player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(SOUL_BOOST_ENCHANTMENT))
                : 0;
        PlayerAbilities abilities = player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        return abilities.setMaxSouls(PlayerAbilities.MAX_SOULS + armorLevel * 10);
    }

    private static int armorLevel(net.minecraft.server.level.ServerPlayer player, Holder<Enchantment> enchantment) {
        if (enchantment == null) return 0;
        int level = 0;
        for (ItemStack stack : net.revilodev.aura.util.AuraCompat.armorSlots(player)) {
            level = Math.max(level, EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack));
        }
        return level;
    }

    private static int heldLevel(SoulGainCalculationEvent event, Holder<Enchantment> enchantment) {
        if (enchantment == null) return 0;
        return Math.max(
                EnchantmentHelper.getItemEnchantmentLevel(enchantment, event.getPlayer().getMainHandItem()),
                EnchantmentHelper.getItemEnchantmentLevel(enchantment, event.getPlayer().getOffhandItem()));
    }

    private static int soulStealLevel(net.minecraft.server.level.ServerPlayer player) {
        return Math.max(
                itemEnchantmentLevel(player.getMainHandItem()),
                itemEnchantmentLevel(player.getOffhandItem()));
    }

    private static int itemEnchantmentLevel(ItemStack stack) {
        for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
            if (entry.getKey().unwrapKey().map(key -> key.equals(SOUL_STEAL_ENCHANTMENT)).orElse(false)) {
                return entry.getIntValue();
            }
        }
        return 0;
    }

    private static ResourceKey<Enchantment> key(String name) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, name));
    }
}
