package com.yision.creategearsandtavern.compat.kaleidoscope.cabinet;

import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BarCabinetBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BottleBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.BarCabinetBlockEntity;
import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.CellarCabinetBlockEntity;
import com.github.ysbbbbbb.kaleidoscopetavern.init.tag.TagMod;
import com.github.ysbbbbbb.kaleidoscopetavern.item.BottleBlockItem;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleStackStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.SlottedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * CGT PORT: замена BarCabinetLineItemHandler (NeoForge IItemHandler) на
 * Fabric SlottedStorage<ItemVariant>. Семантика слотов (1 предмет на слот
 * бара, стеки в подвальном шкафу) сохранена из оригинала.
 */
public class BarCabinetLineStorage implements SlottedStorage<ItemVariant> {
   private final BlockEntity context;
   private final Direction side;
   private final List<BarCabinetLineStorage.Slot> slots = new ArrayList<>();

   private BarCabinetLineStorage(BlockEntity context, Direction side) {
      this.context = context;
      this.side = side;
   }

   @Nullable
   public static BarCabinetLineStorage create(BlockEntity context, Direction side) {
      return context != null && context.getLevel() != null ? new BarCabinetLineStorage(context, side) : null;
   }

   private boolean canAccess() {
      return this.side == null || this.side == Direction.UP || this.side == Direction.DOWN || this.side.getAxis().isHorizontal();
   }

   private BarCabinetLineCache.LineView line() {
      return BarCabinetLineCache.get(this.context.getLevel(), this.context.getBlockPos(), this.context.getBlockState());
   }

   private BlockEntity cabinetForSlot(int slot, int slotsPerCabinet) {
      if (slot >= 0 && slotsPerCabinet != 0) {
         BlockEntity be = this.line().blockEntityAt(this.context.getLevel(), slot / slotsPerCabinet);
         return be != null && !be.isRemoved() ? be : null;
      } else {
         return null;
      }
   }

   private int slotsPerCabinet() {
      if (this.context instanceof BarCabinetBlockEntity) {
         return 2;
      } else {
         return this.context instanceof CellarCabinetBlockEntity ? 9 : 0;
      }
   }

   private static boolean isLeftSlot(int slot) {
      return slot % 2 == 0;
   }

   private static BottleBlock bottleBlock(ItemStack stack) {
      return stack.getItem() instanceof BottleBlockItem item && item.getBlock() instanceof BottleBlock bottleBlock ? bottleBlock : null;
   }

   private boolean canInsertInto(BarCabinetBlockEntity cabinet, int slot, BottleBlock bottle) {
      boolean left = isLeftSlot(slot);
      if (!bottle.irregular()) {
         if (cabinet.isSingle()) {
            return false;
         } else {
            return left ? cabinet.getLeftItem().isEmpty() : cabinet.getRightItem().isEmpty();
         }
      } else {
         return left && cabinet.getLeftItem().isEmpty() && cabinet.getRightItem().isEmpty();
      }
   }

   @Nullable
   private ItemStack currentStack(int slot) {
      int slotsPerCabinet = this.slotsPerCabinet();
      BlockEntity cabinet = this.cabinetForSlot(slot, slotsPerCabinet);
      if (cabinet instanceof BarCabinetBlockEntity barCabinet) {
         return isLeftSlot(slot) ? barCabinet.getLeftItem() : barCabinet.getRightItem();
      } else if (cabinet instanceof CellarCabinetBlockEntity cellarCabinet) {
         return cellarCabinet.getItems().getStackInSlot(slot % slotsPerCabinet);
      } else {
         return null;
      }
   }

   private void applyStack(int slot, ItemStack stack) {
      int slotsPerCabinet = this.slotsPerCabinet();
      BlockEntity cabinet = this.cabinetForSlot(slot, slotsPerCabinet);
      if (cabinet instanceof BarCabinetBlockEntity barCabinet) {
         if (isLeftSlot(slot)) {
            barCabinet.setLeftItem(stack);
         } else {
            barCabinet.setRightItem(stack);
         }

         if (stack.isEmpty()) {
            if (barCabinet.getLeftItem().isEmpty() && barCabinet.getRightItem().isEmpty()) {
               barCabinet.setSingle(false);
            }
         } else {
            BottleBlock bottle = bottleBlock(stack);
            if (bottle != null) {
               barCabinet.setSingle(bottle.irregular());
            }
         }
      } else if (cabinet instanceof CellarCabinetBlockEntity cellarCabinet) {
         cellarCabinet.getItems().setStackInSlot(slot % slotsPerCabinet, stack);
      }
   }

