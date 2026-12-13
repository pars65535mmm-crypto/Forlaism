package com.tyami.forlaism.aaitoka.mkr;

import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.*;

/**
 * 【アンカー逆探知トレーサー (Connector Entity Tracer)】
 *
 * クラス名を決め打ちせず、アンカー（Connector Entity）のヒープ構造・オブジェクト参照を
 * 再帰的に逆走査して、背後で操っている「Non-Entity コアオブジェクト（本体）」を自動検出する。
 */
public final class MkrConnectorTracer {

    private static final Logger LOGGER = LoggerFactory.getLogger(MkrConnectorTracer.class);

    private MkrConnectorTracer() {
    }

    /**
     * 検出された Non-Entity 本体の情報。
     */
    public record NonEntityCore(
            Class<?> coreClass,
            Object instance,
            String sourceFieldPath,
            List<String> suspiciousFields,
            List<String> suspiciousMethods
    ) {
    }

    /**
     * 指定されたEntityから、背後に存在する Non-Entity コアオブジェクトを逆探知する。
     *
     * @param anchorEntity アンカー（Connector Entity）
     * @return 発見された Non-Entity コア候補一覧
     */
    public static List<NonEntityCore> trace(Entity anchorEntity) {
        if (anchorEntity == null) return List.of();

        List<NonEntityCore> results = new ArrayList<>();
        Set<Object> visited = Collections.newSetFromMap(new IdentityHashMap<>());

        // 1. インスタンスフィールドの再帰走査
        scanObject(anchorEntity, anchorEntity.getClass().getSimpleName(), 0, visited, results);

        // 2. そのEntityクラスの静的フィールド（シングルトンやマネージャー参照）も走査
        scanStaticFields(anchorEntity.getClass(), anchorEntity.getClass().getSimpleName() + " (static)", visited, results);

        return results;
    }

    private static void scanObject(
            Object target,
            String path,
            int depth,
            Set<Object> visited,
            List<NonEntityCore> results
    ) {
        if (target == null || depth > 3 || !visited.add(target)) {
            return;
        }

        Class<?> clazz = target.getClass();

        // Minecraft標準やJava標準のオブジェクトは深く追わない
        String pkg = clazz.getPackageName();
        if (pkg.startsWith("java.") || pkg.startsWith("javax.") || pkg.startsWith("sun.")) {
            return;
        }

        // もし「Entityではない外部MODのクラス」なら、Non-Entityコア候補として評価
        if (!(target instanceof Entity) && !pkg.startsWith("net.minecraft.")) {
            if (isCandidateCore(clazz)) {
                results.add(createCoreReport(clazz, target, path));
            }
        }

        // 親クラスを含めた全フィールドを走査
        for (Class<?> c = clazz; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;

                try {
                    field.setAccessible(true);
                    Object child = field.get(target);
                    if (child != null && !child.getClass().isPrimitive()) {
                        scanObject(child, path + "." + field.getName(), depth + 1, visited, results);
                    }
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static void scanStaticFields(
            Class<?> clazz,
            String path,
            Set<Object> visited,
            List<NonEntityCore> results
    ) {
        for (Class<?> c = clazz; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers())) continue;

                try {
                    field.setAccessible(true);
                    Object staticVal = field.get(null);
                    if (staticVal != null && !(staticVal instanceof Entity)) {
                        Class<?> valClass = staticVal.getClass();
                        String pkg = valClass.getPackageName();
                        if (!pkg.startsWith("java.") && !pkg.startsWith("net.minecraft.")) {
                            if (isCandidateCore(valClass)) {
                                results.add(createCoreReport(valClass, staticVal, path + "." + field.getName()));
                            }
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /**
     * そのクラスが Non-Entity コア（本体）らしい特徴を持っているか判定。
     * （クラス名のハードコードは一切せず、構造・特徴のみで判定）
     */
    private static boolean isCandidateCore(Class<?> clazz) {
        int score = 0;

        // 特徴1: シングルトンやインスタンス保持フィールドを持つ
        for (Field f : clazz.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) && f.getType() == clazz) {
                score += 3;
            }
            String fname = f.getName().toLowerCase(Locale.ROOT);
            if (fname.contains("instance") || fname.contains("manager") || fname.contains("core")
                    || fname.contains("entity") || fname.contains("render") || fname.contains("target")) {
                score += 2;
            }
        }

        // 特徴2: 攻撃・テレポート・制御系のメソッドを持つ
        for (var m : clazz.getDeclaredMethods()) {
            String mname = m.getName().toLowerCase(Locale.ROOT);
            if (mname.contains("tick") || mname.contains("update") || mname.contains("attack")
                    || mname.contains("teleport") || mname.contains("kill") || mname.contains("render")
                    || mname.contains("spawn") || mname.contains("wipe")) {
                score += 2;
            }
        }

        return score >= 3;
    }

    private static NonEntityCore createCoreReport(Class<?> clazz, Object instance, String path) {
        List<String> susFields = new ArrayList<>();
        for (Field f : clazz.getDeclaredFields()) {
            susFields.add("(" + f.getType().getSimpleName() + ") " + f.getName());
        }

        List<String> susMethods = new ArrayList<>();
        for (var m : clazz.getDeclaredMethods()) {
            susMethods.add(m.getName() + "()");
        }

        return new NonEntityCore(clazz, instance, path, susFields, susMethods);
    }
}
