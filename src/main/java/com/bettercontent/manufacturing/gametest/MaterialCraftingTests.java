package com.bettercontent.manufacturing.gametest;

import com.bettercontent.manufacturing.ManufacturingMod;
import com.bettercontent.manufacturing.persistence.BuildNbt;
import com.bettercontent.manufacturing.persistence.SettingsNbt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockSourceImpl;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BoatDispenseItemBehavior;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import com.bettercontent.manufacturing.recipe.*;
import com.bettercontent.manufacturing.tconstruct.NativeParts;
import com.google.gson.JsonParser;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.gametest.*;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.recipe.partbuilder.PartRecipe;

@GameTestHolder(ManufacturingMod.ID)
@PrefixGameTestTemplate(false)
public final class MaterialCraftingTests {
    private static CraftingContainer grid() {
        return new TransientCraftingContainer(new AbstractContainerMenu(null, 0) {
            @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(Player player) { return true; }
        }, 3, 3);
    }
    private static ItemStack head() {
        var part = (ToolPartItem) ForgeRegistries.ITEMS.getValue(new ResourceLocation("tconstruct", "pick_head"));
        return part.withMaterial(new MaterialId("tconstruct:iron"));
    }
    private static MaterialShapedRecipe recipe(int count) {
        String json = """
            {"type":"better_manufacturing:material_shaped","pattern":["PC"],
             "key":{"P":{"item":"tconstruct:pick_head"},"C":{"item":"minecraft:cobblestone"}},
             "result":{"item":"minecraft:furnace","count":COUNT},"function":"better_manufacturing:fixture",
             "transfers":[{"role":"head","slot":0}]}
            """.replace("COUNT", Integer.toString(count));
        return ManufacturingRecipes.SHAPED.get().fromJson(new ResourceLocation("better_manufacturing:fixture"), JsonParser.parseString(json).getAsJsonObject());
    }
    @GameTest(template = "empty")
    public static void boatPartsSurviveUpgradeAndPlacement(GameTestHelper helper) {
        var level = helper.getLevel();
        var access = level.registryAccess();
        var handle = (ToolPartItem) ForgeRegistries.ITEMS.getValue(new ResourceLocation("tconstruct:tool_handle"));
        var binding = (ToolPartItem) ForgeRegistries.ITEMS.getValue(new ResourceLocation("tconstruct:tool_binding"));
        var wood = new MaterialId("tconstruct:wood");
        var iron = new MaterialId("tconstruct:iron");
        var recipe = ManufacturingRecipes.VARIANT.get().fromJson(new ResourceLocation("minecraft:oak_boat"), JsonParser.parseString("""
            {"pattern":["H H","PHP","PPP"],"key":{"H":{"item":"tconstruct:tool_handle"},"P":{"item":"minecraft:oak_planks"}},
             "result":{"item":"minecraft:oak_boat"},"function":"better_manufacturing:minecraft/boat",
             "parts":[{"role":"port","slot":0},{"role":"starboard","slot":2},{"role":"brace","slot":4}]}
            """).getAsJsonObject());
        var grid = grid();
        for (int i = 0; i < 9; ++i) if (i != 1) grid.setItem(i, i == 0 || i == 2 || i == 4
            ? handle.withMaterial(wood) : new ItemStack(Items.OAK_PLANKS));
        helper.assertTrue(recipe.matches(grid, level) && SettingsNbt.read(recipe.assemble(grid, access).getTag(), "minecraft:oak_boat")
            .properties().get("durability") == 1.0, "Wood handles must craft at baseline");
        grid.setItem(4, handle.withMaterial(iron));
        var hull = recipe.assemble(grid, access);
        var saved = SettingsNbt.read(hull.getTag(), "minecraft:oak_boat");
        var rate = saved.properties().get("durability");
        helper.assertTrue(Math.abs(rate - 3.1 / 3) < 1e-6 && saved.materials().get("brace").equals("tconstruct:iron"), "Mixed hull wrong");
        var upgrade = ManufacturingRecipes.CHEST_BOAT.get();
        var id = new ResourceLocation("minecraft:oak_chest_boat");
        var chest = upgrade.fromJson(id, JsonParser.parseString("""
            {"ingredients":[{"item":"minecraft:oak_boat"},{"item":"minecraft:chest"},
              {"item":"tconstruct:tool_binding"},{"item":"tconstruct:tool_binding"}],"result":{"item":"minecraft:oak_chest_boat"}}
            """).getAsJsonObject());
        var buffer = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            upgrade.toNetwork(buffer, chest);
            chest = upgrade.fromNetwork(id, buffer);
        } finally { buffer.release(); }
        grid = grid();
        grid.setItem(8, binding.withMaterial(wood));
        grid.setItem(1, binding.withMaterial(iron));
        grid.setItem(5, new ItemStack(Items.CHEST));
        grid.setItem(6, new ItemStack(Items.OAK_BOAT));
        helper.assertTrue(chest.matches(grid, level) && SettingsNbt.read(chest.assemble(grid, access).getTag(), id.toString())
            .properties().get("durability") == 1.0, "Legacy hull upgrade changed baseline");
        grid.getItem(6).getOrCreateTag().putString(SettingsNbt.KEY, "invalid");
        helper.assertTrue(!chest.matches(grid, level), "Malformed hull upgraded");
        grid.setItem(6, hull.copy());
        var upgraded = chest.assemble(grid, access);
        var settings = SettingsNbt.read(upgraded.getTag(), id.toString());
        helper.assertTrue(chest.matches(grid, level) && settings.properties().equals(saved.properties())
            && settings.materials().entrySet().containsAll(saved.materials().entrySet()) && settings.materials().size() == 5,
            "Chest upgrade lost settings");
        grid.setItem(1, binding.withMaterial(wood));
        grid.setItem(8, binding.withMaterial(iron));
        helper.assertTrue(ItemStack.isSameItemSameTags(upgraded, chest.assemble(grid, access)), "Shapeless order changed binding identity");

