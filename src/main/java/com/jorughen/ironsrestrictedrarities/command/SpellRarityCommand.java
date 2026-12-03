package com.jorughen.ironsrestrictedrarities.command;

import com.jorughen.ironsrestrictedrarities.RarityAccess;
import com.jorughen.ironsrestrictedrarities.config.RarityConfig;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import java.util.function.BinaryOperator;
import java.util.stream.Stream;

/**
 * /spellrarity — gestiona los desbloqueos individuales guardados en los datos del jugador.
 *
 * <pre>
 * /spellrarity grant  &lt;jugadores&gt; &lt;rareza&gt;   sube el desbloqueo personal hasta esa rareza (nunca lo baja)
 * /spellrarity revoke &lt;jugadores&gt; &lt;rareza&gt;   quita esa rareza y las superiores del desbloqueo personal
 * /spellrarity set    &lt;jugadores&gt; &lt;rareza|none&gt;
 * /spellrarity reset  &lt;jugadores&gt;
 * /spellrarity get    &lt;jugador&gt;             resultado = rareza efectiva (0 ninguna, 1 common ... 5 legendary)
 * /spellrarity check  &lt;jugador&gt; &lt;rareza&gt;    falla si el jugador no puede usar esa rareza (para execute store success)
 * /spellrarity info                         (sin permisos) muestra tus propios desbloqueos
 * </pre>
 */
public final class SpellRarityCommand {
    private static final String NONE = "none";

    private static final DynamicCommandExceptionType UNKNOWN_RARITY = new DynamicCommandExceptionType(o ->
            Component.translatableWithFallback("command.irons_restricted_rarities.unknown_rarity", "Unknown rarity: %s", o));
    private static final DynamicCommandExceptionType CHECK_FAILED = new DynamicCommandExceptionType(o ->
            Component.translatableWithFallback("command.irons_restricted_rarities.check_failed", "%s cannot use that rarity", o));

    private static final SuggestionProvider<CommandSourceStack> RARITIES = (ctx, b) ->
            SharedSuggestionProvider.suggest(rarityNames(), b);
    private static final SuggestionProvider<CommandSourceStack> RARITIES_OR_NONE = (ctx, b) ->
            SharedSuggestionProvider.suggest(Stream.concat(rarityNames(), Stream.of(NONE)), b);

    private SpellRarityCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("spellrarity")
                .then(Commands.literal("info").executes(ctx -> info(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("grant").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(rarityArg(RARITIES).executes(ctx -> modify(ctx, RarityAccess::higher, "granted")))))
                .then(Commands.literal("revoke").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(rarityArg(RARITIES).executes(ctx -> modify(ctx, SpellRarityCommand::revokeOp, "revoked")))))
                .then(Commands.literal("set").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(rarityArg(RARITIES_OR_NONE).executes(ctx -> modify(ctx, (old, r) -> r, "set")))))
                .then(Commands.literal("reset").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> apply(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"), null, (o, r) -> null, "set"))))
                .then(Commands.literal("get").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> info(ctx.getSource(), EntityArgument.getPlayer(ctx, "target")))))
                .then(Commands.literal("check").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(rarityArg(RARITIES).executes(SpellRarityCommand::check)))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> rarityArg(SuggestionProvider<CommandSourceStack> suggestions) {
        return Commands.argument("rarity", StringArgumentType.word()).suggests(suggestions);
    }

    /** revoke X: si el jugador tenía X o más, queda con la rareza anterior a X (o ninguna). */
    @Nullable
    private static SpellRarity revokeOp(@Nullable SpellRarity old, @Nullable SpellRarity r) {
        if (old == null || r == null || old.compareTo(r) < 0) return old;
        return RarityAccess.fromOrdinal(r.ordinal() - 1);
    }

    private static int modify(CommandContext<CommandSourceStack> ctx, BinaryOperator<SpellRarity> op, String verb) throws CommandSyntaxException {
        String raw = StringArgumentType.getString(ctx, "rarity");
        SpellRarity rarity = null;
        if (!NONE.equalsIgnoreCase(raw)) {
            rarity = RarityAccess.parse(raw);
            if (rarity == null) throw UNKNOWN_RARITY.create(raw);
        }
        return apply(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"), rarity, op, verb);
    }

    private static int apply(CommandSourceStack source, Collection<ServerPlayer> players, @Nullable SpellRarity rarity,
                             BinaryOperator<SpellRarity> op, String verb) {
        int changed = 0;
        for (ServerPlayer p : players) {
            SpellRarity before = RarityAccess.getPersonal(p);
            SpellRarity after = op.apply(before, rarity);
            if (before == after) continue;
            RarityAccess.setPersonal(p, after);
            changed++;
            if (RarityConfig.NOTIFY_ON_CHANGE.get()) {
                p.sendSystemMessage(Component.translatableWithFallback(
                        "message.irons_restricted_rarities.personal_changed",
                        "Your spell rarity unlock is now: %s", name(after)));
            }
        }
        int total = players.size();
        int finalChanged = changed;
        source.sendSuccess(() -> Component.translatableWithFallback(
                "command.irons_restricted_rarities." + verb,
                "Updated personal spell rarity unlock for %s of %s player(s)", finalChanged, total), true);
        return Math.max(changed, 0);
    }

    private static int info(CommandSourceStack source, ServerPlayer p) {
        SpellRarity effective = RarityAccess.effectiveMax(p);
        source.sendSuccess(() -> Component.translatableWithFallback(
                "command.irons_restricted_rarities.info",
                "%s — effective: %s | personal: %s | config list: %s | global: %s | restriction enabled: %s",
                p.getDisplayName(), name(effective), name(RarityAccess.getPersonal(p)),
                name(RarityAccess.getFromConfigList(p)), name(RarityAccess.getGlobal()),
                RarityConfig.ENABLED.get()), false);
        return effective == null ? 0 : effective.ordinal() + 1;
    }

    private static int check(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(ctx, "target");
        String raw = StringArgumentType.getString(ctx, "rarity");
        SpellRarity rarity = RarityAccess.parse(raw);
        if (rarity == null) throw UNKNOWN_RARITY.create(raw);
        if (!RarityAccess.canCast(p, rarity)) throw CHECK_FAILED.create(p.getDisplayName());
        ctx.getSource().sendSuccess(() -> Component.translatableWithFallback(
                "command.irons_restricted_rarities.check_passed", "%s can use %s spells", p.getDisplayName(), name(rarity)), false);
        return 1;
    }

    private static MutableComponent name(@Nullable SpellRarity r) {
        if (r == null) return Component.translatableWithFallback("command.irons_restricted_rarities.none", "none");
        return r.getDisplayName().withStyle(r.getChatFormatting());
    }

    private static Stream<String> rarityNames() {
        return Arrays.stream(SpellRarity.values()).map(r -> r.name().toLowerCase(Locale.ROOT));
    }
}
