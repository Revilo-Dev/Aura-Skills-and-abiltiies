package net.revilodev.aura.skills;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.Locale;

public enum SkillCategory {
    STRENGTH("strength", Identifier.parse("minecraft:iron_sword")),
    RESISTANCE("resistance", Identifier.parse("minecraft:shield")),
    AGILITY("agility", Identifier.parse("minecraft:rabbit_foot")),
    VITALITY("vitality", Identifier.parse("minecraft:golden_apple")),
    LUCK("luck", Identifier.parse("minecraft:emerald"));


    public final String id;
    public final Identifier icon;

    SkillCategory(String id, Identifier icon) {
        this.id = id;
        this.icon = icon;
    }

    public String id() {
        return id;
    }

    public String title() {
        return Component.translatable("skill_category.aura." + id).getString();
    }

    public Identifier iconId() {
        return icon;
    }

    public Item icon() {
        return BuiltInRegistries.ITEM.getOptional(icon).orElse(Items.BOOK);
    }

    public static SkillCategory byId(String id) {
        // resolves configured category ids
        if (id == null) return STRENGTH;
        String s = id.toLowerCase(Locale.ROOT);
        for (SkillCategory c : values()) if (c.id.equals(s)) return c;
        return STRENGTH;
    }
}
