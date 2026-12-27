package com.yision.creategearsandtavern.compat.kaleidoscope.client;

/**
 * CGT PORT: duck-интерфейс для render-state — в 26.2 у BlockEntityRenderState нет
 * ни blockState, ни ссылки на BlockEntity, поэтому признак «прокси-часть бочки»
 * выставляется в фазе extractRenderState и читается в submit.
 * CGT PORT: лежит ВНЕ пакета mixin — классы из mixin-пакета запрещено грузить
 * напрямую (IllegalClassLoadError), а duck-интерфейсы на него ссылаются.
 */
public interface CGTProxyRenderState {
   void cgt$setProxyPart(boolean proxyPart);

   boolean cgt$isProxyPart();
}
