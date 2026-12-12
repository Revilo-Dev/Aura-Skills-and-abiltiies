package net.revilodev.aura.effect;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.brewing.PotionBrewEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.revilodev.aura.CodexMod;

// codex potions
public final class CodexPotions {
    public static final DeferredRegister<Potion> REGISTER = DeferredRegister.create(Registries.POTION, CodexMod.MOD_ID);
    public static final Holder<Potion> ABILITY_POWER = REGISTER.register("ability_power",
            () -> new Potion("ability_power", new MobEffectInstance(CodexMobEffects.ABILITY_POWER_BOOST, 200, 0)));
    public static final Holder<Potion> STRONG_ABILITY_POWER = REGISTER.register("strong_ability_power",
            () -> new Potion("ability_power", new MobEffectInstance(CodexMobEffects.ABILITY_POWER_BOOST, 160, 1)));
    public static final Holder<Potion> SUPREME_ABILITY_POWER = REGISTER.register("supreme_ability_power",
            () -> new Potion("ability_power", new MobEffectInstance(CodexMobEffects.ABILITY_POWER_BOOST, 100, 2)));
    public static final Holder<Potion> COOLDOWN_RESET = REGISTER.register("cooldown_reset",
            () -> new Potion("cooldown_reset", new MobEffectInstance(CodexMobEffects.COOLDOWN_RESET, 1, 0)));

    private CodexPotions() {}

    public static void register(IEventBus modBus) {
        REGISTER.register(modBus);
        NeoForge.EVENT_BUS.addListener(CodexPotions::onPotionBrew);
    }

    private static void onPotionBrew(PotionBrewEvent.Pre event) {
        if (event.getLength() < 4) return;
        ItemStack ingredient = event.getItem(3);
        Holder<Potion> result = null;
        boolean changed = false;
        for (int index = 0; index < 3; index++) {
            ItemStack input = event.getItem(index);
            PotionContents contents = input.get(DataComponents.POTION_CONTENTS);
            if (contents == null) continue;
            if (contents.is(Potions.AWKWARD) && ingredient.is(Items.GOLDEN_APPLE)) {
                result = ABILITY_POWER;
            } else if (contents.is(ABILITY_POWER) && ingredient.is(Items.GLOWSTONE_DUST)) {
                result = STRONG_ABILITY_POWER;
            } else if (contents.is(STRONG_ABILITY_POWER) && ingredient.is(Items.GLOWSTONE_DUST)) {
                result = SUPREME_ABILITY_POWER;
            } else if (contents.is(Potions.AWKWARD) && ingredient.is(Items.CHORUS_FRUIT)) {
                result = COOLDOWN_RESET;
            }
            if (result != null) {
                ItemStack output = input.copy();
                output.set(DataComponents.POTION_CONTENTS, contents.withPotion(result));
                event.setItem(index, output);
                changed = true;
                result = null;
            }
        }
        if (changed) event.setCanceled(true);
    }
}
