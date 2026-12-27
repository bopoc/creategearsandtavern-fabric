package com.yision.creategearsandtavern.compat.kaleidoscope.cabinet;

import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BarCabinetBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.CellarCabinetBlock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class BarCabinetLineCache {
   private static final int MAX_CONNECTED_CABINETS = 16;
   // CGT PORT (multiplayer): в одиночке кеш доступен с серверного и клиентского
   // потоков (клиентский рендер/поиск storages) — обертка synchronized; Level не
   // переопределяет equals, поэтому IdentityHashMap корректен как ключ по идентичности.
   private static final Map<Level, Map<BlockPos, BarCabinetLineCache.LineView>> CACHE =
      Collections.synchronizedMap(new IdentityHashMap<>());

   private BarCabinetLineCache() {
   }

   public static BarCabinetLineCache.LineView get(Level level, BlockPos pos, BlockState state) {
      if (level != null && pos != null && isCabinetState(state)) {
         // CGT PORT (multiplayer): levelCache — обычный HashMap, поэтому все
         // обращения к нему (get/put/remove/clear) выполняются под монитором CACHE.
         synchronized (CACHE) {
            Map<BlockPos, BarCabinetLineCache.LineView> levelCache = CACHE.computeIfAbsent(level, ignored -> new HashMap<>());
            BarCabinetLineCache.LineView cached = levelCache.get(pos);
            if (cached != null && cached.isValidFor(level, pos, state)) {
               return cached;
            } else {
               BarCabinetLineCache.LineView rebuilt = scan(level, pos, state);

               for (BlockPos part : rebuilt.positions()) {
                  levelCache.put(part, rebuilt);
               }

               return rebuilt;
            }
         }
      } else {
         return BarCabinetLineCache.LineView.empty();
      }
   }

   /** CGT PORT (multiplayer): очистка при остановке сервера — иначе утекают Level'ы. */
   public static void clear() {
      synchronized (CACHE) {
         CACHE.clear();
      }
   }

   /** CGT PORT (multiplayer): очистка кэша одного уровня (выгрузка мира/сервера, выход из мультиплеера). */
   public static void clearLevel(@Nullable Level level) {
      if (level != null) {
         synchronized (CACHE) {
            CACHE.remove(level);
         }
      }
   }

   // CGT PORT: NeoForge level.invalidateCapabilities убран — на Fabric transfer-storage
   // создаётся заново при каждом find(), достаточно чистить собственный кэш линий.
   public static void invalidateAround(Level level, BlockPos pos) {
      if (level != null && pos != null) {
         synchronized (CACHE) {
            Map<BlockPos, BarCabinetLineCache.LineView> levelCache = CACHE.get(level);
            if (levelCache == null) {
               return;
            }

            BarCabinetLineCache.LineView existing = levelCache.remove(pos);
            if (existing != null) {
               for (BlockPos part : existing.positions()) {
                  levelCache.remove(part);
               }
            }

            for (Direction direction : Plane.HORIZONTAL) {
               BlockPos neighbor = pos.relative(direction);
               BarCabinetLineCache.LineView neighborLine = levelCache.remove(neighbor);
               if (neighborLine != null) {
                  for (BlockPos part : neighborLine.positions()) {
                     levelCache.remove(part);
                  }
               }
            }
         }
      }
   }

   private static BarCabinetLineCache.LineView scan(Level level, BlockPos pos, BlockState state) {
      Direction facing = (Direction)state.getValue(BarCabinetBlock.FACING);
      Direction left = facing.getClockWise();
      Direction right = facing.getCounterClockWise();
      Block lineBlock = state.getBlock();
      BlockPos start = pos;

      for (int leftSteps = 0; matches(level, start.relative(left), facing, lineBlock); leftSteps++) {
         if (leftSteps >= 15) {
            return BarCabinetLineCache.LineView.empty();
         }

         start = start.relative(left);
      }

      List<BlockPos> positions = new ArrayList<>();

      BlockPos cursor;
      for (cursor = start; positions.size() < 16 && matches(level, cursor, facing, lineBlock); cursor = cursor.relative(right)) {
         positions.add(cursor.immutable());
      }

      return matches(level, cursor, facing, lineBlock)
         ? BarCabinetLineCache.LineView.empty()
         : new BarCabinetLineCache.LineView(List.copyOf(positions), facing, lineBlock, level.getGameTime(), hash(level, positions, facing));
   }

   private static boolean matches(Level level, BlockPos pos, Direction facing, Block lineBlock) {
      BlockState state = level.getBlockState(pos);
      return state.getBlock() == lineBlock && state.getValue(BarCabinetBlock.FACING) == facing && level.getBlockEntity(pos) != null;
   }

   private static boolean isCabinetState(BlockState state) {
      return state != null
         && (state.getBlock() instanceof BarCabinetBlock || state.getBlock() instanceof CellarCabinetBlock)
         && state.hasProperty(BarCabinetBlock.FACING);
   }

   private static int hash(Level level, List<BlockPos> positions, Direction facing) {
      int result = facing.ordinal();

      for (BlockPos part : positions) {
         BlockState state = level.getBlockState(part);
         result = 31 * result + part.hashCode();
         result = 31 * result + state.getBlock().hashCode();
         result = 31 * result + ((Direction)state.getValue(BarCabinetBlock.FACING)).ordinal();
      }

      return result;
   }

   public record LineView(List<BlockPos> positions, Direction facing, Block lineBlock, long scannedAtGameTime, int structureHash) {
      private static final BarCabinetLineCache.LineView EMPTY = new BarCabinetLineCache.LineView(List.of(), Direction.NORTH, Blocks.AIR, -1L, 0);

      static BarCabinetLineCache.LineView empty() {
         return EMPTY;
      }

      boolean isValidFor(Level level, BlockPos queriedPos, BlockState queriedState) {
         if (!this.positions.isEmpty() && this.positions.contains(queriedPos)) {
            if (!BarCabinetLineCache.isCabinetState(queriedState)
               || queriedState.getBlock() != this.lineBlock
               || queriedState.getValue(BarCabinetBlock.FACING) != this.facing) {
               return false;
            } else if (BarCabinetLineCache.hash(level, this.positions, this.facing) != this.structureHash) {
               return false;
            } else {
               Direction left = this.facing.getClockWise();
               Direction right = this.facing.getCounterClockWise();
               BlockPos first = this.positions.getFirst();
               BlockPos last = this.positions.getLast();
               return !BarCabinetLineCache.matches(level, first.relative(left), this.facing, this.lineBlock)
                  && !BarCabinetLineCache.matches(level, last.relative(right), this.facing, this.lineBlock);
            }
         } else {
            return false;
         }
      }

      BlockEntity blockEntityAt(Level level, int cabinetIndex) {
         return cabinetIndex >= 0 && cabinetIndex < this.positions.size() ? level.getBlockEntity(this.positions.get(cabinetIndex)) : null;
      }
   }
}
