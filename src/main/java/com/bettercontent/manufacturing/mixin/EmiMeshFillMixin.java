package com.bettercontent.manufacturing.mixin;

import com.bettercontent.manufacturing.recipe.PartVariantRecipe;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import dev.emi.emi.registry.EmiRecipeFiller;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/** EMI can count four handles but select the same two-handle material stack four times. */
@Mixin(value = EmiRecipeFiller.class, remap = false)
abstract class EmiMeshFillMixin {
    @Inject(method = "getStacks", at = @At("RETURN"), cancellable = true)
    private static <T extends AbstractContainerMenu> void manufacturing$fillMesh(
            StandardRecipeHandler<T> handler, EmiRecipe page, AbstractContainerScreen<T> screen, int amount,
            CallbackInfoReturnable<List<ItemStack>> result) {
        if (result.getReturnValue() != null || amount < 1 || handler == null
                || !(page.getBackingRecipe() instanceof PartVariantRecipe mesh)
                || !mesh.function().equals("better_manufacturing:sifter/frame")
                || mesh.getWidth() != 3 || mesh.getHeight() != 3) return;
        var menu = screen.getMenu();
        var targets = handler.getCraftingSlots(page, menu);
        var player = Minecraft.getInstance().player;
        if (player == null || targets.size() < 9) return;

        // Plan one complete craft on copies. EMI still performs the actual transfer.
        var stock = handler.getInputSources(menu).stream().distinct().filter(slot -> slot.hasItem()
                && slot.mayPickup(player)).map(slot -> slot.getItem().copy()).toList();
        var desired = new ArrayList<ItemStack>(9);
        for (var ingredient : mesh.getIngredients()) {
            var target = targets.get(desired.size());
            if (target == null || ingredient.isEmpty()) return;
            var source = stock.stream().filter(stack -> !stack.isEmpty() && ingredient.test(stack)
                    && target.mayPlace(stack)).findFirst().orElse(null);
            if (source == null) return;
            desired.add(source.split(1));
        }
        result.setReturnValue(desired);
    }
}
