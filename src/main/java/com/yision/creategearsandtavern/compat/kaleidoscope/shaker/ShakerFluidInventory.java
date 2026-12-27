package com.yision.creategearsandtavern.compat.kaleidoscope.shaker;

import com.github.ysbbbbbb.kaleidoscopetavern.item.BottleBlockItem;
import com.github.ysbbbbbb.kaleidoscopetavern.item.ShakerItem;
import com.yision.creategearsandtavern.compat.kaleidoscope.cocktail.CocktailFluidConversions;
import com.yision.creategearsandtavern.registry.CGTDataComponents;
import com.zurrtum.create.infrastructure.fluids.FluidItemInventoryWrapper;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import net.minecraft.world.item.ItemStack;

/**
 * CGT PORT: замена ShakerFluidHandler (NeoForge IFluidHandlerItem) для item-формы
 * шейкера. Единицы — дропли (20250 = 250 mB). Регистрируется в
 * AllFluidItemInventory.ALL (см. CGTKaleidoscopeShakerFluids.registerTransfer).
 * Слоты: при готовом результате — 0 = коктейль; иначе 0..2 = ингредиенты.
 * Все операции порционные (all-or-nothing по 20250).
 */
public class ShakerFluidInventory extends FluidItemInventoryWrapper {
   public static final int SLOT_AMOUNT = ShakerIngredientConversions.SLOT_AMOUNT;
   public static final int INPUT_SLOTS = ShakerIngredientConversions.INPUT_SLOTS;

   @Override
   public int getMaxAmountPerStack() {
      return SLOT_AMOUNT;
   }

   private boolean hasResult() {
      return ShakerItem.hasResult(this.stack);
   }

   private ShakerContentsAccess access() {
      return new ShakerContentsAccess.ItemShakerContentsAccess(this.stack);
   }

   private int resultAmount() {
      ItemStack result = ShakerItem.getResult(this.stack);
      Integer amount = result.get(CGTDataComponents.SHAKER_COCKTAIL_AMOUNT);
      int mb = amount != null && amount > 0 ? Math.min(amount, 250) : 250;
      return mb * 81;
   }

   private void setResultAmountDroplets(int droplets) {
      ShakerContentsAccess access = this.access();
      ItemStack result = access.getResult().copy();
      int mb = Math.round((float)droplets / 81.0F);
      if (mb <= 0) {
         result.remove(CGTDataComponents.SHAKER_COCKTAIL_AMOUNT);
      } else {
         result.set(CGTDataComponents.SHAKER_COCKTAIL_AMOUNT, mb);
      }

      access.setResult(result);
   }

   private FluidStack currentResultFluid() {
      return CocktailFluidConversions.fromShakerResult(ShakerItem.getResult(this.stack), ShakerItem.getStorage(this.stack));
   }

   @Override
   public boolean canInsert() {
      return !this.hasResult();
   }

   @Override
   public boolean canExtract() {
      return true;
   }

   @Override
   public FluidStack getStack() {
      return this.getStack(0);
   }

   @Override
   public void setStack(FluidStack stack) {
      this.setStack(0, stack);
   }

   @Override
   public int size() {
      return this.hasResult() ? 1 : INPUT_SLOTS;
   }

   @Override
   public FluidStack getStack(int slot) {
      if (this.hasResult()) {
         if (slot != 0) {
            return FluidStack.EMPTY;
         } else {
            FluidStack resultFluid = this.currentResultFluid();
            if (resultFluid.isEmpty()) {
               return FluidStack.EMPTY;
            } else {
               int amount = this.resultAmount();
               return amount <= 0 ? FluidStack.EMPTY : resultFluid.copyWithAmount(amount);
            }
         }
      } else if (slot < 0 || slot >= INPUT_SLOTS) {
         return FluidStack.EMPTY;
      } else {
         ItemStack ingredient = ShakerItem.getStorage(this.stack).getStackInSlot(slot);
         return ShakerIngredientConversions.toSourceFluid(ingredient);
      }
   }

   @Override
   public void setStack(int slot, FluidStack stack) {
      if (slot >= 0 && slot < INPUT_SLOTS && !this.hasResult() && !stack.isEmpty()) {
         var ingredient = ShakerIngredientConversions.toIngredientStack(stack.copyWithAmount(SLOT_AMOUNT));
         if (ingredient.isPresent()) {
            ShakerContentsAccess access = this.access();
            var storage = access.getStorage();
            storage.setStackInSlot(slot, ingredient.get().copyWithCount(1));
            access.setStorage(storage);
            access.markChanged();
         }
      }
   }

   @Override
   public boolean isValid(int slot, FluidStack stack) {
      if (slot < 0 || slot >= INPUT_SLOTS || this.hasResult() || stack.isEmpty() || stack.getAmount() < SLOT_AMOUNT) {
         return false;
      } else if (!ShakerItem.getStorage(this.stack).getStackInSlot(slot).isEmpty()) {
         return false;
      } else {
         var ingredient = ShakerIngredientConversions.toIngredientStack(stack.copyWithAmount(SLOT_AMOUNT));
         return ingredient.isPresent() && BottleBlockItem.isValidForShaker(ingredient.get());
      }
   }

