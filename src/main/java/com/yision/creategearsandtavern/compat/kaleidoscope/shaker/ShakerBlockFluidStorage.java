package com.yision.creategearsandtavern.compat.kaleidoscope.shaker;

import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.mixology.ShakerBlockEntity;
import com.github.ysbbbbbb.kaleidoscopetavern.item.BottleBlockItem;
import com.github.ysbbbbbb.kaleidoscopetavern.util.neo.ItemStackHandler;
import com.yision.creategearsandtavern.compat.kaleidoscope.cocktail.CocktailFluidConversions;
import com.yision.creategearsandtavern.registry.CGTDataComponents;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * CGT PORT: замена FluidHandler.BLOCK для ShakerBlockEntity. Шейкер хранит
 * содержимое в предметах (ItemStackHandler + SHAKER_RESULT), поэтому состояние
 * буферизуется снапшотом и записывается в BlockEntity только при commit.
 */
public class ShakerBlockFluidStorage implements Storage<FluidVariant> {
   public static final int SLOT_AMOUNT = ShakerIngredientConversions.SLOT_AMOUNT;
   public static final int INPUT_SLOTS = ShakerIngredientConversions.INPUT_SLOTS;

   private final ShakerBlockEntity blockEntity;
   private final ShakerBlockFluidStorage.Participant participant = new ShakerBlockFluidStorage.Participant();
   @Nullable
   private ShakerBlockFluidStorage.Snapshot staged;

   public ShakerBlockFluidStorage(ShakerBlockEntity blockEntity) {
      this.blockEntity = blockEntity;
   }

   private ShakerBlockFluidStorage.Snapshot snapshot() {
      if (this.staged == null) {
         this.staged = this.liveSnapshot();
      }

      return this.staged;
   }

   // CGT PORT (multiplayer): снимок живого состояния BlockEntity без создания staged.
   // Нужен для iterator() и проверок до updateSnapshots: iterator() вызывается вне
   // транзакций и не должен оставлять staged (иначе устаревший staged перезапишет
   // изменения игрока в BE при следующей транзакции).
   private ShakerBlockFluidStorage.Snapshot liveSnapshot() {
      ItemStackHandler storage = this.blockEntity.getStorage();
      ItemStackHandler copy = new ItemStackHandler(storage.getSlots());
      for (int i = 0; i < copy.getSlots(); i++) {
         copy.setStackInSlot(i, storage.getStackInSlot(i));
      }

      return new ShakerBlockFluidStorage.Snapshot(copy, this.blockEntity.getResult());
   }

   private ShakerBlockFluidStorage.Snapshot current() {
      return this.staged != null ? this.staged : this.liveSnapshot();
   }

   private boolean hasResult(ShakerBlockFluidStorage.Snapshot snapshot) {
      return !snapshot.result().isEmpty();
   }

   private int resultAmount(ShakerBlockFluidStorage.Snapshot snapshot) {
      Integer amount = snapshot.result().get(CGTDataComponents.SHAKER_COCKTAIL_AMOUNT);
      int mb = amount != null && amount > 0 ? Math.min(amount, 250) : 250;
      return mb * 81;
   }

   private void setResultAmount(ShakerBlockFluidStorage.Snapshot snapshot, int droplets) {
      ItemStack result = snapshot.result().copy();
      int mb = Math.round((float)droplets / 81.0F);
      if (mb <= 0) {
         result.remove(CGTDataComponents.SHAKER_COCKTAIL_AMOUNT);
      } else {
         result.set(CGTDataComponents.SHAKER_COCKTAIL_AMOUNT, mb);
      }

      this.staged = new ShakerBlockFluidStorage.Snapshot(snapshot.storage(), result);
   }

   private FluidStack resultFluid(ShakerBlockFluidStorage.Snapshot snapshot) {
      return CocktailFluidConversions.fromShakerResult(snapshot.result(), snapshot.storage());
   }

   private FluidStack ingredientFluid(ShakerBlockFluidStorage.Snapshot snapshot, int slot) {
      return ShakerIngredientConversions.toSourceFluid(snapshot.storage().getStackInSlot(slot));
   }

