package com.yision.creategearsandtavern.content.fluids.drink;

import com.github.ysbbbbbb.kaleidoscopetavern.datamap.data.DrinkEffectData;
import com.yision.creategearsandtavern.registry.CGTDataComponents;
import com.yision.creategearsandtavern.registry.CGTFluids;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluid;

/**
 * CGT PORT: в оригинале это класс, расширяющий NeoForge VirtualFluid, с вложенным
 * FluidType (описание + качество). На Fabric 26.2 виртуальный флюид создаётся
 * через Create-класс FluidEntry (still/flowing без блока и ведра), а логика
 * описания перенесена в клиентский обработчик (FluidVariantRenderHandler).
 */
public final class KaleidoscopeDrinkFluid {
   public static final String QUALITY_NAME_TRANSLATION_KEY = "fluid.creategearsandtavern.kaleidoscope_drink.with_quality";

   private KaleidoscopeDrinkFluid() {
   }

   public static KaleidoscopeDrinkVariant variant(FluidStack stack) {
      Identifier drinkId = resolveDrinkId(stack);
      KaleidoscopeDrinkVariant stored = stack.get(CGTDataComponents.KALEIDOSCOPE_DRINK_VARIANT);
      int level = stored != null && stored.drinkId().equals(drinkId) ? stored.brewLevel() : 0;
      return new KaleidoscopeDrinkVariant(drinkId, CGTDrinkCatalog.normalizedBrewLevel(drinkId, level));
   }

   public static boolean hasValidIdentity(FluidStack stack) {
      CGTDrinkDefinition definition = CGTFluids.definition(stack.getFluid());
      if (definition == null) {
         return false;
      } else {
         KaleidoscopeDrinkVariant stored = stack.get(CGTDataComponents.KALEIDOSCOPE_DRINK_VARIANT);
         return stored == null || stored.drinkId().equals(definition.drinkId());
      }
   }

   public static Identifier resolveDrinkId(FluidStack stack) {
      CGTDrinkDefinition definition = CGTFluids.definition(stack.getFluid());
      if (definition == null) {
         throw new IllegalArgumentException("Unknown drink fluid: " + stack.getFluid());
      } else {
         return definition.drinkId();
      }
   }

   /** CGT PORT: описание флюида в 26.2 строится из имени предмета-напитка. */
   public static String descriptionKey(Fluid fluid) {
      CGTDrinkDefinition definition = CGTFluids.definition(fluid);
      return definition == null ? null : definition.item().getDescriptionId();
   }
}
