package com.tyami.forlaism.aaitoka.mkr;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.*;

/**
 * 敵エンティティの不死身・防御ロジックを解剖し、
 * AI（LLM）が即死コードを即興生成するための詳細診断レポートを作成するインスペクター。
 */
public final class MkrTargetInspector {

    private MkrTargetInspector() {
    }

    /**
     * 対象Entityの防御カルテ（プロンプト用テキスト）を作成する。
     */
    public static String inspect(Entity target) {
        if (target == null) {
            return "Target is null.";
        }

        Class<?> clazz = target.getClass();
        StringBuilder sb = new StringBuilder();

        sb.append("=== TARGET ENTITY DIAGNOSIS REPORT ===\n");
        sb.append("Target Class: ").append(clazz.getName()).append("\n");
        sb.append("Simple Name: ").append(clazz.getSimpleName()).append("\n");
        sb.append("Package: ").append(clazz.getPackageName()).append("\n");

        // 1. 継承階層
        sb.append("\n[Inheritance Hierarchy]\n");
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            sb.append("  -> ").append(current.getName());
            Class<?>[] interfaces = current.getInterfaces();
            if (interfaces.length > 0) {
                sb.append(" implements ");
                for (int i = 0; i < interfaces.length; i++) {
                    sb.append(interfaces[i].getSimpleName());
                    if (i < interfaces.length - 1) sb.append(", ");
                }
            }
            sb.append("\n");
            current = current.getSuperclass();
        }

        // 2. 現在の基本状態
        sb.append("\n[Current Entity Status]\n");
        sb.append("  Entity ID: ").append(target.getId()).append("\n");
        sb.append("  UUID: ").append(target.getUUID()).append("\n");
        sb.append("  isAlive: ").append(target.isAlive()).append("\n");
        sb.append("  isInvulnerable: ").append(target.isInvulnerable()).append("\n");
        sb.append("  isRemoved: ").append(target.isRemoved()).append("\n");
        sb.append("  getRemovalReason: ").append(target.getRemovalReason()).append("\n");

        if (target instanceof LivingEntity living) {
            sb.append("  Health: ").append(living.getHealth()).append(" / ").append(living.getMaxHealth()).append("\n");
            sb.append("  isDeadOrDying: ").append(living.isDeadOrDying()).append("\n");
            sb.append("  invulnerableTime: ").append(living.invulnerableTime).append("\n");
            sb.append("  deathTime: ").append(living.deathTime).append("\n");
        }

        // 3. フィールド走査（リフレクションでprivateも取得）
        sb.append("\n[Suspicious & Critical Fields]\n");
        Set<String> scannedFieldNames = new HashSet<>();
        Class<?> scanClass = clazz;
        int fieldCount = 0;

        while (scanClass != null && scanClass != Object.class && fieldCount < 50) {
            for (Field field : scanClass.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                if (!scannedFieldNames.add(field.getName())) {
                    continue;
                }

                try {
                    field.setAccessible(true);
                    Object val = field.get(target);
                    String fieldNameLower = field.getName().toLowerCase(Locale.ROOT);

                    // 防御・不死に関係ありそうなフィールド、またはプリミティブ型を優先抽出
                    boolean isCritical = fieldNameLower.contains("health")
                            || fieldNameLower.contains("invuln")
                            || fieldNameLower.contains("immortal")
                            || fieldNameLower.contains("shield")
                            || fieldNameLower.contains("protect")
                            || fieldNameLower.contains("god")
                            || fieldNameLower.contains("cancel")
                            || fieldNameLower.contains("dead")
                            || fieldNameLower.contains("death")
                            || fieldNameLower.contains("damage")
                            || fieldNameLower.contains("alive")
                            || fieldNameLower.contains("barrier")
                            || field.getType().isPrimitive()
                            || field.getType() == Boolean.class
                            || field.getType() == Float.class
                            || field.getType() == Double.class
                            || field.getType() == Integer.class;

                    if (isCritical || fieldCount < 20) {
                        sb.append("  - (")
                                .append(field.getType().getSimpleName())
                                .append(") ")
                                .append(scanClass.getSimpleName())
                                .append(".")
                                .append(field.getName())
                                .append(" = ")
                                .append(val)
                                .append("\n");
                        fieldCount++;
                    }
                } catch (Throwable ignored) {
                }
            }
            scanClass = scanClass.getSuperclass();
        }

        // 4. オーバーライドされた主要メソッド
        sb.append("\n[Overridden Defense & Lifecycle Methods]\n");
        Set<String> targetMethodNames = Set.of(
                "hurt", "actuallyHurt", "die", "kill", "discard",
                "setRemoved", "isInvulnerable", "tick", "baseTick",
                "aiStep", "heal", "setHealth", "checkDespawn"
        );

        for (Method method : clazz.getMethods()) {
            if (targetMethodNames.contains(method.getName())
                    && method.getDeclaringClass() != Entity.class
                    && method.getDeclaringClass() != LivingEntity.class) {
                sb.append("  - Overridden: ")
                        .append(method.getDeclaringClass().getSimpleName())
                        .append(".")
                        .append(method.getName())
                        .append("(")
                        .append(Arrays.toString(method.getParameterTypes()))
                        .append(")\n");
            }
        }

        sb.append("=== END OF REPORT ===\n");
        return sb.toString();
    }
}
