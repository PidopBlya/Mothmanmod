MOTHMAN: Horror Mod 3.0 — Minecraft 1.20.1, Forge и Fabric

УСТАНОВКА
  Forge 47.3.0+ : mothman-forge-1.20.1-3.0.0.jar в папку mods.
  Fabric        : mothman-fabric-1.20.1-3.0.0.jar + Fabric API в папку mods.
  GeckoLib уже внутри. Крики слышны, только если стоит Simple Voice Chat (на сервере и у игроков).
  В мультиплеере мод нужен и на сервере, и у каждого игрока.

ДНИ
  1   только далёкие звуки
  2   сталкерит
  3   летает, стучит в двери и окна, убивает мобов
  4   скрежет окна, пещерный
  5+  полная охота
  Приходит в основном ночью, днём заметно реже.

ШКАЛА ЗЛОСТИ (вверху экрана)
  Растёт: удары по нему, крик в голосовой чат, ломание его построек (и домов, когда он рядом).
  100 = hunting_raged: открывает деревянные двери, быстрее и бьёт сильнее, приходит сам
  (даже раньше 5-го дня, кроме 1-го). Длится 150 секунд. Спокойствие медленно снижает шкалу.

ЧТО УМЕЕТ
  Приседает в проходах высотой 2 блока, ползёт в лазах высотой 1.
  Разбивает стекло (нужен gamerule mobGriefing): стучит, идут трещины, разлетается.
  Взлетает во время погони и хватает (вырваться: 8 нажатий Shift).
  Добивает игрока с анимацией и кровью; видят все. Друзья могут отбить жертву ударами.
  Скример показывается только после смерти от него.
  Не трогает жителей, големов, приручённых и названных мобов.

НАСТРОЙКИ: config/mothman.properties
  huntFromDay, quietDays, delayMinSeconds, delayMaxSeconds, spawnRadiusMin/Max,
  rageSeconds, voiceScreamThresholdDb (-16; если крик не замечает, поставь -24).

КОМАНДЫ (нужны читы)
  /mothman spawn <hunter|stalker|flyer|sky_hunter|window|butcher|knocker|scratcher|cave>
  /mothman anger <0-100>     /mothman status     /mothman clear
  /time add 24000 — следующий день

СБОРКА (нужны JDK 17 и 21, Gradle 8.12.1)
  cd forge  && gradle build     ->  forge/build/libs
  cd fabric && gradle build     ->  fabric/build/libs
  Общий код лежит в common/. Позы приседания и ползания: tools/make_crawl.py.
