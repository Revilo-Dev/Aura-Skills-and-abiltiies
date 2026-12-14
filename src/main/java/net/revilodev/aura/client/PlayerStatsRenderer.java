package net.revilodev.aura.client;

import com.revilo.levelup.api.LevelUpApi;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.revilodev.aura.abilities.AbilitiesAttachments;
import net.revilodev.aura.abilities.AbilityElement;
import net.revilodev.aura.abilities.AbilityConfig;
import net.revilodev.aura.abilities.AbilityId;
import net.revilodev.aura.abilities.PlayerAbilities;
import net.revilodev.aura.abilities.logic.AbilityScaling;
import net.revilodev.aura.attributes.CodexAttributes;
import net.revilodev.aura.client.abilities.AbilityKeybinds;
import net.revilodev.aura.skills.PlayerSkills;
import net.revilodev.aura.skills.SkillBalance;
import net.revilodev.aura.skills.SkillCategory;
import net.revilodev.aura.skills.SkillId;
import net.revilodev.aura.skills.SkillsAttachments;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@SuppressWarnings("resource")
public final class PlayerStatsRenderer {
    private static final ResourceKey<Enchantment> ABILITY_POWER_ENCHANT = enchantmentKey("ability_power");
    private static final Identifier LEVEL_BAR_TEX = Identifier.fromNamespaceAndPath("aura", "textures/gui/levelbar-small.png");
    private static final Identifier LEVEL_BAR_PROGRESS_TEX = Identifier.fromNamespaceAndPath("aura", "textures/gui/levelbar-small-progress.png");
    private static final int LEVEL_BAR_WIDTH = 95;
    private static final int LEVEL_BAR_TEXTURE_WIDTH = 95;
    private static final int LEVEL_BAR_HEIGHT = 5;
    private static final long LEVEL_BAR_ANIMATION_MS = 350L;
    private static final long LEVEL_BAR_CHANGE_DELAY_MS = 300L;
    private static float levelBarMainValue = -1.0F;
    private static float levelBarMainStart;
    private static float levelBarMainTarget;
    private static long levelBarMainAnimationStart;
    private static float levelBarChangeValue = -1.0F;
    private static float levelBarChangeStart;
    private static float levelBarChangeTarget;
    private static long levelBarChangeAnimationStart;
    private static long levelBarChangeDelayUntil;
    private static java.util.UUID levelBarAnimationPlayer;
    private static final int CONTENT_TOP = 38;
    private static final int CONTENT_BOTTOM = 6;
    private static final int SCROLL_AREA_OFFSET_Y = -4;
    private static final int ROW_HEIGHT = 10;
    private static final int CATEGORY_HEIGHT = 13;

    private PlayerStatsRenderer() {
    }

