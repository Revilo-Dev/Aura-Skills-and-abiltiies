package net.revilodev.aura.client.abilities;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.revilodev.aura.abilities.AbilitiesAttachments;
import net.revilodev.aura.abilities.AbilitiesNetwork;
import net.revilodev.aura.abilities.AbilityElement;
import net.revilodev.aura.abilities.AbilityId;
import net.revilodev.aura.abilities.AbilityRegistry;
import net.revilodev.aura.abilities.PlayerAbilities;
import net.revilodev.aura.abilities.AbilityConfig;
import net.revilodev.aura.abilities.logic.AbilityScaling;
import net.revilodev.aura.attributes.CodexAttributes;
import net.revilodev.aura.client.AuraClientConfig;
import net.revilodev.aura.CodexMod;

import java.util.List;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@OnlyIn(Dist.CLIENT)
// ability keybinds
public final class AbilityKeybinds {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "keybinds"));
    private static final Map<AbilityId, KeyMapping> KEYS = new EnumMap<>(AbilityId.class);
    private static final Set<KeyMapping> UNIQUE_KEYS = new HashSet<>();
    private static boolean altWasDown = false;
    private static boolean jumpWasDown = false;
    private static int altSelectionIndex = 0;
    private static boolean altSelectionChanged = false;

    private AbilityKeybinds() {}

    public static void register(IEventBus modBus) {
        if (KEYS.isEmpty()) createMappings();
        modBus.addListener(AbilityKeybinds::onRegisterKeyMappings);
        NeoForge.EVENT_BUS.addListener(AbilityKeybinds::onClientTick);
        NeoForge.EVENT_BUS.addListener(AbilityKeybinds::onMouseScroll);
    }

    public static String keyName(AbilityId id) {
        KeyMapping key = KEYS.get(id);
        return key != null ? key.getTranslatedKeyMessage().getString() : "Unbound";
    }

    public static KeyMapping mapping(AbilityId id) {
        return KEYS.get(id);
    }

    public static void rebind(AbilityId id, InputConstants.Key key) {
        KeyMapping mapping = KEYS.get(id);
        if (mapping == null || key == null) return;
        mapping.setKey(key);
        KeyMapping.resetMapping();
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            mc.options.save();
        }
    }

    public static List<AbilityId> conflictingAbilities(AbilityId id) {
        KeyMapping base = KEYS.get(id);
        if (base == null) return List.of();
        InputConstants.Key key = base.getKey();
        if (key == null || key.equals(InputConstants.UNKNOWN)) return List.of();

        List<AbilityId> out = new ArrayList<>();
        for (var entry : KEYS.entrySet()) {
            if (entry.getKey() == id) continue;
            if (entry.getKey().element() == id.element()) continue;
            KeyMapping other = entry.getValue();
            if (other != null && key.equals(other.getKey())) out.add(entry.getKey());
        }
        return List.copyOf(out);
    }

    public static List<KeyMapping> conflictingNonAbilityMappings(AbilityId id) {
        Minecraft mc = Minecraft.getInstance();
        KeyMapping base = KEYS.get(id);
        if (mc == null || base == null) return List.of();
        InputConstants.Key key = base.getKey();
        if (key == null || key.equals(InputConstants.UNKNOWN)) return List.of();

        List<KeyMapping> out = new ArrayList<>();
        for (KeyMapping mapping : mc.options.keyMappings) {
            if (mapping == null || mapping == base || KEYS.containsValue(mapping)) continue;
            if (key.equals(mapping.getKey())) out.add(mapping);
        }
        return List.copyOf(out);
    }

    public static AbilityId altSelection() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        PlayerAbilities data = mc.player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        List<AbilityId> grid = altGrid(data);
        if (grid.isEmpty()) return null;
        return grid.get(Mth.clamp(altSelectionIndex, 0, grid.size() - 1));
    }

    public static List<AbilityId> altDisplayAbilities() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return List.of();
        PlayerAbilities data = mc.player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        return selectedAltAbilities(data);
    }

    private static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        for (KeyMapping key : UNIQUE_KEYS) event.register(key);
    }

    private static void onClientTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            jumpWasDown = false;
            return;
        }
        if (AuraClientConfig.disableSkillsAndAbilities()) return;

        PlayerAbilities data = mc.player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        data.tickCooldowns();
        boolean jumpDown = mc.options.keyJump.isDown();
        if (!mc.player.onGround() && data.activeTicks(AbilityId.WIND_LEAP) > 0 && jumpDown && !jumpWasDown) {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new AbilitiesNetwork.LeapBurstPayload());
        }
        jumpWasDown = jumpDown;
        List<AbilityId> grid = altGrid(data);
        if (!grid.isEmpty()) {
            altSelectionIndex = Mth.clamp(altSelectionIndex, 0, grid.size() - 1);
        } else {
            altSelectionIndex = 0;
        }

        boolean altDown = Minecraft.getInstance().hasAltDown();
        if (altDown && !altWasDown) {
            altSelectionChanged = false;
        } else if (!altDown && altWasDown) {
            if (altSelectionChanged) {
                useAbility(altSelection());
            }
            altSelectionChanged = false;
        }
        altWasDown = altDown;

        Set<KeyMapping> handled = new HashSet<>();
        for (var entry : KEYS.entrySet()) {
            AbilityId abilityId = entry.getKey();
            if (abilityId.isCore() || !abilityId.isSpecialization()) continue;
            KeyMapping mapping = entry.getValue();
            if (!handled.add(mapping)) continue;
            while (mapping.consumeClick()) {
                AbilityId selected = data.selectedSpecialization(abilityId.element());
                AbilityId resolved = (selected != null)
                        ? selected
                        : firstUnlockedSpecialization(data, abilityId.element());
                if (resolved != null) {
                    useAbility(resolved);
                }
            }
        }
    }

    private static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!Minecraft.getInstance().hasAltDown() || mc.player == null) return;
        PlayerAbilities data = mc.player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        List<AbilityId> grid = altGrid(data);
        if (grid.isEmpty()) return;
        double delta = event.getScrollDeltaY();
        if (delta == 0.0D) return;
        altSelectionIndex = Math.floorMod(altSelectionIndex - (delta > 0.0D ? 1 : -1), grid.size());
        altSelectionChanged = true;
        event.setCanceled(true);
    }

    private static List<AbilityId> altGrid(PlayerAbilities data) {
        return selectedAltAbilities(data);
    }

    private static List<AbilityId> selectedAltAbilities(PlayerAbilities data) {
        if (data == null) return List.of();
        List<AbilityId> selected = new ArrayList<>();
        for (AbilityElement element : AbilityElement.values()) {
            AbilityId id = data.selectedSpecialization(element);
            if (id != null && id.isSpecialization() && AuraClientConfig.abilityEnabled(id) && data.rank(id.core()) > 0) {
                selected.add(id);
            }
        }
        return List.copyOf(selected);
    }

    private static AbilityId firstUnlockedSpecialization(PlayerAbilities data, AbilityElement element) {
        if (data == null || element == null) return null;
        for (var def : AbilityRegistry.all()) {
            AbilityId id = def.id();
            if (id.element() == element && id.isSpecialization()) {
                return id;
            }
        }
        return null;
    }

    private static void createMappings() {
        addElementShared(AbilityId.FIRE_BURST, "fire", InputConstants.KEY_Z);
        addElementShared(AbilityId.FIRE_NOVA, "fire", InputConstants.KEY_Z);
        addElementShared(AbilityId.FIRE_IMPLODE, "fire", InputConstants.KEY_Z);
        addElementShared(AbilityId.FIRE_STORM, "fire", InputConstants.KEY_Z);

        addElementShared(AbilityId.ICE_BURST, "ice", InputConstants.KEY_X);
        addElementShared(AbilityId.ICE_NOVA, "ice", InputConstants.KEY_X);
        addElementShared(AbilityId.ICE_PIERCE, "ice", InputConstants.KEY_X);
        addElementShared(AbilityId.ICE_IMPLODE, "ice", InputConstants.KEY_X);
        addElementShared(AbilityId.ICE_STORM, "ice", InputConstants.KEY_X);

        addElementShared(AbilityId.LIGHTNING_STRIKE, "lightning", InputConstants.KEY_C);
        addElementShared(AbilityId.LIGHTNING_ZAP, "lightning", InputConstants.KEY_C);
        addElementShared(AbilityId.LIGHTNING_NOVA, "lightning", InputConstants.KEY_C);
        addElementShared(AbilityId.LIGHTNING_IMPLODE, "lightning", InputConstants.KEY_C);
        addElementShared(AbilityId.LIGHTNING_STORM, "lightning", InputConstants.KEY_C);

        addElementShared(AbilityId.POISON_BURST, "poison", InputConstants.KEY_V);
        addElementShared(AbilityId.POISON_NOVA, "poison", InputConstants.KEY_V);
        addElementShared(AbilityId.POISON_IMPLODE, "poison", InputConstants.KEY_V);

        addElementShared(AbilityId.FORCE_AEGIS, "force", InputConstants.KEY_B);
        addElementShared(AbilityId.FORCE_BURST, "force", InputConstants.KEY_B);
        addElementShared(AbilityId.FORCE_SHOCKWAVE, "force", InputConstants.KEY_B);
        addElementShared(AbilityId.FORCE_RAMPAGE, "force", InputConstants.KEY_B);

        addElementShared(AbilityId.BLOOD_HEAL, "blood", InputConstants.KEY_N);
        addElementShared(AbilityId.BLOOD_CLEANSE, "blood", InputConstants.KEY_N);
        addElementShared(AbilityId.BLOOD_BURST, "blood", InputConstants.KEY_N);
        addElementShared(AbilityId.BLOOD_DRAIN, "blood", InputConstants.KEY_N);

        addElementShared(AbilityId.WIND_DASH, "wind", InputConstants.KEY_M);
        addElementShared(AbilityId.WIND_LEAP, "wind", InputConstants.KEY_M);
        addElementShared(AbilityId.WIND_LUNGE, "wind", InputConstants.KEY_M);
    }

    private static void add(AbilityId id, String keyName, int defaultKey) {
        KeyMapping mapping = new KeyMapping("key.aura.ability." + keyName, defaultKey, CATEGORY);
        KEYS.put(id, mapping);
        UNIQUE_KEYS.add(mapping);
    }

    private static void addElementShared(AbilityId id, String keyName, int defaultKey) {
        KeyMapping existing = null;
        for (Map.Entry<AbilityId, KeyMapping> entry : KEYS.entrySet()) {
            if (entry.getKey().element() == id.element()) {
                existing = entry.getValue();
                break;
            }
        }
        if (existing == null) {
            existing = new KeyMapping("key.aura.ability." + keyName, defaultKey, CATEGORY);
            UNIQUE_KEYS.add(existing);
        }
        KEYS.put(id, existing);
    }

    private static void useAbility(AbilityId id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || id == null) return;
        if (!AuraClientConfig.abilityEnabled(id)) return;
        PlayerAbilities data = mc.player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        if (!id.isSpecialization() || data.rank(id.core()) <= 0) return;
        AbilityUseFail fail = localFailure(mc, data, id);
        if (fail != null) {
            AbilityHudOverlay.notifyFailedUse(id, fail);
            return;
        }
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new AbilitiesNetwork.AbilityUsePayload(id.ordinal()));
    }

    private static AbilityUseFail localFailure(Minecraft mc, PlayerAbilities data, AbilityId id) {
        if (mc.player != null && !mc.player.isCreative() && data.cooldownTicks(id) > 0) {
            return AbilityUseFail.COOLDOWN;
        }
        if (mc.player != null && !mc.player.isCreative() && AbilityConfig.soulbarEnabled()) {
            int rank = Math.max(1, data.rank(id.core()));
            int cost = AbilityScaling.soulCost(id, rank, CodexAttributes.abilityPower(mc.player, id));
            if (data.souls() < cost) return AbilityUseFail.SOULS;
        }
        return mc.player == null ? AbilityUseFail.NO_TARGET : null;
    }

    private static boolean hasTarget(Minecraft mc, double range) {
        if (mc.player == null) return false;
        Vec3 eye = mc.player.getEyePosition();
        Vec3 end = eye.add(mc.player.getLookAngle().scale(range));
        AABB box = mc.player.getBoundingBox().expandTowards(mc.player.getLookAngle().scale(range)).inflate(1.2D);
        return !mc.player.level().getEntitiesOfClass(LivingEntity.class, box, entity -> entity != mc.player && entity.isAlive())
                .stream()
                .filter(entity -> entity.position().distanceToSqr(end) < range * range + 4.0D)
                .toList()
                .isEmpty();
    }

    private static boolean hasNearby(Minecraft mc, double radius) {
        if (mc.player == null) return false;
        return !mc.player.level().getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(radius), entity -> entity != mc.player && entity.isAlive()).isEmpty();
    }

    private static boolean hasNearbyInFront(Minecraft mc, double radius) {
        if (mc.player == null) return false;
        Vec3 facing = mc.player.getLookAngle().normalize();
        return !mc.player.level().getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(radius), entity -> {
            if (entity == mc.player || !entity.isAlive()) return false;
            Vec3 toTarget = entity.position().subtract(mc.player.position()).normalize();
            return facing.dot(toTarget) > 0.15D;
        }).isEmpty();
    }

    public enum AbilityUseFail {
        COOLDOWN,
        NO_TARGET,
        SOULS
    }
}