   private void writeBack() {
      ShakerBlockFluidStorage.Snapshot snapshot = this.staged;
      this.staged = null;
      if (snapshot != null) {
         this.blockEntity.setStorage(snapshot.storage());
         this.blockEntity.setResult(snapshot.result());
         // CGT PORT (multiplayer): refresh() = setChanged() + sendBlockUpdated(...),
         // иначе клиент не видит изменений содержимого шейкера после транзакции.
         this.blockEntity.refresh();
      }
   }

   @Override
   public long insert(FluidVariant resource, long maxAmount, TransactionContext transaction) {
      if (resource.isBlank() || maxAmount < SLOT_AMOUNT) {
         return 0L;
      } else {
         ShakerBlockFluidStorage.Snapshot snapshot = this.current();
         if (this.hasResult(snapshot)) {
            return 0L;
         } else {
            ItemStackHandler storage = snapshot.storage();

            for (int slot = 0; slot < storage.getSlots(); slot++) {
               if (storage.getStackInSlot(slot).isEmpty()) {
                  FluidStack sample = new FluidStack(resource.getFluid(), SLOT_AMOUNT, resource.getComponentsPatch());
                  Optional<ItemStack> ingredient = ShakerIngredientConversions.toIngredientStack(sample);
                  if (ingredient.isEmpty() || !BottleBlockItem.isValidForShaker(ingredient.get())) {
                     return 0L;
                  }

                  // CGT PORT (multiplayer): снапшот транзакции создаём только когда
                  // действительно меняем состояние (после проверок).
                  this.participant.updateSnapshots(transaction);
                  ShakerBlockFluidStorage.Snapshot base = this.current();
                  ItemStackHandler copy = copyOf(base.storage());
                  copy.setStackInSlot(slot, ingredient.get().copyWithCount(1));
                  this.staged = new ShakerBlockFluidStorage.Snapshot(copy, base.result());
                  return SLOT_AMOUNT;
               }
            }

            return 0L;
         }
      }
   }

   @Override
   public long extract(FluidVariant resource, long maxAmount, TransactionContext transaction) {
      if (maxAmount < SLOT_AMOUNT || resource.isBlank()) {
         return 0L;
      } else {
         ShakerBlockFluidStorage.Snapshot snapshot = this.current();
         if (this.hasResult(snapshot)) {
            FluidStack resultFluid = this.resultFluid(snapshot);
            if (resultFluid.isEmpty() || !variantMatches(resultFluid, resource)) {
               return 0L;
            } else {
               int available = this.resultAmount(snapshot);
               int drained = Math.min(available, SLOT_AMOUNT);
               if (drained <= 0) {
                  return 0L;
               } else {
                  this.participant.updateSnapshots(transaction);
                  ShakerBlockFluidStorage.Snapshot base = this.current();
                  int remaining = available - drained;
                  if (remaining <= 0) {
                     this.staged = new ShakerBlockFluidStorage.Snapshot(new ItemStackHandler(INPUT_SLOTS), ItemStack.EMPTY);
                  } else {
                     this.setResultAmount(base, remaining);
                  }

                  return drained;
               }
            }
         } else {
            ItemStackHandler storage = snapshot.storage();

            for (int slot = 0; slot < storage.getSlots(); slot++) {
               FluidStack source = this.ingredientFluid(snapshot, slot);
               if (!source.isEmpty() && variantMatches(source, resource)) {
                  this.participant.updateSnapshots(transaction);
                  ShakerBlockFluidStorage.Snapshot base = this.current();
                  ItemStackHandler copy = copyOf(base.storage());
                  copy.setStackInSlot(slot, ItemStack.EMPTY);
                  this.staged = new ShakerBlockFluidStorage.Snapshot(copy, base.result());
                  return SLOT_AMOUNT;
               }
            }

            return 0L;
         }
      }
   }

   private static boolean variantMatches(FluidStack stack, FluidVariant variant) {
      return FluidVariant.of(stack.getFluid(), stack.getComponentChanges()).equals(variant);
   }

   private static ItemStackHandler copyOf(ItemStackHandler storage) {
      ItemStackHandler copy = new ItemStackHandler(storage.getSlots());
      for (int i = 0; i < copy.getSlots(); i++) {
         copy.setStackInSlot(i, storage.getStackInSlot(i));
      }

      return copy;
   }

