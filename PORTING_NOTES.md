# Create: Gears and Tavern — порт на Fabric 26.2

Контракт портирования (для всех участников работы).

## Целевая среда
- Minecraft 26.2, Fabric Loader 0.20.1, Fabric API 0.161.2+26.2, Java 25
- Официальные маппинги 26.2 (ванилла): `net.minecraft.resources.Identifier` (НЕ ResourceLocation),
  `net.minecraft.world.level.storage.ValueInput/ValueOutput` вместо CompoundTag в BlockEntity-методах,
  `InteractionResult` вместо ItemInteractionResult в useItemOn и т.п.
- Зависимости: `com.zurrtum.create.*` (Create Fabric порт, create-fly 6.0.9-2, modid `create`),
  `com.github.ysbbbbbb.kaleidoscopetavern.*` (Kaleidoscope Tavern Fabric порт, modid `kaleidoscope_tavern`)

## Декомпилированные источники (для сверки API)
Локальные рабочие копии декомпилированных jar (вне репозитория, для сверки):
- Аддон (оригинал, NeoForge 1.21.1) — пакет `com.yision.creategearsandtavern`
- Create Fabric порт — пакет `com.zurrtum.create` (create-fly)
- Kaleidoscope Fabric порт — пакет `com.github.ysbbbbbb.kaleidoscopetavern`
- Распакованные JAR (ресурсы, данные) тех же модов

## Целевой проект (корень репозитория)
- `src/main/java/com/yision/creategearsandtavern/...` — общий код
- `src/client/java/com/yision/creategearsandtavern/client/...` — клиентский код (split source sets, loom)
- `src/main/resources/` — fabric.mod.json, миксины, assets, data

## Ключевые API-факты (проверено по декомпилированным источникам)
- Create: БЕЗ Registrate — регистрация через `Registry.register`/статические поля.
- Create рецепты: record-классы, свой MapCodec/StreamCodec, `SERIALIZER = new RecipeSerializer(MAP_CODEC, STREAM_CODEC)`.
  `RecipeSerializer` в 26.2 — record(MapCodec, StreamCodec). Базового ProcessingRecipe НЕТ.
  `MixingRecipe implements BasinRecipe, TimedRecipe`; спот использует `FillingBySpout` + `getRecipeFor(AllRecipeTypes.FILLING, FillingInput, world)`.
  Миксер: `BasinOperatingBlockEntity` → `recipe.matches(new BasinInput(...), level)` / `recipe.apply(...)`.
- Create FluidStack: `com.zurrtum.create.infrastructure.fluids.FluidStack` — компонентная модель:
  `new FluidStack(Fluid, int)`, `set/get/remove(DataComponentType)`, `copyWithAmount`, `getComponentChanges()`,
  `directComponents()`, `FluidStack.areFluidsAndComponentsEqual(a,b)`, `getAmount/setAmount(int)`, `isEmpty`, `isOf(Fluid)`.
- Флюиды Create: `FluidEntry` (public, поле `still`/`flowing` — FlowableFluid, без блока/ведра) — виртуальные флюиды.
- Transfer API: `net.fabricmc.fabric.api.transfer.v1.*`; `FluidStorage.ITEM.registerForItems(provider, items...)`,
  `FluidStorage.SIDED.registerForBlockEntity(fn, type)`, `ItemStorage.SIDED.registerForBlockEntity(fn, type)`.
  `ContainerItemContext` для item-хендлеров.
- Create-внутренний реестр item-флюидов: `com.zurrtum.create.AllFluidItemInventory.ALL` (public Map<Item, Entry>,
  `new Entry(Supplier<FluidItemInventoryWrapper>)`) — аддон МОЖЕТ класть туда свои записи.
- Шейкер/бочки Kaleidoscope: СВОЙ `com.github.ysbbbbbb.kaleidoscopetavern.util.neo.ItemStackHandler`
  (IItemHandler API: getSlots/insertItem/extractItem/setStackInSlot/getStackInSlot/isItemValid/getSlotLimit).
  `CustomFluidTank extends SingleVariantStorage<FluidVariant>` — транзакционно-осведомлённый Storage.
