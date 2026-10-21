package com.richardsenger.piratesnships.mob;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.hazards.HazardsConfig;
import com.richardsenger.piratesnships.mob.ai.DuelistDebug;
import com.richardsenger.piratesnships.mob.entity.Pirate;
import com.richardsenger.piratesnships.mob.entity.Sailor;
import com.richardsenger.piratesnships.mob.kraken.Kraken;
import com.richardsenger.piratesnships.mob.kraken.KrakenContent;
import com.richardsenger.piratesnships.mob.kraken.KrakenVariant;
import com.richardsenger.piratesnships.mob.pirate.PirateKind;
import com.richardsenger.piratesnships.mob.sailor.SailorArming;
import com.richardsenger.piratesnships.mob.sailor.SailorLooks;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * {@code /pirates mob spawn <pirate|sailor|navy_soldier|navy_officer|shark|seagull|kraken> [count]} (permission 2; a sailor also
 * {@code sailor <unarmed|cutlass|musket> [look]}, MOB5; a pirate also {@code pirate [<kind>] [count]}, MOB4): spawns mobs
 * around the source position, up to {@link #MAX_COUNT} at once. Disabled types ({@code mobs.<type>.enabled}) are
 * refused. The humanoids' natural spawning waits for the world structures (docs/design.md §10.1); sharks also spawn
 * naturally in oceans.
 *
 * <p>{@code /pirates mob debug <on|off>} (permission 2) traces the fighting mobs near the source ({@link #debug}).
 */
public final class MobCommands {

    public static final String KEY = "commands." + Constants.MOD_ID + ".mob.";
    public static final String KEY_SPAWNED = KEY + "spawned";
    public static final String KEY_UNKNOWN = KEY + "unknown";
    public static final String KEY_DISABLED = KEY + "disabled";
    public static final int MAX_COUNT = 64;
    /** The shark's command argument (not a {@link MobKind}: it has no faction, duelist skill or humanoid rig). */
    public static final String SHARK = "shark";
    /** The kraken's command argument (K1a); its toggle is {@code hazards.kraken.enabled}. */
    public static final String KRAKEN = KrakenContent.ID;
    /** The seagull's command argument (MOB8); its toggle is {@code mobs.seagulls.enabled}. */
    public static final String SEAGULL = "seagull";
    private static final double SPREAD = 1.5;

    private MobCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("pirates").then(Commands.literal("mob").requires(s -> s.hasPermission(2))
                .then(Commands.literal("spawn").then(sailor()).then(pirateSpawn()).then(krakenSpawn()).then(Commands.argument("type", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                Stream.concat(Arrays.stream(MobKind.values()).map(MobKind::id), Stream.of(SHARK, SEAGULL, KRAKEN)), b))
                        .executes(c -> spawn(c, 1))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, MAX_COUNT))
                                .executes(c -> spawn(c, IntegerArgumentType.getInteger(c, "count"))))))
                .then(Commands.literal("debug")
                        .then(Commands.literal("on").executes(c -> debug(c.getSource(), true)))
                        .then(Commands.literal("off").executes(c -> debug(c.getSource(), false))))));
    }

    /**
     * MOB5: {@code /pirates mob spawn sailor [count]} as for every type, and {@code /pirates mob spawn sailor <arming>
     * [look]} for one sailor with that arming ({@code unarmed}, {@code cutlass}, {@code musket}) and look (0..3; else
     * rolled). A literal beside the {@code type} argument, which brigadier prefers when the word matches.
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> sailor() {
        var node = Commands.literal(MobKind.SAILOR.id())
                .executes(c -> spawnSailor(c, 1, null, -1))
                .then(Commands.argument("count", IntegerArgumentType.integer(1, MAX_COUNT))
                        .executes(c -> spawnSailor(c, IntegerArgumentType.getInteger(c, "count"), null, -1)));
        for (SailorArming a : SailorArming.values()) {
            node.then(Commands.literal(a.id())
                    .executes(c -> spawnSailor(c, 1, a, -1))
                    .then(Commands.argument("look", IntegerArgumentType.integer(0, SailorLooks.COUNT - 1))
                            .executes(c -> spawnSailor(c, 1, a, IntegerArgumentType.getInteger(c, "look")))));
        }
        return node;
    }

    private static int spawnSailor(CommandContext<CommandSourceStack> c, int count, @Nullable SailorArming arming, int look) {
        String id = MobKind.SAILOR.id();
        if (!MobConfig.enabled(MobKind.SAILOR).get()) {
            c.getSource().sendFailure(Component.translatable(KEY_DISABLED, id));
            return 0;
        }
        ServerLevel level = c.getSource().getLevel();
        Vec3 at = c.getSource().getPosition();
        int n = spawn(level, MobContent.SAILOR.get(), at, count, mob -> {
            if (!(mob instanceof Sailor s)) return;
            if (arming != null) s.setArming(arming);
            if (look >= 0) s.setLook(look);
        });
        c.getSource().sendSuccess(() -> Component.translatable(KEY_SPAWNED, n, id), true);
        return n;
    }

    /**
     * MOB4: {@code /pirates mob spawn pirate [<kind>] [count]}: the pirate's own branch (a literal, so brigadier takes it
     * before the generic {@code type} word); a kind presets every spawned pirate's {@link PirateKind}, without one each
     * rolls its kind by the config weights.
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> pirateSpawn() {
        var pirate = Commands.literal(MobKind.PIRATE.id())
                .executes(c -> spawnPirate(c, null, 1))
                .then(Commands.argument("count", IntegerArgumentType.integer(1, MAX_COUNT))
                        .executes(c -> spawnPirate(c, null, IntegerArgumentType.getInteger(c, "count"))));
        for (PirateKind kind : PirateKind.values()) {
            pirate.then(Commands.literal(kind.id())
                    .executes(c -> spawnPirate(c, kind, 1))
                    .then(Commands.argument("count", IntegerArgumentType.integer(1, MAX_COUNT))
                            .executes(c -> spawnPirate(c, kind, IntegerArgumentType.getInteger(c, "count")))));
        }
        return pirate;
    }

    /**
     * KRK2: {@code /pirates mob spawn kraken [count]} and {@code /pirates mob spawn kraken elder [count]}: the kraken's
     * own branch (a literal, taken before the generic {@code type} word), the second one spawns elder krakens.
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> krakenSpawn() {
        return Commands.literal(KRAKEN)
                .executes(c -> spawnKraken(c, KrakenVariant.KRAKEN, 1))
                .then(Commands.argument("count", IntegerArgumentType.integer(1, MAX_COUNT))
                        .executes(c -> spawnKraken(c, KrakenVariant.KRAKEN, IntegerArgumentType.getInteger(c, "count"))))
                .then(Commands.literal(KrakenVariant.ELDER.id())
                        .executes(c -> spawnKraken(c, KrakenVariant.ELDER, 1))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, MAX_COUNT))
                                .executes(c -> spawnKraken(c, KrakenVariant.ELDER, IntegerArgumentType.getInteger(c, "count")))));
    }

    private static int spawnKraken(CommandContext<CommandSourceStack> c, KrakenVariant variant, int count) {
        if (!HazardsConfig.KRAKEN_ENABLED.get()) {
            c.getSource().sendFailure(Component.translatable(KrakenContent.KEY_DISABLED));
            return 0;
        }
        int n = spawn(c.getSource().getLevel(), KrakenContent.KRAKEN.get(), c.getSource().getPosition(), count, mob -> {
            if (mob instanceof Kraken k) k.setVariant(variant);
        });
        String id = variant.elder() ? KrakenContent.ELDER_ID : KRAKEN;
        c.getSource().sendSuccess(() -> Component.translatable(KEY_SPAWNED, n, id), true);
        return n;
    }

    private static int spawnPirate(CommandContext<CommandSourceStack> c, @Nullable PirateKind kind, int count) {
        String id = MobKind.PIRATE.id();
        if (!MobConfig.enabled(MobKind.PIRATE).get()) {
            c.getSource().sendFailure(Component.translatable(KEY_DISABLED, id));
            return 0;
        }
        int n = spawnPirates(c.getSource().getLevel(), kind, c.getSource().getPosition(), count);
        String what = kind == null ? id : id + " " + kind.id();
        c.getSource().sendSuccess(() -> Component.translatable(KEY_SPAWNED, n, what), true);
        return n;
    }

    /** Spawns {@code count} pirates of {@code kind} (null: each rolls its own) around {@code at}; returns how many were added. */
    public static int spawnPirates(ServerLevel level, @Nullable PirateKind kind, Vec3 at, int count) {
        RandomSource random = level.getRandom();
        int added = 0;
        for (int i = 0; i < count; i++) {
            Pirate mob = MobContent.PIRATE.get().create(level);
            if (mob == null) continue;
            double x = at.x + (count == 1 ? 0 : (random.nextDouble() * 2 - 1) * SPREAD);
            double z = at.z + (count == 1 ? 0 : (random.nextDouble() * 2 - 1) * SPREAD);
            mob.moveTo(x, at.y, z, random.nextFloat() * 360f, 0);
            if (kind != null) mob.setPirateKind(kind);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(x, at.y, z)), MobSpawnType.COMMAND, null);
            if (level.addFreshEntity(mob)) added++;
        }
        return added;
    }

    /**
     * {@code /pirates mob debug <on|off>}: traces the state changes of fighting mobs within {@link DuelistDebug#RANGE}
     * blocks of the source (the duelist goal, the target goal, the brain's decision) to the server log, and to the
     * player's chat at a throttled rate. A debug aid for playtests, so the lines are plain English (not translated).
     */
    private static int debug(CommandSourceStack source, boolean on) {
        Object key = source.getPlayer() != null ? source.getPlayer().getUUID() : "source:" + source.getTextName();
        if (on) {
            if (source.getPlayer() != null) DuelistDebug.listen(source.getPlayer());
            else DuelistDebug.listen(key, source.getLevel().dimension(), source.getPosition());
            source.sendSuccess(() -> Component.literal("Mob debug on: state changes of mobs within " + (int) DuelistDebug.RANGE
                    + " blocks go to the server log (and to your chat, at most " + DuelistDebug.CHAT_LINES_PER_SECOND
                    + " lines a second). Difficulty: " + source.getLevel().getDifficulty().getKey()), false);
        } else {
            boolean was = DuelistDebug.unlisten(key);
            source.sendSuccess(() -> Component.literal(was ? "Mob debug off" : "Mob debug was not on"), false);
        }
        return 1;
    }

    private static int spawn(CommandContext<CommandSourceStack> c, int count) {
        String id = StringArgumentType.getString(c, "type");
        if (SHARK.equals(id)) {
            if (!MobConfig.SHARK_ENABLED.get()) {
                c.getSource().sendFailure(Component.translatable(KEY_DISABLED, id));
                return 0;
            }
            int n = spawn(c.getSource().getLevel(), MobContent.SHARK.get(), c.getSource().getPosition(), count);
            c.getSource().sendSuccess(() -> Component.translatable(KEY_SPAWNED, n, id), true);
            return n;
        }
        if (SEAGULL.equals(id)) {
            if (!com.richardsenger.piratesnships.mob.seagull.SeagullConfig.ENABLED.get()) {
                c.getSource().sendFailure(Component.translatable(KEY_DISABLED, id));
                return 0;
            }
            int n = spawn(c.getSource().getLevel(), MobContent.SEAGULL.get(), c.getSource().getPosition(), count);
            c.getSource().sendSuccess(() -> Component.translatable(KEY_SPAWNED, n, id), true);
            return n;
        }
        if (KRAKEN.equals(id)) {
            if (!HazardsConfig.KRAKEN_ENABLED.get()) {
                c.getSource().sendFailure(Component.translatable(KrakenContent.KEY_DISABLED));
                return 0;
            }
            int n = spawn(c.getSource().getLevel(), KrakenContent.KRAKEN.get(), c.getSource().getPosition(), count);
            c.getSource().sendSuccess(() -> Component.translatable(KEY_SPAWNED, n, id), true);
            return n;
        }
        Optional<MobKind> kind = MobKind.byId(id);
        if (kind.isEmpty()) {
            c.getSource().sendFailure(Component.translatable(KEY_UNKNOWN, id));
            return 0;
        }
        if (!MobConfig.enabled(kind.get()).get()) {
            c.getSource().sendFailure(Component.translatable(KEY_DISABLED, id));
            return 0;
        }
        int n = spawn(c.getSource().getLevel(), kind.get(), c.getSource().getPosition(), count);
        c.getSource().sendSuccess(() -> Component.translatable(KEY_SPAWNED, n, id), true);
        return n;
    }

    /** Spawns {@code count} mobs of {@code kind} around {@code at}; returns how many were added. */
    public static int spawn(ServerLevel level, MobKind kind, Vec3 at, int count) {
        return spawn(level, MobContent.type(kind), at, count);
    }

    /** Spawns {@code count} mobs of {@code type} around {@code at}; returns how many were added. */
    public static int spawn(ServerLevel level, EntityType<? extends Mob> type, Vec3 at, int count) {
        return spawn(level, type, at, count, mob -> { });
    }

    /** Spawns {@code count} mobs of {@code type} around {@code at}, each preset by {@code preset} before finalizeSpawn. */
    public static int spawn(ServerLevel level, EntityType<? extends Mob> type, Vec3 at, int count, java.util.function.Consumer<Mob> preset) {
        RandomSource random = level.getRandom();
        int added = 0;
        for (int i = 0; i < count; i++) {
            Mob mob = type.create(level);
            if (mob == null) continue;
            double x = at.x + (count == 1 ? 0 : (random.nextDouble() * 2 - 1) * SPREAD);
            double z = at.z + (count == 1 ? 0 : (random.nextDouble() * 2 - 1) * SPREAD);
            mob.moveTo(x, at.y, z, random.nextFloat() * 360f, 0);
            preset.accept(mob);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(x, at.y, z)), MobSpawnType.COMMAND, null);
            if (level.addFreshEntity(mob)) added++;
        }
        return added;
    }
}
