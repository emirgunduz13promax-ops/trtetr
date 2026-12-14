package com.example.guideskint;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Хранит путеводные скинты игроков (без лимита) с именами. */
public class SkintData extends SavedData {
    public record Entry(String name, String dim, BlockPos pos) {}

    private final Map<UUID, List<Entry>> byOwner = new HashMap<>();

    public static SkintData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(SkintData::load, SkintData::new, GuideSkintMod.MODID);
    }

    public void add(UUID owner, String name, String dim, BlockPos pos) {
        byOwner.computeIfAbsent(owner, k -> new ArrayList<>()).add(new Entry(name, dim, pos.immutable()));
        setDirty();
    }

    /** Обновляет имя существующей записи (или добавляет, если ещё нет). */
    public void setName(UUID owner, String dim, BlockPos pos, String name) {
        List<Entry> list = byOwner.computeIfAbsent(owner, k -> new ArrayList<>());
        for (int i = 0; i < list.size(); i++) {
            Entry e = list.get(i);
            if (e.dim().equals(dim) && e.pos().equals(pos)) {
                list.set(i, new Entry(name, dim, pos.immutable()));
                setDirty();
                return;
            }
        }
        list.add(new Entry(name, dim, pos.immutable()));
        setDirty();
    }

    public void remove(String dim, BlockPos pos) {
        boolean changed = false;
        for (List<Entry> list : byOwner.values()) {
            changed |= list.removeIf(e -> e.dim().equals(dim) && e.pos().equals(pos));
        }
        if (changed) {
            setDirty();
        }
    }

    public List<Entry> list(UUID owner) {
        return new ArrayList<>(byOwner.getOrDefault(owner, List.of()));
    }

    public int count(UUID owner) {
        return byOwner.getOrDefault(owner, List.of()).size();
    }

    /** Убирает записи о блоках, которых уже нет (только в загруженных чанках). */
    public void prune(MinecraftServer server) {
        boolean changed = false;
        for (List<Entry> list : byOwner.values()) {
            changed |= list.removeIf(e -> {
                ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(e.dim()));
                ServerLevel level = server.getLevel(key);
                return level != null && level.isLoaded(e.pos())
                        && !level.getBlockState(e.pos()).is(GuideSkintMod.GUIDE_SKINT.get());
            });
        }
        if (changed) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag owners = new ListTag();
        byOwner.forEach((uuid, list) -> {
            CompoundTag o = new CompoundTag();
            o.putUUID("owner", uuid);
            ListTag entries = new ListTag();
            for (Entry e : list) {
                CompoundTag t = new CompoundTag();
                t.putString("name", e.name());
                t.putString("dim", e.dim());
                t.put("pos", NbtUtils.writeBlockPos(e.pos()));
                entries.add(t);
            }
            o.put("entries", entries);
            owners.add(o);
        });
        tag.put("owners", owners);
        return tag;
    }

    public static SkintData load(CompoundTag tag) {
        SkintData data = new SkintData();
        ListTag owners = tag.getList("owners", Tag.TAG_COMPOUND);
        for (int i = 0; i < owners.size(); i++) {
            CompoundTag o = owners.getCompound(i);
            List<Entry> list = new ArrayList<>();
            ListTag entries = o.getList("entries", Tag.TAG_COMPOUND);
            for (int j = 0; j < entries.size(); j++) {
                CompoundTag t = entries.getCompound(j);
                String name = t.contains("name") ? t.getString("name") : "Skint";
                list.add(new Entry(name, t.getString("dim"), NbtUtils.readBlockPos(t.getCompound("pos"))));
            }
            data.byOwner.put(o.getUUID("owner"), list);
        }
        return data;
    }
}
