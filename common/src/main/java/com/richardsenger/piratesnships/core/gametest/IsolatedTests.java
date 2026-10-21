package com.richardsenger.piratesnships.core.gametest;

import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * The GameTests that keep their declared batch whatever {@link BatchGrouping} would group them with (TST2): a whole
 * class ({@code c}) or some of its methods ({@code m}), each with the reason. Classes are named by their path below
 * the mod's root package ({@code ship.template.BrigGameTests}), since two classes may share a simple name.
 *
 * <p>The rule for an entry: a test that sails, moves or assembles a ship (ships drift past their cell, Sable splits
 * them, code finds ships level-wide), runs voyages, raids, squads or patrols, places structures or whole ports, spawns
 * mobs whose AI walks or targets beyond its cell, fires shots that leave the cell, queries entities, players or ships
 * level-wide, writes level-wide state (the clock, the weather, game rules, wind or sea-state holds, the port, captain
 * or harbor master registries, markets, factions, the scoreboard), or measures tick windows tightly. Tests that only
 * use blocks, block entities, mobs without AI and mock players inside their own cell share batches. Overriding config
 * is not a reason to be listed here: {@link BatchGrouping} groups those tests by their overrides.
 *
 * <p>Every class's tests were read once for this list on 2026-10-19 (1,514 tests). A new class that needs to run
 * alone either declares a batch of its own and is added here, or is caught by {@link OverrideScan}'s level-wide calls;
 * {@code IsolatedTestsTest} checks that every entry names an existing class and method.
 */
final class IsolatedTests {

    private static final Map<String, String> CLASSES = new HashMap<>();
    private static final Map<String, String> METHODS = new HashMap<>();
    private static final Map<String, String> SLOW = new HashMap<>();

    private IsolatedTests() {
    }

    /** Why this test must keep its declared batch, or null. {@code className} is the class's name below the root. */
    static @Nullable String reason(String className, String method) {
        String r = CLASSES.get(className);
        return r != null ? r : METHODS.get(className + "#" + method);
    }

    /** {@link #reason} for a class. */
    static @Nullable String reason(Class<?> testClass, String method) {
        return reason(name(testClass), method);
    }

    /** A class's name below the mod's root package. */
    static String name(Class<?> testClass) {
        String n = testClass.getName();
        String root = "com.richardsenger.piratesnships.";
        return n.startsWith(root) ? n.substring(root.length()) : n;
    }

    static Map<String, String> classes() {
        return Collections.unmodifiableMap(CLASSES);
    }

    static Map<String, String> methods() {
        return Collections.unmodifiableMap(METHODS);
    }

    /**
     * TST3, the slow lane: the tests whose batch takes more than a minute of an idle machine's suite however they are
     * batched (CPU on the server thread in one tick), {@code class#method} to the reason. Each also keeps its declared
     * batch (it is listed above, or {@link OverrideScan} keeps it), so its time is its own; {@code tools/gametest_batches.py}
     * reads this list ({@code slow(...)} entries) and reports these batches apart from the rest, and flags any other batch
     * over a minute. The suite runs them as before.
     */
    static Map<String, String> slow() {
        return Collections.unmodifiableMap(SLOW);
    }

    /** {@link #slow} for one test, or null. */
    static @Nullable String slowReason(String className, String method) {
        return SLOW.get(className + "#" + method);
    }

    private static void c(String className, String reason) {
        CLASSES.put(className, reason);
    }

    private static void slow(String className, String reason, String... methods) {
        for (String method : methods) SLOW.put(className + "#" + method, reason);
    }

    private static void m(String className, String reason, String... methods) {
        for (String method : methods) METHODS.put(className + "#" + method, reason);
    }

