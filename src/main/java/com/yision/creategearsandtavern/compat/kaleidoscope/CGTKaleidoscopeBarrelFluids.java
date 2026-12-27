package com.yision.creategearsandtavern.compat.kaleidoscope;

import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BarrelBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.BarrelBlockEntity;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModBlocks;
import com.github.ysbbbbbb.kaleidoscopetavern.util.fluids.CustomFluidTank;
import com.github.ysbbbbbb.kaleidoscopetavern.util.neo.ItemStackHandler;
import com.yision.creategearsandtavern.compat.fabric.ItemStackHandlerStorage;
import com.yision.creategearsandtavern.content.fluids.drink.CGTDrinkCatalog;
import com.yision.creategearsandtavern.content.fluids.drink.DrinkFluidConversions;
import com.yision.creategearsandtavern.content.fluids.drink.DrinkItemFluidInventory;
import com.yision.creategearsandtavern.mixin.kaleidoscope.BarrelBlockEntityAccessor;
import com.zurrtum.create.api.packager.InventoryIdentifier;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.SlottedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/**
 * CGT PORT: замена NeoForge-регистрации capabilities (FluidHandler.BLOCK /
 * ItemHandler.BLOCK) на Fabric transfer API. Логика виртуального drain
 * варящейся бочки сохранена; остаток хранится в дроплях (20250 = 1 бутылка).
 */
public class CGTKaleidoscopeBarrelFluids {
   private static final Map<String, Long> VIRTUAL_DRAIN_REMAINDER = new ConcurrentHashMap<>();
   // CGT PORT (multiplayer): пустой слот для недоступной стороны BarrelItemStorage.
   private static final net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage<ItemVariant> EMPTY_ITEM_SLOT =
      new net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage<>() {
         @Override
         public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
            return 0L;
         }

