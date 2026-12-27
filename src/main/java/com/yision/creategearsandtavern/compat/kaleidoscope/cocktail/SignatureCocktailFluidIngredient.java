package com.yision.creategearsandtavern.compat.kaleidoscope.cocktail;

import com.github.ysbbbbbb.kaleidoscopetavern.init.ModItems;
import com.github.ysbbbbbb.kaleidoscopetavern.item.SignatureCocktailBlockItem;
import com.mojang.serialization.MapCodec;
import com.yision.creategearsandtavern.content.fluids.drink.CGTDrinkCatalog;
import com.yision.creategearsandtavern.content.fluids.drink.DrinkItemFluidInventory;
import com.yision.creategearsandtavern.content.fluids.drink.KaleidoscopeDrinkFluid;
import com.yision.creategearsandtavern.registry.CGTFluids;
import com.zurrtum.create.foundation.fluid.FluidIngredient;
import com.zurrtum.create.foundation.fluid.FluidIngredientSerializer;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/**
 * CGT PORT: NeoForge FluidIngredient → Create Fabric FluidIngredient
 * (dispatch через FluidIngredientSerializer.REGISTRY строковым ключом).
 * Захват последнего совпавшего стека сохранён (ThreadLocal).
 */
public final class SignatureCocktailFluidIngredient implements FluidIngredient {
   public static final SignatureCocktailFluidIngredient INSTANCE = new SignatureCocktailFluidIngredient();
   // CGT PORT: MapCodec.unit/StreamCodec.unit принимают константное значение, не лямбду
   public static final MapCodec<SignatureCocktailFluidIngredient> CODEC = MapCodec.unit(INSTANCE);
   public static final StreamCodec<RegistryFriendlyByteBuf, SignatureCocktailFluidIngredient> PACKET_CODEC = StreamCodec.unit(INSTANCE);
   public static final FluidIngredientSerializer SERIALIZER = FluidIngredientSerializer.register(
      "creategearsandtavern:signature_cocktail",
      type -> new FluidIngredientSerializer() {
         @Override
         public String type() {
            return type;
         }

         @Override
         public MapCodec<? extends FluidIngredient> codec() {
            return SignatureCocktailFluidIngredient.CODEC;
         }

         @Override
         // CGT PORT: StreamCodec с двумя тип-аргументами
         public StreamCodec<RegistryFriendlyByteBuf, ? extends FluidIngredient> packetCodec() {
            return SignatureCocktailFluidIngredient.PACKET_CODEC;
         }
      }
   );
   private static final ThreadLocal<FluidStack> LAST_MATCHED = new ThreadLocal<>();

   public static SignatureCocktailFluidIngredient instance() {
      return INSTANCE;
   }

   private SignatureCocktailFluidIngredient() {
   }

   public static FluidStack consumeMatchedFluid() {
      FluidStack fluid = LAST_MATCHED.get();
      LAST_MATCHED.remove();
      return fluid == null ? FluidStack.EMPTY : fluid;
   }

   @Override
   public boolean test(FluidStack fluidStack) {
      LAST_MATCHED.remove();
      if (fluidStack == null || fluidStack.isEmpty()) {
         return false;
      } else if (CGTFluids.definition(fluidStack.getFluid()) == null) {
         return false;
      } else if (!CGTDrinkCatalog.isSignatureCocktail(KaleidoscopeDrinkFluid.variant(fluidStack).drinkId())) {
         return false;
      } else {
         LAST_MATCHED.set(fluidStack.copy());
         return true;
      }
   }

   @Override
   public int amount() {
      return DrinkItemFluidInventory.SERVING;
   }

   @Override
   public List<Fluid> getMatchingFluids() {
      return List.of(CGTFluids.getEntry(CGTDrinkCatalog.SIGNATURE_COCKTAIL_ID).source());
   }

   @Override
   public List<FluidStack> getMatchingFluidStacks() {
      return List.of(
         CGTFluids.signatureCocktailStack(DrinkItemFluidInventory.SERVING, List.of(), SignatureCocktailBlockItem.getColor(new ItemStack(ModItems.SIGNATURE_COCKTAIL)))
      );
   }

   @Override
   public FluidIngredientSerializer getSerializer() {
      return SERIALIZER;
   }

   /** CGT PORT: инициализация статического SERIALIZER при загрузке класса. */
   public static void touch() {
   }

   @Override
   public int hashCode() {
      return SignatureCocktailFluidIngredient.class.hashCode();
   }

   @Override
   public boolean equals(Object obj) {
      return obj instanceof SignatureCocktailFluidIngredient;
   }
}
