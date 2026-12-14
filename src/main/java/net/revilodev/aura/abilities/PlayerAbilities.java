package net.revilodev.aura.abilities;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.ValueIOSerializable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

public final class PlayerAbilities implements ValueIOSerializable {
    private static final int RECENT_COUNT = 4;
    public static final int MAX_SOULS = 100;

    private int points;
    private int souls;
    private int maxSouls = MAX_SOULS;
    private int soulsConsumed;
    private int soulConsumptionCount;
    private final EnumMap<AbilityId, Integer> ranks = new EnumMap<>(AbilityId.class);
    private final EnumMap<AbilityId, Integer> cooldowns = new EnumMap<>(AbilityId.class);
    private final EnumMap<AbilityId, Integer> switchCooldowns = new EnumMap<>(AbilityId.class);
    private final EnumMap<AbilityId, Integer> activeTicks = new EnumMap<>(AbilityId.class);
    private final EnumMap<AbilityElement, AbilityId> selectedSpecializations = new EnumMap<>(AbilityElement.class);
    private final List<AbilityId> recent = new ArrayList<>();

    public PlayerAbilities() {
        reset();
    }

    public int points() {
        return points;
    }

    public int souls() {
        return souls;
    }

    public int maxSouls() {
        return maxSouls;
    }

    public double averageSoulConsumption() {
        return soulConsumptionCount == 0 ? 0.0D : soulsConsumed / (double) soulConsumptionCount;
    }

    public void addSouls(int amount) {
        if (amount > 0) souls = Math.min(maxSouls, souls + amount);
    }

    public boolean consumeSouls(int amount) {
        if (amount <= 0) return true;
        if (souls < amount) return false;
        souls -= amount;
        soulsConsumed = Math.min(Integer.MAX_VALUE, soulsConsumed + amount);
        soulConsumptionCount = Math.min(Integer.MAX_VALUE, soulConsumptionCount + 1);
        return true;
    }

    public void setSouls(int amount) {
        souls = Math.max(0, Math.min(maxSouls, amount));
    }

    public boolean setMaxSouls(int amount) {
        int previous = maxSouls;
        maxSouls = Math.max(MAX_SOULS, amount);
        souls = Math.min(souls, maxSouls);
        return previous != maxSouls;
    }

    public int rank(AbilityId id) {
        return ranks.getOrDefault(id, 0);
    }

    public boolean unlocked(AbilityId id) {
        return rank(id) > 0;
    }

    public int cooldownTicks(AbilityId id) {
        return Math.max(0, cooldowns.getOrDefault(id, 0));
    }

    public int activeTicks(AbilityId id) {
        return Math.max(0, activeTicks.getOrDefault(id, 0));
    }

    public int switchCooldownTicks(AbilityId id) {
        return Math.max(0, switchCooldowns.getOrDefault(id, 0));
    }

    public boolean tryUpgrade(AbilityId id) {
        return tryUpgrade(id, false);
    }

    public boolean tryUpgrade(AbilityId id, boolean free) {
        if (!canUpgrade(id, free)) return false;

        // scaling cost per rank
        int cur = rank(id);
        if (!free) points -= upgradeCost(id);
        ranks.put(id, cur + 1);
        if (cur == 0 && id.isCore()) {
            selectFirstSpecialization(id.element());
        }
        return true;
    }

    public boolean tryDowngrade(AbilityId id) {
        return tryDowngrade(id, false);
    }

    public boolean tryDowngrade(AbilityId id, boolean free) {
        if (!canDowngrade(id)) return false;

        // refund current rank cost
        int cur = rank(id);
        int next = cur - 1;
        ranks.put(id, next);
        clearLockedSpecializations();
        if (!free) points += cur;
        if (next <= 0) {
            cooldowns.remove(id);
            activeTicks.remove(id);
            recent.remove(id);
        }
        return true;
    }

    public boolean canUpgrade(AbilityId id) {
        return canUpgrade(id, false);
    }

    public boolean canUpgrade(AbilityId id, boolean ignorePointCost) {
        if (id == null || !AbilityConfig.enabled(id)) return false;
        int cur = rank(id);
        if (cur >= id.maxRank() || (!ignorePointCost && points < upgradeCost(id))) return false;
        if (id.required() != null && rank(id.required()) <= 0) return false;
        return true;
    }

