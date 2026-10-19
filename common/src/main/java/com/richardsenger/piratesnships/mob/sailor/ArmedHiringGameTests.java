package com.richardsenger.piratesnships.mob.sailor;

import com.richardsenger.piratesnships.Constants;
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