        var water = new BlockPos(2, 1, 2);
        helper.setBlock(water, Blocks.WATER);
        var player = helper.makeMockSurvivalPlayer();
        var pos = helper.absolutePos(water);
        player.moveTo(pos.getX() + .5, pos.getY() + 1.2, pos.getZ() + .5, 0, 90);
        player.setItemInHand(InteractionHand.MAIN_HAND, hull);
        hull.use(level, player, InteractionHand.MAIN_HAND);
        var boats = helper.getEntities(EntityType.BOAT, water, 3);
        helper.assertTrue(boats.size() == 1 && boats.get(0).getPersistentData().getCompound("better_manufacturing:boat")
            .getDouble("durability") == rate, "Hand placement lost rating");
        boats.get(0).discard();
        helper.setBlock(water.north(), Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.SOUTH));
        new BoatDispenseItemBehavior(Boat.Type.OAK, true).execute(new BlockSourceImpl(level, helper.absolutePos(water.north())), upgraded);
        var vessels = helper.getEntities(EntityType.CHEST_BOAT, water, 3);
        helper.assertTrue(vessels.size() == 1, "Chest boat did not dispense");
        var restored = new ChestBoat(level, 0, 0, 0);
        restored.load(vessels.get(0).saveWithoutId(new CompoundTag()));
        var record = restored.getPersistentData().getCompound("better_manufacturing:boat");
        helper.assertTrue(record.getDouble("durability") == rate && record.getCompound("materials").size() == 5,
            "Dispenser placement or entity reload lost boat settings");
        vessels.get(0).discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void explicitSubassemblyTransfers(GameTestHelper helper) {
        var serializer = ManufacturingRecipes.SHAPED.get();
        var sourceRecipe = serializer.fromJson(new ResourceLocation("better_manufacturing:subassembly_fixture"), JsonParser.parseString("""
            {"type":"better_manufacturing:material_shaped","pattern":["PP"],
             "key":{"P":{"item":"tconstruct:pick_head"}},"result":{"item":"minecraft:furnace"},
             "function":"better_manufacturing:fixture","qualifications":["test:fixture_access"],
             "transfers":[{"role":"head","slot":0},{"role":"support","slot":1}]}
            """).getAsJsonObject());
        var input = grid(); input.setItem(0, head()); input.setItem(1, head());
        input.getItem(1).getOrCreateTag().putInt("BetterContentJackhammerWear", 7);
        var source = sourceRecipe.assemble(input, helper.getLevel().registryAccess());
        String upgradedJson = """
            {"type":"better_manufacturing:material_shaped","pattern":["FC"],
             "key":{"F":{"item":"minecraft:furnace"},"C":{"item":"minecraft:cobblestone"}},
             "result":{"item":"minecraft:smoker"},"function":"better_manufacturing:fixture_upgrade",
             "transfers":[{"role":"cutter","slot":0,"source_role":"head","source_function":"better_manufacturing:fixture"},
                          {"role":"brace","slot":0,"source_role":"support","source_function":"better_manufacturing:fixture"}],
             "qualification_transfers":[{"slot":0,"qualification":"test:fixture_access"}]}
            """;
        var json = JsonParser.parseString(upgradedJson).getAsJsonObject();
        var upgraded = serializer.fromJson(new ResourceLocation("better_manufacturing:upgrade_fixture"), json);
        var shifted = grid(); shifted.setItem(7, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)); shifted.setItem(8, source);
        var result = upgraded.assemble(shifted, helper.getLevel().registryAccess());
        helper.assertTrue(!result.isEmpty(), "Explicit mirrored subassembly transfer failed");
        var before = BuildNbt.read(source.getTag(), "minecraft:furnace", "better_manufacturing:fixture").build();
        var after = BuildNbt.read(result.getTag(), "minecraft:smoker", "better_manufacturing:fixture_upgrade").build();
        helper.assertTrue(after.components().get("cutter").equals(before.components().get("head"))
            && after.components().get("brace").equals(before.components().get("support")) && after.qualifications().equals(before.qualifications()), "Subassembly lost quantities, original wear or access identity");
        var buffer = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            serializer.toNetwork(buffer, upgraded);
            var copy = serializer.fromNetwork(upgraded.getId(), buffer);
            helper.assertTrue(ItemStack.isSameItemSameTags(copy.assemble(shifted, helper.getLevel().registryAccess()), result), "Network subassembly bindings changed");
        } finally { buffer.release(); }
        json.getAsJsonArray("transfers").remove(1);
        helper.assertTrue(serializer.fromJson(upgraded.getId(), json).assemble(shifted, helper.getLevel().registryAccess()).isEmpty(), "Subassembly silently lost an unaccounted component");
        json = JsonParser.parseString(upgradedJson).getAsJsonObject(); json.remove("qualification_transfers");
        helper.assertTrue(serializer.fromJson(upgraded.getId(), json).assemble(shifted, helper.getLevel().registryAccess()).isEmpty(), "Subassembly silently lost progression identity");
        source.getOrCreateTag().putString("Inventory", "preserve");
        helper.assertTrue(upgraded.assemble(shifted, helper.getLevel().registryAccess()).isEmpty() && source.getTag().contains("Inventory"), "Subassembly erased unsupported inventory metadata");
        helper.succeed();
    }
    @GameTest(template = "empty")
    public static void mirroredOffsetCrafting(GameTestHelper helper) {
        var recipe = recipe(1); var grid = grid();
        grid.setItem(4, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)); grid.setItem(5, head());
        NativeParts.read(grid.getItem(5));
        helper.assertTrue(recipe.matches(grid, helper.getLevel()), "Mirrored shifted recipe did not match");
        ItemStack preview = recipe.assemble(grid, helper.getLevel().registryAccess());
        ItemStack actual = recipe.assemble(grid, helper.getLevel().registryAccess());
        helper.assertTrue(ItemStack.isSameItemSameTags(preview, actual), "Preview differs from actual build");
        var build = BuildNbt.read(actual.getTag(), "minecraft:furnace", "better_manufacturing:fixture");
        helper.assertTrue(build.valid() && build.build().components().get("head").materialVariant().equals("tconstruct:iron"), "Material was not transferred from explicit mirrored slot");
        helper.assertTrue(!grid.getItem(5).hasTag() || !grid.getItem(5).getTag().contains(BuildNbt.KEY), "Craft preview mutated input");
        helper.succeed();
    }
    @GameTest(template = "empty")
    public static void batchAndUnrelatedNbt(GameTestHelper helper) {
        var grid = grid(); grid.setItem(0, head()); grid.setItem(1, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE));
        var output = recipe(2).assemble(grid, helper.getLevel().registryAccess());
        var build = BuildNbt.read(output.getTag(), "minecraft:furnace", "better_manufacturing:fixture");
        helper.assertTrue(output.getCount() == 2 && build.build().components().get("head").materialQuanta() == 90
            && !build.build().components().get("head").wholePart(), "Batch manufactured two refundable whole heads");
        grid.getItem(0).getOrCreateTag().putInt("BetterContentJackhammerWear", 7);
        helper.assertTrue(recipe(2).assemble(grid, helper.getLevel().registryAccess()).isEmpty(), "Stateful component duplicated through batch output");
        var worn = recipe(1).assemble(grid, helper.getLevel().registryAccess());
        helper.assertTrue(!worn.isEmpty() && BuildNbt.read(worn.getTag(), "minecraft:furnace", "better_manufacturing:fixture").build()
            .components().get("head").retainedData().get("better_manufacturing:source_part_tag").contains("BetterContentJackhammerWear:7"), "Existing wear lost");
        grid.getItem(0).getOrCreateTag().putString("UnrelatedInventory", "must not copy");
        helper.assertTrue(recipe(1).assemble(grid, helper.getLevel().registryAccess()).isEmpty(), "Unreviewed metadata accepted");
        helper.assertTrue(grid.getItem(0).getTag().contains("UnrelatedInventory"), "Rejected craft erased input data");
        helper.succeed();
    }
    @GameTest(template = "empty")
    public static void recipeNetworkRoundTrip(GameTestHelper helper) {
        var base = recipe(1);
        var original = new MaterialShapedRecipe(base.base(), base.function(), base.transfers(), java.util.Set.of("test:fixture_access"));
        var buffer = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            ManufacturingRecipes.SHAPED.get().toNetwork(buffer, original);
            var copy = ManufacturingRecipes.SHAPED.get().fromNetwork(original.getId(), buffer);
            var grid = grid(); grid.setItem(0, head()); grid.setItem(1, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE));
            var expected = original.assemble(grid, helper.getLevel().registryAccess());
            helper.assertTrue(!expected.isEmpty() && ItemStack.isSameItemSameTags(expected, copy.assemble(grid, helper.getLevel().registryAccess())), "Network recipe lost transfers");
        } finally { buffer.release(); }
        helper.succeed();
    }
    @GameTest(template = "empty")
    public static void nativeStatsAndBoundedMetadata(GameTestHelper helper) {
        var wood = com.bettercontent.manufacturing.tconstruct.TinkersStats.read(new MaterialId("tconstruct:wood"));
        var iron = com.bettercontent.manufacturing.tconstruct.TinkersStats.read(new MaterialId("tconstruct:iron"));
        var handleKey = new com.bettercontent.manufacturing.api.MaterialEngineeringProfile.Stat("tconstruct:handle", "mining_speed",
            com.bettercontent.manufacturing.api.MaterialEngineeringProfile.Semantics.ADDITIVE_MODIFIER);
        var headKey = new com.bettercontent.manufacturing.api.MaterialEngineeringProfile.Stat("tconstruct:head", "mining_speed",
            com.bettercontent.manufacturing.api.MaterialEngineeringProfile.Semantics.BASE);
        // Core loads upstream wood (head present); wave-two native profiles override it
        // with the pack's wood head=null. Iron has both roles in either data set.
        helper.assertTrue(wood.containsKey(handleKey) && iron.containsKey(handleKey)
            && iron.containsKey(headKey) && iron.get(headKey) > 0
            && !handleKey.equals(headKey), "Native stat roles conflated");
        helper.assertTrue(handleKey.relative(wood.get(handleKey), wood.get(handleKey)) == 1,
            "Reference handle lost its base multiplier");
        helper.assertTrue(com.bettercontent.manufacturing.tconstruct.TinkersStats.read(new MaterialId("better_manufacturing:unknown")).isEmpty(), "Unknown material gained fallback stats");
        var input = head(); var nested = new net.minecraft.nbt.CompoundTag();
        for (int i = 0; i < 10; i++) { var parent = new net.minecraft.nbt.CompoundTag(); parent.put("child", nested); nested = parent; }
        input.getOrCreateTag().put("display", nested);
        boolean rejected = false;
        try { NativeParts.read(input); } catch (IllegalArgumentException tooDeep) { rejected = true; }
        helper.assertTrue(rejected && input.getTag().contains("display"), "Nested metadata was accepted or erased");
        helper.succeed();
    }
    @GameTest(template = "empty")
    public static void shapelessBindingsAndAccess(GameTestHelper helper) {
        var json = JsonParser.parseString("""
            {"type":"better_manufacturing:material_shapeless","ingredients":[{"item":"minecraft:cobblestone"},{"item":"tconstruct:pick_head"}],
             "result":{"item":"minecraft:furnace"},"function":"better_manufacturing:fixture",
             "transfers":[{"role":"head","ingredient":1}],"qualifications":["test:fixture_access"]}
            """).getAsJsonObject();
        var serializer = ManufacturingRecipes.SHAPELESS.get();
        var recipe = serializer.fromJson(new ResourceLocation("better_manufacturing:shapeless_fixture"), json);
        var grid = grid(); grid.setItem(8, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)); grid.setItem(2, head());
        var before = grid.getItem(2).copy();
        var result = recipe.assemble(grid, helper.getLevel().registryAccess());
        var decoded = BuildNbt.read(result.getTag(), "minecraft:furnace", "better_manufacturing:fixture");
        helper.assertTrue(!result.isEmpty() && decoded.valid() && decoded.build().qualifications().equals(java.util.Set.of("test:fixture_access")), "Shapeless recipe failed to bind ingredient/access");
        helper.assertTrue(ItemStack.isSameItemSameTags(before, grid.getItem(2)), "Shapeless preview modified input");
        var buffer = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            serializer.toNetwork(buffer, recipe);
            var copy = serializer.fromNetwork(recipe.getId(), buffer);
            helper.assertTrue(ItemStack.isSameItemSameTags(result, copy.assemble(grid, helper.getLevel().registryAccess())), "Shapeless network lost provenance/access");
        } finally { buffer.release(); }
        grid.getItem(2).getOrCreateTag().putString("UnreviewedInventory", "keep");
        helper.assertTrue(recipe.assemble(grid, helper.getLevel().registryAccess()).isEmpty() && grid.getItem(2).getTag().contains("UnreviewedInventory"), "Unsafe shapeless metadata accepted/erased");
        json.getAsJsonArray("ingredients").set(0, JsonParser.parseString("{\"item\":\"tconstruct:pick_head\"}"));
        var transfers = json.getAsJsonArray("transfers");
        transfers.add(JsonParser.parseString("{\"role\":\"other_head\",\"ingredient\":0}"));
        recipe = serializer.fromJson(recipe.getId(), json);
        grid.clearContent(); grid.setItem(0, head());
        grid.setItem(1, ((ToolPartItem) head().getItem()).withMaterial(new MaterialId("tconstruct:wood")));
        helper.assertTrue(recipe.assemble(grid, helper.getLevel().registryAccess()).isEmpty(), "Ambiguous material/role assignment was guessed");
        grid.setItem(1, head());
        result = recipe.assemble(grid, helper.getLevel().registryAccess());
        helper.assertTrue(!result.isEmpty() && BuildNbt.read(result.getTag(), "minecraft:furnace", "better_manufacturing:fixture").build().components().size() == 2,
            "Identical provenance permutations did not match");
        helper.succeed();
    }
    @GameTest(template = "empty")
    public static void pinnedPartCosts(GameTestHelper helper) {
        for (var entry : NativeParts.COSTS.entrySet()) {
            var id = new ResourceLocation("tconstruct", "tools/parts/builder/" + entry.getKey());
            var recipe = helper.getLevel().getRecipeManager().byKey(id).orElseThrow();
            helper.assertTrue(recipe instanceof PartRecipe && ((PartRecipe) recipe).getCost() == entry.getValue(), "Pinned part cost drift: " + id);
        }
        helper.succeed();
    }
}
