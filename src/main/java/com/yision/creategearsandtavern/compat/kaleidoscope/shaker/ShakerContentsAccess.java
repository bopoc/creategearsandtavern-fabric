package com.yision.creategearsandtavern.compat.kaleidoscope.shaker;

import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.mixology.ShakerBlockEntity;
import com.github.ysbbbbbb.kaleidoscopetavern.item.ShakerItem;
import com.github.ysbbbbbb.kaleidoscopetavern.util.neo.ItemStackHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public interface ShakerContentsAccess {
   ItemStackHandler getStorage();

   ItemStack getResult();

   void setStorage(ItemStackHandler var1);

   void setResult(ItemStack var1);

   void clear();

   void markChanged();

   boolean isBlockForm();

   public static final class BlockShakerContentsAccess implements ShakerContentsAccess {
      private final ShakerBlockEntity blockEntity;

      public BlockShakerContentsAccess(ShakerBlockEntity blockEntity) {
         this.blockEntity = blockEntity;
      }

      @Override
      public ItemStackHandler getStorage() {
         return this.blockEntity.getStorage();
      }

      @Override
      public ItemStack getResult() {
         return this.blockEntity.getResult();
      }

      @Override
      public void setStorage(ItemStackHandler handler) {
         this.blockEntity.setStorage(handler);
      }

      @Override
      public void setResult(ItemStack result) {
         this.blockEntity.setResult(result);
      }

      @Override
      public void clear() {
         ItemStackHandler empty = new ItemStackHandler(3);
         this.setStorage(empty);
         this.setResult(ItemStack.EMPTY);
         this.markChanged();
      }

      @Override
      public void markChanged() {
         this.blockEntity.setChanged();
         this.syncToClient();
      }

      private void syncToClient() {
         Level level = this.blockEntity.getLevel();
         if (level != null) {
            BlockPos pos = this.blockEntity.getBlockPos();
            BlockState state = this.blockEntity.getBlockState();
            level.sendBlockUpdated(pos, state, state, 2);
         }
      }

      @Override
      public boolean isBlockForm() {
         return true;
      }

      public ShakerBlockEntity blockEntity() {
         return this.blockEntity;
      }
   }

   public static final class ItemShakerContentsAccess implements ShakerContentsAccess {
      private final ItemStack stack;

      public ItemShakerContentsAccess(ItemStack stack) {
         this.stack = stack;
      }

      @Override
      public ItemStackHandler getStorage() {
         return ShakerItem.getStorage(this.stack);
      }

      @Override
      public ItemStack getResult() {
         return ShakerItem.getResult(this.stack);
      }

      @Override
      public void setStorage(ItemStackHandler handler) {
         ShakerItem.setStorage(this.stack, handler);
      }

      @Override
      public void setResult(ItemStack result) {
         ShakerItem.setResult(this.stack, result);
      }

      @Override
      public void clear() {
         ShakerItem.removeAll(this.stack);
      }

      @Override
      public void markChanged() {
      }

      @Override
      public boolean isBlockForm() {
         return false;
      }

      public ItemStack stack() {
         return this.stack;
      }
   }
}
