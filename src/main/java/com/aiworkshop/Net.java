package com.aiworkshop;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

final class Net {
    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(AiWorkshop.ID, "main"), () -> "1", "1"::equals, "1"::equals);

    /** Сообщение над открытым окном (заполняется на клиенте). */
    static volatile String note = "";

    record Wish(int container, String text) { }
    record Note(String text) { }

    static void register() {
        CHANNEL.registerMessage(0, Wish.class,
                (m, buf) -> { buf.writeVarInt(m.container()); buf.writeUtf(m.text(), 4000); },
                buf -> new Wish(buf.readVarInt(), buf.readUtf(4000)),
                Net::onWish);
        CHANNEL.registerMessage(1, Note.class,
                (m, buf) -> buf.writeUtf(m.text(), 512),
                buf -> new Note(buf.readUtf(512)),
                Net::onNote);
    }

    static void say(ServerPlayer p, String text) {
        String shortText = text.length() > 500 ? text.substring(0, 500) : text;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Note(shortText));
    }

    private static void onWish(Wish m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer p = ctx.get().getSender();
            if (p != null && p.containerMenu instanceof Compiler menu && menu.containerId == m.container())
                menu.wish(p, m.text());
        });
        ctx.get().setPacketHandled(true);
    }

    private static void onNote(Note m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> { note = m.text(); });
        ctx.get().setPacketHandled(true);
    }
}