- CustomIngredient (ингредиенты-предметы): `net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredient`
  + `CustomIngredientSerializer.register(...)`; в JEI-коде Create видно `(FabricIngredient)ingredient).getCustomIngredient()`.
- FluidIngredient Create: `com.zurrtum.create.foundation.fluid.FluidIngredient` (интерфейс: amount(), test(FluidStack),
  getMatchingFluids(), getMatchingFluidStacks(), getSerializer()) + `FluidIngredientSerializer` (Map<String, serializer> REGISTRY,
  `register(String type, Function<String, Serializer>)`, record Serializer(String type)).
- CreateRegistries: `com.zurrtum.create.api.registry.CreateRegistries.ARM_INTERACTION_POINT_TYPE` / `ITEM_ATTRIBUTE_TYPE`
  — vanilla-style реестры, `Registry.register(CreateRegistries.ARM_INTERACTION_POINT_TYPE, Identifier, type)`.
- ArmInteractionPoint: класс с `type/level/pos/mode/cachedState` полями protected; методы insert/getSlotCount/extract/
  getInteractionPositionVector/serialize/deserialize — совместимы с оригиналом. Mode — вложенный enum.
- ItemAttribute (26.2): `appliesTo(ItemStack, Level)`, `getType()`, `getTranslationKey()`, `getTranslationParameters()`;
  ItemAttributeType: `createAttribute()`, `getAllAttributes(ItemStack, Level)`, `codec()`, `packetCodec()` (назыв. streamCodec в ориг.).
- InventoryIdentifier: `com.zurrtum.create.api.packager.InventoryIdentifier` — `REGISTRY` (SimpleRegistry<Block, Finder>),
  `Finder.find(Level, BlockState, BlockFace) -> InventoryIdentifier` (@Nullable), record `Bounds(BoundingBox)`.
- SchematicRequirementRegistries: `com.zurrtum.create.api.schematic.requirement.SchematicRequirementRegistries.BLOCKS`
  (SimpleRegistry<Block, BlockRequirement>); `ItemRequirement` в `com.zurrtum.create.content.schematics.requirement`
  (`ItemUseType.CONSUME`, `StrictNbtStackRequirement`, `ItemRequirement.of(state, be)`, `ItemRequirement.INVALID`).
  SafeNbtWriterRegistry: `com.zurrtum.create.api.schematic.nbt.SafeNbtWriterRegistry.REGISTRY`
  (`SimpleRegistry<BlockEntityType<?>, SafeNbtWriter>`; `writeSafe(BlockEntity, CompoundTag, Provider)`).
- BlockHelper: `com.zurrtum.create.foundation.utility.BlockHelper.destroyBlock(...)`.
- PotionFluidHandler: `com.zurrtum.create.content.fluids.potion.PotionFluidHandler` — `fillBottle(ItemStack, FluidStack)`,
  `getFluidFromPotion(PotionContents, BottleType, int)`. Флюид зелья = `AllFluids.POTION` с компонентами
  `AllDataComponents.POTION_FLUID_BOTTLE_TYPE` (`com.zurrtum.create.infrastructure.component.BottleType`).
- Kaleidoscope ModDataComponents (Fabric): поля-константы БЕЗ Supplier: BREW_LEVEL, SHAKER_RESULT,
  SIGNATURE_COCKTAIL_EFFECTS, SIGNATURE_COCKTAIL_COLOR.
- ValueInput/ValueOutput в BlockEntity: `input.getLong(key).orElse(def)`, `input.getBooleanOr(key, def)`,
  `output.putLong(key, v)`, `output.putBoolean(key, v)`.
- Клиент 26.2: item-модельный пайплайн переделан (submit-рендер, `net.minecraft.client.resources.model.geometry.BakedQuad`,
  нет классического `BakedModel.getQuads`/`ItemColors.getModel`) — пиксельный скрейпинг цветов из DrinkColors НЕ портируем.
  Вместо него: `FluidVariantRendering.register(fluid, handler)` (тинт) + `AllFluidConfigs.MODEL.put(fluid, Unbaked)`
  (текстуры `create:block/potion_still|potion_flow`; Create сам подмешивает MODEL в FluidStateModelSet миксином).
