package com.yision.creategearsandtavern.compat.fabric;

import com.github.ysbbbbbb.kaleidoscopetavern.util.neo.ItemStackHandler;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.SlottedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * CGT PORT: обёртка kaleidoscope {@link ItemStackHandler} (нео-стиль IItemHandler,
 * нетранзакционный) в Fabric {@link SlottedStorage}. Изменения буферизуются в
 * staged-копии и записываются в handler только при commit транзакции —
 * симуляция (extract внутри abort-транзакции, как в Create count()) не трогает
 * handler и не вызывает onContentsChanged.
 */
public class ItemStackHandlerStorage implements SlottedStorage<ItemVariant> {
   private final ItemStackHandler handler;
   @Nullable
   private final Runnable onChange;
   private final ItemStackHandlerStorage.Participant participant = new ItemStackHandlerStorage.Participant();
   @Nullable
   private ItemStack[] staged;

   protected ItemStackHandlerStorage(ItemStackHandler handler) {
      this(handler, null);
   }

   protected ItemStackHandlerStorage(ItemStackHandler handler, @Nullable Runnable onChange) {
      this.handler = handler;
      // CGT PORT: kaleidoscope-хендлеры (например, ingredient бочки) имеют ПУСТОЙ
      // onContentsChanged, поэтому изменения из труб не вызывают refresh() — клиент
      // не получает update-пакет и предмет продолжает «плавать». Колбэк вызывается
      // после коммита, если содержимое реально изменилось.
      this.onChange = onChange;
   }

   public static ItemStackHandlerStorage of(ItemStackHandler handler) {
      return new ItemStackHandlerStorage(handler);
   }

   public static ItemStackHandlerStorage of(ItemStackHandler handler, Runnable onChange) {
      return new ItemStackHandlerStorage(handler, onChange);
   }

   protected ItemStackHandler handler() {
      return this.handler;
   }

   private ItemStack current(int slot) {
      return this.staged != null ? this.staged[slot] : this.handler.getStackInSlot(slot);
   }

   private void stage(TransactionContext transaction) {
      this.participant.updateSnapshots(transaction);
   }

   @Override
   public int getSlotCount() {
      return this.handler.getSlots();
   }

   @Override
   public SingleSlotStorage<ItemVariant> getSlot(int slot) {
      return new ItemStackHandlerStorage.Slot(slot);
   }

