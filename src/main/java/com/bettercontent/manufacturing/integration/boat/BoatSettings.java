package com.bettercontent.manufacturing.integration.boat;

import com.bettercontent.manufacturing.api.MachineSettings;
import com.bettercontent.manufacturing.api.NumericInputs;
import com.bettercontent.manufacturing.persistence.SettingsNbt;
import com.bettercontent.manufacturing.tconstruct.NativePartCapture;
import com.bettercontent.manufacturing.tconstruct.NativePartRates;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;
import slimeknights.tconstruct.tools.stats.HandleMaterialStats;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public final class BoatSettings {
    private BoatSettings() {}
    private static final NativePartRates.Measure DURABILITY = NativePartRates.Measure.HANDLE_DURABILITY;
    private static final String PROPERTY = "durability";
    private static final String PLACED = "better_manufacturing:boat";

    private static MaterialVariantId material(ItemStack stack, String shape) {
        if (!(stack.getItem() instanceof ToolPartItem part) || !MaterialRegistry.isFullyLoaded()
            || !shape.equals(String.valueOf(ForgeRegistries.ITEMS.getKey(part))))
            throw new IllegalArgumentException("Expected " + shape);
        var id = part.getMaterial(stack);
        if (!part.canUseMaterial(id.getId())) throw new IllegalArgumentException("Unsupported boat part material");
        return id;
    }

    private static double durability(MaterialId id) {
        return MaterialRegistry.getInstance().<HandleMaterialStats>getMaterialStats(id, HandleMaterialStats.ID)
            .orElseThrow(() -> new IllegalArgumentException("Missing handle stats: " + id)).durability();
    }

    /** Called inside PartSettings' native capture. Wood, not iron, is the existing boat baseline. */
    public static MachineSettings hull(String output, Map<String, ItemStack> inputs) {
        if (!inputs.keySet().equals(Set.of("port", "starboard", "brace")) || !MaterialRegistry.isFullyLoaded())
            throw new IllegalArgumentException("Expected three boat handles");
        double wood = durability(new MaterialId("tconstruct:wood"));
        double sum = 0;
        var labels = new HashMap<String, String>();
        for (var entry : inputs.entrySet()) {
            var stack = entry.getValue();
            var id = material(stack, "tconstruct:tool_handle");
            labels.put(entry.getKey(), id.toString());
            double selected = durability(id.getId());
            NativePartCapture.record(stack, DURABILITY, selected, wood);
            sum += NativePartRates.derive(DURABILITY, selected, wood);
        }
        return new MachineSettings(output, Map.of(PROPERTY, sum / 3), labels, null);
    }

    /** Binding stats are empty in TCon. Preserve their identities but inherit the actual hull rating. */
    public static MachineSettings upgrade(String output, ItemStack hull, ItemStack first, ItemStack second) {
        var id = output.replace("_chest_", "_");
        if (!id.equals(String.valueOf(ForgeRegistries.ITEMS.getKey(hull.getItem()))))
            throw new IllegalArgumentException("Wrong hull for chest boat");
        var source = SettingsNbt.read(hull.getTag(), id);
        if (hull.hasTag() && hull.getTag().contains(SettingsNbt.KEY) && source == null)
            throw new IllegalArgumentException("Invalid hull settings");
        var labels = new HashMap<String, String>();
        if (source != null) labels.putAll(source.materials());
        String a = material(first, "tconstruct:tool_binding").toString();
        String b = material(second, "tconstruct:tool_binding").toString();
        labels.put("binding_a", a.compareTo(b) <= 0 ? a : b);
        labels.put("binding_b", a.compareTo(b) <= 0 ? b : a);
        var properties = source == null ? Map.of(PROPERTY, 1.0) : source.properties();
        var inputs = new NumericInputs("better_manufacturing:minecraft/chest_boat", Map.of(), Map.of("hull", properties));
        return new MachineSettings(output, properties, labels, null, inputs);
    }

    /** Forge saves this small projection with the entity. No live stat reads on damage or load. */
    public static void place(Boat boat, ItemStack stack) {
        if (boat.level().isClientSide || (boat.getType() != EntityType.BOAT && boat.getType() != EntityType.CHEST_BOAT)) return;
        var settings = SettingsNbt.read(stack.getTag(), String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem())));
        if (settings == null || !settings.properties().containsKey(PROPERTY)) return;
        var record = new CompoundTag();
        record.putDouble(PROPERTY, settings.properties().get(PROPERTY));
        var labels = new CompoundTag();
        settings.materials().forEach(labels::putString);
        record.put("materials", labels);
        boat.getPersistentData().put(PLACED, record);
    }
}