    public int upgradeCost(AbilityId id) {
        if (id == null) return Integer.MAX_VALUE;
        return rank(id) + 1;
    }

    public boolean canDowngrade(AbilityId id) {
        if (id == null) return false;
        int cur = rank(id);
        if (cur <= 0) return false;

        // keep dependent nodes valid
        if (cur == 1) {
            for (AbilityId other : AbilityId.values()) {
                if (other.required() == id && rank(other) > 0) return false;
            }
        }
        return true;
    }

    public void addPoints(int amount) {
        if (amount > 0) points += amount;
    }

    public void setPoints(int amount) {
        points = Math.max(0, amount);
    }

    public void setRank(AbilityId id, int rank) {
        if (id == null) return;
        int next = Math.max(0, Math.min(id.maxRank(), rank));
        ranks.put(id, next);
        clearLockedSpecializations();
        if (next <= 0) {
            cooldowns.remove(id);
            activeTicks.remove(id);
            recent.remove(id);
        }
    }

    public void setCooldown(AbilityId id, int ticks) {
        if (id == null) return;
        int next = Math.max(0, ticks);
        if (next <= 0) cooldowns.remove(id);
        else cooldowns.put(id, next);
    }

    public void setActiveTicks(AbilityId id, int ticks) {
        if (id == null) return;
        int next = Math.max(0, ticks);
        if (next <= 0) activeTicks.remove(id);
        else activeTicks.put(id, next);
    }

    public boolean resetCooldowns() {
        boolean changed = !cooldowns.isEmpty() || !switchCooldowns.isEmpty();
        cooldowns.clear();
        switchCooldowns.clear();
        return changed;
    }

    // sets the specialization switch cooldown
    public void setSwitchCooldownTicks(AbilityId id, int ticks) {
        if (id == null) return;
        int next = Math.max(0, ticks);
        if (next <= 0) switchCooldowns.remove(id);
        else switchCooldowns.put(id, next);
    }

    public AbilityId selectedSpecialization(AbilityElement element) {
        return selectedSpecializations.get(element);
    }

    public boolean selectSpecialization(AbilityId id) {
        if (id == null || !id.isSpecialization()) return false;
        selectedSpecializations.put(id.element(), id);
        return true;
    }

    private void selectFirstSpecialization(AbilityElement element) {
        if (selectedSpecializations.containsKey(element)) return;
        for (AbilityId id : AbilityId.values()) {
            if (id.element() == element && id.isSpecialization() && AbilityConfig.enabled(id)) {
                selectedSpecializations.put(element, id);
                return;
            }
        }
    }

    /** Removes a selection when its core ability mastery no longer meets the lock level. */
    public boolean clearLockedSpecializations() {
        return selectedSpecializations.entrySet().removeIf(entry -> AbilityConfig.affinityLocked(this, entry.getValue()));
    }

    public boolean tickCooldowns() {
        boolean changed = false;
        for (AbilityId id : AbilityId.values()) {
            int cur = cooldownTicks(id);
            if (cur <= 0) continue;
            int next = cur - 1;
            if (next <= 0) cooldowns.remove(id);
            else cooldowns.put(id, next);
            changed = true;
        }
        for (AbilityId id : AbilityId.values()) {
            int cur = switchCooldownTicks(id);
            if (cur <= 0) continue;
            if (cur == 1) switchCooldowns.remove(id);
            else switchCooldowns.put(id, cur - 1);
            changed = true;
        }
        return changed;
    }

    public void markUsed(AbilityId id) {
        if (id == null) return;
        if (id.isCore() && !unlocked(id)) return;

        // recent bar order
        recent.remove(id);
        recent.add(0, id);
        while (recent.size() > RECENT_COUNT) {
            recent.remove(recent.size() - 1);
        }
    }

    public void markSpecializationSwitched(AbilityId from, AbilityId to) {
        if (to == null || !to.isSpecialization()) return;
        recent.removeIf(id -> id != null && id.isSpecialization() && id.element() == to.element());
        recent.add(0, to);
        while (recent.size() > RECENT_COUNT) {
            recent.remove(recent.size() - 1);
        }
    }

    public List<AbilityId> recentAbilities() {
        return List.copyOf(recent);
    }

    public void adminReset() {
        reset();
    }