    public static Result render(GuiGraphicsExtractor graphics, int panelX, int panelY, int panelWidth, int panelHeight,
                                int scroll, int mouseX, int mouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return new Result(0, null, null, null);

        Player player = minecraft.player;
        int level = LevelUpApi.levelForTotalXp(LevelUpApi.getXp(player));
        drawOutlinedLevel(graphics, minecraft, Integer.toString(level), panelX + panelWidth / 2, panelY + 10);
        int xpX = panelX + (panelWidth - LEVEL_BAR_WIDTH) / 2;
        int xpY = panelY + 28;
        long xpCurrent = LevelUpApi.getXpIntoCurrentLevel(player);
        long xpMaximum = Math.max(1L, LevelUpApi.getXpNeededForNextLevel(player));
        GuiTexture.blit(graphics, LEVEL_BAR_TEX, xpX, xpY, LEVEL_BAR_WIDTH, LEVEL_BAR_HEIGHT, 0.0F, 0.0F, 1.0F, 1.0F);
        float progress = Math.max(0.0F, Math.min(1.0F, LevelUpApi.getProgressToNextLevel(player)));
        BarProgress barProgress = updateLevelBarProgress(player, progress);
        int changeWidth = Math.round(LEVEL_BAR_WIDTH * barProgress.change());
        int changeSourceWidth = Math.round(LEVEL_BAR_TEXTURE_WIDTH * barProgress.change());
        if (changeWidth > 0) GuiTexture.blit(graphics, LEVEL_BAR_PROGRESS_TEX, xpX, xpY, changeWidth, LEVEL_BAR_HEIGHT, 0.0F, 0.0F,
                (float) changeSourceWidth / LEVEL_BAR_TEXTURE_WIDTH, 1.0F);
        int progressWidth = Math.round(LEVEL_BAR_WIDTH * barProgress.main());
        int progressSourceWidth = Math.round(LEVEL_BAR_TEXTURE_WIDTH * barProgress.main());
        if (progressWidth > 0) GuiTexture.blit(graphics, LEVEL_BAR_PROGRESS_TEX, xpX, xpY, progressWidth, LEVEL_BAR_HEIGHT, 0.0F, 0.0F,
                (float) progressSourceWidth / LEVEL_BAR_TEXTURE_WIDTH, 1.0F);
        boolean xpBarHovered = mouseX >= xpX && mouseX <= xpX + LEVEL_BAR_WIDTH && mouseY >= xpY && mouseY <= xpY + LEVEL_BAR_HEIGHT;

        List<Line> lines = lines(player);
        int contentX = panelX + 8;
        int contentY = panelY + CONTENT_TOP + SCROLL_AREA_OFFSET_Y;
        int contentRight = panelX + panelWidth - 8;
        int contentBottom = panelY + panelHeight - CONTENT_BOTTOM + SCROLL_AREA_OFFSET_Y;
        int maxScroll = Math.max(0, contentHeight(lines) - (contentBottom - contentY));
        int clampedScroll = Mth.clamp(scroll, 0, maxScroll);
        String hoveredKey = null;
        AbilityId hoveredAbility = null;
        SkillId hoveredSkill = null;

        graphics.enableScissor(contentX, contentY, contentRight, contentBottom);
        int y = contentY - clampedScroll;
        for (Line line : lines) {
            if (line.category()) {
                int titleHeight = line.subcategory() ? ROW_HEIGHT : CATEGORY_HEIGHT;
                if (y + titleHeight > contentY && y < contentBottom) {
                    if (line.subcategory()) drawSubcategory(graphics, minecraft, contentX, contentRight, y, line.label());
                    else drawCategory(graphics, minecraft, contentX, contentRight, y, line.label());
                }
                y += titleHeight;
                continue;
            }
            if (y + ROW_HEIGHT > contentY && y < contentBottom) {
                boolean hovered = mouseX >= contentX && mouseX <= contentRight && mouseY >= y && mouseY < y + ROW_HEIGHT;
                if (hovered) {
                    hoveredKey = line.key();
                    hoveredAbility = line.ability();
                    hoveredSkill = line.skill();
                }
                drawRow(graphics, minecraft, contentX, contentRight, y, line, hovered);
            }
            y += ROW_HEIGHT;
        }
        graphics.disableScissor();
        drawScrollbar(graphics, contentRight, contentY, contentBottom, clampedScroll, maxScroll, contentHeight(lines));
        if (xpBarHovered) graphics.setTooltipForNextFrame(minecraft.font, Component.literal(xpCurrent + " / " + xpMaximum + " XP"), mouseX, mouseY);
        return new Result(maxScroll, hoveredKey, hoveredAbility, hoveredSkill);
    }

    private static BarProgress updateLevelBarProgress(Player player, float progress) {
        long now = System.currentTimeMillis();
        if (!player.getUUID().equals(levelBarAnimationPlayer) || levelBarMainValue < 0.0F) {
            levelBarAnimationPlayer = player.getUUID();
            levelBarMainValue = progress;
            levelBarMainStart = progress;
            levelBarMainTarget = progress;
            levelBarMainAnimationStart = now;
            levelBarChangeValue = progress;
            levelBarChangeStart = progress;
            levelBarChangeTarget = progress;
            levelBarChangeAnimationStart = now;
            levelBarChangeDelayUntil = now;
            return new BarProgress(progress, progress);
        }
        if (Math.abs(progress - levelBarMainTarget) > 0.001F) {
            levelBarMainValue = interpolate(levelBarMainStart, levelBarMainTarget,
                    now - levelBarMainAnimationStart, LEVEL_BAR_ANIMATION_MS);
            levelBarChangeValue = interpolate(levelBarChangeStart, levelBarChangeTarget,
                    Math.max(0L, now - levelBarChangeAnimationStart), LEVEL_BAR_ANIMATION_MS);
            levelBarMainStart = levelBarMainValue;
            levelBarMainTarget = progress;
            levelBarMainAnimationStart = now;
            levelBarChangeStart = levelBarChangeValue;
            levelBarChangeTarget = progress;
            levelBarChangeAnimationStart = now + LEVEL_BAR_CHANGE_DELAY_MS;
            levelBarChangeDelayUntil = levelBarChangeAnimationStart;
        }
        levelBarMainValue = interpolate(levelBarMainStart, levelBarMainTarget,
                now - levelBarMainAnimationStart, LEVEL_BAR_ANIMATION_MS);
        if (now >= levelBarChangeDelayUntil) {
            levelBarChangeValue = interpolate(levelBarChangeStart, levelBarChangeTarget,
                    now - levelBarChangeAnimationStart, LEVEL_BAR_ANIMATION_MS);
        }
        return new BarProgress(levelBarMainValue, levelBarChangeValue);
    }

