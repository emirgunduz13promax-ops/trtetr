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
import java.util.List;
import java.util.UUID;

/** Список всех путеводных скинтов в мире (без ограничения количества). */
public class SkintData extends SavedData {
    public record Entry(UUID owner, String name, String dim, BlockPos pos) {}

    private final List<Entry> entries = new ArrayList<>();

    public static SkintData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(SkintData::load, SkintData::new, GuideSkintMod.MODID + "_v2");
    }

    public void add(UUID owner, String name, String dim, BlockPos pos) {
        entries.add(new Entry(owner, name, dim, pos.immutable()));
        setDirty();
    }

    public void remove(String dim, BlockPos pos) {
        if (entries.removeIf(e -> e.dim().equals(dim) && e.pos().equals(pos))) {
            setDirty();
        }
    }

    public int indexOf(String dim, BlockPos pos) {
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (e.dim().equals(dim) && e.pos().equals(pos)) return i;
        }
        return -1;
    }

    public void rename(int index, String name) {
        Entry e = entries.get(index);
        entries.set(index, new Entry(e.owner(), name, e.dim(), e.pos()));
        setDirty();
    }

    public List<Entry> all() {
        return new ArrayList<>(entries);
    }

    public int countByOwner(UUID owner) {
        int c = 0;
        for (Entry e : entries) if (e.owner().equals(owner)) c++;
        return c;
    }

    /** Убирает записи о блоках, которых уже нет (только в загруженных чанках). */
    public void prune(MinecraftServer server) {
        boolean changed = entries.removeIf(e -> {
            ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(e.dim()));
            ServerLevel level = server.getLevel(key);
            return level != null && level.isLoaded(e.pos())
                    && !level.getBlockState(e.pos()).is(GuideSkintMod.GUIDE_SKINT.get());
        });
        if (changed) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Entry e : entries) {
            CompoundTag t = new CompoundTag();
            t.putUUID("owner", e.owner());
            t.putString("name", e.name());
            t.putString("dim", e.dim());
            t.put("pos", NbtUtils.writeBlockPos(e.pos()));
            list.add(t);
        }
        tag.put("entries", list);
        return tag;
    }

    public static SkintData load(CompoundTag tag) {
        SkintData data = new SkintData();
        ListTag list = tag.getList("entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            data.entries.add(new Entry(t.getUUID("owner"), t.getString("name"), t.getString("dim"),
                    NbtUtils.readBlockPos(t.getCompound("pos"))));
        }
        return data;
    }
}
