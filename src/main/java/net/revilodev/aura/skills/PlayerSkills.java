package net.revilodev.aura.skills;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.ValueIOSerializable;

import java.util.EnumMap;
import java.util.List;

public final class PlayerSkills implements ValueIOSerializable {
    private static final int START_POINTS = 0;

    private int points = START_POINTS;
    private final EnumMap<SkillId, Integer> levels = new EnumMap<>(SkillId.class);
    private boolean modifiersDirty = true;
    private boolean startingBookGiven = false;

    public PlayerSkills() {
        initDefaults();
    }

    public int points() {
        return points;
    }

    public int level(SkillId id) {
        return levels.getOrDefault(id, 0);
    }

    public boolean tryUpgrade(SkillId id) {
        return tryUpgrade(id, false);
    }

    public boolean tryUpgrade(SkillId id, boolean free) {
        SkillDefinition def = SkillRegistry.def(id);
        if (def == null) return false;

        // parent gate
        if (!canUnlock(id)) return false;

        int cur = level(id);
        if (cur >= def.maxLevel()) return false;

        int p = points;
        if (!free && p <= 0) return false;

        if (!free) points = p - 1;
        levels.put(id, cur + 1);
        modifiersDirty = true;
        return true;
    }

    public boolean tryDowngrade(SkillId id) {
        return tryDowngrade(id, false);
    }

    public boolean tryDowngrade(SkillId id, boolean free) {
        // keep child investments valid
        if (!canDowngrade(id)) return false;
        int cur = level(id);

        levels.put(id, cur - 1);
        if (!free) points = Math.max(0, points + 1);
        modifiersDirty = true;
        return true;
    }

    public void adminAddPoints(int amt) {
        if (amt <= 0) return;
        points = Math.max(0, points + amt);
    }

    public void adminSetPoints(int amt) {
        points = Math.max(0, amt);
    }

    public void adminResetPoints() {
        points = START_POINTS;
    }

    public int adminAddLevel(SkillId id, int amt) {
        if (amt <= 0) return level(id);

        SkillDefinition def = SkillRegistry.def(id);
        int max = def != null ? def.maxLevel() : Integer.MAX_VALUE;

        int cur = level(id);
        int next = cur + amt;
        if (next < 0) next = 0;
        if (next > max) next = max;

        if (next != cur) {
            levels.put(id, next);
            modifiersDirty = true;
        }
        return next;
    }

    public void adminResetAll() {
        initDefaults();
    }

    public boolean canUnlock(SkillId id) {
        if (id == null) return false;
        if (id.primary()) return true;
        SkillId parent = id.parent();
        return parent != null && level(parent) > 0;
    }

    public boolean canDowngrade(SkillId id) {
        if (id == null) return false;

        int cur = level(id);
        if (cur <= 0) return false;

        return !id.primary() || !hasInvestedChildren(id) || cur > 1;
    }

    public boolean consumeModifiersDirty() {
        boolean dirty = modifiersDirty;
        modifiersDirty = false;
        return dirty;
    }

    public boolean startingBookGiven() {
        return startingBookGiven;
    }

    public void markStartingBookGiven() {
        startingBookGiven = true;
    }

    @Override
    public void serialize(ValueOutput output) {
        output.putInt("gp", points);
        output.putBoolean("startingBookGiven", startingBookGiven);

        // packed levels
        ValueOutput levelsOutput = output.child("l");
        for (SkillId id : SkillId.values()) levelsOutput.putInt(id.name(), level(id));
    }

    @Override
    public void deserialize(ValueInput input) {
        initDefaults();

        // current format
        if (input.getInt("gp").isPresent()) {
            points = Math.max(0, input.getIntOr("gp", 0));

        // legacy fallback
        } else if (input.child("p").isPresent()) {
            ValueInput p = input.childOrEmpty("p");
            int total = 0;
            for (SkillCategory c : SkillCategory.values()) {
                total += Math.max(0, p.getIntOr(c.name(), 0));
            }
            points = Math.max(0, total);
        }

        if (input.child("l").isPresent()) {
            ValueInput l = input.childOrEmpty("l");
            for (SkillId id : SkillId.values()) {
                levels.put(id, Math.max(0, Math.min(id.maxLevel(), l.getIntOr(id.name(), 0))));
            }
        }

        startingBookGiven = input.getBooleanOr("startingBookGiven", false);

        modifiersDirty = true;
    }

    public CompoundTag serializeNBT() {
        CompoundTag root = new CompoundTag();
        root.putInt("gp", points);
        root.putBoolean("startingBookGiven", startingBookGiven);
        CompoundTag levelsTag = new CompoundTag();
        for (SkillId id : SkillId.values()) levelsTag.putInt(id.name(), level(id));
        root.put("l", levelsTag);
        return root;
    }

    public void deserializeNBT(CompoundTag nbt) {
        initDefaults();
        if (nbt == null) return;
        if (nbt.contains("gp")) {
            points = Math.max(0, nbt.getIntOr("gp", 0));
        } else if (nbt.contains("p")) {
            CompoundTag p = nbt.getCompoundOrEmpty("p");
            int total = 0;
            for (SkillCategory c : SkillCategory.values()) total += Math.max(0, p.getIntOr(c.name(), 0));
            points = Math.max(0, total);
        }
        if (nbt.contains("l")) {
            CompoundTag levelsTag = nbt.getCompoundOrEmpty("l");
            for (SkillId id : SkillId.values()) levels.put(id, Math.max(0, Math.min(id.maxLevel(), levelsTag.getIntOr(id.name(), 0))));
        }
        startingBookGiven = nbt.getBooleanOr("startingBookGiven", false);
        modifiersDirty = true;
    }

    private void initDefaults() {
        // reset per player state
        points = START_POINTS;
        for (SkillId id : SkillId.values()) levels.put(id, 0);
        modifiersDirty = true;
    }

    private boolean hasInvestedChildren(SkillId parent) {
        List<SkillDefinition> secondaries = SkillRegistry.secondarySkillsFor(parent);
        for (SkillDefinition def : secondaries) {
            if (level(def.id()) > 0) return true;
        }
        return false;
    }
}
