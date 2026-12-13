package com.tyami.forlaism.aaitoka.mkr;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.annihilation.TrialHaloEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 対bossA（描画干渉・無限再召喚・強制テレポート）
 * および対bossB（メモリ書き換え・Unsafe改ざん）
 * をシステム根幹レイヤーから無力化・抹消するパージエンジン。
 */
@Mod.EventBusSubscriber(modid = Forlaism.MOD_ID)
public final class MkrSystemPurge {

    private static final Logger LOGGER = LoggerFactory.getLogger(MkrSystemPurge.class);

    /**
     * スポーン窒息トラップ対象クラス名一覧。
     * ここに登録されたクラスは、生成された0tick目で即座に消滅する。
     */
    private static final Set<String> TRAPPED_CLASS_NAMES = ConcurrentHashMap.newKeySet();

    private MkrSystemPurge() {
    }

    /**
     * スポーン窒息トラップにクラスを登録。
     */
    public static void setTrap(String className, boolean trap) {
        if (className == null || className.isBlank()) return;
        if (trap) {
            TRAPPED_CLASS_NAMES.add(className.trim());
        } else {
            TRAPPED_CLASS_NAMES.remove(className.trim());
        }
    }

    public static Set<String> getTrappedClassNames() {
        return Collections.unmodifiableSet(TRAPPED_CLASS_NAMES);
    }

    /**
     * 【bossA対策：スポーン窒息フィルター】
     * 無限再召喚系のEntityがワールドに湧いた瞬間（0tick）に捕捉し、消滅させる。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        if (entity == null) return;

        String className = entity.getClass().getName();

        // トラップ対象、またはMkrTargetRegistryでロックされているクラスなら即座に窒息死
        if (TRAPPED_CLASS_NAMES.contains(className) || MkrTargetRegistry.isLocked(entity)) {
            LOGGER.info("[MKR Purge] 窒息トラップ発動: {} をスポーン直後に即消滅", className);

            try {
                if (event.isCancelable()) {
                    event.setCanceled(true);
                }
            } catch (Throwable ignored) {
            }

            try {
                entity.setRemoved(Entity.RemovalReason.KILLED);
                entity.discard();
                if (event.getLevel() instanceof ServerLevel serverLevel) {
                    TrialHaloEngine.erase(serverLevel, entity);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * 【bossA対策：Forge EventBus リスナー切断】
     * 描画イベントやTickイベントでプレイヤーを強制テレポートさせたり攻撃してくる
     * 敵MODのイベントリスナーを、ForgeのEVENT_BUSから物理的に切断・強制登録解除する。
     *
     * @param packageOrModKeyword パッケージ名またはキーワード（例: "cheatboss", "com.evilmod"）
     * @return 切断に成功したリスナー数
     */
    public static int unregisterListeners(String packageOrModKeyword) {
        if (packageOrModKeyword == null || packageOrModKeyword.isBlank()) return 0;
        String keywordLower = packageOrModKeyword.trim().toLowerCase(Locale.ROOT);

        int count = 0;
        try {
            // Forge EventBus内部のリスナー保持構造をリフレクション走査
            Object eventBus = MinecraftForge.EVENT_BUS;
            Class<?> busClass = eventBus.getClass();

            // EventBusの全フィールドからマップやリストを探す
            for (Field field : getAllFields(busClass)) {
                field.setAccessible(true);
                Object val = field.get(eventBus);

                if (val instanceof Map<?, ?> map) {
                    List<Object> toUnregister = new ArrayList<>();
                    for (Object key : map.keySet()) {
                        if (matchesKeyword(key, keywordLower)) {
                            toUnregister.add(key);
                        }
                    }
                    for (Object target : toUnregister) {
                        try {
                            MinecraftForge.EVENT_BUS.unregister(target);
                            count++;
                            LOGGER.info("[MKR Purge] 切断したリスナー: {}", target.getClass().getName());
                        } catch (Throwable ignored) {
                        }
                    }
                } else if (val instanceof Collection<?> col) {
                    for (Object item : new ArrayList<>(col)) {
                        if (matchesKeyword(item, keywordLower)) {
                            try {
                                MinecraftForge.EVENT_BUS.unregister(item);
                                count++;
                                LOGGER.info("[MKR Purge] 切断したリスナー: {}", item.getClass().getName());
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                }
            }
        } catch (Throwable t) {
            LOGGER.error("[MKR Purge] イベントリスナー切断中にエラー", t);
        }

        return count;
    }

    /**
     * 【bossB対策：バックグラウンドスレッドキラー】
     * 裏で別スレッドを回してメモリ書き換えや蘇生監視を行っている敵MODのスレッドを特定し、強制停止する。
     *
     * @param keyword パッケージ名またはスレッド名キーワード
     * @return 停止させたスレッド数
     */
    public static int killThreads(String keyword) {
        if (keyword == null || keyword.isBlank()) return 0;
        String keywordLower = keyword.trim().toLowerCase(Locale.ROOT);

        int count = 0;
        Map<Thread, StackTraceElement[]> allThreads = Thread.getAllStackTraces();

        for (Map.Entry<Thread, StackTraceElement[]> entry : allThreads.entrySet()) {
            Thread thread = entry.getKey();
            if (thread == Thread.currentThread()) continue;

            boolean match = thread.getName().toLowerCase(Locale.ROOT).contains(keywordLower);

            if (!match) {
                for (StackTraceElement ste : entry.getValue()) {
                    if (ste.getClassName().toLowerCase(Locale.ROOT).contains(keywordLower)) {
                        match = true;
                        break;
                    }
                }
            }

            if (match) {
                try {
                    thread.interrupt();
                    count++;
                    LOGGER.info("[MKR Purge] 敵性スレッドを強制停止: {}", thread.getName());
                } catch (Throwable ignored) {
                }
            }
        }

        return count;
    }

    /**
     * 【bossB対策：深層ストレージ直接パージ】
     * 指定されたクラス名またはキーワードに一致するEntityを、ワールド全体の内部リストから徹底的に抹消する。
     */
    public static int deepPurgeEntities(ServerLevel level, String keyword) {
        if (keyword == null || keyword.isBlank()) return 0;
        String keywordLower = keyword.trim().toLowerCase(Locale.ROOT);

        int count = 0;
        for (Entity entity : level.getAllEntities()) {
            if (entity.getClass().getName().toLowerCase(Locale.ROOT).contains(keywordLower)) {
                try {
                    if (entity instanceof LivingEntity living) {
                        living.setHealth(0.0F);
                    }
                    TrialHaloEngine.erase(level, entity);
                    count++;
                } catch (Throwable ignored) {
                }
            }
        }

        return count;
    }

    private static boolean matchesKeyword(Object obj, String keywordLower) {
        if (obj == null) return false;
        String className = obj.getClass().getName().toLowerCase(Locale.ROOT);
        String toStr = obj.toString().toLowerCase(Locale.ROOT);
        return className.contains(keywordLower) || toStr.contains(keywordLower);
    }

    private static List<Field> getAllFields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            fields.addAll(Arrays.asList(c.getDeclaredFields()));
        }
        return fields;
    }
}