    static {
        m("audio.AudioGameTests", "Two tests assemble and roll ships",
                "rollingShipCreaks", "stillShipIsSilent");
        m("chart.ChartGameTests", "Some tests touch the port registry, chunk structure starts or a ship",
                "theStateCarriesPortsAndNeverOtherPlayers", "portsAppearOnceRevealed", "aWreckNearbyIsRevealed",
                "onlyTheOwnersChartShowsTheShip");
        m("combat.boarding.BoardingGameTests", "Ship tests assemble or move ships; crew members path with AI",
                "plankLaidFromAReachesBsDeck", "plankItemIsUsedUpLayingARun", "plankFromTheSideClimbsToAHigherDeck",
                "plankBreaksWhenTheHullsPart", "breakingAnySegmentBreaksTheRun",
                "plankIsRefusedWhenTheHullsAreFarApart", "plankOverOpenWaterIsRefused", "plankIsRefusedWhenDisabled",
                "gangwayFromAShipRampsUpOneBlockToAPier", "gangwayRampsUpTwoBlocksAndBreaksAcrossTheStep",
                "gangwayToAPierFourBlocksUpIsTooSteep", "gangwayWithAPostInTheWayIsBlocked",
                "gangwayFromAPierIsLaidInTheShipsPlot", "gangwayIsPickedUpFromThePierEnd",
                "gangwayAtAPierRidesOutAHeave", "gangwayAtAPierBreaksWhenTheShipDriftsOff",
                "gangwayFromAPierBreaksWhenTheShipHeavesPastBreakRise",
                "gangwayBetweenDocksIsPlainBlocksAndCrewWalkIt", "crewWalkAStraightBoardTwoUpOverSix");
        c("combat.boarding.order.BoardingOrderGameTests", "Every test assembles ships; AI crew, husks and pirates fight");
        m("combat.cannon.CannonCarriageGameTests", "One test holds an assembled hull's heel, one holds a dimension-wide storm",
                "aHeeledDeckRollsALooseGunToTheRail", "aStormShutsThePortsAndTheCaptainOpensThem");
        c("combat.cannon.CannonCrewGameTests", "Every test assembles a floating hull with crew and fires cannonballs");
        m("combat.cannon.CannonFollowUpGameTests", "One test changes the mobGriefing rule, hull tests use ships, a bouncing ball flies out",
                "withoutMobGriefingThePlankSurvives", "aPlankShotOutOfAHullDropsAPlankBesideTheShip",
                "aBallGrazingAHullBouncesOff", "aGrazingBallBouncesOffWithoutBreakingAnything");
        m("combat.cannon.CannonGameTests", "Ship tests assemble hulls",
                "ballBelowTheWaterlineHolesTheHullAndItFloods",
                "cannonOnAShipFiresFromItsWorldMuzzleWithTheShipsVelocity", "crewMemberFiresALoadedCannon");
        c("combat.cannon.CannonOrderGameTests", "Every test assembles a ship with crew; orders reach crew by radius");
        m("combat.cannon.CannonShotGameTests", "Sail, hull and crew-locker tests assemble ships",
                "chainShotTearsTheClothWithinTheRadiusAndTheSailDrawsLess",
                "withoutRiggingDamageChainShotTearsNoCloth", "tornClothMendsCellByCell", "chainShotBreachesNoHull",
                "grapeshotHitsTheMobsOnATargetDeckAndSparesTheFiringCrew",
                "crewLoadsThePreferredShotFromAMixedLocker", "crewLoadsBallsFromAMixedLockerByDefault",
                "crewLoadsWhateverShotTheLockerHolds");
        c("combat.cannon.npc.GunneryGameTests", "Two assembled ships; crews find targets within 64 blocks");
        m("combat.firearms.FirearmGameTests", "One test sets the level weather to rain",
                "rainMisfireClicksAndKeepsTheGunLoaded");
        m("combat.grapple.GrappleGameTests", "Ship tests assemble two hulls and haul them",
                "hookLatchesOntoAnotherShipsHull", "haulingPullsTheShipsTogetherAndStopsAtTheHoldDistance",
                "walkingBeyondTheRopeSnapsItAndReturnsTheHook", "hookOnTheThrowersOwnShipDoesNotLatchAndComesBack",
                "hookOnTheThrowersOwnShipLatchesWithoutHauling", "hookOnAWorldBlockFromAShipHaulsTheShipTowardIt",
                "hookPassingCloseToACleatLatchesOntoItsHorn", "ropeTiedToACleatHoldsTheShipNotThePlayer",
                "cleatsOffNeitherCatchNorTieOff");
        m("combat.grapple.GrappleHaulGameTests", "Quay tests assemble and haul a free-floating hull",
                "sneakingFreezesTheRopeAndBackingAwayHaulsTheShip", "withoutSneakTheRopePaysOutAndTheShipStays",
                "aPullAboveTheCapSlipsTheRope", "aRopeTiedToACleatIgnoresSneak", "haulingOffDoesNothing",
                "anAirbornePlayerIsPulledTowardTheHook", "withNoClimbRiseAHandHeldRopePullsThePlayerToTheHook",
                "haulingAndPullingDoNotInterfere", "aSwimmerBelowTheHullClimbsToTheDeck");
        m("combat.grapple.GrappleLaunchGameTests", "Rain weather, a 16-block lead-ball search and ring tests with ships",
                "aimedMusketFiresTheHookOnRelease", "rainMisfireKeepsTheHookInTheMusket",
                "hookPassingCloseToARingLatchesOntoIt", "ringLatchedHookHoldsWhereAPlainLatchSnaps",
                "ropeTiedToARingKeepsHaulingAfterThePlayerLetsGo");
        m("combat.grapple.GrappleSlideGameTests", "These assemble two ships",
                "fromTheCrowsNestTheThrowersOwnRopeIsNoClimb", "aSwimmerGrabsTheRopeMidwayAndSlidesToTheLowerShip",
                "sneakingLetsGoWhereThePlayerHangs", "releasingTheHookDropsTheRider",
                "aRopeLosingItsCleatDropsTheRider", "aLevelRopeCrawlsTowardTheHook",
                "aRopeFromTheMastTopToTheOwnDeckIsNoClimb", "disabledSlideRefusesTheRopeAndDropsRiders");
        m("combat.grapple.RopeSwingGameTests", "One test sails a ship at 4 m/s",
                "aPlayerHangingOverAShipsSideIsCarriedUnderWay");
        m("combat.melee.sound.MeleeSoundGameTests", "One test installs a global sound sink catching every sound",
                "soundsOffPlaysNothing");
        m("core.advancement.AdvancementGameTests", "Some tests assemble ships, hold wind or sea state, or edit the port registry",
                "assembleSetSailAndMakeWay", "aMinuteOfStormAboard", "everyPortKindVisited",
                "treasureDugAndWreckOpened", "escortQuestCompleted");
        c("core.perf.PerformanceGameTests", "The performance scene: ships, voyages, gunnery, sea state, wind; measures tick times");
        c("crew.galley.MealGameTests", "Sets the level day time; every test uses an assembled ship with crew");
        m("crew.hammock.HammockGameTests", "Others use an assembled ship, set day time or spawn AI crew",
                "hangsBetweenTwoFencePostsAndNotWithoutSupports", "whistleShowsCrewAndBunks",
                "hammockRuleAtNightAndDawn", "anOrderAtNightGetsTheSleeperUp", "disabledMoraleIsFrozen",
                "sleeperLiesAlongAWorldHammockAndWakesToLook", "sleeperLiesAlongTheHammockOnATurningShip");
        c("crew.hammock.PlayerSleepGameTests", "Sets level day time, skips the night, assembles and moves ships, checks level.players()");
        c("crew.hiring.HiringGameTests", "Assembles ships, registers ports in the global PortRegistry, writes hiring and market data");
        c("crew.lean.RailLeanGameTests", "Assembles ships; crew with AI walk; the lean reaches every ship of the level");
        c("crew.npc.CrewPoseGameTests", "Assembles ships; tight tick-margin timing checks");
        c("crew.upkeep.DesertionGameTests", "Moves the level clock, assembles ships, registers ports; desertion runs level-wide");
        c("crew.upkeep.UpkeepGameTests", "Moves the level clock for dawns, assembles ships, global ship upkeep and registry state");
        c("crew.walk.CrewWalkAvoidGameTests", "Assembles ships, crew with AI walk and path");
        c("crew.walk.CrewWalkGameTests", "Assembles ships, AI crew walking; meal and nightfall rules reach every ship");
        c("crew.walk.StationFacingGameTests", "Every test assembles a ship");
        m("hazards.HazardGameTests", "Ship and spawner tests leave their cell",
                "smallShipIsPulledTowardTheCentre", "heavyShipMovesLessThanALightOne",
                "setSailInsideAWaterspoutIsFurled", "spawnerPlacesWaterspoutsOnlyInThunderstorms",
                "disabledWaterspoutsDoNotForm");
        c("hazards.waves.WaveGameTests", "Level-wide sea-state holds, assembled ships, long tick-window measurements");
        c("hazards.waves.boats.BoatWaveGameTests", "Level-wide sea-state holds and test sea level; one test assembles a ship");
        m("law.MarketNoticeBoardGameTests", "One clears the global bounty board, one registers a port, one places a structure",
                "theLoadFollowsTheBountiesPostedThroughTheBackend", "aPortsQuestOffersArePostedOnItsBoard",
                "theMarketSquareCarriesTheBoard");
        m("law.NoticeBoardGameTests", "The names list is capped at 32 board-wide",
                "openingWithoutDoubloonsListsTheBounties");
        m("law.brig.BrigGameTests", "One prisoner pillager has AI and walks",
                "prisonerFollowsCaptor");
        m("law.brig.PrisonerInteractionGameTests", "The press-gang test assembles a ship and edits the ship registry",
                "pressGangOnTheOwnShipOnly");
        c("law.brig.ShipBrigGameTests", "Both tests assemble a ship");
        c("law.world.FlagWorldGameTests", "Assembles ships; navy and pirates with AI observe ships within 48 blocks");
        m("law.world.LawWorldGameTests", "The unwitnessed-theft check would see villagers from neighbouring cells",
                "takingFromChestUnseenOrFromOwnChestIsNoTheft");
        c("law.world.PlunderCrimeGameTests", "Opens global markets never removed; each test needs its own batch");
        c("law.world.PlunderNoticeGameTests", "Assembled ships observed by AI navy soldiers within the observe range");
        m("mob.MobGameTests", "AI duelists and musketeers, a ship, global debug, commands",
                "pirateDuelsAPlayerThroughTheMeleeEngine", "playerParryStaggersThePirate",
                "pirateFeintBaitsAnEarlyParry", "piratesHostileOffLeavesThePiratePassive",
                "piratesAndNavyFightEachOther", "pirateHitsAStandingPlayer", "pirateCatchesAPlayerWalkingAway",
                "pirateHitsAStrafingPlayer", "pirateHitsAKitingPlayer", "navySoldierShootsAWantedPlayer",
                "navySoldierReportsAimThenReload", "navySoldierIgnoresAnInnocentPlayer",
                "debugCommandTracesNearbyDuelists", "spawnCommandSpawnsTheAskedCount", "disabledTypeDisappears",
                "mobsOnADeckMoveWithTheShip");
        m("mob.SharkGameTests", "AI sharks target players or sailors",
                "sharkStaysInWaterAndCruises", "sharkSwimmingUpStopsUnderTheSurface", "sharkBitesASwimmingPlayer",
                "sharkBitesASwimmingSailor", "withTheToggleOffASharkIgnoresASailor",
                "frenzyChargesAWoundedSwimmerWithoutCircling", "sharkIgnoresAPlayerOnPlanksAboveTheWater",
                "sharkIgnoresAPlayerInABoat", "peacefulSharkStaysPassive", "strandedSharkTakesDamage",
                "strandedSharkFlopsBackIntoTheWater", "disabledSharkDisappearsAndCannotBeSpawned",
                "spawnCommandSpawnsSharksInTheWater");
        c("mob.captain.CaptainGameTests", "Writes the global captain and port registries; AI pirates, navy and players in duels");
        c("mob.harbor.HarborMasterGameTests", "Global harbor master and port registries; harbor masters with AI walk back to posts");
        c("mob.kraken.KrakenGameTests", "AI kraken targets ships and swimmers; assembled ships; level-wide entity queries");
        c("mob.kraken.ElderKrakenGameTests", "AI elder kraken grips a hull and the spawner places it; level-wide entity queries");
        m("mob.monsters.MonstersGameTests", "AI mobs, a ship, harbor masters and markets",
                "aZombieHuntsASailor", "withTheToggleOffAZombieIgnoresASailor", "anArmedCrewMemberFightsBack",
                "anUnarmedCrewMemberRuns", "aBlowFromAMonsterWakesASleeper",
                "piratesAndNavyFightBackAgainstMonsters", "onlyAMonsterAboardHuntsTheDeck",
                "theIslandFenceDoesNotFearPiratesTheVillageMasterDoes", "theFenceCanBeMadeToFearPirates");
        m("mob.pirate.PirateKindGameTests", "Musketeer and pistoleer target players, the command spawns AI pirates",
                "aMusketeerShootsAtTenBlocks", "aPistoleerFiresOnceThenClosesToMelee", "theSpawnCommandTakesAKind");
        m("mob.sailor.ArmedHiringGameTests", "The others assemble ships and register ports",
                "hiredArmedSailorKeepsWeaponAndLook", "anIslandPirateRecruitKeepsItsKindAndDismissalGivesItBack",
                "aHiredVillagerKeepsItsLook");
        c("mob.sailor.SailorArmingGameTests", "Every test spawns AI sailors that pick targets, flee or shoot");
        c("mob.seagull.SeagullGameTests", "AI seagulls fly beyond their cell; setDayTime and the weather level-wide; registers ports, assembles and moves a ship");
        c("mob.squad.SquadGameTests", "Places jigsaw navy outposts; squads patrol and walk with AI; husk attacker; queries navy across outpost box");
        c("mob.village.VillageLifeGameTests", "setDayTime level-wide; zombie with AI; registers port, ship assembly fixture; discards residents within 48 blocks");
        c("mob.watch.VillageWatchGameTests", "setDayTime level-wide; AI watchmen walk the streets and fight zombies, pirates and raiders; global watch registry");
        c("mob.village.VillageLifeLooksGameTests", "setDayTime level-wide; walking residents with AI; cleanUp discards all VillageResidents within 64 blocks");
        m("rpg.ReputationGameTests", "Most use off-level mock players and markets under random ids; hostility tests spawn AI mobs that target players",
                "pirateIgnoresALikedPlayerUntilAttacked", "pirateTargetsADislikedPlayer",
                "navySoldierAttacksAHatedPlayerWithoutABounty", "disabledReputationChangesNothing");
        m("rpg.career.CareerRewardsGameTests", "Mostly per-player state; shipyard test registers a port in the global PortRegistry",
                "outpostOrderNeedsACaptainAndIsDiscounted");
        m("rpg.career.HonorGameTests", "Each test uses its own name on the shared scoreboard and teams are never removed; ship test assembles a Sable ship",
                "namingAShipPutsTheOwnersTitleInFront");
        m("rpg.career.ShipGrantGameTests", "Redemptions assemble ships, scan SableShips.all level-wide and register ports; grant and full-pack tests are per-player",
                "captainRedeemsAtANavyOutpostDesk", "captainRedeemsAtANavyOfficer",
                "dreadCaptainRedeemsAtAPirateIsland", "noFreeBerthKeepsTheCommission", "disabledGrantsNothing");
        c("rpg.quest.CaptainHuntGameTests", "Global port registry, captain registry and bounties; hunt offers search for captains in reach");
        c("rpg.quest.QuestChartingGameTests", "World-sim voyages and lanes; Lanes.computeNext works through every queued pair; global port registry");
        c("rpg.quest.QuestGameTests", "Every test registers ports in global PortRegistry; generated offers depend on other ports and captains");
        c("rpg.quest.QuestSeaGameTests", "Materializes world-sim voyages into Sable ships, sinks/captures them; registers ports");
        m("sailing.SailingGameTests", "Wind sample check is read-only; the weather test changes level rain/thunder",
                "windFollowsLevelWeather");
        c("sailing.anchor.AnchorPhysicsGameTests", "Assembles and drives Sable hulls; holds the wind override; tight tick timing");
        c("sailing.ballast.BallastGameTests", "Assembles floating Sable hulls; measures pitch over tick windows");
        c("sailing.helm.HelmSteeringGameTests", "Every test assembles a Sable ship; some hold the level-wide wind override");
        c("sailing.oars.OarGameTests", "Assembles and rows ships; every test holds the wind override");
        m("sailing.rope.RopeLineGameTests", "Land rope tests stay in their own cell; three tests assemble Sable ships",
                "sameHeightCleatsAndARingOnAShipMakeLinesAndNoSail", "cleatOnLandAndCleatOnAShipAreRefused",
                "linesSurviveATurnedDisassemblyAndReassembly");
        m("sailing.ship.BoomGameTests", "Hand-sheeting test is on land; the other two assemble ships and set the wind override",
                "aBoomedSailDrivesOnBothTacksAndNotAback",
                "autoTrimSheetsTheBoomAndItGybesWhenTheWindCrossesTheStern");
        c("sailing.ship.HelmHandoverGameTests", "Assembles ships, Sable splits/new bodies, scans SableShips.all level-wide");
        m("sailing.ship.SailDyeGameTests", "Land sails and block entities stay in their own cell; one test assembles and disassembles a ship",
                "assemblyReefingAndDisassemblyKeepTheSailsLooks");
        c("sailing.ship.SailingGameTestsControls", "Every test assembles ships; wind overrides; level-wide-ish anchor entity query (48 radius)");
        c("sailing.ship.SailingGameTestsHeel", "Assembles and sails hulls under the level-wide wind override");
        m("sailing.ship.SailingGameTestsRigging", "Winch placement and state tests are local; one assembles and disassembles a ship",
                "turnedDisassemblyRefreshesHeadCloth");
        c("sailing.ship.SailingGameTestsShips", "Nearly all tests assemble and sail ships under the wind override; only a config test is on land");
        m("sailing.ship.SailingGameTestsStays", "Land stay test is local (config-batched); the other assembles a ship",
                "triangularSailOnAssembledShip");
        c("sailing.ship.SailingGameTestsTurning", "Sails ships in 160-block templates under the wind override; measures ticks");
        c("seachest.PaddleGameTests", "Every test sets the level-wide wind override; floating chests drift");
        m("seachest.SeaChestGameTests", "Block/entity tests stay in walled cells; drift test sets the wind override; deck test assembles a ship",
                "driftsEastInAWestWind", "onAShipDeckTheItemPlacesTheBlock");
        m("ship.assembly.AssemblyGameTests", "Gather-only tests are local; the rest assemble Sable ships; limit test sets global config directly",
                "hullAboveLimitIsRefused", "assemblyCreatesSubLevelAndShipData",
                "plotFreedThisTickKeepsChestContent", "plotFreedThisTickHasNoPhantomBlocks",
                "assemblyInWaterRestoresTheSea", "disassemblyPutsBlocksBackOnTheGrid", "yawedShipSnapsToQuarterTurn",
                "disassemblyRefusedWhileMoving", "disassemblyRefusedWhileTilted", "disassemblyRefusedWhenObstructed");
        c("ship.assembly.HelmReplaceGameTests", "Assembles ships, splits create bodies, scans SableShips.all; javadoc requires own batches");
        c("ship.assembly.RejoinGameTests", "Assembles ships, splits/rejoins bodies, scans SableShips.all; javadoc requires own batches");
        c("ship.assembly.SplitGameTests", "Every test assembles Sable ships and splits them; it finds ships level-wide (shipsHere) and changes the splitting setting");
        m("ship.decor.NameplateGameTests", "The row tests only place blocks; the others assemble and disassemble Sable ships",
                "namingAndRenamingAShipUpdatesItsNameplate", "plateHungOnANamedShipShowsItsName",
                "disassemblyClearsTheNameplate", "plateStaysEmptyWhenTheToggleIsOff",
                "theNameReachesTheRowsMasterAfterARename", "aSpruceNameBoardShowsTheNameInARowOfMixedWoods",
                "aRowSurvivesAssemblyAndATurnedDisassembly");
        m("ship.decor.flag.FlagGameTests", "Most are flagpole block-entity tests in the cell; one sets the dimension-wide wind and assembles a ship",
                "flagOnTurnedShipStreamsDownwind");
        m("ship.decor.flag.FlagStackGameTests", "Stacked-pole tests stay in the cell; one assembles a Sable ship",
                "aStackedPoleSurvivesAssemblyWithItsFlagAtTheHead");
        m("ship.decor.railing.BulwarkGameTests", "Cannonballs fly out of the cell to the east; one test assembles two ships",
                "aBulwarkedShipFloodsLikeARailedOne", "aCannonFiresThroughAGunPortAtEveryElevation",
                "aPlainBulwarkStopsTheBallAtEveryElevation", "wallsBlockBarrelCanBeTurnedOff");
        m("ship.decor.railing.RailingGameTests", "Cannon and swivel shots leave the cell; the gangway and assembly tests assemble ships",
                "aCannonFiresThroughAPortAtEveryElevation", "aPlainRailingStopsOnlyADepressedShot",
                "twoPortsInARowAreOneOpeningACannonFiresThroughTheSecond",
                "threePortsInARowHavePostsOnlyAtTheOuterEnds", "aSwivelGunSitsOnTheRailedEdge",
                "aGangwayFromAPortReachesAPier", "aRailingAssembledIntoAShipStaysAndIsSuperLight");
        m("ship.decor.railing.RailingGateGameTests", "Gate block tests are fine; two tests use a villager or crew member with AI and pathing",
                "crewPathThroughAnOpenGateOnly", "aPlankFromEitherSillOfAnOpenDoubleGateAndCrewCross");
        c("ship.decor.railing.RailingGrappleGameTests", "Every test assembles two Sable ships and hauls them with a grapple");
        c("ship.decor.flag.FlagBannerGameTests", "Assembles a ship under a customised flag and lets AI navy soldiers target the player");
        c("ship.hull.ShipStatusGameTests", "Every test assembles a ship; status is sent to players found level-wide");
        c("ship.hull.pump.PumpPatchGameTests", "Every test assembles a Sable ship in a basin");
        c("ship.hull.runtime.CompartmentStabilityGameTests", "Assembles ships; one test holds the sea state (level-wide)");
        c("ship.hull.runtime.DryHullGameTests", "Every test assembles Sable ships; othersIn queries ships and entities");
        m("ship.rigging.BoardingNetGameTests", "Land net tests are fine (the husk's goals are disabled); one test assembles a ship",
                "onAShipTheCrewPassesAndAZombieIsHeld");
        m("ship.rigging.RatlineFootGameTests", "Land tests are fine; the ship variants assemble ships, some sailing under way",
                "walksAlongTheRailFromALatchOnAStillShip", "walksAlongTheRailFromALatchUnderWay",
                "stepsInboardFromALatchOnAStillShip", "stepsInboardFromALatchUnderWay",
                "walksAroundAChainplateOnAStillShip", "walksAroundAChainplateUnderWay",
                "stepsInboardFromAChainplateOnAStillShip", "stepsInboardFromAChainplateUnderWay",
                "climbsFromTheRailTopUnderWay");
        m("ship.rigging.RatlineNetGameTests", "Land net tests are fine; the ship and crow's-nest tests assemble, sail or turn ships",
                "threeStrandsOnAShipAndAPlayerClimbsTheFill", "aFanSurvivesAssemblyAndATurnedDisassembly",
                "playerClimbsAVerticalNetOnAShip", "playerClimbsASixtyDegreeNetOnAShip",
                "playerClimbsAFortyFiveDegreeNetOnAShip", "playerClimbsANetOnAShipUnderWay",
                "playerClimbsANetOnATurningShip", "untrackedClimberKeepsUpWithAShipUnderWay",
                "untrackedClimberKeepsUpWithATurningShip", "playerClimbsOffASixtyDegreeNetOntoTheCrowsNest",
                "playerClimbsOffAVerticalNetOntoTheCrowsNest", "playerClimbsDownFromTheCrowsNest",
                "aNetSurvivesAssemblyAndATurnedDisassembly");
        m("ship.rigging.RatlineSheetGameTests", "Land latch tests are fine; the ship climbs assemble ships, some under way",
                "playerClimbsALatchedNetOnAStillShip", "playerClimbsALatchedNetOnAShipUnderWay",
                "untrackedClimberKeepsUpWithALatchedNetUnderWay");
        m("ship.rigging.RatlinesGameTests", "Placement and land climbing are fine; two tests assemble a hull in a basin",
                "playerClimbsAHungRunOnAShip", "playerClimbsASlopedRunOnAShip");
        c("ship.screen.ShipScreenGameTests", "Every test assembles or disassembles a ship with crew at the helm");
        c("ship.template.BrigGameTests", "Places and assembles big brig templates; sails, patrols with the navy, runs voyages, sets day time");
        c("ship.template.BrigTrimGameTests", "Places and assembles big brig templates, heels them and sails them");
        c("ship.template.SailPlanGameTests", "Places, assembles and sails every template under a level-wide wind override");
        c("ship.template.ShipNetClimbGameTests", "Places full sloop and brig templates (big structures) on land");
        c("ship.template.ShipOrderGameTests", "Registers ports (port registry), assembles ordered ships, places templates");
        c("ship.template.CutterGameTests", "Places and assembles cutter templates, sails them on both tacks, materialises navy patrols, orders at ports");
        c("ship.template.MerchantCogGameTests", "Places and assembles the cog, sails her against the sloop, materialises a convoy, orders at ports");
        m("ship.template.ShipTemplateGameTests", "Palette and unknown-template checks are pure; the others place or assemble a sloop larger than the template",
                "placeSloopFacingNorth", "placeAndAssembleSloopFacingEast", "placeAndAssembleBasicSloopFacingNorth",
                "obstructedPlacementRefuses");
        c("station.StationGameTests", "Assembled ships, crew with AI, sailing, wind override, level-wide queries for seats and orphans");
        c("station.capstan.CapstanGameTests", "Every test assembles a ship and uses crew who work the anchor");
        c("station.capstan.CapstanMotionGameTests", "Every test assembles a ship and drops or raises its anchor");
        c("station.helm.HelmStationGameTests", "Assembled ships sail and steer under a wind override");
        c("station.jobs.JobBoardGameTests", "Every test assembles the StationGameTests ship; the crew hoists sails");
        m("station.lookout.LookoutGameTests", "Two nest block tests are fine; the rest assemble ships, run voyages and convoys, scan entities",
                "lookoutKeepsWatchUnderAPole", "crewMemberKeepsWatchInTheNest", "sharkIsCalledOnce",
                "anAcaciaNestSightsAShark", "playerInTheNestIsTold", "npcMerchantIsCalledOnceWithItsBearing",
                "renownedShipIsCalledByName", "callReachesNestAndDeckWithoutChat",
                "crewLookoutCallsThePlayersAboard", "sightingIsCalledAgainCloserOrLater",
                "isMannedByASeatedLookoutOrAPlayerInTheNest", "switchedOffLookoutCallsNothing",
                "silentLookoutTellsNobody", "sharkBeyondTheRangeIsNotCalled", "forgottenSharkIsCalledAgain");
        c("station.pump.PumpOrderGameTests", "Assembles ships; crew is spawned and ordered to pump");
        c("station.winch.WinchOrderGameTests", "Assembles ships; crew is spawned and sails are hoisted");
        m("survival.SurvivalGameTests", "Cold tests change their area's biome; shipDeckProtects assembles a ship",
                "coldWaterFreezesAndHurts", "meterThawsOutOfColdWater", "boatProtects", "leatherArmourProtects",
                "warmEffectProtects", "creativePlayersDoNotFreeze", "warmWaterDoesNotFreeze", "shipDeckProtects",
                "disabledColdWaterDoesNotFreeze");
        m("trade.TradeGameTests", "Most use UUID-unique markets; one adds ports to the level-wide PortRegistry",
                "contractsNameTheirDestinationByName");
        c("trade.cargo.CargoWeightGameTests", "Every test assembles floating Sable ships");
        m("trade.desk.HarborDeskGameTests", "Others touch PortRegistry, set the global static port locator, or check refresh within a tick window",
                "theDeskTitleIsThePortsName", "placedDeskBindsThroughThePortLocator",
                "openSessionsRefreshAndCloseEndsOne");
        c("trade.fees.FeesGameTests", "Assembles and anchors Sable ships, registers ports in PortRegistry, DockingFees.check scans level-wide");
        m("world.NavyOutpostGameTests", "Placing the outpost registers a port and spawns a navy garrison, and opens the sky",
                "outpostFacesTheSeaToTheNorthWithItsGarrison", "outpostTurnsToTheSeaToTheEastWithItsGarrison",
                "outpostBlockEntitiesSurviveTheWorldgenPromotion");
        m("world.PirateIslandGameTests", "Camp placement registers a port and harbor master and seeds from the level seed and absolute chunk",
                "islandCampFacesTheSeaWithJettyTreasureAndFence");
        m("world.WorldGameTests", "Village placement registers ports and harbor master; reinstalls the global desk locator",
                "villageFacesTheSeaToTheNorth", "villageTurnsToTheSeaToTheEast");
        c("world.port.PortNameGameTests", "Registers ports; assertNamed checks name uniqueness across the whole PortRegistry");
        m("world.port.ShipSpotGameTests", "The others register ports, deliver/assemble ships, query SableShips.all",
                "shallowBerthDeliversFartherOut", "spotCommandNamesTheSpot", "noDeepWaterRefuses",
                "aBrigNeedsDeeperWaterThanASloop");
        m("world.structure.OutpostLayoutGameTests", "Placed tests build 160-block outposts, register ports, spawn garrisons",
                "navyOutpostPlaced1", "navyOutpostPlaced2", "navyOutpostPlaced3");
        c("world.structure.PileFootingsGameTests", "buildSea writes 2 blocks past the cell edge, over the barrier");
        c("world.structure.TerraformGameTests", "Plans and places whole ports on synthetic coasts; registers ports; writes region dumps");
        c("world.structure.HillGameTests", "Plans and places whole ports on a synthetic hill coast; registers ports; writes region dumps");
        m("world.structure.PortTerrainGameTests", "Bumpy-shore tests place whole ports and register them",
                "villageOnBumpySnowyShore", "islandOnBumpySnowyShore", "outpostOnBumpySnowyShore");
        m("world.structure.StructureLayoutGameTests", "Placed tests build islands on 160 beaches and register ports",
                "pirateIslandPlaced1", "pirateIslandPlaced2", "pirateIslandPlaced3");
        c("world.treasure.TreasureMapGameTests", "Registers test ports with treasure sites in the level-wide PortRegistry; maps bind to the nearest site anywhere");
        c("world.village.BerthDepthGameTests", "Places a whole village, registers a port, delivers and assembles a brig");
        c("world.village.HarbourGameTests", "Plans towns and villages with their harbour fronts and places whole ones on 160 and 224 "
                + "beaches; registers ports, spawns residents, writes region dumps");
        c("world.village.LighthouseGameTests","Plans villages and places whole ones on 160 beaches; registers ports, spawns residents, writes region dumps");
        c("world.village.RoadEndGameTests", "Plans villages on a beach with a pond or a lake and places one on a 160 beach; registers a port, "
                + "spawns residents, writes a region dump");
        m("world.village.VillageLayoutGameTests", "Placed tests build villages, register ports, spawn harbor master",
                "villagePlaced1", "villagePlaced2", "villagePlaced3");
        // TST3: the slow lane (see slow()); each keeps its own batch so its minutes stay its own
        m("world.structure.RealCoastGameTests", "Plans every smoke-seed port site on the overworld noise: minutes of one tick's CPU",
                "smokeSeedPortsKeepTheirPieces", "smokeSeedSitesSearch");
        slow("world.structure.RealCoastGameTests", "147 sites planned twice (STR8 and STR9 rules) on the seed's noise; "
                + "about 28,000 noise cells sampled once each (SeedTerrain)", "smokeSeedPortsKeepTheirPieces");
        slow("world.structure.RealCoastGameTests", "36 site searches (a scored lattice of 49 points each) and plans on the seed's "
                + "noise; about 23,000 noise cells sampled once each (SeedTerrain)", "smokeSeedSitesSearch");
        // WG7: both grids' sites searched on the seed's noise
        m("world.structure.PortDensityGameTests", "Searches the ports within 4,000 blocks, twice (two grids), on the overworld noise: minutes of one tick's CPU",
                "smokeSeedPortDensity");
        slow("world.structure.PortDensityGameTests", "two grids, about 250 site searches each (a scored lattice of 49 points) "
                + "on the seed's noise (SeedTerrain)", "smokeSeedPortDensity");
        // TST3: the town placements (STR11) had joined the world module's batch
        m("world.village.VillageLayoutGameTests", "Placed tests build towns on 224 beaches, register ports, place every resident",
                "townPlaced1", "townPlaced2", "townPlaced3");
        c("worldsim.captain.CaptainVoyageGameTests", "Materializes captain voyages and ships, bounties, captain registry");
        c("worldsim.faction.FactionGameTests", "Global per-world faction state; javadoc says each test needs its own batch");
        c("worldsim.materialize.ArmedShipGameTests", "Materializes armed ships and patrols with crews");
        c("worldsim.materialize.LaneVoyageGameTests", "Lane convoys sail ships; adds ports to PortRegistry");
        c("worldsim.materialize.MaterializeGameTests", "Materializes, sinks and captures voyage ships; world-sim state");
        c("worldsim.navy.NavyGameTests", "Navy patrols hunt and fire at ships; world-sim state");
        c("worldsim.raid.RaidGameTests", "Raids land raiders; changes global faction tension and raid data");
        c("worldsim.voyage.VoyageGameTests", "Registers ports, runs world-sim voyages and lanes, iterates Voyages.active level-wide");
        // LANE2: lanes on the smoke seed's terrain, read from its noise in one tick
        c("worldsim.lane.TerrainLaneGameTests", "Searches smoke-seed lanes on height cells read from the overworld noise: "
                + "a minute or more of one tick's CPU");
        slow("worldsim.lane.TerrainLaneGameTests", "Floods a 333,000-cell closed sea on the seed's terrain (about 200,000 columns "
                + "sampled from the noise)", "villagesTheBiomeMapSeparatedAreApartForBoats");
        slow("worldsim.lane.TerrainLaneGameTests", "An 8,000-block lane and a separate-seas verdict on the seed's terrain",
                "laneOnePairsOnHeightCells");
    }
}
