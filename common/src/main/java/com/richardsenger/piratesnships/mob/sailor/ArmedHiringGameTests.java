package com.richardsenger.piratesnships.mob.sailor;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.crew.hiring.Candidate;
import com.richardsenger.piratesnships.mob.entity.Pirate;
import com.richardsenger.piratesnships.mob.pirate.PirateKind;
import com.richardsenger.piratesnships.mob.pirate.PirateKindConfig;
import com.richardsenger.piratesnships.mob.village.ResidentInteractions;
import com.richardsenger.piratesnships.mob.village.ResidentPlan;
import com.richardsenger.piratesnships.mob.village.Residents;
import com.richardsenger.piratesnships.mob.village.VillageResident;
import com.richardsenger.piratesnships.mob.village.VillageRole;
import net.minecraft.world.item.Item;
import com.richardsenger.piratesnships.combat.content.CombatContent;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.crew.content.CrewContent;
import com.richardsenger.piratesnships.crew.hammock.HammockBlock;
import com.richardsenger.piratesnships.crew.hammock.ShipBunks;
import com.richardsenger.piratesnships.crew.hiring.Hiring;
import com.richardsenger.piratesnships.crew.hiring.HiringConfig;
import com.richardsenger.piratesnships.crew.hiring.HiringData;
import com.richardsenger.piratesnships.crew.hiring.HiringText;
import com.richardsenger.piratesnships.crew.npc.CrewMember;
import com.richardsenger.piratesnships.mob.MobContent;
import com.richardsenger.piratesnships.mob.entity.Sailor;
import com.richardsenger.piratesnships.ship.ShipRegistry;
import com.richardsenger.piratesnships.ship.sable.ShipBody;
import com.richardsenger.piratesnships.station.StationGameTests;
import com.richardsenger.piratesnships.trade.TradeData;
import com.richardsenger.piratesnships.trade.coin.Wallet;
import com.richardsenger.piratesnships.trade.market.Climate;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.world.port.Port;
import com.richardsenger.piratesnships.world.port.PortRegistry;
import com.richardsenger.piratesnships.world.port.PortService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Hiring an armed sailor (MOB5): sneak-used twice in a port it signs on through the harbor desk's rules and comes aboard
 * as a crew member holding its cutlass, in its look ({@link CrewMember#outfit()} = its sheet); dismissed, it is a sailor
 * with the same look and arming again. The ship and port fixtures are {@code HiringGameTests}'.
 */
public final class ArmedHiringGameTests {

    private static final String BATCH = "pirates_n_ships_sailor_hiring";
    private static final String CONFIG_BATCH = "pirates_n_ships_config_pirate_hiring";

    private ArmedHiringGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(ArmedHiringGameTests.class);
    }

    private static ServerPlayer player(GameTestHelper h, String name, long coins) {
        var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), name);
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        new net.minecraft.server.network.ServerGamePacketListenerImpl(h.getLevel().getServer(), connection, p, cookie);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(12, 5, 20))));
        p.getInventory().clearContent();
        Wallet.give(p, coins);
        return p;
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 200, batch = BATCH)
    public static void hiredArmedSailorKeepsWeaponAndLook(GameTestHelper h) {
        ServerPlayer p = player(h, "armed_hiring_captain", 100);
        StationGameTests.Fixture f = StationGameTests.ship(h, false, x -> {
            x.setBlock(new BlockPos(18, 7, 19), Blocks.OAK_FENCE);
            BlockState foot = CrewContent.HAMMOCK.get().defaultBlockState().setValue(HammockBlock.FACING, Direction.EAST);
            x.setBlock(new BlockPos(19, 7, 19), foot.setValue(HammockBlock.PART, BedPart.FOOT));
            x.setBlock(new BlockPos(20, 7, 19), foot.setValue(HammockBlock.PART, BedPart.HEAD));
        });
        ShipBody ship = f.ship();
        ShipRegistry registry = ShipRegistry.get(h.getLevel().getServer());
        registry.put(registry.find(ship.id()).orElseThrow().withOwner(Optional.of(p.getUUID())));
        Port port = new Port(Constants.id("gametest/armed_hiring_" + UUID.randomUUID().toString().substring(0, 8)), PortKind.SEAFARER_VILLAGE,
                h.getLevel().dimension(), h.absolutePos(new BlockPos(20, 5, 20)),
                BoundingBox.fromCorners(h.absolutePos(BlockPos.ZERO), h.absolutePos(new BlockPos(39, 20, 39))), Climate.TEMPERATE, List.of());
        PortService.register(h.getLevel().getServer(), port);
        for (int x = 8; x < 15; x++) for (int z = 18; z < 23; z++) h.setBlock(new BlockPos(x, 4, z), Blocks.STONE);
        Sailor sailor = h.spawnWithNoFreeWill(MobContent.SAILOR.get(), new BlockPos(10, 5, 20));
        sailor.setArming(SailorArming.CUTLASS);
        sailor.setLook(2);
        h.runAfterDelay(3, () -> {
            h.assertValueEqual(SailorHiring.hire(p, sailor), SailorHiring.Talk.HIRE_OFFER, "the fee is named first");
            h.assertValueEqual(Wallet.count(p), 100L, "nothing paid yet");
            h.assertValueEqual(SailorHiring.hire(p, sailor), SailorHiring.Talk.HIRED, "hired on the second");
            h.assertValueEqual(Wallet.count(p), 100L - HiringConfig.FEE_SAILOR.get(), "the sailor's fee");
            h.assertTrue(sailor.isRemoved(), "the sailor is gone");
            List<CrewMember> aboard = ShipBunks.crewOf(h.getLevel(), ship);
            h.assertValueEqual(aboard.size(), 1, "one crew member aboard");
            CrewMember crew = aboard.get(0);
            h.assertValueEqual(crew.outfit(), "sailor_2", "in the sailor's look");
            h.assertTrue(crew.getMainHandItem().is(CombatContent.CUTLASS.get()), "holds the cutlass: " + crew.getMainHandItem());

            Vec3 at = crew.position();
            Hiring.Result d = Hiring.dismiss(p, crew);
            h.assertValueEqual(d.key(), HiringText.DISMISSED, "dismissed");
            List<Sailor> back = h.getLevel().getEntitiesOfClass(Sailor.class, new AABB(at, at).inflate(0.5));
            h.assertValueEqual(back.size(), 1, "a sailor where the crew member stood");
            h.assertValueEqual(back.get(0).look(), 2, "the same look");
            h.assertValueEqual(back.get(0).arming(), SailorArming.CUTLASS, "the same arming");
            h.assertTrue(back.get(0).getMainHandItem().is(CombatContent.CUTLASS.get()), "the cutlass in hand");
            back.forEach(Sailor::discard);
            PortRegistry.get(h.getLevel().getServer()).remove(port.id());
            TradeData.get(h.getLevel().getServer()).removeMarket(port.id());
            HiringData.get(h.getLevel().getServer()).forget(port.id());
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ LIFE6

    private static String firstName(CrewMember crew) {
        return crew.getCustomName().getString().split(" ")[0];
    }

    /** LIFE6: a look-3 sailor (the woman) signs on under a woman's name, a look-2 sailor under a man's. */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 300, batch = BATCH)
    public static void aWomanSailorSignsOnUnderAWomansName(GameTestHelper h) {
        ServerPlayer p = player(h, "life6_hiring_captain", 100);
        Fixture f = fixture(h, p, PortKind.SEAFARER_VILLAGE, "life6_sailor");
        Sailor woman = h.spawnWithNoFreeWill(MobContent.SAILOR.get(), new BlockPos(10, 5, 20));
        woman.setLook(3);
        h.runAfterDelay(3, () -> {
            Hiring.Result r = SailorHiring.hireNow(p, woman, f.port());
            h.assertTrue(r.done(), "hired: " + r.key());
            h.assertValueEqual(r.crew().outfit(), "sailor_3", "in the woman's look");
            h.assertTrue(com.richardsenger.piratesnships.crew.hiring.HiringRules.WOMEN_NAMES.contains(firstName(r.crew())),
                    "a woman's name: " + r.crew().getCustomName().getString());
            r.crew().discard();
            forget(h, f.port());
            h.succeed();
        });
    }

    /** LIFE6: the desk's sailor recruits are named by the look they wear . */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 300, batch = BATCH)
    public static void aDeskSailorRecruitIsNamedByItsLook(GameTestHelper h) {
        ServerPlayer p = player(h, "life6_desk_captain", 1000);
        Fixture f = fixture(h, p, PortKind.SEAFARER_VILLAGE, "life6_desk");
        h.runAfterDelay(3, () -> {
            Hiring.Result r = Hiring.hireNew(p, f.port(), com.richardsenger.piratesnships.crew.hiring.CandidateKind.SAILOR);
            h.assertTrue(r.done(), "hired: " + r.key());
            int look = SailorLooks.ofTexture(r.crew().outfit()).orElse(0);
            boolean named = com.richardsenger.piratesnships.crew.hiring.HiringRules.WOMEN_NAMES.contains(firstName(r.crew()));
            h.assertValueEqual(named, SailorLooks.woman(look), "the name follows the look " + look + ": " + r.crew().getCustomName().getString());
            r.crew().discard();
            forget(h, f.port());
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ MOB6

    private record Fixture(ShipBody ship, Port port) {
    }

    /** The player's ship (one hammock, fence post) moored at a registered port of {@code kind}; stone on the desk side. */
    private static Fixture fixture(GameTestHelper h, ServerPlayer p, PortKind kind, String what) {
        StationGameTests.Fixture f = StationGameTests.ship(h, false, x -> {
            x.setBlock(new BlockPos(18, 7, 19), Blocks.OAK_FENCE);
            BlockState foot = CrewContent.HAMMOCK.get().defaultBlockState().setValue(HammockBlock.FACING, Direction.EAST);
            x.setBlock(new BlockPos(19, 7, 19), foot.setValue(HammockBlock.PART, BedPart.FOOT));
            x.setBlock(new BlockPos(20, 7, 19), foot.setValue(HammockBlock.PART, BedPart.HEAD));
        });
        ShipRegistry registry = ShipRegistry.get(h.getLevel().getServer());
        registry.put(registry.find(f.ship().id()).orElseThrow().withOwner(Optional.of(p.getUUID())));
        Port port = new Port(Constants.id("gametest/" + what + "_" + UUID.randomUUID().toString().substring(0, 8)), kind,
                h.getLevel().dimension(), h.absolutePos(new BlockPos(20, 5, 20)),
                BoundingBox.fromCorners(h.absolutePos(BlockPos.ZERO), h.absolutePos(new BlockPos(39, 20, 39))), Climate.TEMPERATE, List.of());
        PortService.register(h.getLevel().getServer(), port);
        for (int x = 8; x < 15; x++) for (int z = 18; z < 23; z++) h.setBlock(new BlockPos(x, 4, z), Blocks.STONE);
        return new Fixture(f.ship(), port);
    }

    private static void forget(GameTestHelper h, Port port) {
        PortRegistry.get(h.getLevel().getServer()).remove(port.id());
        TradeData.get(h.getLevel().getServer()).removeMarket(port.id());
        HiringData.get(h.getLevel().getServer()).forget(port.id());
    }

    /**
     * An island pirate recruit rolls a kind: its outfit is the kind's sheet and it holds the kind's melee weapon (a
     * pistoleer its cutlass, no pistol); dismissed it is a pirate of that kind again. All five kinds are tried.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 400, batch = CONFIG_BATCH)
    public static void anIslandPirateRecruitKeepsItsKindAndDismissalGivesItBack(GameTestHelper h) {
        ServerPlayer p = player(h, "pirate_hiring_captain", 100);
        Fixture f = fixture(h, p, PortKind.PIRATE_ISLAND, "pirate_hiring");
        // the weights pinned to the pistoleer: its cutlass in hand, its pistol left behind
        PirateKind want = PirateKind.PISTOLEER;
        for (PirateKind k : PirateKind.values()) {
            com.richardsenger.piratesnships.core.gametest.ConfigOverrides.during(h, PirateKindConfig.weight(k), k == want ? 1 : 0);
        }
        h.runAfterDelay(3, () -> {
            Hiring.Result r = Hiring.hireNew(p, f.port(), com.richardsenger.piratesnships.crew.hiring.CandidateKind.PIRATE);
            h.assertTrue(r.done(), "hired: " + r.key());
            CrewMember crew = r.crew();
            h.assertValueEqual(crew.outfit(), want.textureName(), "in the kind's sheet");
            h.assertTrue(com.richardsenger.piratesnships.crew.hiring.HiringRules.WOMEN_NAMES.contains(firstName(crew)),
                    "LIFE6: a pistoleer is a woman, her name " + crew.getCustomName().getString());
            Item main = switch (want.weapon()) {
                case CUTLASS, PISTOL -> CombatContent.CUTLASS.get();
                case SABER -> CombatContent.SABER.get();
                case MUSKET -> CombatContent.MUSKET.get();
            };
            h.assertTrue(crew.getMainHandItem().is(main), want + " holds " + main + ": " + crew.getMainHandItem());
            h.assertTrue(!crew.getMainHandItem().is(CombatContent.PISTOL.get()) && !crew.getOffhandItem().is(CombatContent.PISTOL.get()),
                    "no pistol: crew fight with melee");
            Vec3 at = crew.position();
            h.assertValueEqual(Hiring.dismiss(p, crew).key(), HiringText.DISMISSED, "dismissed");
            List<Pirate> back = h.getLevel().getEntitiesOfClass(Pirate.class, new AABB(at, at).inflate(0.5));
            h.assertValueEqual(back.size(), 1, "a pirate where the crew member stood");
            h.assertValueEqual(back.get(0).pirateKind(), want, "of the same kind");
            h.assertTrue(h.getLevel().getEntitiesOfClass(Sailor.class, new AABB(at, at).inflate(0.5)).isEmpty(), "no sailor");
            back.forEach(Pirate::discard);
            forget(h, f.port());
            h.succeed();
        });
    }

    /** A hired villager keeps its sheet ({@code villager_<role>_<look>}); dismissed it is a plain sailor. */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 400, batch = BATCH)
    public static void aHiredVillagerKeepsItsLook(GameTestHelper h) {
        ServerPlayer p = player(h, "villager_hiring_captain", 100);
        Fixture f = fixture(h, p, PortKind.SEAFARER_VILLAGE, "villager_hiring");
        h.runAfterDelay(3, () -> {
            ResidentPlan plan = ResidentPlan.standalone(VillageRole.COOPER, h.absolutePos(new BlockPos(10, 5, 20)), Direction.NORTH);
            VillageResident v = Residents.spawn(h.getLevel(), f.port().id(), plan, 2);
            h.assertTrue(v != null, "spawned");
            Hiring.Result r = ResidentInteractions.hireNow(p, v, f.port(), new Candidate(v.getUUID(), "Cooper Jack",
                    com.richardsenger.piratesnships.crew.hiring.CandidateKind.SAILOR, 0));
            h.assertTrue(r.done(), "hired: " + r.key());
            h.assertValueEqual(r.crew().outfit(), "villager_cooper_2", "in its look");
            h.assertValueEqual(r.crew().outfitTexture(), "villager_cooper_2", "the sheet it draws");
            Vec3 at = r.crew().position();
            Hiring.dismiss(p, r.crew());
            List<Sailor> back = h.getLevel().getEntitiesOfClass(Sailor.class, new AABB(at, at).inflate(0.5));
            h.assertValueEqual(back.size(), 1, "a plain sailor comes back");
            back.forEach(Sailor::discard);
            forget(h, f.port());
            h.succeed();
        });
    }

    /** Outside every port a sailor does not sign on. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9, batch = BATCH)
    public static void aSailorOutsideAPortDoesNotSignOn(GameTestHelper h) {
        ServerPlayer p = player(h, "armed_hiring_nowhere", 100);
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        Sailor sailor = h.spawnWithNoFreeWill(MobContent.SAILOR.get(), new BlockPos(4, 1, 4));
        h.assertValueEqual(SailorHiring.hire(p, sailor), SailorHiring.Talk.HIRE_REFUSED, "no port, no hire");
        h.assertTrue(sailor.isAlive(), "still here");
        h.assertValueEqual(Wallet.count(p), 100L, "nothing paid");
        h.succeed();
    }
}
