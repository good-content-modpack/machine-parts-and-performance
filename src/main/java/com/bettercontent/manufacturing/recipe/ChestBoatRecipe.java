package com.bettercontent.manufacturing.recipe;

import com.bettercontent.manufacturing.integration.boat.BoatSettings;
import com.bettercontent.manufacturing.persistence.SettingsNbt;
import com.google.gson.JsonObject;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

/** Keep the vanilla shapeless upgrade, including two interchangeable, potentially mixed bindings. */
public final class ChestBoatRecipe extends ShapelessRecipe {
    private ChestBoatRecipe(ShapelessRecipe base) {
        super(base.getId(), base.getGroup(), base.category(), base.getResultItem(RegistryAccess.EMPTY), base.getIngredients());
        if (getIngredients().size() != 4) throw new IllegalArgumentException("Expected boat, chest and two bindings");
    }

    @Override public RecipeSerializer<?> getSerializer() { return ManufacturingRecipes.CHEST_BOAT.get(); }
    @Override public boolean matches(CraftingContainer grid, Level level) {
        return super.matches(grid, level) && !assemble(grid, level.registryAccess()).isEmpty();
    }
    @Override public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
        ItemStack hull = ItemStack.EMPTY, first = ItemStack.EMPTY, second = ItemStack.EMPTY;
        boolean chest = false;
        for (int slot = 0; slot < grid.getContainerSize(); slot++) {
            var stack = grid.getItem(slot);
            if (stack.isEmpty()) continue;
            if (stack.is(Items.CHEST) && !chest) chest = true;
            else if (stack.getItem() instanceof BoatItem && hull.isEmpty()) hull = stack;
            else if (first.isEmpty()) first = stack;
            else if (second.isEmpty()) second = stack;
            else return ItemStack.EMPTY;
        }
        if (!chest || hull.isEmpty() || second.isEmpty()) return ItemStack.EMPTY;
        var result = super.assemble(grid, access);
        var output = ForgeRegistries.ITEMS.getKey(result.getItem());
        if (output == null) return ItemStack.EMPTY;
        try {
            SettingsNbt.write(result.getOrCreateTag(), BoatSettings.upgrade(output.toString(), hull, first, second));
            return result;
        } catch (IllegalArgumentException invalid) { return ItemStack.EMPTY; }
    }

    public static final class Serializer implements RecipeSerializer<ChestBoatRecipe> {
        private final ShapelessRecipe.Serializer vanilla = new ShapelessRecipe.Serializer();
        @Override public ChestBoatRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new ChestBoatRecipe(vanilla.fromJson(id, json));
        }
        @Override public ChestBoatRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            return new ChestBoatRecipe(vanilla.fromNetwork(id, buffer));
        }
        @Override public void toNetwork(FriendlyByteBuf buffer, ChestBoatRecipe recipe) {
            vanilla.toNetwork(buffer, recipe);
        }
    }
}
