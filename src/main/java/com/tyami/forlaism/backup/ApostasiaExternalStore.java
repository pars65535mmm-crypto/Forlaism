package com.tyami.forlaism.backup;

import com.tyami.forlaism.magusevoker.ApostasiaRuntime;
import com.tyami.forlaism.magusevoker.MagusEvokerForm2Handler;
import com.tyami.forlaism.magusevoker.MagusEvokerManager;
import com.tyami.forlaism.magusevoker.MagusEvokerState;
import com.tyami.forlaism.magusevoker.MagusPiercingDamage;
import com.tyami.forlaism.world.WorldTimeFreezeManager;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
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
import java.nio.file.attribute.PosixFilePermission;
import java.security.CodeSource;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarInputStream;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;

/**
 * JVMの外（ユーザーホーム配下の1か所）に置くアポスタシアの退避領域。
 *
 * ~/.forlaism/apostasia/
 *   summon.flag        召喚中は 1、正規撃破・clear で 0
 *   state.json         ボスの状態
 *   program.backup.jar コンパイル済みボスクラスのコピー
 *   heartbeat          最後にボスが動いた時刻(ms)
 *   sentinel.log       外部ウォッチャーのログ
 *
 * 置き場所は増やさない。代わりに「ボスが生きている間だけ」以下を行う：
 *   - 正しい中身をJVMメモリ内にも保持する（ファイルを消されても復旧できる）
 *   - ディレクトリと主要ファイルを読み取り専用にロックする
 *   - 番人が定期的に heal() で欠損・改変を検知して元に戻す
 *
 * ボスが正規に倒れたら standDown() で全部おとなしくなる：
 *   金庫を空にし、ロックを外し（フォルダを普通に消せる状態に戻し）、
 *   番人は止まって蘇生もしなくなる。PCに残る悪影響はない。
 */
public final class ApostasiaExternalStore {

    public static final Path DIR = Paths.get(System.getProperty("user.home"), ".forlaism", "apostasia");
    private static final Path FLAG = DIR.resolve("summon.flag");
    private static final Path STATE = DIR.resolve("state.json");
    private static final Path PROGRAM = DIR.resolve("program.backup.jar");
    private static final Path HEARTBEAT = DIR.resolve("heartbeat");
    private static final Path LOG = DIR.resolve("sentinel.log");

    private static final String FLAG_NAME = "summon.flag";
    private static final String STATE_NAME = "state.json";
    private static final String PROGRAM_NAME = "program.backup.jar";
    private static final String HEARTBEAT_NAME = "heartbeat";
    private static final String LOADER_ENTRY = "com/tyami/forlaism/backup/ApostasiaBackupLoader.class";

    /** メモリ内の金庫。ディスク上のファイルが消えてもここから復旧できる。 */
    private static volatile byte[] memState;
    private static volatile byte[] memProgram;
    /** -1 = 不明 / 0 = OFF / 1 = ON */
    private static volatile int memFlag = -1;
    private static volatile long memHeartbeat = 0L;
    private static volatile boolean memoryLoaded = false;
    /** 正規撃破したときだけ立つラッチ。単なるフラグ0（書き消し）と区別するためのもの。 */
    private static volatile boolean legitDefeat = false;
    /** 起動時にディスクから読んだフラグ（起動直後のスタンドダウン判定用）。 */
    private static volatile int bootFlag = Integer.MIN_VALUE;
    /** バックアップ側ローダーのクラス（予備tickリスナーとしてEVENT_BUSへ登録する）。 */
    private static volatile Class<?> backupListenerClass;
    private static volatile boolean backupListenerEverRegistered = false;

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

    /** 番人から今のフラグ状態を読む用。-1=不明 / 0=OFF / 1=ON。 */
    static int flagState() {
        return memFlag;
    }

    public static boolean isLegitDefeat() {
        return legitDefeat;
    }

    static int bootFlagState() {
        return bootFlag;
    }

    private static String readDiskFlag() {
        try {
            if (!Files.isRegularFile(FLAG)) return null;
            return Files.readString(FLAG, StandardCharsets.UTF_8).trim();
        } catch (Throwable ignored) {
            return null;
        }
    }

    static boolean diskFlagIsOn() {
        return "1".equals(readDiskFlag());
    }

    static boolean diskFlagIsOff() {
        return "0".equals(readDiskFlag());
    }

