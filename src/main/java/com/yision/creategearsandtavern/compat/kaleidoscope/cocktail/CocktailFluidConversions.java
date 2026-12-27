package com.yision.creategearsandtavern.compat.kaleidoscope.cocktail;

import com.github.ysbbbbbb.kaleidoscopetavern.item.SignatureCocktailBlockItem;
import com.github.ysbbbbbb.kaleidoscopetavern.util.CocktailEffectHelper;
import com.github.ysbbbbbb.kaleidoscopetavern.util.ColorUtils;
import com.github.ysbbbbbb.kaleidoscopetavern.util.CocktailEffectHelper.CollectedData;
import com.github.ysbbbbbb.kaleidoscopetavern.util.neo.ItemStackHandler;
import com.yision.creategearsandtavern.content.fluids.drink.CGTDrinkCatalog;
import com.yision.creategearsandtavern.content.fluids.drink.CGTDrinkDefinition;
import com.yision.creategearsandtavern.content.fluids.drink.DrinkFluidConversions;
import com.yision.creategearsandtavern.registry.CGTFluids;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import net.minecraft.world.item.ItemStack;

public final class CocktailFluidConversions {
   private CocktailFluidConversions() {
   }

   public static FluidStack fromResult(ItemStack result) {
      CGTDrinkDefinition definition = CGTDrinkCatalog.byItem(result.getItem());
      return definition != null && definition.servingKind() == CGTDrinkDefinition.ServingKind.COCKTAIL_GLASS
         ? DrinkFluidConversions.fromItem(result)
         : FluidStack.EMPTY;
   }

   public static FluidStack fromShakerResult(ItemStack result, ItemStackHandler storage) {
      if (result.getItem() instanceof SignatureCocktailBlockItem && !SignatureCocktailBlockItem.hasEffects(result) && storage != null) {
         CollectedData data = CocktailEffectHelper.collectFromStorage(storage);
         ItemStack completed = result.copy();
         SignatureCocktailBlockItem.setEffects(completed, CocktailEffectHelper.mergeEffects(data.effects()));
         SignatureCocktailBlockItem.setColor(completed, ColorUtils.mixColors(data.colors()));
         return fromResult(completed);
      } else {
         return fromResult(result);
      }
   }

   public static ItemStack toCocktailItem(FluidStack fluid) {
      CGTDrinkDefinition definition = CGTFluids.definition(fluid.getFluid());
      return definition != null && definition.servingKind() == CGTDrinkDefinition.ServingKind.COCKTAIL_GLASS
         ? DrinkFluidConversions.toItem(fluid)
         : ItemStack.EMPTY;
   }
}
