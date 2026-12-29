package com.mothman;

import net.minecraft.server.level.ServerPlayer;

/** То, что на Forge и Fabric делается по-разному. */
public interface Platform {
    void sendScare(ServerPlayer player, int variant);

    final class Holder {
        public static Platform INSTANCE;
    }
}
