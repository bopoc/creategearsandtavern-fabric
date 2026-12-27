package com.yision.creategearsandtavern.compat.kaleidoscope.shaker;

import com.github.ysbbbbbb.kaleidoscopetavern.init.ModItems;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yision.creategearsandtavern.registry.CGTRecipeSerializers;
import com.zurrtum.create.AllRecipeTypes;
import com.zurrtum.create.content.processing.basin.BasinInput;
import com.zurrtum.create.content.processing.basin.BasinRecipe;
import com.zurrtum.create.content.processing.recipe.HeatCondition;
import com.zurrtum.create.content.processing.recipe.ProcessingOutput;
import com.zurrtum.create.content.processing.recipe.SizedIngredient;
import com.zurrtum.create.foundation.blockEntity.behaviour.filtering.ServerFilteringBehaviour;
import com.zurrtum.create.foundation.fluid.FluidIngredient;
import com.zurrtum.create.foundation.recipe.TimedRecipe;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * CGT PORT: в порте Create рецепты — record'ы с собственным matches/apply
 * (без ProcessingRecipe-иерархии NeoForge). Кодек повторяет шип оригинала
 * (processing_time/results/heat_requirement/fluid_ingredients/ingredients),
 * но без валидации «results обязателен» — шейкерный рецепт выдаёт результат
 * динамически через ShakerMixing.
 */
public record CGTShakerMixingRecipe(
   int time,
   List<ProcessingOutput> results,
   HeatCondition heat,
   List<FluidIngredient> fluidIngredients,
   List<SizedIngredient> ingredients
) implements BasinRecipe, TimedRecipe {
   public static final MapCodec<CGTShakerMixingRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(
      instance -> instance.group(
            Codec.INT.optionalFieldOf("processing_time", 100).forGetter(CGTShakerMixingRecipe::time),
            ProcessingOutput.CODEC.listOf().optionalFieldOf("results", List.of()).forGetter(CGTShakerMixingRecipe::results),
            HeatCondition.CODEC.optionalFieldOf("heat_requirement", HeatCondition.NONE).forGetter(CGTShakerMixingRecipe::heat),
            FluidIngredient.CODEC.listOf().optionalFieldOf("fluid_ingredients", List.of()).forGetter(CGTShakerMixingRecipe::fluidIngredients),
            SizedIngredient.LIST_CODEC.optionalFieldOf("ingredients", List.of()).forGetter(CGTShakerMixingRecipe::ingredients)
         )
         .apply(instance, CGTShakerMixingRecipe::new)
   );
   public static final StreamCodec<RegistryFriendlyByteBuf, CGTShakerMixingRecipe> STREAM_CODEC = StreamCodec.composite(
      ByteBufCodecs.INT,
      CGTShakerMixingRecipe::time,
      ProcessingOutput.STREAM_CODEC.apply(ByteBufCodecs.list()),
      CGTShakerMixingRecipe::results,
      HeatCondition.PACKET_CODEC,
      CGTShakerMixingRecipe::heat,
      FluidIngredient.PACKET_CODEC.apply(ByteBufCodecs.list()),
      CGTShakerMixingRecipe::fluidIngredients,
      SizedIngredient.PACKET_CODEC.apply(ByteBufCodecs.list()),
      CGTShakerMixingRecipe::ingredients,
      CGTShakerMixingRecipe::new
   );

   public boolean matches(BasinInput input, Level world) {
      if (!this.heat.testBlazeBurner(input.heat())) {
         return false;
      } else {
         ServerFilteringBehaviour filter = input.filter();
         if (filter == null) {
            return false;
         } else if (!filter.test(new ItemStack(ModItems.SHAKER))) {
            return false;
         } else {
            List<ItemStack> outputs = BasinRecipe.tryCraft(input, this.ingredients);
            if (outputs == null) {
               return false;
            } else if (!BasinRecipe.matchFluidIngredient(input, this.fluidIngredients)) {
               return false;
            } else {
               ItemStack result = ShakerMixing.peekCapturedMixerResult();
               if (!result.isEmpty()) {
                  outputs.add(result);
               }

               return input.acceptOutputs(outputs, List.of(), true);
            }
         }
      }
   }

   @Override
   public boolean apply(BasinInput input) {
      if (!this.heat.testBlazeBurner(input.heat())) {
         return false;
      } else {
         Deque<Runnable> changes = new ArrayDeque<>();
         List<ItemStack> outputs = BasinRecipe.prepareCraft(input, this.ingredients, changes);
         if (outputs == null) {
            return false;
         } else if (!BasinRecipe.prepareFluidCraft(input, this.fluidIngredients, changes)) {
            return false;
         } else {
            ItemStack result = ShakerMixing.consumeCapturedMixerResult();
            if (!result.isEmpty()) {
               outputs.add(result);
            }

            if (!input.acceptOutputs(outputs, List.of(), true)) {
               return false;
            } else {
               changes.forEach(Runnable::run);
               return input.acceptOutputs(outputs, List.of(), false);
            }
         }
      }
   }

   public int getIngredientSize() {
      return this.fluidIngredients.size() + this.ingredients.size();
   }

   @Override
   public RecipeSerializer<CGTShakerMixingRecipe> getSerializer() {
      return CGTRecipeSerializers.SHAKER_MIXING;
   }

   @Override
   // CGT PORT: Recipe<T>.getType() возвращает RecipeType<? extends Recipe<T>>;
   // AllRecipeTypes.MIXING типизирован RecipeType<MixingRecipe>, а MixingRecipe
   // тоже Recipe<BasinInput>, поэтому подходим под wildcard
   public RecipeType<? extends Recipe<BasinInput>> getType() {
      return AllRecipeTypes.MIXING;
   }
}
