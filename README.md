# ShahedMod 0.3.0 (Fabric, Minecraft 1.21.11)

## Як зібрати (найпростіше)
1. Відкрийте https://fabricmc.net/develop, оберіть Minecraft 1.21.11, **Mojang mappings**, галочку "Split client and common sources" (за замовчуванням). Завантажте шаблон і розпакуйте.
2. Із цього архіву скопіюйте в шаблон папку `src` (замініть `src/main` і `src/client` на мої; старі `ExampleMod*` файли видаліть).
3. У шаблоні змініть `archives_base_name`/`mod_id` не обов'язково, головне щоб `fabric.mod.json` був мій.
4. Зберіть: `gradlew build` (Windows) або `./gradlew build`. Готовий jar: `build/libs/shahedmod-0.3.0.jar` (не `-sources`).
5. Покладіть jar у `mods` разом із Fabric API.

Альтернатива: `build.gradle`, `gradle.properties`, `settings.gradle` з цього архіву, але версії в `gradle.properties` треба звірити з fabricmc.net/develop, а Gradle wrapper не додано.

## Як грати
- `/give @s shahedmod:propeller_shahed` (простий), `/give @s shahedmod:jet_shahed` (реактивний), `/give @s shahedmod:shahed_tablet`. Також є у креативі (вкладка Combat).
- ПКМ шахедом по землі: ставиться пускова рампа з шахедом.
- ПКМ планшетом по поставленому шахеду: прив'язка (кожен планшет окремий, не стакається).
- ПКМ планшетом у повітря: програми:
  1. Координати: X, Z (Y необов'язково, без Y дрон пікірує на поверхню) -> "Запустити". Дрон злітає, рампа стає порожньою і зникає за 5 секунд.
  2. Камера: вигляд з дрона. Shift - вийти. Після вибуху зв'язок пропадає і гравця повертає на місце.
- Простий: 30 бл/с, радіус 1000, вибух як 5 ТНТ. Реактивний: 50 бл/с, радіус 3000, вибух як 10 ТНТ.
