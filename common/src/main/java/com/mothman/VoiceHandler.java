package com.mothman;

import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import net.minecraft.server.level.ServerPlayer;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Плагин Simple Voice Chat. Класс загружается только если voice chat установлен. */
public class VoiceHandler implements VoicechatPlugin {
    private final Map<UUID, OpusDecoder> decoders = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastShout = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastTalk = new ConcurrentHashMap<>();

    @Override
    public String getPluginId() {
        return MothmanMod.ID;
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(MicrophonePacketEvent.class, this::microphone);
    }

    private void microphone(MicrophonePacketEvent event) {
        VoicechatConnection connection = event.getSenderConnection();
        if (connection == null || !(connection.getPlayer().getPlayer() instanceof ServerPlayer p)) return;
        if (event.getPacket().isWhispering()) return;
        byte[] opus = event.getPacket().getOpusEncodedData();
        OpusDecoder decoder = decoders.computeIfAbsent(p.getUUID(), id -> event.getVoicechat().createDecoder());
        if (opus.length == 0) {                        // игрок замолчал
            decoder.resetState();
            return;
        }
        short[] pcm = decoder.decode(opus);
        double sum = 0;
        for (short s : pcm) sum += (double) s * s;
        double db = 20 * Math.log10(Math.sqrt(sum / Math.max(1, pcm.length)) / 32768.0 + 1e-9);
        if (db < Config.voiceTalkDb) return;
        boolean loud = db >= Config.voiceThresholdDb;
        long now = System.currentTimeMillis();
        Map<UUID, Long> sent = loud ? lastShout : lastTalk;     // разговор не должен глушить крик
        if (now - sent.getOrDefault(p.getUUID(), 0L) < 500) return;
        sent.put(p.getUUID(), now);
        p.server.execute(() -> {
            if (loud) Anger.shout(p);
            else Anger.talk(p);
        });
    }
}
