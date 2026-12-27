package com.yision.creategearsandtavern.mixin.kaleidoscope;

import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BarrelBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.BarrelBlockEntity;
import com.yision.creategearsandtavern.compat.kaleidoscope.CGTKaleidoscopeBarrelFluids;
import com.yision.creategearsandtavern.compat.kaleidoscope.KaleidoscopeBarrelParts;
import com.yision.creategearsandtavern.compat.kaleidoscope.KaleidoscopeBarrelProxy;
import com.yision.creategearsandtavern.compat.kaleidoscope.KaleidoscopeBarrelSides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
// CGT PORT: neighborChanged в 26.2 принимает Orientation вместо BlockPos fromPos
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// CGT PORT: ItemInteractionResult (1.21.1) → InteractionResult (26.2).
@Mixin({BarrelBlock.class})
public abstract class BarrelBlockMixin extends BaseEntityBlock {
   protected BarrelBlockMixin(Properties properties) {
      super(properties);
   }

   @Inject(
      method = {"newBlockEntity"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cgt$createBlockEntityForEveryPart(BlockPos pos, BlockState state, CallbackInfoReturnable<BlockEntity> cir) {
      cir.setReturnValue(new BarrelBlockEntity(pos, state));
   }

   @Override
   protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation fromPos, boolean isMoving) {
      super.neighborChanged(state, level, pos, block, fromPos, isMoving);
      if (!level.isClientSide()) {
         cgt$syncRedstoneLid(level, BarrelBlock.getOriginPos(pos, state));
      }
   }

   // CGT PORT (multiplayer): onRemove удалён в 26.2 — очищаем остаток виртуального
   // drain бочки при разрушении/замене любого её блока (affectNeighborsAfterRemoval
   // вызывается из ServerLevel.updateNeighboursOnBlockSet только на сервере).
   @Override
   protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
      super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
      if (state.getBlock() instanceof BarrelBlock) {
         CGTKaleidoscopeBarrelFluids.clearRemainderAt(level, BarrelBlock.getOriginPos(pos, state));
      }
   }

   @Inject(
      method = {"setPlacedBy"},
      at = {@At("TAIL")}
   )
   private void cgt$syncLidAfterPlacement(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity entity, ItemStack stack, CallbackInfo ci) {
      if (!level.isClientSide()) {
         cgt$syncRedstoneLid(level, BarrelBlock.getOriginPos(pos, state));
      }
   }

   @Inject(
      method = {"useItemOn"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cgt$lockLidInteractionWhenPowered(
      ItemStack stack,
      BlockState state,
      Level level,
      BlockPos pos,
      Player player,
      InteractionHand hand,
      BlockHitResult hitResult,
      CallbackInfoReturnable<InteractionResult> cir
   ) {
      if (hand == InteractionHand.MAIN_HAND) {
         if (state.getValue(BarrelBlock.LAYER) == AttachFace.CEILING) {
            BlockPos origin = BarrelBlock.getOriginPos(pos, state);
            if (cgt$isRedstonePowered(level, origin)) {
               cir.setReturnValue(InteractionResult.SUCCESS);
            }
         }
      }
   }

   @Unique
   private static void cgt$syncRedstoneLid(Level level, BlockPos origin) {
      if (level.getBlockEntity(origin) instanceof BarrelBlockEntity barrel) {
         if (barrel instanceof KaleidoscopeBarrelProxy proxy) {
            boolean powered = cgt$hasAllowedRedstoneSignal(level, origin);
            if (powered != proxy.cgt$isRedstonePowered()) {
               proxy.cgt$setRedstonePowered(powered);
               if (powered) {
                  barrel.closeLid(null);
               } else {
                  barrel.openLid(null);
               }

               // CGT PORT (multiplayer): refresh() = setChanged() + sendBlockUpdated,
               // чтобы клиент гарантированно получил состояние крышки/флага питания.
               barrel.refresh();
            }
         }
      }
   }

   @Unique
   private static boolean cgt$isRedstonePowered(Level level, BlockPos origin) {
      return level.getBlockEntity(origin) instanceof BarrelBlockEntity barrel && barrel instanceof KaleidoscopeBarrelProxy proxy
         ? proxy.cgt$isRedstonePowered()
         : cgt$hasAllowedRedstoneSignal(level, origin);
   }

   @Unique
   private static boolean cgt$hasAllowedRedstoneSignal(Level level, BlockPos origin) {
      for (BlockPos partPos : KaleidoscopeBarrelParts.positions(origin)) {
         BlockState partState = level.getBlockState(partPos);
         if (partState.getBlock() instanceof BarrelBlock) {
            for (Direction side : Direction.values()) {
               if (KaleidoscopeBarrelSides.isAllowedAutomationSide(partState, side) && level.getSignal(partPos.relative(side), side) > 0) {
                  return true;
               }
            }
         }
      }

      return false;
   }
}
