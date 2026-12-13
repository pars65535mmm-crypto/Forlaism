package com.tyami.forlaism.annihilation;

import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import java.util.*;

public final class TrialHaloState {

    private static final Set<Entity> TARGETS =
            Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<UUID> TARGET_UUIDS = new HashSet<>();
    private static final Set<UUID> PROTECTED_ACTIVATORS = new HashSet<>();
    private static final Map<ServerLevel, List<Vec3>> ZONES = new WeakHashMap<>();
    private static final Map<ServerLevel, Set<ResourceLocation>> SUPPRESSED_TYPES = new WeakHashMap<>();
    private static final Set<UUID> CLIENT_TARGETS = new HashSet<>();
    private static final Set<ResourceLocation> GLOBALLY_DESTROYED_TYPES = new HashSet<>();
    public static final double RADIUS_SQR = TrialHaloEngine.RADIUS * TrialHaloEngine.RADIUS;

    private TrialHaloState() {
    }

    public static synchronized void activate(Entity entity) {
        TARGETS.add(entity);
        TARGET_UUIDS.add(entity.getUUID());
        if (entity.level() instanceof ServerLevel level) {
            SUPPRESSED_TYPES.computeIfAbsent(level, ignored -> new HashSet<>())
                    .add(entity.getType().builtInRegistryHolder().key().location());
        }
        CLIENT_TARGETS.add(entity.getUUID());
        destroyEntityTypeFromGlobalRegistry(entity);
    }

    public static synchronized boolean isTarget(Entity entity) {
        return entity != null && !PROTECTED_ACTIVATORS.contains(entity.getUUID()) && (TARGETS.contains(entity) || TARGET_UUIDS.contains(entity.getUUID())
                || isInZone(entity.level() instanceof ServerLevel level ? level : null, entity));
    }

    public static synchronized void addZone(ServerLevel level, Vec3 origin, UUID activator) {
        ZONES.computeIfAbsent(level, ignored -> new ArrayList<>()).add(origin);
        if (activator != null) PROTECTED_ACTIVATORS.add(activator);
    }

    public static synchronized boolean isProtectedActivator(Entity entity) {
        if (entity == null) return false;
        UUID uuid = entity.getUUID();
        if (PROTECTED_ACTIVATORS.contains(uuid)) {
            return true;
        }
        return com.tyami.forlaism.item.HaloOfTheAdventAbility.isProtected(uuid);
    }

    public static synchronized boolean isClientTarget(UUID uuid) {
        return uuid != null && CLIENT_TARGETS.contains(uuid);
    }

    /**
     * デバッグ専用の危険な実験層。EntityTypeをBuiltInRegistryから直接抜く。
     * Forge/Minecraftの通常APIを意図的に迂回し、同種Entity全体を壊す。
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static synchronized void destroyEntityTypeFromGlobalRegistry(Entity entity) {
        ResourceLocation id = entity.getType().builtInRegistryHolder().key().location();
        if (!GLOBALLY_DESTROYED_TYPES.add(id)) return;
        try {
            Object registry = BuiltInRegistries.ENTITY_TYPE;
            ResourceKey key = ResourceKey.create(Registries.ENTITY_TYPE, id);
            Object value = entity.getType();

            setBooleanField(registry, "frozen", false);
            removeFromField(registry, "byLocation", id);
            removeFromField(registry, "byKey", key);
            removeFromField(registry, "byValue", value);
            removeFromField(registry, "toId", value);
            removeFromField(registry, "lifecycles", value);
            removeFromField(registry, "unregisteredIntrusiveHolders", value);
            removeFromListField(registry, "byId", value);
            removeFromListField(registry, "holdersInOrder", value);
            setBooleanField(registry, "frozen", true);
            System.err.println("[Forlaism][TRIAL-HALO] GLOBAL EntityType destroyed: " + id);
        } catch (Throwable t) {
            System.err.println("[Forlaism][TRIAL-HALO] global registry destruction failed for " + id + ": " + t);
        }
    }

    private static void removeFromField(Object owner, String name, Object key) throws Exception {
        Field field = findField(owner.getClass(), name);
        if (field == null) return;
        field.setAccessible(true);
        Object map = field.get(owner);
        if (map instanceof Map<?, ?> raw) {
            ((Map<Object, Object>) raw).remove(key);
            return;
        }
        try {
            Method remove = map.getClass().getMethod("remove", Object.class);
            remove.setAccessible(true);
            remove.invoke(map, key);
        } catch (NoSuchMethodException ignored) {
            Method removeInt = map.getClass().getMethod("removeInt", Object.class);
            removeInt.setAccessible(true);
            removeInt.invoke(map, key);
        }
    }

    private static void removeFromListField(Object owner, String name, Object value) throws Exception {
        Field field = findField(owner.getClass(), name);
        if (field == null) return;
        field.setAccessible(true);
        Object list = field.get(owner);
        if (list instanceof Collection<?> collection) {
            ((Collection<?>) collection).remove(value);
        }
    }

    private static void setBooleanField(Object owner, String name, boolean value) throws Exception {
        Field field = findField(owner.getClass(), name);
        if (field != null) {
            field.setAccessible(true);
            field.setBoolean(owner, value);
        }
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try { return current.getDeclaredField(name); } catch (NoSuchFieldException ignored) {}
        }
        return null;
    }

    public static synchronized boolean isInZone(ServerLevel level, Entity entity) {
        if (level == null || entity == null) return false;
        List<Vec3> zones = ZONES.get(level);
        if (zones == null) return false;
        ResourceLocation type = entity.getType().builtInRegistryHolder().key().location();
        if (!SUPPRESSED_TYPES.getOrDefault(level, Set.of()).contains(type)) return false;
        for (Vec3 origin : zones) {
            if (entity.position().distanceToSqr(origin) <= RADIUS_SQR) return true;
        }
        return false;
    }

    public static synchronized List<Vec3> zones(ServerLevel level) {
        return ZONES.getOrDefault(level, List.of()).stream().toList();
    }

    public static synchronized void clear(Entity entity) {
        TARGETS.remove(entity);
    }
}
