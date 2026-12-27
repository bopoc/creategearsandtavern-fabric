package com.yision.creategearsandtavern.content.fluids.drink;

import com.github.ysbbbbbb.kaleidoscopetavern.init.ModDataComponents;
import com.yision.creategearsandtavern.registry.CGTFluids;
import com.zurrtum.create.infrastructure.fluids.FluidItemInventoryWrapper;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import net.minecraft.world.item.ItemStack;

/**
 * CGT PORT: замена DrinkItemFluidHandler (NeoForge IFluidHandlerItem).
 * Один и тот же wrapper регистрируется и на напитках (слив флюида), и на
 * тарах (наполнение) — как в оригинале. Единицы Fabric Transfer API:
 * 81000 дроплей = 1000 mB, порция 250 mB = 20250.
 */
public class DrinkItemFluidInventory extends FluidItemInventoryWrapper {
   public static final int SERVING = 20250;

   @Override
   public int getMaxAmountPerStack() {
      return SERVING;
   }

   private boolean isDrinkStack() {
      return !this.stack.isEmpty() && CGTDrinkCatalog.byItem(this.stack.getItem()) != null;
   }

   private boolean isContainerStack() {
      return !this.stack.isEmpty() && CGTDrinkCatalog.byItem(this.stack.getItem()) == null;
   }

   @Override
   public boolean canInsert() {
      return this.isContainerStack();
   }

   @Override
   public boolean canExtract() {
      return this.isDrinkStack();
   }

   @Override
   public boolean isValid(int slot, FluidStack stack) {
      if (slot != 0 || stack.isEmpty() || !this.isContainerStack()) {
         return false;
      } else {
         CGTDrinkDefinition definition = CGTFluids.definition(stack.getFluid());
         return definition != null && definition.containerItem() == this.stack.getItem() && KaleidoscopeDrinkFluid.hasValidIdentity(stack);
      }
   }

   @Override
   public FluidStack getStack() {
      if (!this.canExtract()) {
         return FluidStack.EMPTY;
      } else {
         int brewLevel = this.stack.getOrDefault(ModDataComponents.BREW_LEVEL, 0);
         return DrinkFluidConversions.fromItem(this.stack, SERVING, brewLevel);
      }
   }

   @Override
   public void setStack(FluidStack stack) {
      // CGT PORT: прямая запись используется только clearContent/мусорными путями;
      // наполнение идёт через insert, опустошение — через extract.
      if (stack.isEmpty()) {
         if (this.canExtract()) {
            this.stack = CGTDrinkCatalog.byItem(this.stack.getItem()).containerItem().getDefaultInstance();
         }
      }
   }

   @Override
   public int insert(FluidStack stack, int maxAmount) {
      // Всё-или-ничего, как в оригинальном fill(): ровно одна порция.
      if (maxAmount < SERVING || !this.isValid(0, stack) || this.stack.getCount() != 1) {
         return 0;
      } else {
         ItemStack filled = DrinkFluidConversions.toItem(stack);
         if (filled.isEmpty()) {
            return 0;
         } else {
            if (!this.stack.getComponentsPatch().isEmpty()) {
               ItemStack decorated = filled.copy();
               decorated.applyComponents(this.stack.getComponentsPatch());
               if (!ItemStack.isSameItemSameComponents(decorated, filled)) {
                  return 0;
               }
            }

            this.stack = filled;
            return SERVING;
         }
      }
   }

   @Override
   public boolean preciseInsert(FluidStack stack) {
      return this.insert(stack) == SERVING;
   }

   @Override
   public boolean preciseInsert(FluidStack stack, int maxAmount) {
      return maxAmount >= SERVING && this.preciseInsert(stack);
   }

   @Override
   public int extract(FluidStack stack) {
      FluidStack held = this.getStack();
      if (held.isEmpty() || !FluidStack.areFluidsAndComponentsEqual(held, stack)) {
         return 0;
      } else {
         if (this.stack.getCount() == 1) {
            this.stack = CGTDrinkCatalog.byItem(this.stack.getItem()).containerItem().getDefaultInstance();
         }

         return SERVING;
      }
   }

   @Override
   public int extract(FluidStack stack, int maxAmount) {
      // Всё-или-ничего, как в оригинальном drain(maxDrain >= 250).
      return maxAmount < SERVING ? 0 : this.extract(stack);
   }

   @Override
   public FluidStack extractAny(int maxAmount) {
      FluidStack held = this.getStack();
      if (maxAmount < SERVING || held.isEmpty() || this.stack.getCount() != 1) {
         return FluidStack.EMPTY;
      } else {
         this.stack = CGTDrinkCatalog.byItem(this.stack.getItem()).containerItem().getDefaultInstance();
         return held;
      }
   }
}
