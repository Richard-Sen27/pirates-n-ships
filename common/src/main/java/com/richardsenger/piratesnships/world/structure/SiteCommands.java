package com.richardsenger.piratesnships.world.structure;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.datagen.LangBuilder;
import com.richardsenger.piratesnships.core.text.Num;
import com.richardsenger.piratesnships.world.WorldConfig;
import com.richardsenger.piratesnships.world.island.IslandKeys;
import com.richardsenger.piratesnships.world.outpost.OutpostKeys;
import com.richardsenger.piratesnships.world.village.VillageKeys;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.List;
import java.util.Optional;

/**
 * {@code /pirates world site score [x z]} (STR10, operators): the site search's view of the chunk at a position (the
 * command's own by default): per port kind the score of the chunk's middle and its three best points with their offsets,
 * read from the level's generator as world generation would ({@link PortStructure#rankSites}).
 */
public final class SiteCommands {

    static final String KEY = "commands." + Constants.MOD_ID + ".world.site.";
    static final int SHOWN = 3;

    private SiteCommands() {
    }

    /** The {@code site} node under {@code /pirates world}. */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("site").then(Commands.literal("score")
                .executes(c -> score(c, BlockPos.containing(c.getSource().getPosition())))
                .then(Commands.argument("x", IntegerArgumentType.integer()).then(Commands.argument("z", IntegerArgumentType.integer())
                        .executes(c -> score(c, new BlockPos(IntegerArgumentType.getInteger(c, "x"), 0, IntegerArgumentType.getInteger(c, "z")))))));
    }

    private static int score(CommandContext<CommandSourceStack> c, BlockPos at) {
        CommandSourceStack source = c.getSource();
        ServerLevel level = source.getLevel();
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        int seaSurface = generator.getSeaLevel() - 1;
        ChunkPos chunk = new ChunkPos(at);
        BlockPos middle = new BlockPos(chunk.getMiddleBlockX(), seaSurface, chunk.getMiddleBlockZ());
        PortStructure.Terrain terrain = SiteSearch.cached((x, z) -> generator.getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random));
        source.sendSuccess(() -> Component.translatable(KEY + "header", middle.getX(), middle.getZ(),
                Num.two(WorldConfig.SITE_SEARCH_MIN_SCORE.get())), false);
        int shown = 0;
        for (ResourceKey<Structure> key : List.of(VillageKeys.SEAFARER_VILLAGE, IslandKeys.PIRATE_ISLAND, OutpostKeys.NAVY_OUTPOST)) {
            if (!(level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(key) instanceof PortStructure port)) continue;
            Optional<WorldConfig.PortPlacement> config = port.placementConfig();
            if (config.isEmpty()) continue;
            List<SiteCandidate> ranked = port.rankSites(config.get(), middle, seaSurface, terrain);
            SiteCandidate here = SiteScore.score(terrain, seaSurface, middle.getX(), middle.getZ(), 0, 0, port.siteParams(config.get()));
            String kind = port.portKind().getSerializedName();
            source.sendSuccess(() -> Component.translatable(KEY + "kind", kind, Num.two(here.score()), ranked.size()), false);
            for (SiteCandidate site : ranked.subList(0, Math.min(SHOWN, ranked.size()))) {
                source.sendSuccess(() -> Component.translatable(KEY + "point", Num.two(site.score()), site.dx(), site.dz(),
                        site.sea() == null ? "-" : site.sea().getName(), Num.two(site.seaRun()), Num.two(site.berth()), Num.two(site.land()),
                        Num.two(site.flat())), false);
            }
            shown++;
        }
        return shown;
    }

    public static void lang(LangBuilder lang) {
        lang.add(KEY + "header", "Port sites round the chunk at %s %s (min score %s):")
                .add(KEY + "kind", "%s: here %s, %s points scored, best:")
                .add(KEY + "point", "  %s at offset %s %s, sea to the %s (sea %s, berth %s, land %s, flat %s)");
    }
}
