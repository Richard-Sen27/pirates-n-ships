package com.richardsenger.piratesnships.combat.cannon;

import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import com.richardsenger.piratesnships.ship.decor.wood.WoodRecipe;
import com.richardsenger.piratesnships.ship.decor.wood.WoodFamily;
import com.richardsenger.piratesnships.Constants;
import com.google.gson.JsonObject;
import com.richardsenger.piratesnships.combat.content.CombatContent;
import com.richardsenger.piratesnships.core.datagen.DataContributions;
import com.richardsenger.piratesnships.core.datagen.ModelContext;
import com.richardsenger.piratesnships.station.order.WhistleOrder;
import com.richardsenger.piratesnships.station.order.WhistleOrders;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.data.models.blockstates.PropertyDispatch;
import net.minecraft.data.models.blockstates.Variant;
import net.minecraft.data.models.blockstates.VariantProperties;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

/**
 * Datagen of the cannon (docs/design.md §8.2): block states (P2; the models are hand-made, F7g), loot, tags, physical weight,
 * recipe and lang. Called from {@code CannonModule.gatherData}.
 */
public final class CannonData {

    /** CAN5: the subtitle of the carriage's wheels. */
    static final String WHEELS_SUBTITLE = "subtitles." + com.richardsenger.piratesnships.Constants.MOD_ID + ".cannon.wheels";

    static final String IRON = "minecraft:block/anvil";
    /** The carriage of an empty gun (the master's block model) and with the rammer (powder and loaded), WOOD4 parents. */
    static final ResourceLocation CARRIAGE_MODEL = Constants.id("block/cannon_carriage");
    static final ResourceLocation CARRIAGE_RAMMER_MODEL = Constants.id("block/cannon_carriage_rammer");
    /** The elevation wedge the barrel renderer draws (one child per wood). */
    public static final ResourceLocation QUOIN_MODEL = Constants.id("block/cannon_quoin");
    /** The whole gun, the items' parent (barrel, quoin and carriage, with the display entries). */
    static final ResourceLocation ITEM_MODEL = Constants.id("block/cannon");
    /** The rear half: a particle-only model, shared by every member (nothing of the rear is drawn). */
    static final ResourceLocation REAR_MODEL = Constants.id("block/cannon_rear");
    /** WOOD4: every cannon, the selector of the cannon's Sable weight. */
    public static final TagKey<Block> CANNONS = TagKey.create(Registries.BLOCK, Constants.id("cannons"));

    private CannonData() {
    }

