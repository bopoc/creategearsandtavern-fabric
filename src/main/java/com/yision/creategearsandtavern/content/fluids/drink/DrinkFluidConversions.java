package com.yision.creategearsandtavern.content.fluids.drink;

import com.github.ysbbbbbb.kaleidoscopetavern.datamap.data.DrinkEffectData;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModDataComponents;
import com.github.ysbbbbbb.kaleidoscopetavern.item.SignatureCocktailBlockItem;
import com.yision.creategearsandtavern.registry.CGTDataComponents;
import com.yision.creategearsandtavern.registry.CGTFluids;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import java.util.List;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;

public final class DrinkFluidConversions {
   private DrinkFluidConversions() {
   }

   public static FluidStack fromItem(ItemStack item) {
      return fromItem(item, DrinkItemFluidInventory.SERVING, item.getOrDefault(ModDataComponents.BREW_LEVEL, 0));
   }

   public static FluidStack fromItem(ItemStack item, int amount, int brewLevel) {
      if (!item.isEmpty() && amount > 0) {
         CGTDrinkDefinition definition = CGTDrinkCatalog.byItem(item.getItem());
         if (definition == null) {
            return FluidStack.EMPTY;
         } else {
            // CGT PORT: в оригинале поверх этого шёл отсев transient-компонентов
            // (FluidStack#isTransient в 1.21.1); в 26.2 проверяемого аналога нет,
            // посторонние компоненты переносятся в DRINK_ITEM_COMPONENTS как есть.
            DataComponentPatch extra = item.getComponentsPatch()
               .forget(
                  type -> type == ModDataComponents.BREW_LEVEL
                     || type == CGTDataComponents.SHAKER_COCKTAIL_AMOUNT
                     || type == CGTDataComponents.KALEIDOSCOPE_DRINK_VARIANT
                     || type == CGTDataComponents.DRINK_ITEM_COMPONENTS
                     || definition.componentAware()
                        && (type == ModDataComponents.SIGNATURE_COCKTAIL_EFFECTS || type == ModDataComponents.SIGNATURE_COCKTAIL_COLOR)
               );
            FluidStack fluid = CGTFluids.of(definition.drinkId(), amount, brewLevel);
            if (!extra.isEmpty()) {
               fluid.set(CGTDataComponents.DRINK_ITEM_COMPONENTS, extra);
            }

            if (definition.componentAware()) {
               fluid.set(ModDataComponents.SIGNATURE_COCKTAIL_EFFECTS, SignatureCocktailBlockItem.getEffects(item));
               fluid.set(ModDataComponents.SIGNATURE_COCKTAIL_COLOR, SignatureCocktailBlockItem.getColor(item));
            }

            return fluid;
         }
      } else {
         return FluidStack.EMPTY;
      }
   }

   public static ItemStack toItem(FluidStack fluid) {
      if (!fluid.isEmpty() && KaleidoscopeDrinkFluid.hasValidIdentity(fluid)) {
         CGTDrinkDefinition definition = CGTFluids.definition(fluid.getFluid());
         ItemStack item = definition.item().getDefaultInstance();
         item.applyComponents(fluid.getOrDefault(CGTDataComponents.DRINK_ITEM_COMPONENTS, DataComponentPatch.EMPTY));
         if (definition.qualityAware()) {
            item.set(ModDataComponents.BREW_LEVEL, KaleidoscopeDrinkFluid.variant(fluid).brewLevel());
         } else {
            item.remove(ModDataComponents.BREW_LEVEL);
         }

         if (definition.componentAware()) {
            List<DrinkEffectData.Entry> effects = fluid.get(ModDataComponents.SIGNATURE_COCKTAIL_EFFECTS);
            if (effects != null) {
               SignatureCocktailBlockItem.setEffects(item, effects);
            }

            Integer color = fluid.get(ModDataComponents.SIGNATURE_COCKTAIL_COLOR);
            if (color != null) {
               SignatureCocktailBlockItem.setColor(item, color);
            }
         }

         return item;
      } else {
         return ItemStack.EMPTY;
      }
   }
}
