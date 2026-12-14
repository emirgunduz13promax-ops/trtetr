package com.example.guideskint;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public final class NetworkHandler {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(GuideSkintMod.MODID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private NetworkHandler() {}

    public static void register() {
        CHANNEL.registerMessage(0, TeleportPacket.class, TeleportPacket::encode, TeleportPacket::decode, TeleportPacket::handle);
    }

    /** Клиент → сервер: игрок нажал F рядом со скинтом. */
    public static class TeleportPacket {
        public static void encode(TeleportPacket msg, FriendlyByteBuf buf) {}

        public static TeleportPacket decode(FriendlyByteBuf buf) {
            return new TeleportPacket();
        }

        public static void handle(TeleportPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    SkintTeleport.tryTeleport(player);
                }
            });
            ctx.setPacketHandled(true);
        }
    }
}
