package com.yision.creategearsandtavern.mixin;

import com.yision.creategearsandtavern.registry.CGTFluids;
import net.minecraft.core.registries.BuiltInRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * CGT PORT: точка «после всех entrypoint'ов, до заморозки реестров».
 * Fabric Loader вызывает entrypoints в порядке модов, а не зависимостей, поэтому
 * напитки kaleidoscope_tavern регистрируются ПОСЛЕ нашего onInitialize и «наш»
 * скан реестра предметов находит 0 напитков. fabric-registry-sync вызывает
 * BuiltInRegistries.bootStrap() ещё раз строго после всех entrypoint'ов
 * (MainMixin.afterModInit на выделенном сервере, MinecraftMixin.afterModInit на
 * клиенте), и ВНУТРИ него ванила реально выполняет freeze() — поэтому регистрация
 * флюидов обязана произойти в HEAD: TAIL уже после freeze, и ванила падает с
 * «Some intrusive holders were not registered» (конструктор Fluid сам зовёт
 * createIntrusiveHolder, и любой созданный, но не зарегистрированный флюид
 * валит freeze). Ранний ванильный вызов bootStrap (из Bootstrap.wrapStreams)
 * fabric редиректит на createContents, так что сюда он не доходит; guard ready
 * в CGTFluids — на всякий случай.
 */
@Mixin({BuiltInRegistries.class})
public abstract class CGTBootstrapMixin {
   @Inject(
      method = {"bootStrap"},
      at = {@At("HEAD")}
   )
   private static void cgt$finalizeDrinkRegistration(CallbackInfo ci) {
      CGTFluids.finalizeRegistration();
   }
}
