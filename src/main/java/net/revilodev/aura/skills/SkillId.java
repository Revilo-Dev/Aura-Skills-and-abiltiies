package net.revilodev.aura.skills;

import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.revilodev.aura.CodexMod;

public enum SkillId {
    STRENGTH(SkillCategory.STRENGTH, true, null, "strength", 10),
    POWER(SkillCategory.STRENGTH, false, STRENGTH, "strength-power", 5),
    CRIT_POWER(SkillCategory.STRENGTH, false, STRENGTH, "strength-crit", 5),
    HASTE(SkillCategory.STRENGTH, false, STRENGTH, "strength-haste", 2),

    RESISTANCE(SkillCategory.RESISTANCE, true, null, "resistance", 10),
    FIRE_RESISTANCE(SkillCategory.RESISTANCE, false, RESISTANCE, "resistance-fire", 5),
    PROJECTILE_RESISTANCE(SkillCategory.RESISTANCE, false, RESISTANCE, "resistance-projectile", 5),
    KNOCKBACK_RESISTANCE(SkillCategory.RESISTANCE, false, RESISTANCE, "resistance-knockback", 5),

    AGILITY(SkillCategory.AGILITY, true, null, "agility", 10),
    LEAPING(SkillCategory.AGILITY, false, AGILITY, "agility-jump", 5),

    VITALITY(SkillCategory.VITALITY, true, null, "vitaility", 10),
    REGENERATION(SkillCategory.VITALITY, false, VITALITY, "vitaility-regen", 5),
    HEALTH_BOOST(SkillCategory.VITALITY, false, VITALITY, "vitaility-health_boost", 5),
    CLEANSE(SkillCategory.VITALITY, false, VITALITY, "vitaility-cleanse", 5),

    LUCK(SkillCategory.LUCK, true, null, "luck", 10),
    LOOTING(SkillCategory.LUCK, false, LUCK, "luck-looting", 2),
    FORTUNE(SkillCategory.LUCK, false, LUCK, "luck-fortune", 2),

    BLAST_RESISTANCE(SkillCategory.RESISTANCE, false, RESISTANCE, "resistance-blast", "resistance-blast", 5),
    ATTACK_SPEED(SkillCategory.AGILITY, false, AGILITY, "agility-attack-speed", "strength-haste", 5),
    SWIMMING_SPEED(SkillCategory.AGILITY, false, AGILITY, "agility-swimming-speed", "agility-water", 5),
    LUCK_OF_THE_SEA(SkillCategory.LUCK, false, LUCK, "luck-luck-of-the-sea", "luck-sea", 5),
    XP_FORTUNE(SkillCategory.LUCK, false, LUCK, "luck-xp-fortune", "luck-xp", 3);

    private final SkillCategory category;
    private final boolean primary;
    private final SkillId parent;
    private final String translationPath;
    private final Identifier icon;
    private final int defaultMaxLevel;

    SkillId(SkillCategory category, boolean primary, SkillId parent, String iconPath, int maxLevel) {
        this(category, primary, parent, iconPath, iconPath, maxLevel);
    }

    SkillId(SkillCategory category, boolean primary, SkillId parent, String translationPath, String iconPath, int maxLevel) {
        this.category = category;
        this.primary = primary;
        this.parent = parent;
        this.translationPath = translationPath;
        this.icon = Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/skills/" + iconPath + ".png");
        this.defaultMaxLevel = maxLevel;
    }

    public SkillCategory category() { return category; }
    public boolean primary() { return primary; }
    public boolean secondary() { return !primary; }
    public SkillId parent() { return parent; }
    public String title() { return Component.translatable("skill.aura." + translationPath + ".name").getString(); }
    public String attributePath() { return name().toLowerCase(java.util.Locale.ROOT); }
    public Identifier icon() { return icon; }
    public String description() { return Component.translatable("skill.aura." + translationPath + ".description").getString(); }
    public int maxLevel() { return SkillConfig.maxLevel(this); }
    public int defaultMaxLevel() { return defaultMaxLevel; }

    public static SkillId byOrdinal(int ord) {
        // resolves saved skill ids
        SkillId[] v = values();
        if (ord < 0 || ord >= v.length) return null;
        return v[ord];
    }
}