   @Override
   public Iterator<StorageView<FluidVariant>> iterator() {
      // CGT PORT (multiplayer): читаем staged (если есть активная транзакция) или
      // живое состояние BE, но НЕ создаём staged.
      ShakerBlockFluidStorage.Snapshot snapshot = this.current();
      java.util.ArrayList<StorageView<FluidVariant>> views = new java.util.ArrayList<>();
      if (this.hasResult(snapshot)) {
         FluidStack fluid = this.resultFluid(snapshot);
         int amount = this.resultAmount(snapshot);
         if (!fluid.isEmpty() && amount > 0) {
            views.add(new ShakerBlockFluidStorage.View(this, 0, fluid.copyWithAmount(amount), SLOT_AMOUNT));
         }
      } else {
         for (int slot = 0; slot < snapshot.storage().getSlots(); slot++) {
            FluidStack fluid = this.ingredientFluid(snapshot, slot);
            if (!fluid.isEmpty()) {
               views.add(new ShakerBlockFluidStorage.View(this, slot, fluid, SLOT_AMOUNT));
            }
         }
      }

      return views.iterator();
   }

   @Override
   public boolean supportsInsertion() {
      return true;
   }

   @Override
   public boolean supportsExtraction() {
      return true;
   }

   private class Participant extends SnapshotParticipant<ShakerBlockFluidStorage.Snapshot> {
      @Override
      protected ShakerBlockFluidStorage.Snapshot createSnapshot() {
         ShakerBlockFluidStorage.Snapshot current = ShakerBlockFluidStorage.this.snapshot();
         return new ShakerBlockFluidStorage.Snapshot(copyOf(current.storage()), current.result().copy());
      }

      @Override
      protected void readSnapshot(ShakerBlockFluidStorage.Snapshot snapshot) {
         ShakerBlockFluidStorage.this.staged = snapshot;
      }

      @Override
      public void onClose(TransactionContext transaction, TransactionContext.Result result) {
         super.onClose(transaction, result);
         if (result.wasAborted() && transaction.nestingDepth() == 0) {
            // CGT PORT (multiplayer): BlockEntity во время транзакции не меняется,
            // поэтому после abort просто сбрасываем восстановленный staged-буфер,
            // чтобы он не перезаписал более поздние изменения BE (игрок/refresh).
            ShakerBlockFluidStorage.this.staged = null;
         }
      }

      @Override
      protected void onFinalCommit() {
         ShakerBlockFluidStorage.this.writeBack();
      }
   }

   private record Snapshot(ItemStackHandler storage, ItemStack result) {
   }

   private static class View implements SingleSlotStorage<FluidVariant> {
      private final ShakerBlockFluidStorage owner;
      private final int slot;
      private final FluidStack fluid;
      private final long capacity;

      View(ShakerBlockFluidStorage owner, int slot, FluidStack fluid, long capacity) {
         this.owner = owner;
         this.slot = slot;
         this.fluid = fluid;
         this.capacity = capacity;
      }

      // CGT PORT: Storage<T> требует insert(); шейкер в блоке доступен только
      // на выгрузку (оригинальный fluid handler тоже только drain)
      @Override
      public long insert(FluidVariant insertedFluid, long maxAmount, TransactionContext transaction) {
         return 0L;
      }

      @Override
      public long extract(FluidVariant extractedFluid, long maxAmount, TransactionContext transaction) {
         if (!ShakerBlockFluidStorage.variantMatches(this.fluid, extractedFluid)) {
            return 0L;
         } else {
            // CGT PORT: owner.extract сам ограничивает выборку до min(available, SLOT_AMOUNT),
            // частичный результат (SHAKER_COCKTAIL_AMOUNT < 250) выгружается целиком.
            return this.owner.extract(extractedFluid, maxAmount, transaction);
         }
      }

      @Override
      public boolean isResourceBlank() {
         return false;
      }

      @Override
      public FluidVariant getResource() {
         return FluidVariant.of(this.fluid.getFluid(), this.fluid.getComponentChanges());
      }

      @Override
      public long getAmount() {
         return this.fluid.getAmount();
      }

      @Override
      public long getCapacity() {
         return this.capacity;
      }
   }
}
