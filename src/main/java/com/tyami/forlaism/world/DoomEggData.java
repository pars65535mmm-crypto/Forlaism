package com.tyami.forlaism.world;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * 呪いのゾンビの卵の進行段階（ワールド単位で保存）。
 *
 * 0 = 未使用
 * 1 = 一般エラー
 * 2 = Javaエラー
 * 3 = OSエラー
 * 4 = 保存してタイトルへ戻った直後
 * 5 = 白黒化 → 負荷でクラッシュ（以降ずっと5）
 */
public class DoomEggData extends SavedData {

    private static final String DATA_NAME = "forlaism_doom_egg";

    public static final int MAX_STAGE = 5;

    private int stage = 0;

    public DoomEggData() {
    }

    public int getStage() {
        return stage;
    }

    /** 次の段階へ進めて、その段階を返す。5が上限で、それ以降は5のまま。 */
    public int advance() {
        if (stage < MAX_STAGE) {
            stage++;
            setDirty();
        }
        return stage;
    }

    public static DoomEggData load(CompoundTag tag) {
        DoomEggData data = new DoomEggData();
        data.stage = tag.getInt("Stage");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("Stage", stage);
        return tag;
    }

    public static DoomEggData get(MinecraftServer server) {
        return server.overworld()
                .getDataStorage()
                .computeIfAbsent(
                        DoomEggData::load,
                        DoomEggData::new,
                        DATA_NAME
                );
    }
}