   @Override
   public int insert(FluidStack stack, int maxAmount) {
      if (maxAmount < SLOT_AMOUNT || this.hasResult()) {
         return 0;
      } else {
         ShakerContentsAccess access = this.access();
         var storage = access.getStorage();

         for (int slot = 0; slot < storage.getSlots(); slot++) {
            if (storage.getStackInSlot(slot).isEmpty() && this.isValid(slot, stack)) {
               var ingredient = ShakerIngredientConversions.toIngredientStack(stack.copyWithAmount(SLOT_AMOUNT));
               if (ingredient.isEmpty()) {
                  return 0;
               } else {
                  storage.setStackInSlot(slot, ingredient.get().copyWithCount(1));
                  access.setStorage(storage);
                  access.markChanged();
                  return SLOT_AMOUNT;
               }
            }
         }

         return 0;
      }
   }

   @Override
   public boolean preciseInsert(FluidStack stack, int maxAmount) {
      return maxAmount >= SLOT_AMOUNT && this.insert(stack, maxAmount) == SLOT_AMOUNT;
   }

   @Override
   public int extract(FluidStack stack, int maxAmount) {
      if (maxAmount < SLOT_AMOUNT) {
         return 0;
      } else {
         return this.hasResult() ? this.extractResult(stack) : this.extractInput(stack);
      }
   }

   private int extractResult(FluidStack requested) {
      FluidStack resultFluid = this.currentResultFluid();
      if (resultFluid.isEmpty() || !FluidStack.areFluidsAndComponentsEqual(resultFluid, requested)) {
         return 0;
      } else {
         int available = this.resultAmount();
         int drained = Math.min(available, SLOT_AMOUNT);
         if (drained <= 0) {
            return 0;
         } else {
            int remaining = available - drained;
            if (remaining <= 0) {
               this.access().clear();
            } else {
               this.setResultAmountDroplets(remaining);
            }

            this.access().markChanged();
            return drained;
         }
      }
   }

   private int extractInput(FluidStack requested) {
      ShakerContentsAccess access = this.access();
      var storage = access.getStorage();

      for (int slot = 0; slot < storage.getSlots(); slot++) {
         FluidStack source = ShakerIngredientConversions.toSourceFluid(storage.getStackInSlot(slot));
         if (!source.isEmpty() && FluidStack.areFluidsAndComponentsEqual(source, requested)) {
            storage.setStackInSlot(slot, ItemStack.EMPTY);
            access.setStorage(storage);
            access.markChanged();
            return SLOT_AMOUNT;
         }
      }

      return 0;
   }

   @Override
   public FluidStack extractAny(int maxAmount) {
      if (maxAmount < SLOT_AMOUNT) {
         return FluidStack.EMPTY;
      } else if (this.hasResult()) {
         FluidStack resultFluid = this.currentResultFluid();
         if (resultFluid.isEmpty()) {
            return FluidStack.EMPTY;
         } else {
            int drained = this.drainResultAmount();
            return drained <= 0 ? FluidStack.EMPTY : resultFluid.copyWithAmount(drained);
         }
      } else {
         ShakerContentsAccess access = this.access();
         var storage = access.getStorage();

         for (int slot = 0; slot < storage.getSlots(); slot++) {
            FluidStack source = ShakerIngredientConversions.toSourceFluid(storage.getStackInSlot(slot));
            if (!source.isEmpty()) {
               storage.setStackInSlot(slot, ItemStack.EMPTY);
               access.setStorage(storage);
               access.markChanged();
               return source.copyWithAmount(SLOT_AMOUNT);
            }
         }

         return FluidStack.EMPTY;
      }
   }

   private int drainResultAmount() {
      int available = this.resultAmount();
      int drained = Math.min(available, SLOT_AMOUNT);
      if (drained <= 0) {
         return 0;
      } else {
         int remaining = available - drained;
         if (remaining <= 0) {
            this.access().clear();
         } else {
            this.setResultAmountDroplets(remaining);
         }

         this.access().markChanged();
         return drained;
      }
   }

   @Override
   public FluidStack removeStack(int slot, int amount) {
      FluidStack held = this.getStack(slot);
      if (held.isEmpty() || amount <= 0) {
         return FluidStack.EMPTY;
      } else if (this.hasResult() && slot == 0) {
         int remaining = held.getAmount() - amount;
         if (remaining <= 0) {
            this.access().clear();
         } else {
            this.setResultAmountDroplets(remaining);
         }

         this.access().markChanged();
         return held.copyWithAmount(Math.min(held.getAmount(), amount));
      } else if (amount >= SLOT_AMOUNT) {
         return this.removeStack(slot);
      } else {
         return FluidStack.EMPTY;
      }
   }

   @Override
   public FluidStack removeStack(int slot) {
      FluidStack held = this.getStack(slot);
      if (held.isEmpty()) {
         return FluidStack.EMPTY;
      } else if (this.hasResult() && slot == 0) {
         this.access().clear();
         return held;
      } else {
         ShakerContentsAccess access = this.access();
         var storage = access.getStorage();
         if (slot < 0 || slot >= storage.getSlots()) {
            return FluidStack.EMPTY;
         } else {
            storage.setStackInSlot(slot, ItemStack.EMPTY);
            access.setStorage(storage);
            access.markChanged();
            return held;
         }
      }
   }
}
