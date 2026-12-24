package com.goodcontent.machineparts;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(ManufacturingMod.ID)
public final class ManufacturingMod {
    public static final String ID = "machine_parts";
    public ManufacturingMod() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ManufacturingContent.ITEMS.register(bus);
        com.goodcontent.machineparts.integration.tconstruct.AdditionalMetalCasts.ITEMS.register(bus);
        com.goodcontent.machineparts.integration.plastics.PolymerFluids.register(bus);
        com.goodcontent.machineparts.recipe.ManufacturingRecipes.SERIALIZERS.register(bus);
        net.minecraftforge.common.crafting.CraftingHelper.register(new net.minecraft.resources.ResourceLocation(ID, "pneu_empty_tank"),
            com.goodcontent.machineparts.integration.pneutransfer.PneuTransferEmptyTankIngredient.SERIALIZER);
        if (net.minecraftforge.fml.ModList.get().isLoaded("pneumaticcraft")) {
            net.minecraftforge.common.crafting.CraftingHelper.register(new net.minecraft.resources.ResourceLocation(ID, "pneu_native_cost_bundle"),
                com.goodcontent.machineparts.integration.pneumatictools.PneuNativeCostBundleIngredient.SERIALIZER);
            net.minecraftforge.common.crafting.CraftingHelper.register(new net.minecraft.resources.ResourceLocation(ID, "pneu_prepared_drill_bit"),
                com.goodcontent.machineparts.integration.pneumatictools.PneuPreparedDrillBitIngredient.SERIALIZER);
            net.minecraftforge.common.crafting.CraftingHelper.register(new net.minecraft.resources.ResourceLocation(ID, "pneu_prepared_assembly"),
                com.goodcontent.machineparts.integration.pneumatictools.PneuPreparedAssemblyIngredient.SERIALIZER);
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded("sophisticatedstorage") || net.minecraftforge.fml.ModList.get().isLoaded("sophisticatedbackpacks")) {
            net.minecraftforge.common.crafting.CraftingHelper.register(new net.minecraft.resources.ResourceLocation(ID, "sophisticated_cost_bundle"),
                com.goodcontent.machineparts.integration.sophisticatedstorage.SophisticatedCostBundleIngredient.SERIALIZER);
        }
        var loaded = net.minecraftforge.fml.ModList.get();
        if (loaded.isLoaded("create")) com.goodcontent.machineparts.integration.createactors.CreateActorsBlocks.register(bus);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ManufacturingTooltips::append);
        if (loaded.isLoaded("create")) {
            com.goodcontent.machineparts.integration.create.KineticVariantBehaviour.register();
            com.goodcontent.machineparts.integration.createbulk.SteamVariantBehaviour.register();
            com.goodcontent.machineparts.integration.createfluids.FluidVariantBehaviour.register();
            if (loaded.isLoaded("createsifter")) com.goodcontent.machineparts.integration.create.KineticVariantBehaviour.registerSifter();
        }
        if (loaded.isLoaded("create") && loaded.isLoaded("createdieselgenerators"))
            bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                event.enqueueWork(com.goodcontent.machineparts.integration.diesel.DieselSchematic::register));
        if (loaded.isLoaded("compressedcreativity")) com.goodcontent.machineparts.integration.compressed.CompressedVariant.register();
        if (loaded.isLoaded("heat_pipes")) com.goodcontent.machineparts.integration.industrialheat.IndustrialHeatBridge.register();
        if (loaded.isLoaded("vs_clockwork")) com.goodcontent.machineparts.integration.clockwork.ClockworkPlacement.register();
        if (loaded.isLoaded("create"))
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addGenericListener(com.simibubi.create.content.kinetics.drill.DrillBlockEntity.class,
                com.goodcontent.machineparts.integration.create.CreateManufacturing::attach);
    }
}