    public static void gather(DataContributions data) {
        WoodFamily<CannonBlock> cannons = CannonContent.CANNONS;
        // CAN5: the wheels while a gun is moved; vanilla wood steps as a placeholder, played low
        data.sounds(s -> s.event(CannonContent.WHEELS).subtitle(WHEELS_SUBTITLE)
                .sounds("minecraft:step/wood1", "minecraft:step/wood2", "minecraft:step/wood3", "minecraft:step/wood4",
                        "minecraft:step/wood5", "minecraft:step/wood6"));
        data.lang(lang -> {
            lang.add(WHEELS_SUBTITLE, "Gun carriage rumbles");
            cannons.lang(lang, "Cannon"); // WOOD4: "Dark Oak Cannon" (the legacy cannon), "Cherry Cannon", ...
            lang.add(CannonContent.CANNONBALL.get().getDescriptionId(), "Cannonball")
                    .item(CannonContent.CHAIN_SHOT, "Chain Shot")
                    .item(CannonContent.GRAPESHOT, "Grapeshot");
            for (CannonService.Outcome o : CannonService.Outcome.values()) {
                if (o == CannonService.Outcome.FIRED) continue; // MSG1: the shot says it all, no line
                lang.add(o.key(), switch (o) {
                    case POWDER_IN -> "Powder in: now load the shot";
                    case BALL_IN -> "Loaded: empty hand to fire";
                    case NEEDS_POWDER_FIRST -> "Powder first, then the shot";
                    case ALREADY_POWDERED -> "Powder is in: now load the shot";
                    case ALREADY_LOADED -> "Already loaded: empty hand to fire";
                    case RELOADING -> "The barrel is still hot: %s s";
                    case AIMED -> "Elevation: %s°";
                    case FIRED -> throw new IllegalStateException("no line for a shot");
                    case NOT_LOADED -> "Not loaded: powder first, then shot";
                    case DISABLED -> "Cannons are disabled on this server";
                    case NOT_A_CANNON -> "That is not a cannon";
                    case SHOT_DISABLED -> "This shot is disabled on this server";
                    case NOT_RUN_OUT -> "The gun has not been run out";
                    case PORT_CLOSED -> "The gun port is closed";
                    case LASHED -> "The gun is lashed";
                    case ALREADY_LASHED -> "The gun is already lashed";
                    case UNLASHED -> "Lashing cast off";
                    case NOT_LASHED -> "No rope on this gun";
                    case TRAINED_LEFT -> "Trained %s° to the left";
                    case TRAINED_RIGHT -> "Trained %s° to the right";
                    case CENTRED -> "Trained straight out";
                    case TRAVERSE_LIMIT -> "The gun cannot turn further";
                    case SHOT_BLOCKED -> "The shot would hit the hull";
                    case HOLDING -> "Walk to move the gun";
                    case HELD_FAST -> "The gun is lashed";
                    case RUN_OUT -> "The gun is run out";
                    case BREECHING_OFF -> "Breeching cast off";
                    case HANDLING_OFF -> "Guns cannot be moved by hand here";
                });
            }
            // CAN4a: the captain's gun port order (whistle and helm screen)
            lang.add(WhistleOrder.PORTS.nameKey(), "Gun ports")
                    .add(WhistleOrder.PORTS.descriptionKey(), "Close the gun ports, or open them for action if they are closed")
                    .add(WhistleOrders.KEY_PORTS_CLOSED, "The crew closes the gun ports")
                    .add(WhistleOrders.KEY_PORTS_OPENED, "The crew opens the gun ports")
                    .add(WhistleOrders.KEY_NO_PORTS, "No gun stands behind a gun port");
            // the crew order (G13); the whistle entry's lang is the station module's
            CannonStation.CannonOrder fire = CannonStation.CannonOrder.FIRE;
            lang.add(fire.nameKey(), "fire the cannons")
                    .add(fire.nothingToDoKey(), "The gun is not loaded, captain!")
                    .add(fire.unableKey(), "This gun won't fire, captain!");
            // crew loading (C9): the order, and its whistle entry (next to "Fire!", whose lang is the station module's)
            CannonStation.CannonOrder load = CannonStation.CannonOrder.LOAD;
            lang.add(load.nameKey(), "load the guns")
                    .add(load.nothingToDoKey(), "The gun is already loaded, captain!")
                    .add(load.unableKey(), "No powder and shot nearby, captain!")
                    .add(WhistleOrder.LOAD.nameKey(), "Load!")
                    .add(WhistleOrder.LOAD.descriptionKey(), "Crew at the guns load them from powder and shot nearby");
            // NPC gunnery (WS4a): the order and its whistle entry
            CannonStation.CannonOrder atWill = CannonStation.CannonOrder.FIRE_AT_WILL;
            lang.add(atWill.nameKey(), "fire at will")
                    .add(WhistleOrder.FIRE_AT_WILL.nameKey(), "Fire at will")
                    .add(WhistleOrder.FIRE_AT_WILL.descriptionKey(),
                            "Gun crews aim and fire at hostile ships in their arc until you release the crew");
        });
        data.models(CannonData::models);
        data.itemTags(tags -> tags.tag(CannonContent.CANNON_SHOT).add(CombatContent.CANNONBALL.get(),
                CannonContent.CHAIN_SHOT.get(), CannonContent.GRAPESHOT.get()));
        cannons.loot(data, CannonData::masterOnly);
        data.blockTags(tags -> {
            cannons.tag(tags, BlockTags.MINEABLE_WITH_PICKAXE, CANNONS);
            // what a ball may destroy where it is not part of a ship (ship blocks always break, see CannonRules)
            tags.tag(CannonContent.BREAKABLE).addTag(BlockTags.PLANKS).addTag(BlockTags.LOGS).addTag(BlockTags.WOOL)
                    .addTag(BlockTags.WOODEN_SLABS).addTag(BlockTags.WOODEN_STAIRS).addTag(BlockTags.WOODEN_FENCES)
                    .addTag(BlockTags.WOODEN_DOORS).addTag(BlockTags.WOODEN_TRAPDOORS).addTag(BlockTags.FENCE_GATES);
            tags.tag(CannonContent.PROOF).add(Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN).addTag(BlockTags.WITHER_IMMUNE);
        });
        // Sable physics (refs/sable/wiki/Block Physics Properties.md): an iron barrel on a wooden carriage, heavy (4 in
        // all; Sable's #sable:light planks weigh 0.5). The entry is per block id, so each of the two halves gets half:
        // mass 2 and a quarter block of volume. WOOD4: the entry keeps its file (cannon) and selects every member through
        // the family's tag (a mod wood's member as an optional entry; Sable's loader reads no load conditions).
        physics(data, CannonContent.CANNON.id(), "#" + CANNONS.location(), 2.0, 0.25);
        // WOOD4: the carriage from that wood's stripped log and planks (was any log and planks)
        cannons.recipe(data, WoodRecipe.shaped(RecipeCategory.COMBAT, 1, "NIN", "LPL")
                .define('N', WoodRecipe.item(Items.IRON_INGOT)).define('I', WoodRecipe.item(Items.IRON_BLOCK))
                .define('L', WoodRecipe.strippedLog()).define('P', WoodRecipe.planks())
                .group(Constants.MOD_ID + ":cannon").unlockedBy("has_iron_block", WoodRecipe.item(Items.IRON_BLOCK)));
        // CAN3: two balls' worth of iron on a chain; a canvas bag (string) of iron nuggets
        data.recipes(out -> {
            ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, CannonContent.CHAIN_SHOT.get(), 2)
                    .pattern("ICI")
                    .define('I', Items.IRON_INGOT).define('C', Items.CHAIN)
                    .unlockedBy("has_chain", InventoryChangeTrigger.TriggerInstance.hasItems(Items.CHAIN))
                    .save(out, CannonContent.CHAIN_SHOT.id());
            ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, CannonContent.GRAPESHOT.get(), 2)
                    .pattern("NSN").pattern("NNN").pattern("NNN")
                    .define('N', Items.IRON_NUGGET).define('S', Items.STRING)
                    .unlockedBy("has_iron_nugget", InventoryChangeTrigger.TriggerInstance.hasItems(Items.IRON_NUGGET))
                    .save(out, CannonContent.GRAPESHOT.id());
        });
    }

    static void physics(DataContributions data, ResourceLocation id, double mass, double volume) {
        physics(data, id, id.toString(), mass, volume);
    }

    /** The Sable entry {@code id} for {@code selector} (a block id, or {@code #} and a tag). */
    static void physics(DataContributions data, ResourceLocation id, String selector, double mass, double volume) {
        data.json(PackOutput.Target.DATA_PACK, "physics_block_properties", id, () -> {
            JsonObject properties = new JsonObject();
            properties.addProperty("sable:mass", mass);
            properties.addProperty("sable:volume", volume);
            JsonObject json = new JsonObject();
            json.addProperty("selector", selector);
            json.addProperty("priority", 1001);
            json.add("properties", properties);
            return json;
        });
    }

    /** Like vanilla's bed loot: only the master (front) half drops the cannon, so breaking either half yields one. */
    private static LootTable.Builder masterOnly(Block block) {
        return LootTable.lootTable().withPool(LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0f))
                .add(LootItem.lootTableItem(block).when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
                        .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(CannonBlock.PART, CannonPart.FRONT))))
                .when(ExplosionCondition.survivesExplosion()));
    }

    private static void models(ModelContext m) {
        cannons(m);
        // ART15: hand-made 3D item models (art/models/chain_shot.bbmodel, grapeshot.bbmodel), so datagen writes none
        m.handMadeItem(CannonContent.CHAIN_SHOT.get());
        m.handMadeItem(CannonContent.GRAPESHOT.get());
    }

    static VariantProperties.Rotation yRotation(Direction d) {
        return switch (d) {
            case EAST -> VariantProperties.Rotation.R90;
            case SOUTH -> VariantProperties.Rotation.R180;
            case WEST -> VariantProperties.Rotation.R270;
            default -> VariantProperties.Rotation.R0;
        };
    }

    /**
     * The two-block cannon (P2, models F7g, split by CAN2): the master (front) shows the carriage across both blocks
     * (the hand-made {@code cannon_carriage}, with the rammer leaning on it once powder is in {@code cannon_carriage_rammer},
     * from the carriage groups of art/models/cannon*.bbmodel, muzzle to the north, model z 0..32); the barrel and the quoin
     * are drawn by {@code client/CannonBarrelRenderer} at the elevation. The rear half shows nothing ({@code cannon_rear},
     * generated: only a particle texture, one model for every member). Turned by {@link CannonBlock#FACING} (north is
     * unrotated). The whole gun ({@code cannon}: barrel, quoin and carriage, with display entries that fit it into the
     * slot) is the items' parent.
     *
     * <p>WOOD4: the carriage models, the quoin and the item use the wood variables, so every wood gets its children
     * ({@code block/<wood>_cannon_carriage}, {@code _carriage_rammer}, {@code _cannon_quoin} for the renderer, and the
     * item model); the iron barrels stay one model each.
     */
    private static void cannons(ModelContext m) {
        WoodFamily<CannonBlock> cannons = CannonContent.CANNONS;
        m.models().accept(REAR_MODEL, () -> {
            JsonObject textures = new JsonObject();
            textures.addProperty("particle", IRON);
            JsonObject json = new JsonObject();
            json.add("textures", textures);
            return json;
        });
        cannons.childModels(m, CARRIAGE_MODEL);
        cannons.childModels(m, CARRIAGE_RAMMER_MODEL);
        cannons.childModels(m, QUOIN_MODEL);
        cannons.itemModels(m, ITEM_MODEL);
        // CAN3: the loaded shot changes nothing in the look (the barrel's renderer shows the load)
        cannons.forEach((wood, block) -> {
            PropertyDispatch.C4<Direction, CannonLoad, CannonPart, ShotKind> dispatch =
                    PropertyDispatch.properties(CannonBlock.FACING, CannonBlock.LOAD, CannonBlock.PART, CannonBlock.SHOT);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (CannonLoad load : CannonLoad.values()) {
                    for (ShotKind shot : ShotKind.values()) {
                        ResourceLocation front = WoodFamily.child(wood, load == CannonLoad.EMPTY ? CARRIAGE_MODEL : CARRIAGE_RAMMER_MODEL);
                        dispatch.select(d, load, CannonPart.FRONT, shot, Variant.variant().with(VariantProperties.MODEL, front)
                                .with(VariantProperties.Y_ROT, yRotation(d)));
                        dispatch.select(d, load, CannonPart.REAR, shot, Variant.variant().with(VariantProperties.MODEL, REAR_MODEL)
                                .with(VariantProperties.Y_ROT, yRotation(d)));
                    }
                }
            }
            m.blockStates().accept(MultiVariantGenerator.multiVariant(block).with(dispatch));
        });
    }
}
