package com.yision.creategearsandtavern.compat.kaleidoscope.shaker;

import com.github.ysbbbbbb.kaleidoscopetavern.init.ModBlocks;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModItems;
import com.github.ysbbbbbb.kaleidoscopetavern.item.ShakerItem;
import com.yision.creategearsandtavern.registry.CGTDataComponents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * CGT PORT: в оригинале — NeoForge UseItemOnBlockEvent (UsePhase.ITEM_AFTER_BLOCK)
 * отменял частичный вылив (SHAKER_COCKTAIL_AMOUNT 1..249) в пустую посуду.
 * У Fabric такого события нет; UseBlockCallback срабатывает до блочного
 * взаимодействия. Клик шейкером с результатом по EMPTY_GLASSWARE ничего не делает
 * в блочной фазе (GlasswareHolderBlock возвращает PASS), поэтому отмена здесь
 * даёт тот же эффект: ShakerItem.useOn не вызывается.
 */
public final class CGTShakerInteractionEvents {
   private CGTShakerInteractionEvents() {
   }

   public static void register() {
      UseBlockCallback.EVENT.register(CGTShakerInteractionEvents::onUseBlock);
   }

   private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hitResult) {
      var held = player.getItemInHand(hand);
      if (held.getItem() != ModItems.SHAKER || !ShakerItem.hasResult(held)) {
         return InteractionResult.PASS;
      } else if (!level.getBlockState(hitResult.getBlockPos()).is(ModBlocks.EMPTY_GLASSWARE)) {
         return InteractionResult.PASS;
      } else {
         Integer amount = ShakerItem.getResult(held).get(CGTDataComponents.SHAKER_COCKTAIL_AMOUNT);
         return amount != null && amount >= 1 && amount <= 249 ? InteractionResult.FAIL : InteractionResult.PASS;
      }
   }
}
