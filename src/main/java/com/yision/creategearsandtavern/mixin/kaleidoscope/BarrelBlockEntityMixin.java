package com.yision.creategearsandtavern.mixin.kaleidoscope;

import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BarrelBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.BarrelBlockEntity;
import com.yision.creategearsandtavern.compat.kaleidoscope.KaleidoscopeBarrelParts;
import com.yision.creategearsandtavern.compat.kaleidoscope.KaleidoscopeBarrelProxy;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// CGT PORT: loadAdditional/saveAdditional в 26.2 используют ValueInput/ValueOutput
// вместо (CompoundTag, Provider).
@Mixin({BarrelBlockEntity.class})
public class BarrelBlockEntityMixin implements KaleidoscopeBarrelProxy {
   @Unique
   private static final String CGT_CONTROLLER_POS_TAG = "cgt_controller_pos";
   @Unique
   private static final String CGT_PROXY_PART_TAG = "cgt_proxy_part";
   @Unique
   private static final String CGT_REDSTONE_POWERED_TAG = "cgt_redstone_powered";
   @Unique
   private BlockPos cgt$controllerPos;
   @Unique
   private boolean cgt$proxyPart;
   @Unique
   private boolean cgt$structureInitialized;
   @Unique
   private boolean cgt$redstonePowered;

   @Inject(
      method = {"loadAdditional"},
      at = {@At("TAIL")}
   )
   private void cgt$loadProxyData(ValueInput input, CallbackInfo ci) {
      // CGT PORT: this миксина не связан иерархией с целью — каст через Object
      BarrelBlockEntity self = (BarrelBlockEntity)(Object)this;
      this.cgt$controllerPos = input
         .getLong("cgt_controller_pos")
         .<BlockPos>map(BlockPos::of)
         .orElseGet(self::getBlockPos);
      this.cgt$proxyPart = input.getBooleanOr("cgt_proxy_part", false);
      this.cgt$redstonePowered = input.getBooleanOr("cgt_redstone_powered", false);
      this.cgt$structureInitialized = false;
   }

   @Inject(
      method = {"saveAdditional"},
      at = {@At("TAIL")}
   )
   private void cgt$saveProxyData(ValueOutput output, CallbackInfo ci) {
      if (this.cgt$controllerPos != null) {
         output.putLong("cgt_controller_pos", this.cgt$controllerPos.asLong());
      }

      output.putBoolean("cgt_proxy_part", this.cgt$proxyPart);
      output.putBoolean("cgt_redstone_powered", this.cgt$redstonePowered);
   }

   @Inject(
      method = {"tick"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cgt$manageProxyTick(Level level, CallbackInfo ci) {
      BarrelBlockEntity self = (BarrelBlockEntity)(Object)this;
      if (this.cgt$proxyPart) {
         ci.cancel();
      } else if (!level.isClientSide() && !this.cgt$structureInitialized) {
         this.cgt$initializeStructure(self);
      }
   }

   @Unique
   private void cgt$initializeStructure(BarrelBlockEntity controller) {
      Level level = controller.getLevel();
      if (level != null) {
         BlockState state = controller.getBlockState();
         if (!(state.getBlock() instanceof BarrelBlock)) {
            this.cgt$structureInitialized = true;
         } else {
            BlockPos origin = BarrelBlock.getOriginPos(controller.getBlockPos(), state);

            for (BlockPos partPos : KaleidoscopeBarrelParts.positions(origin)) {
               BlockState partState = level.getBlockState(partPos);
               if (partState.getBlock() instanceof BarrelBlock) {
                  BarrelBlockEntity barrelPart;
                  if (level.getBlockEntity(partPos) instanceof BarrelBlockEntity typed) {
                     barrelPart = typed;
                  } else {
                     BlockEntity created = new BarrelBlockEntity(partPos, partState);
                     level.setBlockEntity(created);
                     if (!(created instanceof BarrelBlockEntity typed)) {
                        continue;
                     }

                     barrelPart = typed;
                  }

                  KaleidoscopeBarrelProxy proxy = (KaleidoscopeBarrelProxy)barrelPart;
                  proxy.cgt$setControllerPos(origin);
                  proxy.cgt$setProxyPart(!partPos.equals(origin));
                  proxy.cgt$setStructureInitialized(true);
                  barrelPart.setChanged();
               }
            }

            this.cgt$controllerPos = origin;
            this.cgt$proxyPart = !controller.getBlockPos().equals(origin);
            this.cgt$structureInitialized = true;
            controller.setChanged();
         }
      }
   }

   @Override
   public BlockPos cgt$getControllerPos() {
      BarrelBlockEntity self = (BarrelBlockEntity)(Object)this;
      return this.cgt$controllerPos == null ? self.getBlockPos() : this.cgt$controllerPos;
   }

   @Override
   public void cgt$setControllerPos(BlockPos controllerPos) {
      this.cgt$controllerPos = controllerPos;
   }

   @Override
   public boolean cgt$isProxyPart() {
      return this.cgt$proxyPart;
   }

   @Override
   public void cgt$setProxyPart(boolean proxyPart) {
      this.cgt$proxyPart = proxyPart;
   }

   @Override
   public boolean cgt$isStructureInitialized() {
      return this.cgt$structureInitialized;
   }

   @Override
   public void cgt$setStructureInitialized(boolean initialized) {
      this.cgt$structureInitialized = initialized;
   }

   @Override
   public boolean cgt$isRedstonePowered() {
      return this.cgt$redstonePowered;
   }

   @Override
   public void cgt$setRedstonePowered(boolean powered) {
      this.cgt$redstonePowered = powered;
   }
}
