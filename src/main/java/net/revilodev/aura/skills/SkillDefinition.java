package net.revilodev.aura.skills;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

import java.util.Optional;

public record SkillDefinition(
        SkillId id,
        SkillCategory category,
        boolean primary,
        SkillId parent,
        String title,
        Identifier icon,
        String description,
        int defaultMaxLevel
) {
    public boolean secondary() {
        return !primary;
    }

    public int maxLevel() {
        // reads the configured level cap
        return id.maxLevel();
    }

    public Optional<Item> iconItem() {
        return BuiltInRegistries.ITEM.getOptional(icon);
    }
}
