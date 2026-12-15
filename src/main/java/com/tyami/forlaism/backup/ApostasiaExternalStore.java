package com.tyami.forlaism.backup;

import com.tyami.forlaism.magusevoker.ApostasiaRuntime;
import com.tyami.forlaism.magusevoker.MagusEvokerForm2Handler;
import com.tyami.forlaism.magusevoker.MagusEvokerManager;
import com.tyami.forlaism.magusevoker.MagusEvokerState;
import com.tyami.forlaism.magusevoker.MagusPiercingDamage;
import com.tyami.forlaism.world.WorldTimeFreezeManager;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.CodeSource;
import java.time.Instant;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;

/**
 * JVMの外（ユーザーホーム配下）に置くアポスタシアの退避領域。
 *
 * ~/.forlaism/apostasia/
 *   summon.flag        召喚中は 1、正規撃破・clear で 0
 *   state.json         ボスの状態
 *   program.backup.jar コンパイル済みボスクラスのコピー
 *   heartbeat          最後にボスが動いた時刻(ms)
 *   sentinel.log       外部ウォッチャーのログ
 */
public final class ApostasiaExternalStore {

    public static final Path DIR = Paths.get(System.getProperty("user.home"), ".forlaism", "apostasia");
    private static final Path FLAG = DIR.resolve("summon.flag");
    private static final Path STATE = DIR.resolve("state.json");
    private static final Path PROGRAM = DIR.resolve("program.backup.jar");
    private static final Path HEARTBEAT = DIR.resolve("heartbeat");
    private static final Path LOG = DIR.resolve("sentinel.log");

    private static final Class<?>[] BACKUP_ROOTS = {
            MagusEvokerManager.class,
            MagusEvokerState.class,
            MagusEvokerForm2Handler.class,
            MagusPiercingDamage.class,
            ApostasiaBackupLoader.class,
            ApostasiaStateCodec.class,
            ApostasiaExternalStore.class,
            ApostasiaBackupClassLoader.class
    };

    private ApostasiaExternalStore() {}

    public static void ensureDir() {
        try { Files.createDirectories(DIR); }
        catch (IOException ignored) {}
    }

    // ================= 召喚・撃破フック =================

    public static void onSummon(MagusEvokerState boss) {
        ensureDir();
        setFlag(true);
        touchHeartbeat();
        writeBackup(boss);
        log("summoned: " + boss.id);
    }

    public static void onDefeat() {
        ensureDir();
        setFlag(false);
        touchHeartbeat();
        log("defeated: summon flag OFF");
    }

