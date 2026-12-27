package com.yision.creategearsandtavern.client;

import com.yision.creategearsandtavern.compat.kaleidoscope.cabinet.BarCabinetLineCache;
import com.yision.creategearsandtavern.content.fluids.drink.client.DrinkColors;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public class CreateGearsandTavernClient implements ClientModInitializer {
   @Override
   public void onInitializeClient() {
      DrinkColors.registerClient();
      // CGT PORT (multiplayer): на клиенте кэш линий шкафов привязан к ClientLevel —
      // чистим его при смене мира/измерения и выходе из мультиплеера, чтобы не
      // держать ссылки на старые Level'ы.
      ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> BarCabinetLineCache.clear());
      ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> BarCabinetLineCache.clear());
   }
}
