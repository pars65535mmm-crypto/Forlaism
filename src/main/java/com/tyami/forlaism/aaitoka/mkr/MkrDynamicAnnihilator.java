package com.tyami.forlaism.aaitoka.mkr;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * AIが即興で生成する即死ロジックの実行インターフェース。
 */
@FunctionalInterface
public interface MkrDynamicAnnihilator {

    /**
     * AIによって生成された即死ロジックを実行する。
     *
     * @param level  実行ワールド
     * @param target 即死・存在抹消の対象
     * @param caster 発動者（プレイヤー）
     * @throws Throwable AI生成コードの実行中に発生した例外
     */
    void execute(ServerLevel level, Entity target, Player caster) throws Throwable;
}
