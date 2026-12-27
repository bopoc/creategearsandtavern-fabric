package com.yision.creategearsandtavern.mixin;

import com.yision.creategearsandtavern.content.fluids.drink.CGTDrinkDefinition;
import com.yision.creategearsandtavern.registry.CGTFluids;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluid;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * CGT PORT: create-fly строит имя флюида как Component.translatable("block.<ns>.<path>")
 * по ключу реестра (FluidStack.getName), а наши виртуальные напитки по этому ключу
 * в lang не описаны. Подменяем имя на имя предмета напитка (ключ item-описания
 * kaleidoscope — локализуется во всех её языках). CreateLang.fluidName →
 * FluidStack.getName, так что покрывает очки (goggles), гейджи и тултипы Create.
 */
@Mixin({FluidStack.class})
public abstract class CGTFluidStackNameMixin {
   @Shadow
   @Final
   private Fluid fluid;

   @Inject(
      method = {"getName"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cgt$drinkName(CallbackInfoReturnable<Component> cir) {
      CGTDrinkDefinition definition = CGTFluids.definition(this.fluid);
      if (definition != null) {
         cir.setReturnValue(Component.translatable(definition.item().getDescriptionId()));
      }
   }
}
