package net.revilodev.aura.abilities.logic;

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
import net.revilodev.aura.abilities.event.AbilityPowerCalculationEvent;

// ability power enchantment events
public final class AbilityPowerEnchantmentEvents {
    public static final ResourceKey<Enchantment> ABILITY_POWER_ENCHANTMENT =
            ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "ability_power"));
    private static boolean REGISTERED = false;

    private AbilityPowerEnchantmentEvents() {}

    public static void register() {
        if (REGISTERED) return;
        REGISTERED = true;
        NeoForge.EVENT_BUS.addListener(AbilityPowerEnchantmentEvents::onAbilityPower);
    }

    private static void onAbilityPower(AbilityPowerCalculationEvent event) {
        Holder<Enchantment> holder = event.getPlayer().level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(ABILITY_POWER_ENCHANTMENT);
        if (holder == null) return;

        int level = 0;
        for (ItemStack stack : net.revilodev.aura.util.AuraCompat.armorSlots(event.getPlayer())) {
            level = Math.max(level, EnchantmentHelper.getItemEnchantmentLevel(holder, stack));
        }
        level = Math.max(level, EnchantmentHelper.getItemEnchantmentLevel(holder, event.getPlayer().getMainHandItem()));
        level = Math.max(level, EnchantmentHelper.getItemEnchantmentLevel(holder, event.getPlayer().getOffhandItem()));
        if (level <= 0) return;

        double scale = AbilityConfig.abilityPowerEnchantScale(level);
        event.multiplyAbilityPower(1.0D + scale);
    }
}