   private boolean insertAllowed(int slot, ItemVariant item) {
      ItemStack sample = item.toStack();
      int slotsPerCabinet = this.slotsPerCabinet();
      BlockEntity cabinet = this.cabinetForSlot(slot, slotsPerCabinet);
      if (cabinet instanceof CellarCabinetBlockEntity) {
         return !sample.is(TagMod.CELLAR_CABINET_BLOCKLIST);
      } else if (cabinet instanceof BarCabinetBlockEntity barCabinet) {
         BottleBlock bottle = bottleBlock(sample);
         return bottle != null && this.canInsertInto(barCabinet, slot, bottle);
      } else {
         return false;
      }
   }

   private boolean extractAllowed(int slot, ItemVariant item) {
      return item.matches(this.currentStack(slot));
   }

   private void markCabinetChanged(int slot) {
      int slotsPerCabinet = this.slotsPerCabinet();
      BlockEntity cabinet = this.cabinetForSlot(slot, slotsPerCabinet);
      if (cabinet instanceof BarCabinetBlockEntity barCabinet) {
         barCabinet.refresh();
      } else if (cabinet instanceof CellarCabinetBlockEntity cellarCabinet) {
         cellarCabinet.refresh();
      }
   }

   @Override
   public int getSlotCount() {
      return this.canAccess() ? this.line().positions().size() * this.slotsPerCabinet() : 0;
   }

   @Override
   public BarCabinetLineStorage.Slot getSlot(int slot) {
      while (this.slots.size() <= slot) {
         this.slots.add(new BarCabinetLineStorage.Slot(this.slots.size()));
      }

      return this.slots.get(slot);
   }

   @Override
   public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
      if (!this.canAccess() || maxAmount <= 0) {
         return 0L;
      } else {
         long inserted = 0L;
         int slotCount = this.getSlotCount();

         for (int i = 0; i < slotCount && inserted < maxAmount; i++) {
            inserted += this.getSlot(i).insert(resource, maxAmount - inserted, transaction);
         }

         return inserted;
      }
   }

   @Override
   public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
      if (!this.canAccess() || maxAmount <= 0) {
         return 0L;
      } else {
         long extracted = 0L;
         int slotCount = this.getSlotCount();

         for (int i = 0; i < slotCount && extracted < maxAmount; i++) {
            extracted += this.getSlot(i).extract(resource, maxAmount - extracted, transaction);
         }

         return extracted;
      }
   }

   @Override
   public boolean supportsInsertion() {
      return true;
   }

   @Override
   public boolean supportsExtraction() {
      return true;
   }

   @Override
   public java.util.Iterator<StorageView<ItemVariant>> iterator() {
      List<StorageView<ItemVariant>> views = new ArrayList<>();

      for (int i = 0; i < this.getSlotCount(); i++) {
         views.add(this.getSlot(i));
      }

      return views.iterator();
   }

   private class Slot extends SingleStackStorage {
      private final int index;

      Slot(int index) {
         this.index = index;
      }

      @Override
      protected ItemStack getStack() {
         ItemStack stack = BarCabinetLineStorage.this.currentStack(this.index);
         return stack == null ? ItemStack.EMPTY : stack;
      }

      @Override
      protected void setStack(ItemStack stack) {
         BarCabinetLineStorage.this.applyStack(this.index, stack);
      }

      @Override
      // CGT PORT: SingleStackStorage.getCapacity(ItemVariant) возвращает int в Fabric Transfer API
      protected int getCapacity(ItemVariant item) {
         int slotsPerCabinet = BarCabinetLineStorage.this.slotsPerCabinet();
         BlockEntity cabinet = BarCabinetLineStorage.this.cabinetForSlot(this.index, slotsPerCabinet);
         return cabinet instanceof CellarCabinetBlockEntity ? 64 : 1;
      }

      @Override
      protected boolean canInsert(ItemVariant item) {
         return BarCabinetLineStorage.this.insertAllowed(this.index, item);
      }

      @Override
      protected boolean canExtract(ItemVariant item) {
         return BarCabinetLineStorage.this.extractAllowed(this.index, item);
      }

      @Override
      protected void onFinalCommit() {
         BarCabinetLineStorage.this.markCabinetChanged(this.index);
      }
   }
}
