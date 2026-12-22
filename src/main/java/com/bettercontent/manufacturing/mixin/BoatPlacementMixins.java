package com.bettercontent.manufacturing.mixin;

import com.bettercontent.manufacturing.integration.boat.BoatSettings;
import net.minecraft.core.BlockSource;
import net.minecraft.core.dispenser.BoatDispenseItemBehavior;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Attach before insertion and stack shrink, without taking over the vanilla spawn call. */
public final class BoatPlacementMixins {
    private BoatPlacementMixins() {}

    @Mixin(BoatItem.class)
    public static abstract class Hand {
        @ModifyVariable(method = "use", at = @At("STORE"), ordinal = 0, require = 1)
        private Boat manufacturing$hand(Boat boat, Level level, Player player, InteractionHand hand) {
            BoatSettings.place(boat, player.getItemInHand(hand));
            return boat;
        }
    }

    @Mixin(BoatDispenseItemBehavior.class)
    public static abstract class Dispenser {
        @ModifyVariable(method = "execute", at = @At("STORE"), ordinal = 0, require = 1)
        private Boat manufacturing$dispense(Boat boat, BlockSource source, ItemStack stack) {
            BoatSettings.place(boat, stack);
            return boat;
        }
    }
}
