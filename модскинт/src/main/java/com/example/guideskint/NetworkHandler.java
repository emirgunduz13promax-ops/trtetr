package com.example.guideskint;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class NetworkHandler {
    private static final String PROTOCOL = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(GuideSkintMod.MODID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private static int id = 0;

    private NetworkHandler() {}

    public static void register() {
        CHANNEL.registerMessage(id++, OpenNameScreenPacket.class,
                OpenNameScreenPacket::encode, OpenNameScreenPacket::decode, OpenNameScreenPacket::handle);
        CHANNEL.registerMessage(id++, SetNamePacket.class,
                SetNamePacket::encode, SetNamePacket::decode, SetNamePacket::handle);
        CHANNEL.registerMessage(id++, RequestListPacket.class,
                RequestListPacket::encode, RequestListPacket::decode, RequestListPacket::handle);
        CHANNEL.registerMessage(id++, SkintListPacket.class,
                SkintListPacket::encode, SkintListPacket::decode, SkintListPacket::handle);
        CHANNEL.registerMessage(id++, TeleportToPacket.class,
                TeleportToPacket::encode, TeleportToPacket::decode, TeleportToPacket::handle);
    }

    public static void sendOpenNameScreen(ServerPlayer player, BlockPos pos, String dim) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenNameScreenPacket(pos, dim));
    }

    public static void sendSkintList(ServerPlayer player, List<SkintData.Entry> entries, BlockPos nearPos, String nearDim) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SkintListPacket(entries, nearPos, nearDim));
    }

    // ---------- Server → Client: открыть окно именования ----------
    public static class OpenNameScreenPacket {
        public final BlockPos pos;
        public final String dim;

        public OpenNameScreenPacket(BlockPos pos, String dim) {
            this.pos = pos;
            this.dim = dim;
        }

        public static void encode(OpenNameScreenPacket msg, FriendlyByteBuf buf) {
            buf.writeBlockPos(msg.pos);
            buf.writeUtf(msg.dim);
        }

        public static OpenNameScreenPacket decode(FriendlyByteBuf buf) {
            return new OpenNameScreenPacket(buf.readBlockPos(), buf.readUtf());
        }

        public static void handle(OpenNameScreenPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    ClientPacketHandlers.openNameScreen(msg.pos, msg.dim)));
            ctx.setPacketHandled(true);
        }
    }

    // ---------- Client → Server: задать имя ----------
    public static class SetNamePacket {
        public final BlockPos pos;
        public final String dim;
        public final String name;

        public SetNamePacket(BlockPos pos, String dim, String name) {
            this.pos = pos;
            this.dim = dim;
            this.name = name;
        }

        public static void encode(SetNamePacket msg, FriendlyByteBuf buf) {
            buf.writeBlockPos(msg.pos);
            buf.writeUtf(msg.dim);
            buf.writeUtf(msg.name);
        }

        public static SetNamePacket decode(FriendlyByteBuf buf) {
            return new SetNamePacket(buf.readBlockPos(), buf.readUtf(), buf.readUtf());
        }

        public static void handle(SetNamePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player == null) return;
                String name = msg.name == null || msg.name.isBlank() ? "Skint" : msg.name.trim();
                if (name.length() > 32) name = name.substring(0, 32);
                SkintData.get(player.server).setName(player.getUUID(), msg.dim, msg.pos, name);
            });
            ctx.setPacketHandled(true);
        }
    }

    // ---------- Client → Server: запросить список скинтов (рядом с одним) ----------
    public static class RequestListPacket {
        public static void encode(RequestListPacket msg, FriendlyByteBuf buf) {}

        public static RequestListPacket decode(FriendlyByteBuf buf) {
            return new RequestListPacket();
        }

        public static void handle(RequestListPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player == null) return;
                SkintData data = SkintData.get(player.server);
                data.prune(player.server);
                List<SkintData.Entry> list = data.list(player.getUUID());
                if (list.isEmpty()) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.guideskint.no_skints"), true);
                    return;
                }
                // Найти ближайший скинт игрока
                String dim = player.level().dimension().location().toString();
                BlockPos pp = player.blockPosition();
                SkintData.Entry nearest = null;
                double best = Double.MAX_VALUE;
                for (SkintData.Entry e : list) {
                    if (!e.dim().equals(dim)) continue;
                    double dist = pp.distSqr(e.pos());
                    int r = SkintTeleport.RADIUS;
                    if (Math.abs(pp.getX() - e.pos().getX()) <= r
                            && Math.abs(pp.getY() - e.pos().getY()) <= r
                            && Math.abs(pp.getZ() - e.pos().getZ()) <= r
                            && dist < best) {
                        best = dist;
                        nearest = e;
                    }
                }
                if (nearest == null) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.guideskint.not_near"), true);
                    return;
                }
                sendSkintList(player, list, nearest.pos(), nearest.dim());
            });
            ctx.setPacketHandled(true);
        }
    }

    // ---------- Server → Client: список скинтов для GUI ----------
    public static class SkintListPacket {
        public final List<SkintData.Entry> entries;
        public final BlockPos nearPos;
        public final String nearDim;

        public SkintListPacket(List<SkintData.Entry> entries, BlockPos nearPos, String nearDim) {
            this.entries = entries;
            this.nearPos = nearPos;
            this.nearDim = nearDim;
        }

        public static void encode(SkintListPacket msg, FriendlyByteBuf buf) {
            buf.writeBlockPos(msg.nearPos);
            buf.writeUtf(msg.nearDim);
            buf.writeVarInt(msg.entries.size());
            for (SkintData.Entry e : msg.entries) {
                buf.writeUtf(e.name());
                buf.writeUtf(e.dim());
                buf.writeBlockPos(e.pos());
            }
        }

        public static SkintListPacket decode(FriendlyByteBuf buf) {
            BlockPos nearPos = buf.readBlockPos();
            String nearDim = buf.readUtf();
            int n = buf.readVarInt();
            List<SkintData.Entry> list = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                list.add(new SkintData.Entry(buf.readUtf(), buf.readUtf(), buf.readBlockPos()));
            }
            return new SkintListPacket(list, nearPos, nearDim);
        }

        public static void handle(SkintListPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    ClientPacketHandlers.openSelectScreen(msg.entries, msg.nearPos, msg.nearDim)));
            ctx.setPacketHandled(true);
        }
    }

    // ---------- Client → Server: телепорт к выбранному ----------
    public static class TeleportToPacket {
        public final String dim;
        public final BlockPos pos;

        public TeleportToPacket(String dim, BlockPos pos) {
            this.dim = dim;
            this.pos = pos;
        }

        public static void encode(TeleportToPacket msg, FriendlyByteBuf buf) {
            buf.writeUtf(msg.dim);
            buf.writeBlockPos(msg.pos);
        }

        public static TeleportToPacket decode(FriendlyByteBuf buf) {
            return new TeleportToPacket(buf.readUtf(), buf.readBlockPos());
        }

        public static void handle(TeleportToPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    SkintTeleport.teleportTo(player, msg.dim, msg.pos);
                }
            });
            ctx.setPacketHandled(true);
        }
    }
}