    private static float interpolate(float start, float target, long elapsed, long duration) {
        float progress = Math.min(1.0F, Math.max(0.0F, elapsed / (float) duration));
        float smooth = progress * progress * (3.0F - 2.0F * progress);
        return start + (target - start) * smooth;
    }

    public static boolean contains(int panelX, int panelY, int panelWidth, int panelHeight, double mouseX, double mouseY) {
        return mouseX >= panelX + 8 && mouseX <= panelX + panelWidth - 8
                && mouseY >= panelY + CONTENT_TOP + SCROLL_AREA_OFFSET_Y
                && mouseY <= panelY + panelHeight - CONTENT_BOTTOM + SCROLL_AREA_OFFSET_Y;
    }

    private static List<Line> lines(Player player) {
        PlayerSkills skills = player.getData(SkillsAttachments.PLAYER_SKILLS.get());
        PlayerAbilities abilities = player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
        List<Line> lines = new ArrayList<>();

        lines.add(Line.category("Progression"));
        lines.add(Line.stat("skills_spent", "Skill Points Spent", Integer.toString(skillPointsSpent(skills)), 0xFF6AB2FF, "Allocated skill levels"));
        lines.add(Line.stat("abilities_spent", "Ability Points Spent", Integer.toString(abilityPointsSpent(abilities)), 0xFFC78CFF, "Total ability upgrade cost paid"));
        lines.add(Line.stat("ability_power", "Ability Power", fmt(effectiveAbilityPower(player)), 0xFFC78CFF, "Armor, held-item, and enchantment ability power"));
        lines.add(Line.stat("attack_damage", "Attack Damage", fmt(attackDamage(player)), 0xFF8D8D8D, "Held weapon and damage enchantments"));
        lines.add(Line.stat("defence", "Defence", fmt(player.getAttributeValue(Attributes.ARMOR)), 0xFF8D8D8D, "Equipped armor"));
        lines.add(Line.stat("armor_toughness", "Armor Toughness", fmt(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS)), 0xFF8D8D8D, "Equipped armor toughness"));
        lines.add(Line.stat("protection", "Protection", Integer.toString(protectionEnchantmentLevel(player)), 0xFF8D8D8D, "Armor protection enchantments"));
        lines.add(Line.stat("health", "Max Health", fmt(player.getMaxHealth()), 0xFFFFB3B3, "Maximum health attribute"));
        lines.add(Line.stat("speed", "Movement Speed", fmt(player.getAttributeValue(Attributes.MOVEMENT_SPEED)), modified(skills, SkillId.AGILITY) ? 0xFF99FFB6 : 0xFF8D8D8D, "Movement speed attribute"));
        if (AbilityConfig.soulbarEnabled()) {
            lines.add(Line.category("Soul Mode"));
            lines.add(Line.stat("soul_capacity", "Soul Capacity", Integer.toString(abilities.maxSouls()), 0xFFD48CFF, "Maximum souls that can be stored"));
            lines.add(Line.stat("soul_collection", "Soul Collection", Integer.toString(abilities.souls()), 0xFFD48CFF, "Souls currently stored"));
            lines.add(Line.stat("average_soul_consumption", "Average Soul Consumption", fmt(abilities.averageSoulConsumption()), 0xFFD48CFF, "Average souls spent per successful consumption"));
        }

        lines.add(Line.category("Selected Abilities"));
        for (AbilityElement element : AbilityElement.values()) {
            AbilityId selected = abilities.selectedSpecialization(element);
            if (selected != null) lines.add(Line.ability(selected, abilities.rank(selected.core()) > 0));
        }

        lines.add(Line.category("Skills"));
        for (SkillCategory category : SkillCategory.values()) {
            lines.add(Line.subcategory(category.title()));
            for (SkillId id : SkillId.values()) {
                if (id.category() == category) lines.add(Line.skill(id, skills));
            }
        }

