# Aura Developer Notes

## Opening the Aura book from another mod

Aura exposes a small client-side API for replacement buttons:

```java
import net.revilodev.aura.api.AuraBookApi;

// Call from client-only button code.
AuraBookApi.open();
```

The call opens the standalone Aura book screen on the client and intentionally
does nothing on a dedicated server. A replacement button can be used with Aura's existing **Disable
inventory aura book** client setting so only the other mod's button remains.

## Gameplay integration notes

- Ability requests are sent to the server and validated there; do not deduct
  XP or souls in a client button or HUD.
- `PlayerAbilities` stores ranks, cooldowns, active ability state, selected
  specializations, recent abilities, and Soulbar souls. Its soul capacity is
  100 by default.
- With Soulbar enabled, abilities consume a power-scaled soul cost instead of
  ability XP. Aegis consumes one soul every second while active and can be
  dismissed with its normal ability key.
- With Soulbar enabled, player-killed mobs suppress their normal XP drop and
  spawn purple Soul orbs instead. Hostile mobs always drop at least 1-3 souls;
  every mob death credited to a player drops at least one soul.
- Soul Bottles are available only in Soulbar mode. They are added without
  replacing vanilla loot tables to the vanilla chest tables that contain
  Bottles o' Enchanting: ancient city, pillager outpost, and shipwreck treasure.
  Throwing one creates purple Soul orbs.
- The double-jump input is a client key-edge packet; the server still checks
  that a Wind Leap charge is available and that the player is airborne.
- Aegis applies Slowness I while active. Its orbit uses one short-lived
  particle per charge to avoid duplicate particle trails.
- The Soulbar HUD uses `abilitybar-souls.png` as its 82x30 frame and draws the
  fill from `abilitybar-souls-bar.png` at texture origin `(2, 23)`.

## Soul and ability-power enchantment integration

- `Soul Boost` is a weapon enchantment from levels 1-5. Each level adds 10
  souls to a player-killed mob's soul reward.
- `Soul Steel` is a sword enchantment from levels 1-5. Each level increases
  the soul reward by 20%.
- Both enchantments only affect soul rewards while `enableSoulbar` is enabled.
  Their data files are `data/aura/enchantment/soul_boost.json` and
  `data/aura/enchantment/soul_steel.json`.
- Other mods can add soul modifiers without replacing Aura's calculation:

```java
NeoForge.EVENT_BUS.addListener((SoulGainCalculationEvent event) -> {
    event.addSouls(5);
    event.multiplySouls(1.10D);
});
```

  The event exposes `getPlayer()`, `getSource()`, `getBaseSouls()`,
  `getSouls()`, `setSouls(int)`, `addSouls(int)`, and
  `multiplySouls(double)`. Built-in enchantment keys are exposed as
  `SoulEnchantmentEvents.SOUL_BOOST_ENCHANTMENT` and
  `SoulEnchantmentEvents.SOUL_STEEL_ENCHANTMENT`.
- Ability power uses the same extension pattern through
  `AbilityPowerCalculationEvent`. Other mods can listen to it and call
  `addAbilityPower(double)`, `multiplyAbilityPower(double)`, or
  `setAbilityPower(double)`. The built-in key is exposed as
  `AbilityPowerEnchantmentEvents.ABILITY_POWER_ENCHANTMENT`.

```java
NeoForge.EVENT_BUS.addListener((AbilityPowerCalculationEvent event) ->
        event.multiplyAbilityPower(1.25D));
```

## Soul commands

Operator-only commands are available for testing and administration:

- `/souls` or `/souls get` shows the executor's current souls.
- `/souls add <amount> [targets]` adds souls, capped at 100.
- `/souls set <amount> [targets]` sets souls from 0 to 100.
- `/souls reset [targets]` sets souls to 0.

When a target argument is omitted, the command uses the executor (`@s`).

## Configuration files

Aura registers these configuration files:

| File | Side | Owner | Contents |
| --- | --- | --- | --- |
| `config/aura-server.toml` | Server/world | `SkillConfig` | Skill points, starting book, per-skill max levels, and skill scaling values. |
| `config/aura-abilities-server.toml` | Server/world | `AbilityConfig` | Ability points, `enableAbilities`, `enableAbilityXpConsumption`, `enableSoulbar`, `showSoulbar`, ultimate abilities, cooldown/scaling values, HUD defaults, slot count, switch cooldowns, affinity locks, per-ability enable flags, max ranks, cooldowns, damage, radius, duration, and affinity levels. |
| `config/aura-effects-server.toml` | Server/world | `FireAuraEffectConfig` | Fire-aura ring density, particle speed, band boundaries, accent chance, and light/mid/dark ember style values. |
| `config/aura-client.json` | Client | `AuraClientConfig` | HUD visibility/position, inventory-book visibility, panel blocking, ability/skill editing restrictions, and disabled skill/ability entries. |

The ability and skill files contain dynamic keys named after every
`AbilityId` or `SkillId`. The in-book settings screen writes a subset of the
server values and all client values immediately. `enableSoulbar` is exposed as
the first option under **Settings > Features** and defaults to `false`.
`showSoulbar` is the next feature option and only controls the HUD; soul mode
gameplay remains active when it is disabled.

The local NeoForge development runtime requires
`runs/client/mods/levelup-26.3-neo-6.0.jar`. Gradle fails fast when that exact
26.3 LevelUP jar is missing or replaced by another version.
