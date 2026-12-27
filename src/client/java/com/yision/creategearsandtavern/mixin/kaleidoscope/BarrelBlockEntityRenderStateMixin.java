package com.yision.creategearsandtavern.mixin.kaleidoscope.client;

import com.github.ysbbbbbb.kaleidoscopetavern.client.render.renderstate.BarrelBlockEntityRenderState;
import com.yision.creategearsandtavern.compat.kaleidoscope.client.CGTProxyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin({BarrelBlockEntityRenderState.class})
public class BarrelBlockEntityRenderStateMixin implements CGTProxyRenderState {
   @Unique
   private boolean cgt$proxyPart;

   @Override
   public void cgt$setProxyPart(boolean proxyPart) {
      this.cgt$proxyPart = proxyPart;
   }

   @Override
   public boolean cgt$isProxyPart() {
      return this.cgt$proxyPart;
   }
}