    public static void onTick(MagusEvokerState boss) {
        if (boss.tickCount % 20 != 0) return;
        touchHeartbeat();
        try {
            Files.writeString(STATE, ApostasiaStateCodec.toJson(boss),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            log("state write failed: " + e);
        }
    }

    // ================= ファイル操作 =================

    public static boolean isFlagOn() {
        try {
            return Files.exists(FLAG) && "1".equals(Files.readString(FLAG, StandardCharsets.UTF_8).trim());
        } catch (IOException e) {
            return false;
        }
    }

    public static void setFlag(boolean on) {
        ensureDir();
        try {
            Files.writeString(FLAG, on ? "1" : "0", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            log("flag write failed: " + e);
        }
    }

    public static long getHeartbeatMs() {
        try {
            if (!Files.exists(HEARTBEAT)) return 0L;
            return Long.parseLong(Files.readString(HEARTBEAT, StandardCharsets.UTF_8).trim());
        } catch (Exception e) {
            return 0L;
        }
    }

    /** フラグがONなのにボスが止まってるかどうか。番人とJMXの両方から使う。 */
    public static boolean isBossRunning() {
        if (!isFlagOn()) return false;
        // ゲーム側の時間停止中は止まっていても正常
        if (WorldTimeFreezeManager.isFrozen()) return true;
        if (ApostasiaRuntime.getActiveBossCount() <= 0) return false;
        long hb = getHeartbeatMs();
        return hb > 0L && (System.currentTimeMillis() - hb) < 5000L;
    }

    private static void touchHeartbeat() {
        try {
            Files.writeString(HEARTBEAT, Long.toString(System.currentTimeMillis()), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException ignored) {}
    }

    public static String getStateJson() {
        try {
            return Files.exists(STATE) ? Files.readString(STATE, StandardCharsets.UTF_8) : null;
        } catch (IOException e) {
            return null;
        }
    }

    public static void writeBackup(MagusEvokerState boss) {
        ensureDir();
        try {
            Files.writeString(STATE, ApostasiaStateCodec.toJson(boss), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            log("state write failed: " + e);
        }
        writeProgramBackup();
    }

    /**
     * 今ロードされているボスクラスのバイトを外部JARへ退避する。
     * getDeclaredClasses() は匿名クラスを返さないので、CodeSource のjar/ディレクトリを
     * 直接走査して対象パッケージの .class を全部コピーする。
     */
    public static void writeProgramBackup() {
        ensureDir();
        int written = 0;
        try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(PROGRAM,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING))) {
            CodeSource source = ApostasiaExternalStore.class.getProtectionDomain().getCodeSource();
            if (source != null && source.getLocation() != null) {
                URL location = source.getLocation();
                if ("jar".equals(location.getProtocol())) {
                    JarURLConnection connection = (JarURLConnection) location.openConnection();
                    connection.setUseCaches(false);
                    try (JarFile jar = connection.getJarFile()) {
                        Enumeration<JarEntry> entries = jar.entries();
                        while (entries.hasMoreElements()) {
                            JarEntry entry = entries.nextElement();
                            if (entry.isDirectory() || !entry.getName().endsWith(".class")) continue;
                            if (!isBackupTarget(entry.getName())) continue;
                            try (InputStream in = jar.getInputStream(entry)) {
                                jos.putNextEntry(new JarEntry(entry.getName()));
                                in.transferTo(jos);
                                jos.closeEntry();
                                written++;
                            }
                        }
                    }
                } else if ("file".equals(location.getProtocol())) {
                    Path root = Paths.get(location.toURI());
                    try (Stream<Path> paths = Files.walk(root)) {
                        for (Path p : paths.filter(p -> p.toString().endsWith(".class")).toList()) {
                            String rel = root.relativize(p).toString().replace(File.separatorChar, '/');
                            if (!isBackupTarget(rel)) continue;
                            jos.putNextEntry(new JarEntry(rel));
                            Files.copy(p, jos);
                            jos.closeEntry();
                            written++;
                        }
                    }
                }
            }
            // CodeSource から読めなかった場合の保険
            if (written == 0) {
                ClassLoader loader = ApostasiaExternalStore.class.getClassLoader();
                Set<String> seen = new LinkedHashSet<>();
                for (Class<?> root : BACKUP_ROOTS) {
                    written += addClassWithNested(root, loader, jos, seen);
                }
            }
        } catch (Throwable t) {
            log("program backup failed: " + t);
        }
        log("program backup written: " + written + " classes");
    }

    private static boolean isBackupTarget(String path) {
        return path.startsWith("com/tyami/forlaism/magusevoker/")
                || path.startsWith("com/tyami/forlaism/backup/");
    }

    private static int addClassWithNested(Class<?> c, ClassLoader loader, JarOutputStream jos, Set<String> seen) {
        if (!seen.add(c.getName())) return 0;
        int count = 0;
        String path = c.getName().replace('.', '/') + ".class";
        try (InputStream in = loader.getResourceAsStream(path)) {
            if (in != null) {
                jos.putNextEntry(new JarEntry(path));
                in.transferTo(jos);
                jos.closeEntry();
                count++;
            }
        } catch (IOException ignored) {}
        for (Class<?> nested : c.getDeclaredClasses()) {
            count += addClassWithNested(nested, loader, jos, seen);
        }
        return count;
    }

    // ================= 復元 =================

    /**
     * 外部のJARからボスプログラムをロードし、狀態を復元して実行系を切り替える。
     * JMXの restoreFromBackup 操作から呼ばれる。
     */
    public static void restoreFromBackup() throws Exception {
        ensureDir();
        if (!isFlagOn()) {
            log("restore skipped: summon flag is OFF");
            return;
        }
        if (!Files.isRegularFile(STATE) || !Files.isRegularFile(PROGRAM)) {
            log("restore skipped: state.json or program.backup.jar missing");
            return;
        }

        String json = getStateJson();
        URL jarUrl = PROGRAM.toUri().toURL();
        ApostasiaBackupClassLoader loader = new ApostasiaBackupClassLoader(
                new URL[]{jarUrl}, ApostasiaExternalStore.class.getClassLoader());

        Class<?> loaderClass = Class.forName("com.tyami.forlaism.backup.ApostasiaBackupLoader", true, loader);
        Object result = loaderClass.getMethod("restore", String.class).invoke(null, json);
        if (!(result instanceof Class<?> managerClass)) {
            throw new IllegalStateException("Backup loader did not return a manager class");
        }
        ApostasiaRuntime.activateBackup(managerClass);
        touchHeartbeat();
        log("restored boss program from " + PROGRAM);
    }

    public static void log(String message) {
        ensureDir();
        try {
            String line = Instant.now() + " " + message + System.lineSeparator();
            Files.writeString(LOG, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {}
    }
}
