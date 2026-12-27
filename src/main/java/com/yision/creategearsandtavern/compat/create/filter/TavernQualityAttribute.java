package com.yision.creategearsandtavern.compat.create.filter;

import com.github.ysbbbbbb.kaleidoscopetavern.init.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.zurrtum.create.content.logistics.item.filter.attribute.ItemAttribute;
import com.zurrtum.create.content.logistics.item.filter.attribute.ItemAttributeType;
import com.yision.creategearsandtavern.content.fluids.drink.CGTDrinkCatalog;
import com.yision.creategearsandtavern.content.fluids.drink.CGTDrinkDefinition;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/** CGT PORT: API ItemAttribute/ItemAttributeType Fabric-порта совпадает с NeoForge. */
public record TavernQualityAttribute(int brewLevel) implements ItemAttribute {
   public static final MapCodec<TavernQualityAttribute> CODEC = Codec.intRange(1, 6)
      .xmap(TavernQualityAttribute::new, TavernQualityAttribute::brewLevel)
      .fieldOf("brew_level");
   public static final StreamCodec<ByteBuf, TavernQualityAttribute> STREAM_CODEC = ByteBufCodecs.VAR_INT
      .map(TavernQualityAttribute::new, TavernQualityAttribute::brewLevel);

   private static int extractBrewLevel(ItemStack stack) {
      CGTDrinkDefinition definition = CGTDrinkCatalog.byItem(stack.getItem());
      if (!stack.isEmpty() && definition != null && definition.qualityAware()) {
         int brewLevel = stack.getOrDefault((DataComponentType<Integer>)ModDataComponents.BREW_LEVEL, 0);
         return brewLevel >= 1 && brewLevel <= 6 ? brewLevel : -1;
      } else {
         return -1;
      }
   }

   @Override
   public boolean appliesTo(ItemStack stack, Level level) {
      return extractBrewLevel(stack) == this.brewLevel;
   }

   @Override
   public ItemAttributeType getType() {
      return CGTItemAttributeTypes.TAVERN_QUALITY;
   }

   @Override
   public String getTranslationKey() {
      return "creategearsandtavern.tavern_quality";
   }

   @Override
   public Object[] getTranslationParameters() {
      return new Object[]{Component.translatable("message.kaleidoscope_tavern.barrel.brew_level." + this.brewLevel)};
   }

   public static class Type implements ItemAttributeType {
      @Override
      @NotNull
      public ItemAttribute createAttribute() {
         return new TavernQualityAttribute(1);
      }

      @Override
      public List<ItemAttribute> getAllAttributes(ItemStack stack, Level level) {
         int brewLevel = TavernQualityAttribute.extractBrewLevel(stack);
         return brewLevel < 1 ? List.of() : List.of(new TavernQualityAttribute(brewLevel));
      }

      @Override
      public MapCodec<? extends ItemAttribute> codec() {
         return TavernQualityAttribute.CODEC;
      }

      @Override
      // CGT PORT: метод ItemAttributeType в Fabric-порте называется packetCodec()
      public StreamCodec<? super RegistryFriendlyByteBuf, ? extends ItemAttribute> packetCodec() {
         return TavernQualityAttribute.STREAM_CODEC;
      }
   }
}
