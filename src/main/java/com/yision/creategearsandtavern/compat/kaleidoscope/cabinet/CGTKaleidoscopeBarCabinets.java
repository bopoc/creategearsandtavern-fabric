package com.yision.creategearsandtavern.compat.kaleidoscope.cabinet;

import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BarCabinetBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.CellarCabinetBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModBlocks;
import com.zurrtum.create.api.packager.InventoryIdentifier;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;

public class CGTKaleidoscopeBarCabinets {
   public static void registerTransfer() {
      registerItemStorage(ModBlocks.BAR_CABINET_BE);
      registerItemStorage(ModBlocks.CELLAR_CABINET_BE);
   }

   private static void registerItemStorage(net.minecraft.world.level.block.entity.BlockEntityType<?> type) {
      ItemStorage.SIDED.registerForBlockEntity(
         (BlockEntity be, Direction side) -> BarCabinetLineStorage.create(be, side), type
      );
   }

   public static void registerCreateCompat() {
      registerInventoryIdentifier(ModBlocks.BAR_CABINET, true);
      registerInventoryIdentifier(ModBlocks.GLASS_BAR_CABINET, true);
      registerInventoryIdentifier(ModBlocks.CELLAR_CABINET, false);
   }

   private static void registerInventoryIdentifier(net.minecraft.world.level.block.Block block, boolean bar) {
      if (block != null) {
         InventoryIdentifier.REGISTRY.register(block, (InventoryIdentifier.Finder)(level, state, face) -> {
            if (!(state.getBlock() instanceof BarCabinetBlock) && !(state.getBlock() instanceof CellarCabinetBlock)) {
               return null;
            } else {
               BarCabinetLineCache.LineView line = BarCabinetLineCache.get(level, face.getPos(), state);
               if (line.positions().isEmpty()) {
                  return null;
               } else {
                  BoundingBox bounds = BoundingBox.fromCorners((Vec3i)line.positions().getFirst(), (Vec3i)line.positions().getLast());
                  return new InventoryIdentifier.Bounds(bounds);
               }
            }
         });
      }
   }
}
