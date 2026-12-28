package com.mothman;

import net.minecraftforge.common.ForgeConfigSpec;

/** Настройки: файл config/mothman-common.toml. */
public final class Config {
    static final ForgeConfigSpec SPEC;
    static final ForgeConfigSpec.IntValue RADIUS_MIN, RADIUS_MAX, QUIET_DAYS, HUNT_FROM_DAY, DELAY_MIN, DELAY_MAX;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        RADIUS_MIN = b.comment("Ближе этого (в блоках) существо не появляется на открытом месте").defineInRange("spawnRadiusMin", 20, 8, 64);
        RADIUS_MAX = b.comment("Дальше этого (в блоках) не появляется").defineInRange("spawnRadiusMax", 48, 12, 80);
        QUIET_DAYS = b.comment("Сколько первых игровых дней существо не показывается").defineInRange("quietDays", 1, 0, 100);
        HUNT_FROM_DAY = b.comment("С какого дня оно может напасть само (первый день мира = 1)").defineInRange("huntFromDay", 5, 1, 100);
        DELAY_MIN = b.comment("Минимальная пауза между появлениями во 2-й день, секунды").defineInRange("delayMinSeconds", 300, 20, 3600);
        DELAY_MAX = b.comment("Максимальная пауза между появлениями во 2-й день, секунды").defineInRange("delayMaxSeconds", 600, 30, 7200);
        SPEC = b.build();
    }

    private Config() {}
}
