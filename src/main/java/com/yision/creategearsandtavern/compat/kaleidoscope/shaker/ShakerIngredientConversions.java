package com.yision.creategearsandtavern.compat.kaleidoscope.shaker;

import com.github.ysbbbbbb.kaleidoscopetavern.item.BottleBlockItem;
import com.zurrtum.create.AllFluids;
import com.zurrtum.create.content.fluids.potion.PotionFluidHandler;
import com.zurrtum.create.infrastructure.component.BottleType;
import com.yision.creategearsandtavern.content.fluids.drink.CGTDrinkCatalog;
import com.yision.creategearsandtavern.content.fluids.drink.DrinkFluidConversions;
import com.yision.creategearsandtavern.content.fluids.drink.KaleidoscopeDrinkFluid;
import com.yision.creategearsandtavern.content.fluids.drink.KaleidoscopeDrinkVariant;
import com.yision.creategearsandtavern.registry.CGTFluids;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;

public final class ShakerIngredientConversions {
   // CGT PORT: оригинальные 250 mB → 250 × 81 = 20250 дроплей.
   public static final int SLOT_AMOUNT = 20250;
   public static final int INPUT_SLOTS = 3;

   private ShakerIngredientConversions() {
   }

   public static Optional<ItemStack> toIngredientStack(FluidStack fluid) {
      if (fluid == null || fluid.isEmpty() || fluid.getAmount() < SLOT_AMOUNT) {
         return Optional.empty();
      } else if (CGTFluids.definition(fluid.getFluid()) != null) {
         return drinkFluidToIngredient(fluid);
      } else if (fluid.getFluid().isSame(Fluids.WATER)) {
         return Optional.of(PotionContents.createItemStack(Items.POTION, Potions.WATER));
      } else {
         // CGT PORT: класса PotionFluid в порте нет — зельевой флюид это AllFluids.POTION.
         return fluid.getFluid().isSame(AllFluids.POTION) ? potionFluidToIngredient(fluid) : Optional.empty();
      }
   }

   private static Optional<ItemStack> drinkFluidToIngredient(FluidStack fluid) {
      if (!KaleidoscopeDrinkFluid.hasValidIdentity(fluid)) {
         return Optional.empty();
      } else {
         KaleidoscopeDrinkVariant variant = KaleidoscopeDrinkFluid.variant(fluid);
         var drinkId = variant.drinkId();
         if (!CGTDrinkCatalog.hasDrinkId(drinkId)) {
            return Optional.empty();
         } else if (!CGTDrinkCatalog.byDrinkId(drinkId).qualityAware()) {
            return Optional.empty();
         } else {
            int brewLevel = CGTDrinkCatalog.normalizedBrewLevel(drinkId, variant.brewLevel());
            if (brewLevel < 4) {
               return Optional.empty();
            } else {
               ItemStack stack = DrinkFluidConversions.toItem(fluid);
               return Optional.of(stack);
            }
         }
      }
   }

   private static Optional<ItemStack> potionFluidToIngredient(FluidStack fluid) {
      ItemStack bottle = PotionFluidHandler.fillBottle(ItemStack.EMPTY, fluid);
      if (bottle.isEmpty()) {
         return Optional.empty();
      } else {
         return bottle.getItem() != Items.SPLASH_POTION && bottle.getItem() != Items.LINGERING_POTION ? Optional.of(bottle) : Optional.empty();
      }
   }

   public static FluidStack toSourceFluid(ItemStack ingredient) {
      if (ingredient == null || ingredient.isEmpty()) {
         return FluidStack.EMPTY;
      } else if (ingredient.getItem() instanceof BottleBlockItem) {
         return bottleToSourceFluid(ingredient);
      } else if (ingredient.getItem() == Items.POTION) {
         PotionContents contents = ingredient.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
         return contents.is(Potions.WATER) && contents.customEffects().isEmpty()
            ? new FluidStack(Fluids.WATER, SLOT_AMOUNT)
            : PotionFluidHandler.getFluidStack(SLOT_AMOUNT, contents, BottleType.REGULAR);
      } else {
         return FluidStack.EMPTY;
      }
   }

   private static FluidStack bottleToSourceFluid(ItemStack ingredient) {
      var itemId = BuiltInRegistries.ITEM.getKey(ingredient.getItem());
      if (!CGTDrinkCatalog.hasDrinkId(itemId)) {
         return FluidStack.EMPTY;
      } else {
         return !CGTDrinkCatalog.byDrinkId(itemId).qualityAware() ? FluidStack.EMPTY : DrinkFluidConversions.fromItem(ingredient);
      }
   }

   public static boolean isRestorableIngredient(ItemStack ingredient) {
      return !toSourceFluid(ingredient).isEmpty();
   }
}
