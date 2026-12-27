package com.yision.creategearsandtavern.mixin.kaleidoscope;

import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.BarrelBlockEntity;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({BarrelBlockEntity.class})
public interface BarrelBlockEntityAccessor {
   @Accessor("recipeId")
   void cgt$setRecipeId(Identifier var1);

   @Accessor("brewLevel")
   void cgt$setBrewLevel(int var1);

   @Accessor("brewTime")
   void cgt$setBrewTime(int var1);
}
