package net.revilodev.aura.soul;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.revilodev.aura.abilities.AbilitiesAttachments;
import net.revilodev.aura.abilities.AbilitiesNetwork;
import net.revilodev.aura.abilities.PlayerAbilities;

import java.util.Collection;

public final class SoulsCommands {
    private SoulsCommands() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SoulsCommands::onRegisterCommands);
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        var root = Commands.literal("souls").requires(source -> source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER));
        root.executes(SoulsCommands::getSelf);

        root.then(Commands.literal("get")
                .executes(SoulsCommands::getSelf)
                .then(Commands.argument("targets", EntityArgument.players())
                        .executes(ctx -> get(ctx, EntityArgument.getPlayers(ctx, "targets")))));

        root.then(Commands.literal("add")
                .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                        .executes(ctx -> add(ctx, self(ctx), IntegerArgumentType.getInteger(ctx, "amount")))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> add(ctx, EntityArgument.getPlayers(ctx, "targets"), IntegerArgumentType.getInteger(ctx, "amount"))))));

        root.then(Commands.literal("set")
                .then(Commands.argument("amount", IntegerArgumentType.integer(0))
                        .executes(ctx -> set(ctx, self(ctx), IntegerArgumentType.getInteger(ctx, "amount")))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> set(ctx, EntityArgument.getPlayers(ctx, "targets"), IntegerArgumentType.getInteger(ctx, "amount"))))));

        root.then(Commands.literal("reset")
                .executes(ctx -> set(ctx, self(ctx), 0))
                .then(Commands.argument("targets", EntityArgument.players())
                        .executes(ctx -> set(ctx, EntityArgument.getPlayers(ctx, "targets"), 0))));

        event.getDispatcher().register(root);
    }

    private static int getSelf(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return get(ctx, self(ctx));
    }

    private static Collection<ServerPlayer> self(CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return java.util.List.of(ctx.getSource().getPlayerOrException());
    }

    private static int get(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            SoulEnchantmentEvents.updateMaxSouls(player);
            PlayerAbilities abilities = player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
            int souls = abilities.souls();
            ctx.getSource().sendSuccess(() -> Component.translatable("command.aura.souls.get", player.getDisplayName(), souls, abilities.maxSouls()), false);
        }
        return players.size();
    }

    private static int add(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players, int amount) {
        for (ServerPlayer player : players) {
            PlayerAbilities abilities = player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
            SoulEnchantmentEvents.updateMaxSouls(player);
            abilities.addSouls(amount);
            AbilitiesNetwork.syncTo(player);
            ctx.getSource().sendSuccess(() -> Component.translatable("command.aura.souls.add", amount, player.getDisplayName(), abilities.souls()), true);
        }
        return players.size();
    }

    private static int set(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players, int amount) {
        for (ServerPlayer player : players) {
            PlayerAbilities abilities = player.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
            SoulEnchantmentEvents.updateMaxSouls(player);
            abilities.setSouls(amount);
            AbilitiesNetwork.syncTo(player);
            ctx.getSource().sendSuccess(() -> Component.translatable("command.aura.souls.set", player.getDisplayName(), abilities.souls()), true);
        }
        return players.size();
    }
}