        lines.add(Line.category("Ability Affinities"));
        for (AbilityElement element : AbilityElement.values()) {
            AbilityId core = AbilityId.valueOf(element.name());
            int rank = abilities.rank(core);
            int color = rank > 0 ? elementColor(element) : 0xFF8D8D8D;
            String name = elementName(element);
            double resistance = AbilityScaling.masteryResistance(core, rank);
            lines.add(Line.stat("affinity_resistance_" + element.name(), name + " Immunity", resistance >= 1.0D ? "Immune" : percent(resistance), color, "Affinity mastery resistance"));
            lines.add(Line.stat("affinity_damage_" + element.name(), name + " Average Damage", fmt(averageAbilityDamage(abilities, core, effectiveAbilityPower(player))), color, "Average damage of unlocked " + name.toLowerCase(Locale.ROOT) + " abilities"));
        }
        return lines;
    }

    private static int skillPointsSpent(PlayerSkills skills) {
        int total = 0;
        for (SkillId id : SkillId.values()) total += skills.level(id);
        return total;
    }

    private static int abilityPointsSpent(PlayerAbilities abilities) {
        int total = 0;
        for (AbilityId id : AbilityId.values()) {
            int rank = abilities.rank(id);
            total += rank * (rank + 1) / 2;
        }
        return total;
    }

    private static double averageAbilityDamage(PlayerAbilities abilities, AbilityId core, double abilityPower) {
        double total = 0.0D;
        int count = 0;
        int coreRank = abilities.rank(core);
        if (coreRank <= 0) return 0.0D;
        for (AbilityId id : AbilityId.values()) {
            if (id.element() == core.element() && id.isSpecialization()) {
                total += AbilityScaling.damage(id, Math.max(1, coreRank), abilityPower);
                count++;
            }
        }
        return count == 0 ? 0.0D : total / count;
    }

    private static boolean modified(PlayerSkills skills, SkillId id) {
        return skills.level(id) > 0;
    }

    public static double attackDamage(Player player) {
        double damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        int sharpness = enchantmentLevel(player.getMainHandItem(), "minecraft:sharpness");
        return damage + (sharpness > 0 ? 0.5D + sharpness * 0.5D : 0.0D);
    }

    public static int protectionEnchantmentLevel(Player player) {
        int total = 0;
        for (ItemStack stack : net.revilodev.aura.util.AuraCompat.armorSlots(player)) {
            total += enchantmentLevel(stack, "minecraft:protection");
            total += enchantmentLevel(stack, "minecraft:fire_protection");
            total += enchantmentLevel(stack, "minecraft:blast_protection");
            total += enchantmentLevel(stack, "minecraft:projectile_protection");
            total += enchantmentLevel(stack, "minecraft:feather_falling");
        }
        return total;
    }

    private static double effectiveAbilityPower(Player player) {
        int level = allEquipmentEnchantmentLevel(player, ABILITY_POWER_ENCHANT);
        return CodexAttributes.baseAbilityPower(player) * (1.0D + AbilityConfig.abilityPowerEnchantScale(level));
    }

    private static ResourceKey<Enchantment> enchantmentKey(String name) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("aura", name));
    }

    private static int allEquipmentEnchantmentLevel(Player player, ResourceKey<Enchantment> enchantment) {
        int level = toolEnchantmentLevel(player, enchantment);
        Holder<Enchantment> holder = enchantmentHolder(player, enchantment);
        if (holder == null) return level;
        for (var stack : net.revilodev.aura.util.AuraCompat.armorSlots(player)) level = Math.max(level, EnchantmentHelper.getItemEnchantmentLevel(holder, stack));
        return level;
    }

    private static int toolEnchantmentLevel(Player player, ResourceKey<Enchantment> enchantment) {
        Holder<Enchantment> holder = enchantmentHolder(player, enchantment);
        if (holder == null) return 0;
        return Math.max(
                EnchantmentHelper.getItemEnchantmentLevel(holder, player.getMainHandItem()),
                EnchantmentHelper.getItemEnchantmentLevel(holder, player.getOffhandItem())
        );
    }

    private static int enchantmentLevel(ItemStack stack, String id) {
        for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
            if (entry.getKey().unwrapKey().map(key -> key.identifier().toString().equals(id)).orElse(false)) {
                return entry.getIntValue();
            }
        }
        return 0;
    }

    private static Holder<Enchantment> enchantmentHolder(Player player, ResourceKey<Enchantment> enchantment) {
        return player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment);
    }

    private static int contentHeight(List<Line> lines) {
        int height = 0;
        for (Line line : lines) height += line.category() ? (line.subcategory() ? ROW_HEIGHT : CATEGORY_HEIGHT) : ROW_HEIGHT;
        return height;
    }

    private static void drawCategory(GuiGraphicsExtractor graphics, Minecraft minecraft, int x, int right, int y, String title) {
        drawScaled(graphics, minecraft, title, x + 2, y + 2, 0xA0000000, 0.65F);
        drawScaled(graphics, minecraft, title, x + 1, y + 1, 0xFFFFD879, 0.65F);
        int lineX = x + 5 + Math.round(minecraft.font.width(title) * 0.65F);
        graphics.fillGradient(lineX, y + 5, right - 2, y + 6, 0xC0D39B45, 0x00D39B45);
    }

    private static void drawSubcategory(GuiGraphicsExtractor graphics, Minecraft minecraft, int x, int right, int y, String title) {
        drawScaled(graphics, minecraft, title, x + 2, y + 1, 0xFF9B7327, 0.60F);
        int lineX = x + 5 + Math.round(minecraft.font.width(title) * 0.60F);
        graphics.fillGradient(lineX, y + 4, right - 2, y + 5, 0xA075531B, 0x0075531B);
    }

    private static void drawRow(GuiGraphicsExtractor graphics, Minecraft minecraft, int x, int right, int y, Line line, boolean hovered) {
        if (hovered) graphics.fill(x, y, right, y + ROW_HEIGHT - 1, 0x406D9CD0);
        int textY = hovered ? y : y + 1;
        int labelColor = line.color() == 0xFF8D8D8D ? 0xFF707070 : 0xFFC2C2C2;
        int labelX = x + 2;
        if (line.icon() != null) {
            drawIcon(graphics, line.icon(), labelX, y + 1);
            labelX += 10;
        }
        drawScaled(graphics, minecraft, line.label(), labelX, textY, labelColor, 0.65F);
        int valueX = right - 2 - Math.round(minecraft.font.width(line.value()) * 0.65F);
        drawScaled(graphics, minecraft, line.value(), valueX, textY, line.color(), 0.65F);
    }

    private static void drawScrollbar(GuiGraphicsExtractor graphics, int right, int top, int bottom, int scroll, int maxScroll, int contentHeight) {
        if (maxScroll <= 0) return;
        int viewportHeight = bottom - top;
        int thumbHeight = Math.max(12, viewportHeight * viewportHeight / contentHeight);
        int thumbY = top + Math.round((viewportHeight - thumbHeight) * (scroll / (float) maxScroll));
        graphics.fill(right - 2, top, right - 1, bottom, 0x55303030);
        graphics.fill(right - 2, thumbY, right, thumbY + thumbHeight, 0xFFA0A0A0);
    }

    private static void drawOutlinedLevel(GuiGraphicsExtractor graphics, Minecraft minecraft, String level, int centerX, int y) {
        float scale = 1.65F;
        int x = centerX - Math.round(minecraft.font.width(level) * scale) / 2;
        for (int offsetX = -1; offsetX <= 1; offsetX++) {
            for (int offsetY = -1; offsetY <= 1; offsetY++) {
                if (offsetX != 0 || offsetY != 0) drawScaled(graphics, minecraft, level, x + offsetX, y + offsetY, 0xFF122C5A, scale);
            }
        }
        drawScaled(graphics, minecraft, level, x, y, 0xFF72C7FF, scale);
    }

    private static void drawScaled(GuiGraphicsExtractor graphics, Minecraft minecraft, String text, int x, int y, int color, float scale) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        GuiText.text(graphics, minecraft.font, text, 0, 0, color, false);
        graphics.pose().popMatrix();
    }

    private static void drawIcon(GuiGraphicsExtractor graphics, Identifier icon, int x, int y) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(0.5F, 0.5F);
        GuiTexture.blit(graphics, icon, 0, 0, 16, 16, ((float)(0) / (16)), ((float)(0) / (16)), ((float)((0) + (16)) / (16)), ((float)((0) + (16)) / (16)));
        graphics.pose().popMatrix();
    }

    private static int elementColor(AbilityElement element) {
        return switch (element) {
            case FIRE -> 0xFFFF8A66;
            case ICE -> 0xFF8CD3FF;
            case LIGHTNING -> 0xFFFFE36B;
            case POISON -> 0xFF96E07A;
            case FORCE -> 0xFFC4A5FF;
            case BLOOD -> 0xFFD94A5C;
            case WIND -> 0xFFA9FFD8;
        };
    }

    private static String elementName(AbilityElement element) {
        String raw = element.name().toLowerCase(Locale.ROOT);
        return Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
    }

    private static String percent(double value) {
        return fmt(value * 100.0D) + "%";
    }

    private static String fmt(double value) {
        String out = String.format(Locale.ROOT, "%.2f", value);
        while (out.contains(".") && (out.endsWith("0") || out.endsWith("."))) out = out.substring(0, out.length() - 1);
        return out;
    }

    private static String skillEffect(SkillId id, PlayerSkills skills) {
        int level = skills.level(id);
        return switch (id) {
            case STRENGTH -> "+" + fmt(SkillBalance.strengthDamage(level));
            case POWER -> "+" + fmt(SkillBalance.powerDamage(level));
            case CRIT_POWER -> "+" + fmt(SkillBalance.critPowerDamage(level));
            case HASTE -> "+" + fmt(SkillBalance.hasteBreakSpeed(level)) + " blocks/s";
            case RESISTANCE -> "+" + percent(SkillBalance.resistance(level));
            case FIRE_RESISTANCE -> "+" + percent(SkillBalance.fireResistance(level));
            case PROJECTILE_RESISTANCE -> "+" + percent(SkillBalance.projectileResistance(level));
            case KNOCKBACK_RESISTANCE -> "+" + percent(SkillBalance.knockbackResistance(level));
            case BLAST_RESISTANCE -> "+" + percent(SkillBalance.blastResistance(level));
            case AGILITY -> "+" + percent(SkillBalance.agilitySpeed(level));
            case LEAPING -> "+" + fmt(SkillBalance.leapingBonus(level)) + " jump height";
            case ATTACK_SPEED -> "+" + percent(SkillBalance.attackSpeed(level));
            case SWIMMING_SPEED -> "+" + percent(SkillBalance.swimmingSpeed(level));
            case VITALITY -> "+" + fmt(SkillBalance.vitalityHearts(level)) + " hearts";
            case REGENERATION -> "+" + fmt(SkillBalance.regenHeartsPerSecond(level)) + " hearts/s";
            case HEALTH_BOOST -> "+" + percent(SkillBalance.lifeLeach(skills.level(SkillId.LUCK)));
            case CLEANSE -> "+" + percent(SkillBalance.cleanseImmunities(level));
            case LUCK -> "+" + fmt(SkillBalance.luck(level));
            case LOOTING -> "+" + percent(SkillBalance.lootingChance(level));
            case FORTUNE -> "+" + SkillBalance.fortuneBonus(level);
            case LUCK_OF_THE_SEA -> "+" + fmt(SkillBalance.luckOfTheSea(level)) + " fishing luck";
            case XP_FORTUNE -> "+" + level * 50 + "% XP";
        };
    }

    private static int skillColor(SkillId id) {
        return switch (id.category()) {
            case STRENGTH -> 0xFFFF8E8E;
            case RESISTANCE -> 0xFF8CC7FF;
            case AGILITY -> 0xFF99FFB6;
            case VITALITY -> 0xFFFF9CC8;
            case LUCK -> 0xFFFFE08A;
        };
    }

    public record Result(int maxScroll, String hoveredKey, AbilityId hoveredAbility, SkillId hoveredSkill) {
    }

    private record BarProgress(float main, float change) {
    }

    private record Line(String key, String label, String value, int color, String source, boolean category, boolean subcategory,
                        Identifier icon, AbilityId ability, SkillId skill) {
        static Line category(String title) {
            return new Line("category_" + title, title, "", 0, "", true, false, null, null, null);
        }

        static Line subcategory(String title) {
            return new Line("subcategory_" + title, title, "", 0, "", true, true, null, null, null);
        }

        static Line stat(String key, String label, String value, int color, String source) {
            return new Line(key, label, value, color, source, false, false, null, null, null);
        }

        static Line ability(AbilityId id, boolean unlocked) {
            return new Line("selected_ability_" + id.name(), id.title(), AbilityKeybinds.keyName(id), unlocked ? elementColor(id.element()) : 0xFF8D8D8D,
                    "Open this ability", false, false, id.iconTexture(), id, null);
        }

        static Line skill(SkillId id, PlayerSkills skills) {
            int level = skills.level(id);
            return new Line("selected_skill_" + id.name(), id.title(), skillEffect(id, skills),
                    level > 0 ? skillColor(id) : 0xFF8D8D8D, "Open this skill", false, false, id.icon(), null, id);
        }
    }
}