    private void reset() {
        points = 0;
        souls = 0;
        maxSouls = MAX_SOULS;
        soulsConsumed = 0;
        soulConsumptionCount = 0;
        ranks.clear();
        cooldowns.clear();
        switchCooldowns.clear();
        activeTicks.clear();
        selectedSpecializations.clear();
        recent.clear();
        for (AbilityId id : AbilityId.values()) {
            ranks.put(id, 0);
        }
    }

    @Override
    public void serialize(ValueOutput output) {
        output.putInt("points", points);
        output.putInt("souls", souls);
        output.putInt("maxSouls", maxSouls);
        output.putInt("soulsConsumed", soulsConsumed);
        output.putInt("soulConsumptionCount", soulConsumptionCount);

        // main state buckets
        ValueOutput ranksTag = output.child("ranks");
        ValueOutput cooldownTag = output.child("cooldowns");
        ValueOutput switchCooldownTag = output.child("switchCooldowns");
        ValueOutput activeTag = output.child("active");
        for (AbilityId id : AbilityId.values()) {
            ranksTag.putInt(id.name(), rank(id));
            int cooldown = cooldownTicks(id);
            if (cooldown > 0) cooldownTag.putInt(id.name(), cooldown);
            int switchCooldown = switchCooldownTicks(id);
            if (switchCooldown > 0) switchCooldownTag.putInt(id.name(), switchCooldown);
            int active = activeTicks(id);
            if (active > 0) activeTag.putInt(id.name(), active);
        }

        // ui state
        ValueOutput recentTag = output.child("recent");
        ValueOutput selectedTag = output.child("selectedSpecializations");
        for (int i = 0; i < recent.size(); i++) {
            recentTag.putString("recent" + i, recent.get(i).name());
        }
        for (var entry : selectedSpecializations.entrySet()) {
            selectedTag.putString(entry.getKey().name(), entry.getValue().name());
        }
    }

    @Override
    public void deserialize(ValueInput input) {
        reset();
        points = Math.max(0, input.getIntOr("points", 0));
        maxSouls = Math.max(MAX_SOULS, input.getIntOr("maxSouls", MAX_SOULS));
        souls = Math.max(0, Math.min(maxSouls, input.getIntOr("souls", 0)));
        soulsConsumed = Math.max(0, input.getIntOr("soulsConsumed", 0));
        soulConsumptionCount = Math.max(0, input.getIntOr("soulConsumptionCount", 0));

        // restore saved maps
        ValueInput ranksTag = input.childOrEmpty("ranks");
        ValueInput cooldownTag = input.childOrEmpty("cooldowns");
        ValueInput switchCooldownTag = input.childOrEmpty("switchCooldowns");
        ValueInput activeTag = input.childOrEmpty("active");
        ValueInput recentTag = input.childOrEmpty("recent");
        ValueInput selectedTag = input.childOrEmpty("selectedSpecializations");
        for (AbilityId id : AbilityId.values()) {
            ranks.put(id, Math.max(0, Math.min(id.maxRank(), ranksTag.getIntOr(id.name(), 0))));
            int cooldown = cooldownTag.getIntOr(id.name(), 0);
            if (cooldown > 0) cooldowns.put(id, cooldown);
            int switchCooldown = switchCooldownTag.getIntOr(id.name(), 0);
            if (switchCooldown > 0) switchCooldowns.put(id, switchCooldown);
            int active = activeTag.getIntOr(id.name(), 0);
            if (active > 0) activeTicks.put(id, active);
        }
        for (int i = 0; i < RECENT_COUNT; i++) {
            AbilityId id = parseAbility(recentTag.getStringOr("recent" + i, ""));
            boolean valid = id != null && (
                    (id.isSpecialization() && rank(id.core()) > 0)
                            || (id.isCore() && unlocked(id))
            );
            if (valid && !recent.contains(id)) {
                recent.add(id);
            }
        }
        for (AbilityElement element : AbilityElement.values()) {
            AbilityId id = parseAbility(selectedTag.getStringOr(element.name(), ""));
            if (id != null && id.element() == element && rank(id.core()) > 0) {
                selectedSpecializations.put(element, id);
            }
        }
        clearLockedSpecializations();
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("points", points);
        tag.putInt("souls", souls);
        tag.putInt("maxSouls", maxSouls);
        tag.putInt("soulsConsumed", soulsConsumed);
        tag.putInt("soulConsumptionCount", soulConsumptionCount);
        CompoundTag ranksTag = new CompoundTag();
        CompoundTag cooldownTag = new CompoundTag();
        CompoundTag switchCooldownTag = new CompoundTag();
        CompoundTag activeTag = new CompoundTag();
        for (AbilityId id : AbilityId.values()) {
            ranksTag.putInt(id.name(), rank(id));
            if (cooldownTicks(id) > 0) cooldownTag.putInt(id.name(), cooldownTicks(id));
            if (switchCooldownTicks(id) > 0) switchCooldownTag.putInt(id.name(), switchCooldownTicks(id));
            if (activeTicks(id) > 0) activeTag.putInt(id.name(), activeTicks(id));
        }
        tag.put("ranks", ranksTag);
        tag.put("cooldowns", cooldownTag);
        tag.put("switchCooldowns", switchCooldownTag);
        tag.put("active", activeTag);
        CompoundTag recentTag = new CompoundTag();
        CompoundTag selectedTag = new CompoundTag();
        for (int i = 0; i < recent.size(); i++) recentTag.putString("recent" + i, recent.get(i).name());
        for (var entry : selectedSpecializations.entrySet()) selectedTag.putString(entry.getKey().name(), entry.getValue().name());
        tag.put("recent", recentTag);
        tag.put("selectedSpecializations", selectedTag);
        return tag;
    }

