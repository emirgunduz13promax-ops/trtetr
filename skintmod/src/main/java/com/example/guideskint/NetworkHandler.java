package com.example.guideskint;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class NetworkHandler {
    private static final String PROTOCOL = "3";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(GuideSkintMod.MODID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private NetworkHandler() {}

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, NamePromptPacket.class, NamePromptPacket::encode, NamePromptPacket::decode, NamePromptPacket::handle);
        CHANNEL.registerMessage(id++, RenamePacket.class, RenamePacket::encode, RenamePacket::decode, RenamePacket::handle);
        CHANNEL.registerMessage(id++, RequestListPacket.class, RequestListPacket::encode, RequestListPacket::decode, RequestListPacket::handle);
        CHANNEL.registerMessage(id++, OpenListPacket.class, OpenListPacket::encode, OpenListPacket::decode, OpenListPacket::handle);
        CHANNEL.registerMessage(id++, TeleportToPacket.class, TeleportToPacket::encode, TeleportToPacket::decode, TeleportToPacket::handle);
        CHANNEL.registerMessage(id++, SitPacket.class, SitPacket::encode, SitPacket::decode, SitPacket::handle);
        CHANNEL.registerMessage(id++, FadePacket.class, FadePacket::encode, FadePacket::decode, FadePacket::handle);
    }

    /** Клиент → сервер: сесть на скинт (клавиша B). */
    public record SitPacket() {
        public static void encode(SitPacket m, FriendlyByteBuf b) {}

        public static SitPacket decode(FriendlyByteBuf b) {
            return new SitPacket();
        }

        public static void handle(SitPacket m, Supplier<NetworkEvent.Context> s) {
            NetworkEvent.Context c = s.get();
            c.enqueueWork(() -> {
                ServerPlayer p = c.getSender();
                if (p != null) SkintTeleport.sit(p);
            });
            c.setPacketHandled(true);
        }
    }

    /** Сервер → клиент: затемнить (true) или осветлить (false) экран. */
    public record FadePacket(boolean out) {
        public static void encode(FadePacket m, FriendlyByteBuf b) {
            b.writeBoolean(m.out);
        }

        public static FadePacket decode(FriendlyByteBuf b) {
            return new FadePacket(b.readBoolean());
        }

        public static void handle(FadePacket m, Supplier<NetworkEvent.Context> s) {
            NetworkEvent.Context c = s.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.fade(m.out)));
            c.setPacketHandled(true);
        }
    }

    public record Info(String name, String dim, BlockPos pos) {}

    /** Сервер → клиент: открыть окно «назови скинт». */
    public record NamePromptPacket(String dim, BlockPos pos, String defaultName) {
        public static void encode(NamePromptPacket m, FriendlyByteBuf b) {
            b.writeUtf(m.dim);
            b.writeBlockPos(m.pos);
            b.writeUtf(m.defaultName);
        }

        public static NamePromptPacket decode(FriendlyByteBuf b) {
            return new NamePromptPacket(b.readUtf(), b.readBlockPos(), b.readUtf());
        }

        public static void handle(NamePromptPacket m, Supplier<NetworkEvent.Context> s) {
            NetworkEvent.Context c = s.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ClientHooks.openNameScreen(m.dim, m.pos, m.defaultName)));
            c.setPacketHandled(true);
        }
    }

    /** Клиент → сервер: дать скинту имя. */
    public record RenamePacket(String dim, BlockPos pos, String name) {
        public static void encode(RenamePacket m, FriendlyByteBuf b) {
            b.writeUtf(m.dim);
            b.writeBlockPos(m.pos);
            b.writeUtf(m.name, 64);
        }

        public static RenamePacket decode(FriendlyByteBuf b) {
            return new RenamePacket(b.readUtf(), b.readBlockPos(), b.readUtf(64));
        }

        public static void handle(RenamePacket m, Supplier<NetworkEvent.Context> s) {
            NetworkEvent.Context c = s.get();
            c.enqueueWork(() -> {
                ServerPlayer p = c.getSender();
                if (p == null) return;
                String name = m.name.trim();
                if (name.isEmpty()) return;
                if (name.length() > 24) name = name.substring(0, 24);
                SkintData data = SkintData.get(p.server);
                int idx = data.indexOf(m.dim, m.pos);
                if (idx < 0) return;
                if (!data.all().get(idx).owner().equals(p.getUUID())) return;
                data.rename(idx, name);
            });
            c.setPacketHandled(true);
        }
    }

    /** Клиент → сервер: прислать список скинтов (игрок нажал E рядом со скинтом). */
    public record RequestListPacket() {
        public static void encode(RequestListPacket m, FriendlyByteBuf b) {}

        public static RequestListPacket decode(FriendlyByteBuf b) {
            return new RequestListPacket();
        }

        public static void handle(RequestListPacket m, Supplier<NetworkEvent.Context> s) {
            NetworkEvent.Context c = s.get();
            c.enqueueWork(() -> {
                ServerPlayer p = c.getSender();
                if (p != null) SkintTeleport.sendList(p);
            });
            c.setPacketHandled(true);
        }
    }

    /** Сервер → клиент: открыть окно со всеми скинтами. */
    public record OpenListPacket(List<Info> list, int current) {
        public static void encode(OpenListPacket m, FriendlyByteBuf b) {
            b.writeVarInt(m.current);
            b.writeVarInt(m.list.size());
            for (Info i : m.list) {
                b.writeUtf(i.name(), 64);
                b.writeUtf(i.dim());
                b.writeBlockPos(i.pos());
            }
        }

        public static OpenListPacket decode(FriendlyByteBuf b) {
            int current = b.readVarInt();
            int n = b.readVarInt();
            List<Info> list = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                list.add(new Info(b.readUtf(64), b.readUtf(), b.readBlockPos()));
            }
            return new OpenListPacket(list, current);
        }

        public static void handle(OpenListPacket m, Supplier<NetworkEvent.Context> s) {
            NetworkEvent.Context c = s.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ClientHooks.openListScreen(m.list, m.current)));
            c.setPacketHandled(true);
        }
    }

    /** Клиент → сервер: телепортироваться к выбранному скинту. */
    public record TeleportToPacket(String dim, BlockPos pos) {
        public static void encode(TeleportToPacket m, FriendlyByteBuf b) {
            b.writeUtf(m.dim);
            b.writeBlockPos(m.pos);
        }

        public static TeleportToPacket decode(FriendlyByteBuf b) {
            return new TeleportToPacket(b.readUtf(), b.readBlockPos());
        }

        public static void handle(TeleportToPacket m, Supplier<NetworkEvent.Context> s) {
            NetworkEvent.Context c = s.get();
            c.enqueueWork(() -> {
                ServerPlayer p = c.getSender();
                if (p != null) SkintTeleport.teleportTo(p, m.dim, m.pos);
            });
            c.setPacketHandled(true);
        }
    }
}
