package com.yision.creategearsandtavern.mixin.kaleidoscope.client;

import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BarrelBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.BarrelBlockEntity;
import com.github.ysbbbbbb.kaleidoscopetavern.client.render.block.BarrelBlockEntityRender;
import com.github.ysbbbbbb.kaleidoscopetavern.client.render.renderstate.BarrelBlockEntityRenderState;
import com.yision.creategearsandtavern.compat.kaleidoscope.client.CGTProxyRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// CGT PORT: в 26.2 BE-рендер перешёл на render-state пайплайн (extract/submit),
// а у BlockEntityRenderState нет ни blockState, ни ссылки на world. Оригинальный
// аддон вычислял «контроллер или прокси-часть» прямо в render() из getBlockState();
// здесь то же самое делается в extractRenderState (там доступен BlockEntity),
// результат кладётся на duck-поле state-класса и читается в submit.
// CGT PORT: признак НЕ хранится в BlockEntity — он не синхронизируется на клиент
// (update-пакет Kaleidoscope не содержит наших NBT-ключей), поэтому вычисляется
// каждый кадр из getOriginPos, как в оригинале.
@Mixin({BarrelBlockEntityRender.class})
public class BarrelBlockEntityRenderMixin {
   @Inject(
      method = {"extractRenderState(Lcom/github/ysbbbbbb/kaleidoscopetavern/blockentity/brew/BarrelBlockEntity;Lcom/github/ysbbbbbb/kaleidoscopetavern/client/render/renderstate/BarrelBlockEntityRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cgt$skipProxyExtract(
      BarrelBlockEntity blockEntity,
      BarrelBlockEntityRenderState barrel,
      float partialTick,
      Vec3 cameraPos,
      ModelFeatureRenderer.CrumblingOverlay crumblingOverlay,
      CallbackInfo ci
   ) {
      boolean proxyPart = BarrelBlock.getOriginPos(blockEntity.getBlockPos(), blockEntity.getBlockState())
         .equals(blockEntity.getBlockPos()) == false;
      ((CGTProxyRenderState)(Object)barrel).cgt$setProxyPart(proxyPart);
      if (proxyPart) {
         // не извлекаем состояние: facing и остальное остались бы пустыми,
         // а submit для прокси-части всё равно отменяется по флагу
         ci.cancel();
      }
   }

   @Inject(
      method = {"submit(Lcom/github/ysbbbbbb/kaleidoscopetavern/client/render/renderstate/BarrelBlockEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cgt$renderOnlyController(
      BarrelBlockEntityRenderState barrel,
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      CameraRenderState cameraRenderState,
      CallbackInfo ci
   ) {
      if (((CGTProxyRenderState)(Object)barrel).cgt$isProxyPart()) {
         ci.cancel();
      }
   }
}
