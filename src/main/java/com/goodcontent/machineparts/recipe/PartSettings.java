package com.goodcontent.machineparts.recipe;

import com.goodcontent.machineparts.api.MachineSettings;
import com.goodcontent.machineparts.persistence.SettingsNbt;
import com.goodcontent.machineparts.tconstruct.NativePartRates;
import com.goodcontent.machineparts.tconstruct.NativePartCapture;
import com.goodcontent.machineparts.tconstruct.NativePartRates.Measure;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.TierSortingRegistry;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;
import java.util.*;

/** Used only during recipe calculation. Runtime machines never consult material data. */
public final class PartSettings {
    private PartSettings() {}
    public static MachineSettings bake(String output, String function, Map<String, ItemStack> inputs) {
        return NativePartCapture.bake(function, inputs, () -> bakeResult(output, function, inputs));
    }
    private static MachineSettings bakeResult(String output, String function, Map<String, ItemStack> inputs) {
        // Family recipes share the shaped-result codec; each owner validates its own
        // output, part roles and native property envelope. No runtime material lookup.
        switch (function) {
            case "machine_parts:minecraft/boat": return com.goodcontent.machineparts.integration.boat.BoatSettings.hull(output, inputs);
            case "machine_parts:sifter/machine": return com.goodcontent.machineparts.integration.sifter.SifterFrameSettings.bake(output, function, inputs);
            case "machine_parts:create/field_work", "machine_parts:create/rolling": return com.goodcontent.machineparts.integration.createactors.CreateActorsPartSettings.bake(output, function, inputs);
            case "machine_parts:createbulk/crushing_wheel", "machine_parts:createbulk/weighted_ejector", "machine_parts:createbulk/steam_engine": return com.goodcontent.machineparts.integration.createbulk.BulkPartSettings.bake(output, function, inputs);
            case "machine_parts:create/fluid_envelope", "machine_parts:create/fluid_transfer": return com.goodcontent.machineparts.integration.createfluids.FluidPartSettings.bake(output, function, inputs);
            case "machine_parts:industrialheat/thermal": return com.goodcontent.machineparts.integration.industrialheat.IndustrialHeatSettings.bake(output, function, inputs);
            case "machine_parts:rail_beetle/drives", "machine_parts:rail_beetle/modules": return com.goodcontent.machineparts.integration.railbeetle.RailBeetlePartSettings.bake(output, function, inputs);
            case "machine_parts:pneupressure/compression", "machine_parts:pneupressure/pressure", "machine_parts:pneupressure/rotation", "machine_parts:pneupressure/valve_blank": return com.goodcontent.machineparts.integration.pneupressure.PneupressureSettings.bake(output, function, inputs);
            case "machine_parts:pneuprocess/chemistry", "machine_parts:pneuprocess/vacuum_thermal": return com.goodcontent.machineparts.integration.pneuprocess.PneuProcessSettings.bake(output, function, inputs);
            case "machine_parts:pneumaticcraft/drilling": return com.goodcontent.machineparts.integration.pneumatictools.PneumatictoolsSettings.bake(output, function, inputs);
            case "machine_parts:pneumaticcraft/fluid_transfer": return com.goodcontent.machineparts.integration.pneutransfer.PneuTransferSettings.bake(output, function, inputs);
            case "machine_parts:compressedcreativity/blower", "machine_parts:compressedcreativity/mesh", "machine_parts:compressedcreativity/conversion", "machine_parts:compressedcreativity/pressure_tube": return com.goodcontent.machineparts.integration.compressed.CompressedSettings.bake(output, function, inputs);
            case "machine_parts:createdieselgenerators/engines": return com.goodcontent.machineparts.integration.diesel.DieselSettings.bake(output, function, inputs);
            case "machine_parts:powergrid/heating", "machine_parts:powergrid/motors", "machine_parts:powergrid/generation": return com.goodcontent.machineparts.integration.powergrid.PowergridPartSettings.bake(output, function, inputs);
            case "machine_parts:ae2/precision", "machine_parts:alexscaves/quarry_work", "machine_parts:rats/quarry_work": return com.goodcontent.machineparts.integration.precisionquarry.PrecisionQuarrySettings.bake(output, function, inputs);
            case "machine_parts:bees/separation", "machine_parts:bees/gyrofuge/speed", "machine_parts:bees/gyrofuge/efficiency", "machine_parts:bees/gyrofuge/extraction", "machine_parts:bees/gyrofuge/processing": return com.goodcontent.machineparts.integration.bees.BeesPartSettings.bake(output, function, inputs);
            case "machine_parts:sophisticatedstorage/hopper": return com.goodcontent.machineparts.integration.sophisticatedstorage.HopperEngineering.bake(output, function, inputs);
            case "machine_parts:prettypipes/extraction", "machine_parts:prettypipes/speed", "machine_parts:prettypipes/pressurizer": return com.goodcontent.machineparts.recipe.PrettyPipesSettings.bake(output, function, inputs);
            case "machine_parts:littlelogistics/propulsion", "machine_parts:littlelogistics/transfer": return com.goodcontent.machineparts.integration.littlelogistics.LittleLogisticsSettings.bake(output, function, inputs);
            case "machine_parts:trackwork/running_gear": return com.goodcontent.machineparts.integration.trackwork.TrackworkSettings.bake(output, function, inputs);
            case "machine_parts:clockwork/gas_engine": return com.goodcontent.machineparts.integration.clockwork.ClockworkItemApplication.gasEngine(output, inputs);
            case "machine_parts:clockwork/gas_thermal", "machine_parts:clockwork/flight_actuators",
                "machine_parts:clockwork/reactionwheel_prep": return com.goodcontent.machineparts.integration.clockwork.ClockworkPartSettings.bake(output, function, inputs);
            case "machine_parts:eureka/engine": return com.goodcontent.machineparts.integration.eureka.EurekaEngineSettings.bake(output, function, inputs);
            default: break;
        }
        boolean cutter = function.equals("machine_parts:create/cutting") || function.equals("machine_parts:create/sawing");
        boolean screen = function.equals("machine_parts:sifter/frame");
        boolean airflow = function.equals("machine_parts:create/airflow");
        boolean fourParts = screen || (airflow && output.equals("create:propeller"));
        // Native head mining speed describes working plates and blades; handle mining speed
        // describes motion throughput, while handle durability supplies pump pressure.
        Measure measure = switch (function) {
            case "machine_parts:sifter/frame", "machine_parts:create/mixing" -> Measure.HANDLE_MINING_SPEED;
            case "machine_parts:create/pumping" -> Measure.HANDLE_DURABILITY;
            case "machine_parts:create/pressing", "machine_parts:create/milling",
                "machine_parts:create/airflow" -> Measure.HEAD_MINING_SPEED;
            default -> null;
        };
        if (!cutter && measure == null) throw new IllegalArgumentException("Unsupported variant function");
        if (!MaterialRegistry.isFullyLoaded()) throw new IllegalArgumentException("Material data not loaded");
        if ((!fourParts && inputs.size() != 1) || (fourParts && !inputs.keySet().equals(Set.of("north", "east", "south", "west"))))
            throw new IllegalArgumentException("Wrong variant parts");
        var labels = new LinkedHashMap<String, String>(); double rate = 1.5; String tier = null;
        var registry = MaterialRegistry.getInstance();
        for (var entry : inputs.entrySet()) {
            var stack = entry.getValue();
            var itemId = ForgeRegistries.ITEMS.getKey(stack.getItem());
            if (itemId == null) throw new IllegalArgumentException("Unknown ingredient");
            // A configured native component contributes its already baked properties, never its original parts.
            if (!(stack.getItem() instanceof ToolPartItem part)) {
                var tag = stack.getTag();
                var settings = SettingsNbt.read(tag, itemId.toString());
                if (!(function.equals("machine_parts:create/mixing") && itemId.toString().equals("create:whisk"))
                    && !(airflow && itemId.toString().equals("create:propeller")))
                    throw new IllegalArgumentException("Not a compatible configured component");
                // Only a genuinely unconfigured native part uses the baseline. A malformed,
                // oversized or wrong-output record cannot be laundered into a newly baked machine.
                if (settings == null && tag != null && tag.contains(SettingsNbt.KEY))
                    throw new IllegalArgumentException("Invalid configured component settings");
                // A configured whisk/propeller must carry its own native work property;
                // otherwise a wrong-family envelope could be laundered into a new craft.
                if (settings != null && !settings.properties().keySet().equals(Set.of(airflow ? "airflow" : "work_rate")))
                    throw new IllegalArgumentException("Wrong configured component rating");
                rate = Math.min(rate, settings == null ? 1 : settings.rate());
                if (settings == null) labels.put(entry.getKey(), itemId.toString());
                else settings.materials().forEach((role, label) -> labels.put(entry.getKey() + "_" + role, label));
                continue;
            }
            var material = part.getMaterial(stack);
            if (!part.canUseMaterial(material.getId())) throw new IllegalArgumentException("Part cannot use material");
            String materialId = material.toString(); labels.put(entry.getKey(), materialId);
            if (cutter) {
                var required = function.endsWith("sawing") ? Set.of("tconstruct:small_blade", "tconstruct:broad_blade") : Set.of("tconstruct:pick_head");
                if (!required.contains(itemId.toString())) throw new IllegalArgumentException("Wrong cutter shape");
                var stats = registry.<HeadMaterialStats>getMaterialStats(material.getId(), HeadMaterialStats.ID).orElseThrow(() -> new IllegalArgumentException("No head stats"));
                rate = Math.min(rate, NativePartRates.relative(part, stack, Measure.HEAD_MINING_SPEED));
                var name = TierSortingRegistry.getName(stats.tier());
                if (name == null) throw new IllegalArgumentException("Unknown native tier");
                tier = name.toString();
            } else {
                String required = airflow ? "tconstruct:small_blade" : screen || function.endsWith("mixing") || function.endsWith("pumping") ? "tconstruct:tool_handle" : "tconstruct:large_plate";
                if (!itemId.toString().equals(required)) throw new IllegalArgumentException("Wrong working part shape");
                rate = Math.min(rate, NativePartRates.relative(part, stack, measure));
            }
        }
        return new MachineSettings(output, Map.of(airflow ? "airflow" : function.endsWith("pumping") ? "pressure" : "work_rate", rate), labels, tier);
    }
}