         @Override
         public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
            return 0L;
         }

         @Override
         public boolean isResourceBlank() {
            return true;
         }

         @Override
         public ItemVariant getResource() {
            return ItemVariant.blank();
         }

         @Override
         public long getAmount() {
            return 0L;
         }

         @Override
         public long getCapacity() {
            return 0L;
         }
      };

   public static void registerTransfer() {
      FluidStorage.SIDED.registerForBlockEntity(CGTKaleidoscopeBarrelFluids.BarrelFluidStorage::create, ModBlocks.BARREL_BE);
      ItemStorage.SIDED.registerForBlockEntity(CGTKaleidoscopeBarrelFluids.BarrelItemStorage::create, ModBlocks.BARREL_BE);
   }

   public static void registerCreateCompat() {
      InventoryIdentifier.REGISTRY.register(ModBlocks.BARREL, (level, state, face) -> {
         BlockPos origin = BarrelBlock.getOriginPos(face.getPos(), state);
         return new InventoryIdentifier.Bounds(BoundingBox.fromCorners(origin.offset(-1, 0, -1), origin.offset(1, 2, 1)));
      });
   }

   @Nullable
   private static BlockEntity resolveController(Level level, BlockEntity fallback, BlockPos blockPos, BlockState blockState) {
      if (fallback instanceof KaleidoscopeBarrelProxy proxy) {
         BlockPos controllerPos = proxy.cgt$getControllerPos();
         if (controllerPos != null && level != null) {
            BlockEntity controller = level.getBlockEntity(controllerPos);
            if (controller != null) {
               return controller;
            }
         }
      }

      if (blockState == null || !(blockState.getBlock() instanceof BarrelBlock)) {
         return fallback;
      } else {
         BlockPos originPos = BarrelBlock.getOriginPos(blockPos, blockState);
         BlockEntity controller = level == null ? null : level.getBlockEntity(originPos);
         return controller == null ? fallback : controller;
      }
   }

   @Nullable
   private static BarrelBlockEntity asBarrel(@Nullable BlockEntity blockEntity) {
      return blockEntity instanceof BarrelBlockEntity barrel ? barrel : null;
   }

   private static void syncChanged(@Nullable BlockEntity blockEntity) {
      if (blockEntity != null) {
         blockEntity.setChanged();
         if (blockEntity instanceof BarrelBlockEntity barrel) {
            barrel.refresh();
         } else {
            Level level = blockEntity.getLevel();
            if (level != null) {
               BlockPos pos = blockEntity.getBlockPos();
               BlockState state = level.getBlockState(pos);
               level.sendBlockUpdated(pos, state, state, 3);
            }
         }
      }
   }

   @Nullable
   private static String key(@Nullable BlockEntity barrel) {
      // CGT PORT (multiplayer): остаток виртуального drain — серверное состояние.
      // В одиночке клиент и сервер живут в одном JVM и ключ dimension|pos у них
      // совпадает: клиентская итерация стораджа (visibleFluid -> clearRemainder)
      // могла бы стереть серверный остаток. Считаем ключ только для ServerLevel.
      if (barrel != null && barrel.getLevel() instanceof ServerLevel serverLevel) {
         return serverLevel.dimension().identifier() + "|" + barrel.getBlockPos().asLong();
      } else {
         return null;
      }
   }

   private static long getRemainder(BlockEntity barrel) {
      String key = key(barrel);
      return key == null ? 0L : VIRTUAL_DRAIN_REMAINDER.getOrDefault(key, 0L);
   }

   private static void setRemainder(BlockEntity barrel, long remainder) {
      String key = key(barrel);
      if (key != null) {
         if (remainder <= 0L) {
            VIRTUAL_DRAIN_REMAINDER.remove(key);
         } else {
            VIRTUAL_DRAIN_REMAINDER.put(key, remainder);
         }
      }
   }

   private static void clearRemainder(BlockEntity barrel) {
      String key = key(barrel);
      if (key != null) {
         VIRTUAL_DRAIN_REMAINDER.remove(key);
      }
   }

   /** CGT PORT (multiplayer): очистка временного серверного состояния при остановке сервера. */
   public static void clearServerState() {
      VIRTUAL_DRAIN_REMAINDER.clear();
   }

   /**
    * CGT PORT (multiplayer): сброс остатка виртуального drain при разрушении/замене
    * бочки — иначе запись остаётся в статической карте после исчезновения бочки
    * (утечка + возможное влияние на новую бочку в той же позиции).
    */
   public static void clearRemainderAt(@Nullable Level level, @Nullable BlockPos pos) {
      if (level instanceof ServerLevel serverLevel && pos != null) {
         VIRTUAL_DRAIN_REMAINDER.remove(serverLevel.dimension().identifier() + "|" + pos.asLong());
      }
   }

   private static boolean consumeVirtualOutput(BlockEntity barrel, long drainedAmount) {
      BarrelBlockEntity typed = asBarrel(barrel);
      // CGT PORT (multiplayer): mutate-ветка только на сервере (см. key()).
      if (typed != null && drainedAmount > 0L && typed.getLevel() instanceof ServerLevel) {
         long pending = getRemainder(typed) + drainedAmount;
         int bottles = (int)(pending / DrinkItemFluidInventory.SERVING);
         long remainder = pending % DrinkItemFluidInventory.SERVING;
         ItemStackHandler output = typed.getOutput();
         if (bottles > 0) {
            output.extractItem(0, bottles, false);
         }

         if (!output.getStackInSlot(0).isEmpty()) {
            setRemainder(typed, remainder);
            syncChanged(typed);
            return true;
         } else {
            clearRemainder(typed);
            typed.clearItemsAndFluid();
            BarrelBlockEntityAccessor accessor = (BarrelBlockEntityAccessor)typed;
            accessor.cgt$setRecipeId(null);
            accessor.cgt$setBrewLevel(0);
            accessor.cgt$setBrewTime(-1);
            syncChanged(typed);
            return true;
         }
      } else {
         return false;
      }
   }

   static boolean isVisibleDrinkItem(@Nullable Identifier itemId) {
      return itemId != null && BuiltInRegistries.ITEM.getOptional(itemId).map(CGTDrinkCatalog::byItem).isPresent();
   }

   private static FluidStack tankFluid(CustomFluidTank tank) {
      FluidVariant variant = tank.getFluidVariant();
      return variant.isBlank() ? FluidStack.EMPTY : new FluidStack(variant.getFluid(), (int)tank.getFluidAmountTransfer(), variant.getComponentsPatch());
   }

   private static FluidStack visibleFluid(BarrelBlockEntity barrel) {
      FluidStack current = tankFluid(barrel.getFluid());
      if (!current.isEmpty()) {
         clearRemainder(barrel);
         return current;
      } else if (!barrel.isBrewing()) {
         clearRemainder(barrel);
         return FluidStack.EMPTY;
      } else {
         ItemStack result = barrel.getOutput().getStackInSlot(0);
         if (result.isEmpty()) {
            clearRemainder(barrel);
            return FluidStack.EMPTY;
         } else {
            Identifier itemId = BuiltInRegistries.ITEM.getKey(result.getItem());
            if (!CGTKaleidoscopeBarrelFluids.isVisibleDrinkItem(itemId)) {
               clearRemainder(barrel);
               return FluidStack.EMPTY;
            } else {
               try {
                  long availableAmount = Math.max(0L, result.getCount() * (long)DrinkItemFluidInventory.SERVING - getRemainder(barrel));
                  int visibleBrewLevel = CGTDrinkCatalog.normalizedBrewLevel(
                     CGTDrinkCatalog.byItem(result.getItem()).drinkId(), Math.max(1, barrel.getBrewLevel())
                  );
                  return DrinkFluidConversions.fromItem(result, (int)Math.min(availableAmount, 2147483647L), visibleBrewLevel);
               } catch (IllegalArgumentException var6) {
                  CGTKaleidoscopeBarrelFluids.clearRemainder(barrel);
                  return FluidStack.EMPTY;
               }
            }
         }
      }
   }

   private static boolean isAllowedAccessSide(BlockState state, @Nullable Direction accessSide) {
      return KaleidoscopeBarrelSides.isAllowedAutomationSide(state, accessSide);
   }

   private static class BarrelFluidStorage implements Storage<FluidVariant> {
      private final BlockEntity context;
      private final Direction accessSide;

      @Nullable
      static Storage<FluidVariant> create(BlockEntity be, @Nullable Direction side) {
         return CGTKaleidoscopeBarrelFluids.isAllowedAccessSide(be.getBlockState(), side) ? new CGTKaleidoscopeBarrelFluids.BarrelFluidStorage(be, side) : null;
      }

      private BarrelFluidStorage(BlockEntity context, Direction accessSide) {
         this.context = context;
         this.accessSide = accessSide;
      }

      private BarrelBlockEntity controller() {
         BlockEntity resolved = CGTKaleidoscopeBarrelFluids.resolveController(this.context.getLevel(), this.context, this.context.getBlockPos(), this.context.getBlockState());
         BarrelBlockEntity barrel = CGTKaleidoscopeBarrelFluids.asBarrel(resolved);
         return barrel == null ? null : barrel;
      }

      private boolean canAccess() {
         return CGTKaleidoscopeBarrelFluids.isAllowedAccessSide(this.context.getBlockState(), this.accessSide);
      }

      private void syncOnCommit(TransactionContext transaction, BlockEntity barrel) {
         // CGT PORT: OuterCloseCallback.afterOuterClose(Result) — один параметр
         transaction.addOuterCloseCallback(result -> {
            if (result == TransactionContext.Result.COMMITTED) {
               CGTKaleidoscopeBarrelFluids.syncChanged(barrel);
            }
         });
      }

      @Override
      public long insert(FluidVariant resource, long maxAmount, TransactionContext transaction) {
         if (!this.canAccess() || resource.isBlank() || maxAmount <= 0L) {
            return 0L;
         } else {
            BarrelBlockEntity barrel = this.controller();
            if (barrel == null || barrel.isBrewing()) {
               return 0L;
            } else {
               long filled = barrel.getFluid().insert(resource, maxAmount, transaction);
               if (filled > 0L) {
                  this.syncOnCommit(transaction, barrel);
               }

               return filled;
            }
         }
      }

      @Override
      public long extract(FluidVariant resource, long maxAmount, TransactionContext transaction) {
         if (!this.canAccess() || maxAmount <= 0L) {
            return 0L;
         } else {
            BarrelBlockEntity barrel = this.controller();
            if (barrel == null) {
               return 0L;
            } else {
               CustomFluidTank tank = barrel.getFluid();
               if (tank.getFluidAmountTransfer() <= 0L && barrel.isBrewing()) {
                  FluidStack visible = CGTKaleidoscopeBarrelFluids.visibleFluid(barrel);
                  if (visible.isEmpty()) {
                     return 0L;
                  } else {
                     FluidVariant expected = FluidVariant.of(visible.getFluid(), visible.getComponentChanges());
                     if (!expected.equals(resource)) {
                        return 0L;
                     } else {
                        long drained = Math.min(maxAmount, visible.getAmount());
                        if (drained <= 0L) {
                           return 0L;
                        } else {
                           transaction.addOuterCloseCallback(result -> {
                              if (result == TransactionContext.Result.COMMITTED) {
                                 CGTKaleidoscopeBarrelFluids.consumeVirtualOutput(barrel, drained);
                              }
                           });
                           return drained;
                        }
                     }
                  }
               } else if (barrel.isBrewing()) {
                  return 0L;
               } else {
                  long extracted = tank.extract(resource, maxAmount, transaction);
                  if (extracted > 0L) {
                     this.syncOnCommit(transaction, barrel);
                  }

                  return extracted;
               }
            }
         }
      }

      @Override
      public Iterator<StorageView<FluidVariant>> iterator() {
         if (!this.canAccess()) {
            return List.<StorageView<FluidVariant>>of().iterator();
         } else {
            BarrelBlockEntity barrel = this.controller();
            if (barrel == null) {
               return List.<StorageView<FluidVariant>>of().iterator();
            } else {
               FluidStack visible;
               long capacity;
               if (barrel.getFluid().getFluidAmountTransfer() > 0L) {
                  visible = CGTKaleidoscopeBarrelFluids.tankFluid(barrel.getFluid());
                  capacity = barrel.getFluid().getCapacityTransfer();
               } else {
                  visible = CGTKaleidoscopeBarrelFluids.visibleFluid(barrel);
                  capacity = barrel.isBrewing() ? visible.getAmount() : barrel.getFluid().getCapacityTransfer();
               }

               if (visible.isEmpty()) {
                  return List.<StorageView<FluidVariant>>of().iterator();
               } else {
                  FluidVariant variant = FluidVariant.of(visible.getFluid(), visible.getComponentChanges());
                  return List.<StorageView<FluidVariant>>of(new CGTKaleidoscopeBarrelFluids.BarrelFluidStorage.View(variant, visible.getAmount(), capacity)).iterator();
               }
            }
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

      private class View implements StorageView<FluidVariant> {
         private final FluidVariant variant;
         private final long amount;
         private final long capacity;

         View(FluidVariant variant, long amount, long capacity) {
            this.variant = variant;
            this.amount = amount;
            this.capacity = capacity;
         }

         @Override
         public long extract(FluidVariant extractedFluid, long maxAmount, TransactionContext transaction) {
            return BarrelFluidStorage.this.extract(extractedFluid, maxAmount, transaction);
         }

         @Override
         public boolean isResourceBlank() {
            return this.variant.isBlank();
         }

         @Override
         public FluidVariant getResource() {
            return this.variant;
         }

         @Override
         public long getAmount() {
            return this.amount;
         }

         @Override
         public long getCapacity() {
            return this.capacity;
         }
      }
   }

   private static class BarrelItemStorage implements SlottedStorage<ItemVariant> {
      private final BlockEntity context;
      private final Direction accessSide;
      private final SlottedStorage<ItemVariant> delegate;

      @Nullable
      static SlottedStorage<ItemVariant> create(BlockEntity be, @Nullable Direction side) {
         if (!CGTKaleidoscopeBarrelFluids.isAllowedAccessSide(be.getBlockState(), side)) {
            return null;
         } else {
            BlockEntity resolved = CGTKaleidoscopeBarrelFluids.resolveController(be.getLevel(), be, be.getBlockPos(), be.getBlockState());
            BarrelBlockEntity barrel = CGTKaleidoscopeBarrelFluids.asBarrel(resolved);
            if (barrel == null) {
               return null;
            } else {
               // CGT PORT: ingredient-хендлер бочки имеет пустой onContentsChanged (в отличие от
               // флюидного танка с this::refresh) — без этого колбэка извлечение трубой не вызывает
               // refresh(): клиент не получает update-пакет, и вынутый предмет продолжает «плавать»,
               // плюс BE не помечается изменённым для сохранения.
               return new CGTKaleidoscopeBarrelFluids.BarrelItemStorage(
                  be, side, ItemStackHandlerStorage.of(barrel.getIngredient(), () -> {
                     if (barrel.getLevel() != null && !barrel.getLevel().isClientSide()) {
                        barrel.refresh();
                     }
                  })
               );
            }
         }
      }

      private BarrelItemStorage(BlockEntity context, Direction accessSide, SlottedStorage<ItemVariant> delegate) {
         this.context = context;
         this.accessSide = accessSide;
         this.delegate = delegate;
      }

      private BarrelBlockEntity controller() {
         BlockEntity resolved = CGTKaleidoscopeBarrelFluids.resolveController(this.context.getLevel(), this.context, this.context.getBlockPos(), this.context.getBlockState());
         return CGTKaleidoscopeBarrelFluids.asBarrel(resolved);
      }

      private boolean canAccess() {
         return CGTKaleidoscopeBarrelFluids.isAllowedAccessSide(this.context.getBlockState(), this.accessSide);
      }

      @Override
      public int getSlotCount() {
         return this.canAccess() ? this.delegate.getSlotCount() : 0;
      }

      @Override
      public net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage<ItemVariant> getSlot(int slot) {
         // CGT PORT (multiplayer): при запрещённой стороне слот недоступен (пустой).
         return this.canAccess() ? this.delegate.getSlot(slot) : CGTKaleidoscopeBarrelFluids.EMPTY_ITEM_SLOT;
      }

      @Override
      public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
         BarrelBlockEntity barrel = this.controller();
         if (!this.canAccess() || barrel == null || barrel.isBrewing()) {
            return 0L;
         } else {
            return this.delegate.insert(resource, maxAmount, transaction);
         }
      }

      @Override
      public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
         BarrelBlockEntity barrel = this.controller();
         if (!this.canAccess() || barrel == null || barrel.isBrewing()) {
            return 0L;
         } else {
            return this.delegate.extract(resource, maxAmount, transaction);
         }
      }

      @Override
      public Iterator<StorageView<ItemVariant>> iterator() {
         // CGT PORT (multiplayer): при запрещённой стороне итератор пуст.
         return this.canAccess() ? this.delegate.iterator() : List.<StorageView<ItemVariant>>of().iterator();
      }

      @Override
      public boolean supportsInsertion() {
         return true;
      }

      @Override
      public boolean supportsExtraction() {
         return true;
      }
   }
}