    public void deserializeNBT(CompoundTag nbt) {
        reset();
        if (nbt == null) return;
        points = Math.max(0, nbt.getIntOr("points", 0));
        maxSouls = Math.max(MAX_SOULS, nbt.getIntOr("maxSouls", MAX_SOULS));
        souls = Math.max(0, Math.min(maxSouls, nbt.getIntOr("souls", 0)));
        soulsConsumed = Math.max(0, nbt.getIntOr("soulsConsumed", 0));
        soulConsumptionCount = Math.max(0, nbt.getIntOr("soulConsumptionCount", 0));
        CompoundTag ranksTag = nbt.getCompoundOrEmpty("ranks");
        CompoundTag cooldownTag = nbt.getCompoundOrEmpty("cooldowns");
        CompoundTag switchCooldownTag = nbt.getCompoundOrEmpty("switchCooldowns");
        CompoundTag activeTag = nbt.getCompoundOrEmpty("active");
        CompoundTag recentTag = nbt.getCompoundOrEmpty("recent");
        CompoundTag selectedTag = nbt.getCompoundOrEmpty("selectedSpecializations");
        for (AbilityId id : AbilityId.values()) {
            ranks.put(id, Math.max(0, Math.min(id.maxRank(), ranksTag.getIntOr(id.name(), 0))));
            int cooldown = cooldownTag.getIntOr(id.name(), 0);
            if (cooldown > 0) cooldowns.put(id, cooldown);
            int switchCooldown = switchCooldownTag.getIntOr(id.name(), 0);
            if (switchCooldown > 0) switchCooldowns.put(id, switchCooldown);
            int active = activeTag.getIntOr(id.name(), 0);
            if (active > 0) activeTicks.put(id, active);
        }
        for (int i = 0; i < RECENT_COUNT; i++) {
            AbilityId id = parseAbility(recentTag.getStringOr("recent" + i, ""));
            boolean valid = id != null && ((id.isSpecialization() && rank(id.core()) > 0) || (id.isCore() && unlocked(id)));
            if (valid && !recent.contains(id)) recent.add(id);
        }
        for (AbilityElement element : AbilityElement.values()) {
            AbilityId id = parseAbility(selectedTag.getStringOr(element.name(), ""));
            if (id != null && id.element() == element && rank(id.core()) > 0) selectedSpecializations.put(element, id);
        }
        clearLockedSpecializations();
    }

    private static AbilityId parseAbility(String name) {
        if (name == null || name.isEmpty()) return null;
        if ("MAGIC".equals(name)) return AbilityId.BLOOD;
        if ("MAGIC_HEAL".equals(name)) return AbilityId.BLOOD_HEAL;
        if ("MAGIC_CLEANSE".equals(name)) return AbilityId.BLOOD_CLEANSE;
        try {
            return AbilityId.valueOf(name);
        } catch (Exception ignored) {
            // invalid saved id
            return null;
        }
    }
}
