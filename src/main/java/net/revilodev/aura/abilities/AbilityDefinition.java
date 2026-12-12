package net.revilodev.aura.abilities;

import net.minecraft.resources.Identifier;

public record AbilityDefinition(
        AbilityId id,
        String title,
        String description,
        Identifier iconTexture,
        AbilityElement element,
        AbilitySpecialization specialization,
        AbilityNodeType type,
        AbilityId required,
        int defaultMaxRank,
        int baseCooldownTicks
) {
    public static AbilityDefinition fromId(AbilityId id) {
        // builds ability definitions
        return new AbilityDefinition(id, id.title(), id.description(), id.iconTexture(), id.element(), id.specialization(), id.type(), id.required(), id.defaultMaxRank(), id.baseCooldownTicks());
    }

    public int maxRank() {
        return id.maxRank();
    }
}