- CompactingRecipe в create-fly НЕ имеет fluid_results (только items). Соки (ориг. compacting → 1000 mB флюида)
  сконвертированы в `create:mixing` с `fluid_results` (81000 дроплей = 1000 mB) — расхождение: пресс → миксер.
- Fabric custom ingredient в JSON диспетчится по ключу **"fabric:type"** (не "type").
- ИНГРЕДИЕНТЫ РЕЦЕПТОВ 26.2: ваниль убрала объектную форму `{"item": ...}`/`{"tag": ...}` — только
  строки: `"minecraft:apple"` или тег `"#c:fruits/grapes"` (префикс #). Все рецептыdatapack'а
  (7 соков) были с объектами → молча не парсились (не в RecipeManager, не в JEI, миксер не крафтит).
  Переписаны на строки ×8. Эталон формата — рецепты самого create-fly (data/create/recipe/).
- Recipe JSON `neoforge:conditions` удалены; зависимость на kaleidoscope_tavern — required в fabric.mod.json.

## API-факты ваниллы 26.2, всплывшие при компиляции (все исправлены в коде)
- `BlockBehaviour.onRemove` удалён — вместо него `affectNeighborsAfterRemoval(BlockState, ServerLevel, BlockPos, boolean)`
  (только сервер; newState недоступен, проверка «тот же блок» упразднена — безвредно для инвалидации кеша).
  ВАЖНО: цели @Inject задаются строками и компилятор их не проверяет — при runtime-краше
  «could not find any targets» сверять имена методов с целевым jar/minecraft.
- `Level.isClientSide` — приватное поле; только метод `isClientSide()`.
- `BlockBehaviour.neighborChanged(BlockState, Level, BlockPos, Block, Orientation, boolean)` — 5-й параметр
  `net.minecraft.world.level.redstone.Orientation` (не BlockPos fromPos).
- `GameRules` переехал в `net.minecraft.world.level.gamerules.GameRules`; `RULE_DOBLOCKDROPS` → `BLOCK_DROPS`,
  `getGameRules().get(...)` возвращает Boolean. Механизм `Level.restoringBlockSnapshots` удалён.
- `CompoundTag.contains(String)` без типа; `getList(key)` возвращает `Optional<ListTag>`, есть `getListOrEmpty`.
- `ItemStack.saveOptional(Provider)` удалён — сериализация через `ItemStack.CODEC.encodeStart(RegistryOps<Tag>...)`.
- `Recipe<T>.getType()` возвращает `RecipeType<? extends Recipe<T>>` — свои рецепты с чужим типом
  возвращают `RecipeType<? extends Recipe<BasinInput>>` (wildcard).
- `ItemAttributeType.packetCodec()` — `StreamCodec<RegistryFriendlyByteBuf, ? extends ItemAttribute>` (2 тип-параметра).
- `MapCodec.unit(...)`/`StreamCodec.unit(...)` принимают константное ЗНАЧЕНИЕ (не supplier/лямбду);
  instance-поле должно объявляться ДО кодеков (иначе null в static init).
- Fabric Transfer API: `SingleStackStorage.getCapacity(ItemVariant)` возвращает **int**;
  `TransactionContext.addOuterCloseCallback(result -> ...)` — один параметр (`OuterCloseCallback.afterOuterClose(Result)`).
- Sync при стороннем доступе: хендлеры kaleidoscope (`ItemStackHandler`) имеют ПУСТОЙ
  `onContentsChanged` (колбэк есть только у флюидного танка бочки — `this::refresh`). Изменения
  предметных слотов через трубы/воронки НЕ синхронизируются и НЕ помечают BE изменённым —
  `ItemStackHandlerStorage` получил optional `Runnable onChange` (вызывается в onFinalCommit при
  реальном изменении), бочка передаёт `barrel.refresh()` (setChanged + sendBlockUpdated → клиент
  перерисовывает плавающие предметы). Шкафы уже имели `markCabinetChanged` — трогать не нужно.
- `SingleSlotStorage<T>` требует реализации `insert()` (abstract в Storage) — view «только на выгрузку» возвращает 0.
- Миксин-класс не связан иерархией с целью: касты цели — через `(Target)(Object)this` или duck-интерфейс.
- Duck-интерфейсы для миксинов (и вообще ЛЮБЫЕ классы, на которые ссылаются миксины как на обычные типы)
  НЕ должны лежать в пакете `*.mixin.*`: весь пакет из mixins.json охраняется Mixin'ом, и прямая загрузка
  класса оттуда падает с IllegalClassLoadError («cannot be referenced directly»). Duck-интерфейсы —
  в обычном пакете (у нас: `compat.kaleidoscope.client.CGTProxyRenderState`).
- BE-рендер в 26.2 — extract/submit пайплайн: `BlockEntityRenderState` не имеет ни `blockState`, ни ссылки на
  BlockEntity; данные для решения «рисовать/нет» ставятся в `extractRenderState` (там доступен BE) на
  @Unique поле state-класса (через duck-интерфейс), читаются в `submit`.
  ВАЖНО: любые поля «прокси-часть?» должны вычисляться из BlockState (getOriginPos) каждый кадр, а НЕ
  храниться в BlockEntity: клиентский BE не получает наши NBT-ключи (update-пакет Kaleidoscope их не
  содержит, loadAdditional вызывается только при загрузке чанка) — флаг из BE всегда false → все 4+
  частей рисуют полную модель со смещением (жучок «бочка отображается неправильно»).
- Метод ItemAttributeType в Fabric-порте называется `packetCodec()`, у `Recipe.getType()` — covariant-override.
- Loom 1.20 no-remap: flatDir-зависимости НЕ работают (detached-конфигурация с usage
  "fabric-loom-source-mod-metadata" требует вариант) — деп-джары подключаются `implementation files("libs/...")`.

## Что НЕ портируем (и почему)
- JEI-интеграция (6 классов + CreateRecipeCategoryMixin): JEI для Fabric 26.2 отсутствует у пользователя.
  Оставлено как TODO; геймплей не затрагивает.
- datagen (DataGenerators, CGTCompactingRecipeGen): NeoForge GatherDataEvent; рецепты уже в data/ как JSON.
- NeoForge `BlockEntityTypeAddBlocksEvent`: не существует на Fabric; вместо этого Single/мульти-блок бочки
  обрабатывается переопределением `newBlockEntity` миксином (каждая часть бочки получает свой BE).
- Рендер-миксин прокси-частей бочки переехал в `src/client/.../mixin/kaleidoscope/client/`
  (BarrelBlockEntityRenderMixin + BarrelBlockEntityRenderStateMixin + duck CGTProxyRenderState).

## Статус сборки
`gradle clean build` — SUCCESS (Java 25, Loom 1.20.2 no-remap). Выход:
`build/libs/creategearsandtavern-1.2.0.jar` (mod + resources + client-классы),
`creategearsandtavern-1.2.0-sources.jar`. Рефмап для миксинов не нужен: MC 26.2 необфусцирован,
runtime-имена совпадают с компиляционными.

## Аудит мультиплеера (26.2)
Проверено и исправлено:
- `CGTKaleidoscopeBarrelFluids`: остаток виртуального drain — теперь строго серверное состояние.
  `key()` возвращает ключ только для `ServerLevel` (в одиночке клиент и сервер в одном JVM и ключи
  dimension|pos совпадали — клиентская итерация стораджа могла стереть серверный остаток);
  `consumeVirtualOutput` дополнительно guard'ится на `ServerLevel`.
- `BarCabinetLineCache`: кеш линий шкафов — `Collections.synchronizedMap` (доступ с серверного и
  клиентского потоков в одиночке), плюс `clear()` при `SERVER_STOPPED` — иначе утечка Level'ов.
- `CreateGearsandTavern`: на `SERVER_STOPPED` чистятся `BarCabinetLineCache` и
  `VIRTUAL_DRAIN_REMAINDER` (`CGTKaleidoscopeBarrelFluids.clearServerState()`).
- Временные состояния, пережидающие перезаход: `VIRTUAL_DRAIN_REMAINDER` очищается (остаток <1 бутылки
  теряется при рестарте — приемлемо, это неполный разлив).

Проверено и признано корректным:
- Data-компоненты (`KALEIDOSCOPE_DRINK_VARIANT`, `SHAKER_COCKTAIL_AMOUNT`, `DRINK_ITEM_COMPONENTS`) —
  все с `networkSynchronized` → sync предметов/флюидов на клиент работает.
- Сериализаторы рецептов (`shaker_mixing`, `signature_cocktail_filling`) — полные STREAM_CODEC'и;
  custom-ингредиенты (`ready_shaker` — Fabric CustomIngredient, `signature_cocktail_fluid` —
  Create FluidIngredientSerializer) с корректными пакет-кодеками → синхронизация рецептов на клиент
  при входе не падает.
- `ShakerMixing` — ThreadLocal для captured result: изоляция сторон/потоков; клиентская ветка
  (`currentServer() == null`) возвращает false.
- Миксины common-классов не импортируют client-классы; клиентские рендер-миксины в client source set.
- `BarrelBlockEntityMixin`: NBT-ключи отсутствуют в update-пакете — читаются через
  `getLong()/getBooleanOr(...)` с дефолтами, краша/десинка нет (и сами ключи попадают в
  saveCustomOnly → синхронизируются).
- Регистрации в `onInitialize` выполняются на обеих сторонах (components, serializers, transfer-API,
  AllFluidItemInventory, виртуальные флюиды — в одинаковом порядке с обеих сторон).
- `syncChanged`/`refresh` вызываются только из серверных путей (транзакции Transfer API — серверный поток).

## Фиксы по репортам из игры (раунд 2)
По логу пользователя (create-fly 6.0.9-3, kaleidoscope 1.2.0.17, JEI + EMI/JEMI):

1. **`Registered 0 automatically discovered drinks`** — каталог напитков пуст → сломаны
   виртуальный флюид и фильтр по качеству. Причина: Fabric Loader вызывает entrypoints
   **в порядке модов, а не зависимостей** — `creategearsandtavern` (алфавитно) отрабатывает
   раньше `kaleidoscope_tavern`, чьи drink-предметы регистрируются в его `onInitialize`.
   Мы сканировали реестр, находили 0 напитков и сразу ставили `complete=true`,
   блокируя `RegistryEntryAddedCallback`.
   **Фикс**: `CGTFluids.register()` больше не финализирует; финализация
   (`finalizeRegistration` — каталог + регистрация флюидов + `CGTItems.registerTransfer`)
   вызывается из нового миксина `CGTBootstrapMixin` на **HEAD** `BuiltInRegistries.bootStrap()`.
   Проверено байткодом fabric-registry-sync: bootStrap() вызывается после всех entrypoint'ов
   гарантированно и на клиенте (`client.MinecraftMixin.afterModInit` в `Minecraft.<init>`),
   и на выделенном сервере (`MainMixin.afterModInit`, guard по EnvType).
   ВАЖНО: freeze() реально выполняется внутри этого bootStrap — fabric редиректит только
   РАННИЙ вызов bootStrap (из `Bootstrap.wrapStreams`, цель redirect — сам call-site
   `BuiltInRegistries.bootStrap()V` → `createContents()`). Поэтому инжект именно HEAD:
   на TAIL уже после freeze. Механика падения «Some intrusive holders were not registered»:
   ванильный конструктор `Fluid` сам вызывает `createIntrusiveHolder(this)` → любой
   созданный, но не зарегистрированный флюид валит `MappedRegistry.freeze`.
   Первая попытка (TAIL) именно так и упала; перенос на HEAD починил.
   `DrinkColors.registerClient()` переведён на `RegistryEntryAddedCallback` по реестру FLUID —
   рендер-хендлеры и `AllFluidConfigs.MODEL` регистрируются по мере появления наших флюидов
   (синхронно с финализацией, до первого рендера/моделбейка).
2. **`ClassCastException: CGTShakerMixingRecipe → MixingRecipe`** в JEI. Рецепт шейкера
   обязан жить под типом `create:mixing` (иначе `MechanicalMixerBlockEntity.matchStaticFilters`
   его не найдёт), а `MixingRecipe` в create-fly — record (наследование невозможно).
   Касты к `MixingRecipe` в create-fly — только в клиентских категориях JEI (`MixingCategory`)
   и RRV; в рантайме миксера кастов нет (RecipeFinder/RecipeTrieFinder + matches).
   **Фикс**: миксин `CGTJeiMixingCategoryMixin` (client) в
   `MixingCategory.getRecipes(RecipeMap)` — фильтр `entry.value() instanceof MixingRecipe`,
   наш рецепт в JEI-категорию миксера не попадает (в оригинале у него была своя
   JEI-категория `shaker_mixing` — она не портирована, см. выше).
   Известное ограничение: аналогичный каст в create-fly RRV-категории
   (`client.compat.rrv.category.MixingCategory.register`) не закрыт — при установленном
   RRV (мода "Recipe Re-View") краш вернётся; добавить миксин по запросу.
3. **`torchberry_juice_from_torchberries` не парсится** без Twilight Forest — рецепт ссылается
   на предмет `twilightforest:torchberries` и флюид чужого мода
   `kaleidoscope_twilight:torchberry_juice` (аддон kaleidoscope×Twilight).
   **Фикс**: `fabric:load_conditions` (`fabric:all_mods_loaded`: twilightforest +
   kaleidoscope_twilight) в JSON — рецепт грузится только когда оба мода на месте.
   Формат подтверждён по fabric-resource-conditions-api-v1 6.1.1 (ключ `fabric:load_conditions`).

Пересборка: `gradle clean build` → SUCCESS; jar `build/libs/creategearsandtavern-1.2.0.jar`.

## Фиксы по репортам из игры (раунд 3)
Краш «Some intrusive holders were not registered» при запуске:TAIL-инжект в bootStrap
выполняется ПОСЛЕ реально выполняющегося внутри него freeze() (см. выше — fabric
редиректит только ранний вызов). Конструктор ванильного Fluid сам зовёт
`createIntrusiveHolder(this)` (поле `builtInRegistryHolder`), поэтому любой созданный,
но не зарегистрированный флюид валит `MappedRegistry.freeze`. Перенесено на HEAD.
Плюс по запросу пользователя — имена и цвета виртуальных флюидов напитков:
- **Имя**: create-fly строит имя флюида как `Component.translatable("block.<ns>.<path>")`
  (`FluidStack.getName`), наших ключей в lang нет → миксин `CGTFluidStackNameMixin`
  (common, таргет `com.zurrtum.create.infrastructure.fluids.FluidStack#getName`):
  для флюидов напитков возвращаем `Component.translatable(item.getDescriptionId())`
  — локализуется языками kaleidoscope.
  (appendTooltip в DrinkColors был убран в раунде 5: JEI/EMI сами добавляют
  displayName из FluidVariantAttributes.getName, и наш appendTooltip дублировал
  имя в тултипе; дефолтный appendTooltip в fabric — no-op.)
  ВАЖНО (раунд 4): JEI и EMI имя флюида берут МИМО FluidStack — через
  `FluidVariantAttributes.getName(variant)` (проверено байткодом обоих модов:
  `mezz.jei.fabric.platform.FluidHelper#getDisplayName`,
  `dev.emi.emi.platform.fabric.EmiAgnosFabric#getFluidNameAgnos`), где дефолтный
  хендлер снова даёт сырой ключ `block.<ns>.<path>`. Поэтому в `CGTFluids.complete()`
  для каждого зарегистрированного флюида (still+flowing) регистрируется
  `FluidVariantAttributeHandler` (`FluidVariantAttributes.register`) с тем же
  именем-из-предмета. Это официальный API — покрывает JEI/EMI/Jade/любых
  потребителей transfer API без миксинов.
- **Цвет**: вместо испечённой модели (в 26.2 item-модельный пайплайн переделан) —
  скрейп исходной текстуры: `models/item/<path>.json` → `textures.layer0`
  (иначе первая текстура, иначе подъём по parent, до 8 уровней) → PNG через
  `NativeImage.read` → альфа-взвешенное среднее + осветление до max≥128 — точная
  копия формулы `DrinkPalette.representative()` оригинала. Анимированные текстуры —
  только первый кадр (верхний квадрат). Кэш `BASE_COLORS` по itemId, сбрасывается
  при перезагрузке ресурсов (`ResourceManagerHelper(CLIENT)` +
  `SimpleSynchronousResourceReloadListener`, аналог BakingCompleted оригинала).
  Коктейли с `SIGNATURE_COCKTAIL_COLOR` > 0 — цвет из компонента (как раньше);
  без компонента — скрейп layer0 (база). затемнение/осветление по качеству сохранены.
- Репорт «рецепт шейкера не работает» — отложено пользователем; требует диагностики
  (симптомы: что в тазу, крутится ли миксер, лог). Предыдущий краш JEI должен быть
  снят миксином `CGTJeiMixingCategoryMixin` — проверить при следующем запуске.

## Фиксы по репортам из игры (раунд 6)
- **«Рука» (механическая рука) не собирает урожай со шпалеры** (репорт 27.12:
  «подсвечивается, добавляется, точка ставится, но не собирает»).
  Причина: в create-fly 6.0.9-3 переделан API `ArmInteractionPoint`:
  - `getSlotCount(arm)` удалён;
  - `insert(arm, stack, boolean simulate)` → `int insert(arm, stack, int limit)`
    (возвращает, сколько вставлено);
  - `extract(arm, slot, amount, simulate)` → `ItemStack extract(arm, CountFunc)`
    (`CountFunc.compute(stack, count)` возвращает остаток, который рука не может забрать);
  - добавлены `anyMatch(arm, Predicate<ItemStack>)`, `countSpace(arm, stack, limit)`,
    `takeDropItem()`/`dropItemIfNeeded()` (для точек-выдачи с остатком-контейнером).
  `ArmBlockEntity.searchForItem` теперь ищет вход через `anyMatch`, а `collectItem`
  забирает через `extract(CountFunc)`. Наш `GrapevineTrellisHarvestPoint` был написан
  под старый API 6.0.9-2, поэтому его старые переопределения просто не вызывались
  (базовые `anyMatch`/`extract` смотрят в `Container` блока — у шпалеры его нет → false/EMPTY).
  **Фикс**: `GrapevineTrellisHarvestPoint` переписан на API 6.0.9-3:
  `anyMatch` проверяет `pendingDrops`/дропы спелого `GrapeCropBlock` снизу предикатом;
  `extract(CountFunc)` проверяет приемлемость дропа через `func.compute`, при успехе
  `performHarvest` (как в оригинале) и выдаёт из `pendingDrops`; `countSpace`/`insert` → 0
  (точка только TAKE, `cycleMode` всегда TAKE). Логика оригинала (pendingDrops,
  `BlockHelper.destroyBlock`, `GameRules.BLOCK_DROPS`) сохранена.
  `libs/` обновлены до актуальных версий пользователя: `create-fly-26.2-6.0.9-3.jar`,
  `kaleidoscope_tavern-fabric-1.2.0.17.jar`; `build.gradle` обновлён.
  Проверена бинарная совместимость всех ссылок нашего jar на create-fly 6.0.9-3 и
  kaleidoscope 1.2.0.17 (расхождений нет; единственный миксин в create-fly —
  `CGTJeiMixingCategoryMixin` — цель `MixingCategory.getRecipes` на месте).

## Фиксы по аудиту мультиплеера (раунд 7)
Аудит кода порта на баги одиночки/мультиплеера (запрос 27.12: «исправь баги, чтобы
работало и в одиночке, и в мультиплеере»):
1. **`ShakerBlockFluidStorage`** (Fabric `FluidStorage.SIDED` шейкера):
   - `writeBack()` вызывал только `setChanged()` → клиент не получал обновление BE
     после транзакции (труба/воронка выкачали/залили — на клиенте старое содержимое).
     **Фикс**: `blockEntity.refresh()` (`setChanged()` + `sendBlockUpdated(pos,state,state,3)`).
   - `iterator()` вызывал `snapshot()` вне транзакции и оставлял `staged` непустым →
     устаревший `staged` перезаписывал изменения игрока в BE (`addIngredient`/`refresh`)
     при следующей транзакции. **Фикс**: `iterator()` читает `current()` (staged при
     активной транзакции, иначе живой снимок BE) без создания staged; `insert`/`extract`
     проверяют состояние по `current()` и вызывают `updateSnapshots` только после
     проверок, перед изменением.
   - после abort транзакции `SnapshotParticipant.readSnapshot` оставлял `staged`
     восстановленным (BE при этом не менялся) → тот же риск устаревшего staged.
     **Фикс**: override `onClose` — при `wasAborted()` на внешнем уровне `staged = null`.
2. **`ItemStackHandlerStorage`** (ingredient-хендлер бочки, шкафы): тот же баг с
   `staged` после abort → тот же override `onClose` в `Participant`.
3. **`BarCabinetLineCache`**:
   - `levelCache` — обычный `HashMap` мутировался вне `synchronized(CACHE)` (при
     `synchronizedMap` синхронизированы только методы самой карты) → все операции
     (`get`/`put`/`remove`/`clear`/`invalidateAround`) под монитором `CACHE`.
   - утечка ссылок на `Level`: добавлен `clearLevel(Level)`; вызывается из
     `ServerLevelEvents.UNLOAD` (main) и на клиенте из `ClientPlayConnectionEvents.DISCONNECT`
     + `ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE` (`CreateGearsandTavernClient`).
4. **`CGTKaleidoscopeBarrelFluids`**:
   - `VIRTUAL_DRAIN_REMAINDER` не очищался при разрушении бочки → добавлен
     `clearRemainderAt(Level, BlockPos)` (ключ `dimension|pos.asLong()`), вызов из
     `BarrelBlockMixin.affectNeighborsAfterRemoval` (вызывается из
     `ServerLevel.updateNeighboursOnBlockSet` при смене блока, только сервер).
   - `BarrelItemStorage.getSlot(int)`/`iterator()` не проверяли `canAccess()` (в
     отличие от `getSlotCount`/`insert`/`extract`) → при запрещённой стороне
     возвращаются пустой слот (`EMPTY_ITEM_SLOT`) и пустой итератор; `insert`/`extract`
     также отказывают при отсутствующем контроллере (`barrel == null`).
5. **`BarrelBlockMixin`**: `cgt$syncRedstoneLid` после `openLid/closeLid` вызывает
   `barrel.refresh()` вместо `setChanged()` (гарантированная синхронизация крышки/флага
   питания на клиент).
6. **`DrinkColors.BASE_COLORS`**: `HashMap` → `ConcurrentHashMap` (цвет флюида
   запрашивается с рабочих потоков мешинга чанков и сбрасывается при перезагрузке
   ресурсов).

Пересборка: `gradle build` → SUCCESS; jar скопирован в инстанс пользователя.
Не закрыто (известные ограничения): рецепт шейкера (отложен пользователем),
RRV-каст `→ MixingRecipe` в `client.compat.rrv.category.MixingCategory.register`.

## Соглашения по стилю
- Java 25, 4 пробела, как в оригинале.
- НЕ добавлять новые фичи; цель — функциональный паритет с оригиналом на Fabric 26.2.
- Комментарии-маркеры `// CGT PORT:` для заметных решений при расхождении API.