    /**
     * 金庫のフィールドだけが書き消された場合にディスクから再構築する。
     * フラグが0に消されていてもディスクが1なら生きているものとして戻す（正規撃破時は除く）。
     */
    private static void refreshWipedMemory() {
        try {
            if (memFlag == 0 && !legitDefeat && diskFlagIsOn()) {
                memFlag = 1;
            }
            if (memState == null && Files.isRegularFile(STATE)) {
                byte[] data = Files.readAllBytes(STATE);
                if (looksLikeState(data)) memState = data;
            }
            if (memProgram == null && Files.isRegularFile(PROGRAM)) {
                byte[] data = Files.readAllBytes(PROGRAM);
                if (looksLikeProgram(data)) memProgram = data;
            }
            if (memHeartbeat <= 0L && Files.isRegularFile(HEARTBEAT)) {
                try {
                    memHeartbeat = Long.parseLong(Files.readString(HEARTBEAT, StandardCharsets.UTF_8).trim());
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }

    // ================= ロック =================

    private static void unlockDir(Path d) {
        try {
            if (!Files.isDirectory(d)) return;
            Set<PosixFilePermission> perms = new HashSet<>(Files.getPosixFilePermissions(d));
            perms.add(PosixFilePermission.OWNER_READ);
            perms.add(PosixFilePermission.OWNER_WRITE);
            perms.add(PosixFilePermission.OWNER_EXECUTE);
            Files.setPosixFilePermissions(d, perms);
        } catch (Throwable ignored) {
        }
    }

    private static void lockDir(Path d) {
        try {
            if (!Files.isDirectory(d)) return;
            Files.setPosixFilePermissions(d, EnumSet.of(
                    PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_EXECUTE,
                    PosixFilePermission.GROUP_READ, PosixFilePermission.GROUP_EXECUTE,
                    PosixFilePermission.OTHERS_READ, PosixFilePermission.OTHERS_EXECUTE));
        } catch (Throwable ignored) {
        }
    }

    private static void unlockFile(Path f) {
        try {
            if (!Files.exists(f)) return;
            Set<PosixFilePermission> perms = new HashSet<>(Files.getPosixFilePermissions(f));
            perms.add(PosixFilePermission.OWNER_WRITE);
            Files.setPosixFilePermissions(f, perms);
        } catch (Throwable ignored) {
        }
        try {
            Files.setAttribute(f, "dos:readonly", false);
        } catch (Throwable ignored) {
        }
    }

    private static void lockFile(Path f) {
        try {
            if (!Files.exists(f)) return;
            Files.setPosixFilePermissions(f, EnumSet.of(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.GROUP_READ,
                    PosixFilePermission.OTHERS_READ));
        } catch (Throwable ignored) {
        }
        try {
            Files.setAttribute(f, "dos:readonly", true);
        } catch (Throwable ignored) {
        }
    }

    private static void lockDownAll() {
        lockFile(FLAG);
        lockFile(PROGRAM);
        lockDir(DIR);
    }

    private static void unlockAll() {
        unlockFile(FLAG);
        unlockFile(STATE);
        unlockFile(PROGRAM);
        unlockFile(HEARTBEAT);
        unlockDir(DIR);
    }

    /** プライマリへ書いて（必要なら）ロックする。 */
    private static boolean writePrimaryFile(String name, byte[] data, boolean lockAfter) {
        Path p = DIR.resolve(name);
        try {
            Files.createDirectories(DIR);
            boolean exists = Files.exists(p);
            if (exists) {
                unlockFile(p);
            } else {
                unlockDir(DIR);
            }
            Files.write(p, data, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            if (lockAfter && memFlag == 1) lockFile(p);
            if (memFlag == 1) lockDir(DIR);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** プライマリ1ファイルを正しい内容に直す（欠損・改変の修復）。 */
    private static void healPrimaryFile(String name, byte[] expected, boolean lockAfter) {
        Path p = DIR.resolve(name);
        try {
            byte[] cur = null;
            try {
                if (Files.isRegularFile(p)) cur = Files.readAllBytes(p);
            } catch (Throwable ignored) {
            }
            if (cur != null && Arrays.equals(cur, expected)) {
                if (lockAfter) lockFile(p);
                if (memFlag == 1) lockDir(DIR);
                return;
            }
            boolean exists = Files.exists(p);
            if (exists) {
                unlockFile(p);
            } else {
                Files.createDirectories(DIR);
                unlockDir(DIR);
            }
            Files.write(p, expected, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            if (lockAfter) lockFile(p);
            if (memFlag == 1) lockDir(DIR);
        } catch (Throwable ignored) {
        }
    }

    private static byte[] flagBytes(boolean on) {
        return (on ? "1" : "0").getBytes(StandardCharsets.UTF_8);
    }

    private static boolean looksLikeState(byte[] data) {
        try {
            return ApostasiaStateCodec.fromJson(new String(data, StandardCharsets.UTF_8)) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean looksLikeProgram(byte[] data) {
        try (JarInputStream jis = new JarInputStream(new ByteArrayInputStream(data))) {
            JarEntry e;
            boolean any = false;
            while ((e = jis.getNextJarEntry()) != null) {
                any = true;
                if (LOADER_ENTRY.equals(e.getName())) return true;
            }
            return any;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 起動時にプライマリからメモリ内の金庫へ読み込む。検証を通ったものだけ採用する。 */
    private static void loadMemoryFromDisk() {
        if (memoryLoaded) return;
        memoryLoaded = true;
        try {
            if (Files.isRegularFile(FLAG)) {
                String s = Files.readString(FLAG, StandardCharsets.UTF_8).trim();
                if ("1".equals(s)) memFlag = 1;
                else if ("0".equals(s)) memFlag = 0;
            }
        } catch (Throwable ignored) {
        }
        try {
            if (Files.isRegularFile(STATE)) {
                byte[] data = Files.readAllBytes(STATE);
                if (looksLikeState(data)) memState = data;
            }
        } catch (Throwable ignored) {
        }
        try {
            if (Files.isRegularFile(PROGRAM)) {
                byte[] data = Files.readAllBytes(PROGRAM);
                if (looksLikeProgram(data)) memProgram = data;
            }
        } catch (Throwable ignored) {
        }
        try {
            if (Files.isRegularFile(HEARTBEAT)) {
                memHeartbeat = Long.parseLong(Files.readString(HEARTBEAT, StandardCharsets.UTF_8).trim());
            }
        } catch (Throwable ignored) {
        }
        bootFlag = memFlag;
    }

    /**
     * プライマリを金庫の内容に揃え直す。ボスが生きている間（フラグON）だけロックも再適用する。
     * ファイルが消されても改変されても、番人がこれを呼ぶたびに元に戻る。
     */
    public static void heal() {
        try {
            if (!memoryLoaded) loadMemoryFromDisk();
            refreshWipedMemory();
            boolean active = memFlag == 1;
            if (memFlag == 1) {
                healPrimaryFile(FLAG_NAME, flagBytes(true), true);
            } else if (memFlag == 0 && (legitDefeat || diskFlagIsOff())) {
                healPrimaryFile(FLAG_NAME, flagBytes(false), false);
            }
            // memFlag==0 だが正規撃破でもディスクOFFでもない場合は、書き消しを疑ってフラグに触らない
            if (memState != null) healPrimaryFile(STATE_NAME, memState, false);
            if (memProgram != null) healPrimaryFile(PROGRAM_NAME, memProgram, active);
            if (memHeartbeat > 0L) {
                healPrimaryFile(HEARTBEAT_NAME, Long.toString(memHeartbeat).getBytes(StandardCharsets.UTF_8), false);
            }
            if (active) lockDir(DIR);

            // 予備tickリスナーの維持（解除されていたら登録し直し、バックアップ無効時は外す）
            if (backupListenerClass != null) {
                if (ApostasiaRuntime.usingBackup()) {
                    registerBackupListener();
                } else {
                    unregisterBackupListener();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean isListenerRegistered(Class<?> c) {
        try {
            Object bus = net.minecraftforge.common.MinecraftForge.EVENT_BUS;
            java.lang.reflect.Field f = bus.getClass().getDeclaredField("listeners");
            f.setAccessible(true);
            Object map = f.get(bus);
            return map instanceof java.util.Map<?, ?> m && m.containsKey(c);
        } catch (Throwable ignored) {
            return true; // 分からなければ登録あり扱い（誤検知を避ける）
        }
    }

    private static void registerBackupListener() {
        Class<?> c = backupListenerClass;
        if (c == null) return;
        if (backupListenerEverRegistered && !isListenerRegistered(c)) {
            log("tamper: backup tick listener was removed, re-registering");
        }
        try {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(c);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(c);
            backupListenerEverRegistered = true;
        } catch (Throwable ignored) {
        }
    }

    private static void unregisterBackupListener() {
        Class<?> c = backupListenerClass;
        backupListenerClass = null;
        backupListenerEverRegistered = false;
        if (c == null) return;
        try {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(c);
        } catch (Throwable ignored) {
        }
    }

    /**
     * 撃破後（または守るものが無いとき）に全部おとなしくする：
     * 金庫を空にして、ロックを全て外す。フォルダは普通に消せる状態に戻る。
     */
    public static void standDown() {
        memState = null;
        memProgram = null;
        memHeartbeat = 0L;
        memFlag = -1;
        unregisterBackupListener();
        unlockAll();
    }

    // ================= 召喚・撃破フック =================

    public static void ensureDir() {
        try {
            Files.createDirectories(DIR);
        } catch (Throwable ignored) {
        }
        if (!memoryLoaded) {
            loadMemoryFromDisk();
            if (memFlag == 1) {
                lockDownAll();
            }
        }
    }

    public static void onSummon(MagusEvokerState boss) {
        ensureDir();
        legitDefeat = false;
        setFlag(true);
        ApostasiaWatchdog.arm();
        touchHeartbeat();
        writeBackup(boss);
        log("summoned: " + boss.id);
    }

    public static void onDefeat() {
        ensureDir();
        legitDefeat = true;
        setFlag(false);
        touchHeartbeat();
        // 金庫を空にしてロックを外し、番人を止める（蘇生もされなくなる）
        standDown();
        ApostasiaWatchdog.stop();
        log("defeated: summon flag OFF");
    }

    public static void onTick(MagusEvokerState boss) {
        if (boss.tickCount % 20 != 0) return;
        touchHeartbeat();
        writeStateBytes(ApostasiaStateCodec.toJson(boss));
    }

    private static void writeStateBytes(String json) {
        byte[] data = json.getBytes(StandardCharsets.UTF_8);
        memState = data;
        if (!writePrimaryFile(STATE_NAME, data, false)) {
            log("state write failed");
        }
    }

    // ================= ファイル操作 =================

    public static boolean isFlagOn() {
        if (memFlag >= 0) return memFlag == 1;
        try {
            return Files.exists(FLAG) && "1".equals(Files.readString(FLAG, StandardCharsets.UTF_8).trim());
        } catch (IOException e) {
            return false;
        }
    }

    public static void setFlag(boolean on) {
        if (on) legitDefeat = false;
        memFlag = on ? 1 : 0;
        ensureDir();
        if (!writePrimaryFile(FLAG_NAME, flagBytes(on), true)) {
            log("flag write failed");
        }
    }

    public static long getHeartbeatMs() {
        if (memHeartbeat > 0L) return memHeartbeat;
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
        long now = System.currentTimeMillis();
        memHeartbeat = now;
        writePrimaryFile(HEARTBEAT_NAME, Long.toString(now).getBytes(StandardCharsets.UTF_8), false);
    }

    public static String getStateJson() {
        if (memState != null) return new String(memState, StandardCharsets.UTF_8);
        try {
            return Files.exists(STATE) ? Files.readString(STATE, StandardCharsets.UTF_8) : null;
        } catch (IOException e) {
            return null;
        }
    }

    public static void writeBackup(MagusEvokerState boss) {
        ensureDir();
        writeStateBytes(ApostasiaStateCodec.toJson(boss));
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
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (JarOutputStream jos = new JarOutputStream(baos)) {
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
        if (written > 0) {
            byte[] data = baos.toByteArray();
            memProgram = data;
            if (!writePrimaryFile(PROGRAM_NAME, data, true)) {
                log("program backup write failed");
            }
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
        // 消されていたらまず金庫からプライマリを復旧してから判定する
        heal();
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
        // 予備tickリスナーとして登録する（通常のtick経路が切断されてもこちらから駆動できる）
        backupListenerClass = loaderClass;
        registerBackupListener();
        touchHeartbeat();
        log("restored boss program from " + PROGRAM);
    }

    public static void log(String message) {
        ensureDir();
        try {
            if (!Files.exists(LOG)) {
                unlockDir(DIR);
            }
            String line = Instant.now() + " " + message + System.lineSeparator();
            Files.writeString(LOG, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        } finally {
            // ボスが生きている間だけロックし直す（撃破後はフォルダを触らせない）
            if (memFlag == 1) {
                lockDir(DIR);
            }
        }
    }
}
