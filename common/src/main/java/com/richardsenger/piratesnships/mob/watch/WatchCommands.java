package com.richardsenger.piratesnships.mob.watch;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.datagen.LangBuilder;
import com.richardsenger.piratesnships.mob.entity.Sailor;
import com.richardsenger.piratesnships.world.port.Port;
import com.richardsenger.piratesnships.world.port.PortArguments;
import com.richardsenger.piratesnships.world.port.PortRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.Map;
import java.util.Optional;

/**
 * Operators (permission 2, MOB7): {@code /pirates village watch [port]} lists the watch of {@code port} (without it: the
 * port the source stands in, else the nearest), slot by slot; {@code /pirates village watch spawn} puts a watchman at the
 * source position, facing its way (in a registered port it joins that port's watch). Brigadier merges this tree with the
 * village commands' {@code /pirates village}.
 */
public final class WatchCommands {

    public static final String KEY = "commands." + Constants.MOD_ID + ".village.watch.";
    public static final String HEADER = KEY + "header";
    public static final String LINE = KEY + "line";
    public static final String ALIVE = KEY + "alive";
    public static final String GONE = KEY + "gone";
    public static final String NONE = KEY + "none";
    public static final String NO_PORT = KEY + "no_port";
    public static final String SPAWNED = KEY + "spawned";
    public static final String DISABLED = KEY + "disabled";

    private WatchCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> watch = Commands.literal("watch")
                .executes(c -> {
                    CommandSourceStack src = c.getSource();
                    BlockPos at = BlockPos.containing(src.getPosition());
                    var index = PortRegistry.get(src.getServer()).index();
                    Optional<Port> port = index.containing(src.getLevel().dimension(), at)
                            .or(() -> index.nearest(src.getLevel().dimension(), at));
                    if (port.isEmpty()) {
                        src.sendFailure(Component.translatable(NO_PORT));
                        return 0;
                    }
                    return list(src, port.get());
                })
                .then(Commands.literal("spawn").executes(c -> {
                    CommandSourceStack src = c.getSource();
                    ServerLevel level = src.getLevel();
                    Sailor w = Watch.spawnAt(level, BlockPos.containing(src.getPosition()), Direction.fromYRot(src.getRotation().y));
                    if (w == null) {
                        src.sendFailure(Component.translatable(DISABLED));
                        return 0;
                    }
                    src.sendSuccess(() -> Component.translatable(SPAWNED, w.getDisplayName()), true);
                    return 1;
                }));
        PortArguments.addTo(watch, "port", b -> b.executes(c -> list(c.getSource(), PortArguments.get(c, "port"))));
        dispatcher.register(Commands.literal("pirates").then(Commands.literal("village").requires(s -> s.hasPermission(2))
                .then(watch)));
    }

    private static int list(CommandSourceStack src, Port port) {
        Map<Integer, WatchRegistry.Entry> watch = WatchRegistry.get(src.getServer()).watch(port.id());
        String name = port.named() ? port.name() : port.id().toString();
        if (watch.isEmpty()) {
            src.sendSuccess(() -> Component.translatable(NONE, name), false);
            return 0;
        }
        long alive = watch.values().stream().filter(WatchRegistry.Entry::alive).count();
        src.sendSuccess(() -> Component.translatable(HEADER, name, alive, watch.size()), false);
        ServerLevel level = src.getServer().getLevel(watch.values().iterator().next().dimension());
        watch.forEach((slot, e) -> {
            Component who = level != null && e.alive() && level.getEntity(e.id()) instanceof Sailor s ? s.getDisplayName()
                    : Component.literal(e.id().toString().substring(0, 8));
            Component state = e.alive() ? Component.translatable(ALIVE) : Component.translatable(GONE, e.diedDay());
            src.sendSuccess(() -> Component.translatable(LINE, slot + 1, who, e.post().toShortString(), state), false);
        });
        return watch.size();
    }

    public static void lang(LangBuilder lang) {
        lang.add(HEADER, "The watch of %s: %s of %s watchmen on duty")
                .add(LINE, "  %s. %s, post %s, %s")
                .add(ALIVE, "on duty")
                .add(GONE, "lost on day %s, to be replaced")
                .add(NONE, "%s has no watch")
                .add(NO_PORT, "No port here")
                .add(SPAWNED, "Watchman %s takes his post")
                .add(DISABLED, "The village watch is disabled in the server config (mobs.village_watch.enabled)");
    }
}