   @Override
   public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
      if (resource.isBlank() || maxAmount <= 0) {
         return 0L;
      } else {
         long inserted = 0L;

         for (int i = 0; i < this.getSlotCount() && inserted < maxAmount; i++) {
            inserted += this.getSlot(i).insert(resource, maxAmount - inserted, transaction);
         }

         return inserted;
      }
   }

   @Override
   public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
      if (maxAmount <= 0) {
         return 0L;
      } else {
         long extracted = 0L;

         for (int i = 0; i < this.getSlotCount() && extracted < maxAmount; i++) {
            extracted += this.getSlot(i).extract(resource, maxAmount - extracted, transaction);
         }

         return extracted;
      }
   }

   @Override
   public Iterator<StorageView<ItemVariant>> iterator() {
      List<StorageView<ItemVariant>> views = new ArrayList<>();

      for (int i = 0; i < this.getSlotCount(); i++) {
         views.add(this.getSlot(i));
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

   private class Participant extends SnapshotParticipant<ItemStack[]> {
      @Override
      protected ItemStack[] createSnapshot() {
         if (ItemStackHandlerStorage.this.staged == null) {
            ItemStackHandlerStorage.this.staged = new ItemStack[ItemStackHandlerStorage.this.getSlotCount()];

            for (int i = 0; i < ItemStackHandlerStorage.this.staged.length; i++) {
               ItemStackHandlerStorage.this.staged[i] = ItemStackHandlerStorage.this.handler.getStackInSlot(i);
            }
         }

         ItemStack[] snapshot = new ItemStack[ItemStackHandlerStorage.this.staged.length];

         for (int i = 0; i < snapshot.length; i++) {
            snapshot[i] = ItemStackHandlerStorage.this.staged[i].copy();
         }

         return snapshot;
      }

      @Override
      protected void readSnapshot(ItemStack[] snapshot) {
         ItemStackHandlerStorage.this.staged = snapshot;
      }

      @Override
      public void onClose(TransactionContext transaction, TransactionContext.Result result) {
         super.onClose(transaction, result);
         if (result.wasAborted() && transaction.nestingDepth() == 0) {
            // CGT PORT (multiplayer): handler во время транзакции не меняется —
            // после abort сбрасываем восстановленный staged-буфер, иначе он
            // перезапишет более поздние изменения handler'а (игрок/refresh).
            ItemStackHandlerStorage.this.staged = null;
         }
      }

      @Override
      protected void onFinalCommit() {
         ItemStack[] staged = ItemStackHandlerStorage.this.staged;
         ItemStackHandlerStorage.this.staged = null;
         boolean changed = false;

         for (int i = 0; i < staged.length; i++) {
            if (!ItemStack.isSameItemSameComponents(staged[i], ItemStackHandlerStorage.this.handler.getStackInSlot(i))
               || staged[i].getCount() != ItemStackHandlerStorage.this.handler.getStackInSlot(i).getCount()) {
               ItemStackHandlerStorage.this.handler.setStackInSlot(i, staged[i]);
               changed = true;
            }
         }

         if (changed && ItemStackHandlerStorage.this.onChange != null) {
            ItemStackHandlerStorage.this.onChange.run();
         }
      }
   }

   private class Slot implements SingleSlotStorage<ItemVariant> {
      private final int index;

      Slot(int index) {
         this.index = index;
      }

      @Override
      public boolean isResourceBlank() {
         return this.getResource().isBlank();
      }

      @Override
      public ItemVariant getResource() {
         return ItemVariant.of(ItemStackHandlerStorage.this.current(this.index));
      }

      @Override
      public long getAmount() {
         return ItemStackHandlerStorage.this.current(this.index).getCount();
      }

      @Override
      public long getCapacity() {
         return ItemStackHandlerStorage.this.handler.getSlotLimit(this.index);
      }

      @Override
      public long insert(ItemVariant insertedItem, long maxAmount, TransactionContext transaction) {
         ItemStack stack = insertedItem.toStack((int)Math.min(maxAmount, Integer.MAX_VALUE));
         if (stack.isEmpty()) {
            return 0L;
         } else {
            ItemStackHandlerStorage.this.stage(transaction);
            ItemStack remain = ItemStackHandlerStorage.this.handler.insertItem(this.index, stack, true);
            long inserted = stack.getCount() - remain.getCount();
            if (inserted > 0L) {
               ItemStack target = ItemStackHandlerStorage.this.current(this.index);
               if (target.isEmpty()) {
                  ItemStackHandlerStorage.this.staged[this.index] = stack.copyWithCount((int)inserted);
               } else {
                  ItemStack grown = target.copy();
                  grown.grow((int)inserted);
                  ItemStackHandlerStorage.this.staged[this.index] = grown;
               }
            }

            return inserted;
         }
      }

      @Override
      public long extract(ItemVariant extractedItem, long maxAmount, TransactionContext transaction) {
         ItemStackHandlerStorage.this.stage(transaction);
         ItemStack current = ItemStackHandlerStorage.this.current(this.index);
         if (current.isEmpty() || !extractedItem.matches(current)) {
            return 0L;
         } else {
            long extracted = Math.min(maxAmount, current.getCount());
            if (extracted > 0L) {
               ItemStack shrunk = current.copy();
               shrunk.shrink((int)extracted);
               ItemStackHandlerStorage.this.staged[this.index] = shrunk;
            }

            return extracted;
         }
      }
   }
}
