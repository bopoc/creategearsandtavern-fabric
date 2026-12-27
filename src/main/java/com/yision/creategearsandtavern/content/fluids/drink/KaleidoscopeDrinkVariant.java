package com.yision.creategearsandtavern.content.fluids.drink;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

public record KaleidoscopeDrinkVariant(Identifier drinkId, int brewLevel) {
   public static final Codec<KaleidoscopeDrinkVariant> CODEC = RecordCodecBuilder.create(
      instance -> instance.group(
            Identifier.CODEC.fieldOf("drink_id").forGetter(KaleidoscopeDrinkVariant::drinkId),
            Codec.INT.fieldOf("brew_level").forGetter(KaleidoscopeDrinkVariant::brewLevel)
         )
         .apply(instance, KaleidoscopeDrinkVariant::new)
   );
   public static final StreamCodec<ByteBuf, KaleidoscopeDrinkVariant> STREAM_CODEC = StreamCodec.composite(
      Identifier.STREAM_CODEC,
      KaleidoscopeDrinkVariant::drinkId,
      ByteBufCodecs.VAR_INT,
      KaleidoscopeDrinkVariant::brewLevel,
      KaleidoscopeDrinkVariant::new
   );

   public CGTDrinkDefinition definition() {
      return CGTDrinkCatalog.byDrinkId(this.drinkId);
   }

   public String qualityTranslationKey() {
      return "message.kaleidoscope_tavern.barrel.brew_level." + this.brewLevel;
   }
}
