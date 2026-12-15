package com.tyami.forlaism.backup;

import java.net.URL;
import java.net.URLClassLoader;

/**
 * 外部の program.backup.jar からボスのプログラムを読み込むためのクラスローダー。
 * ボス関連のクラスだけ子優先（=JAR側を優先）、それ以外は親（ゲーム本体）に任せる。
 */
public final class ApostasiaBackupClassLoader extends URLClassLoader {

    ApostasiaBackupClassLoader(URL[] urls, ClassLoader parent) {
        super(urls, parent);
    }

    private static boolean childFirst(String name) {
        return name.equals("com.tyami.forlaism.backup.ApostasiaBackupLoader")
                || name.equals("com.tyami.forlaism.backup.ApostasiaStateCodec")
                || name.equals("com.tyami.forlaism.backup.ApostasiaExternalStore")
                || name.equals("com.tyami.forlaism.backup.ApostasiaBackupClassLoader")
                || name.startsWith("com.tyami.forlaism.magusevoker.MagusEvokerManager")
                || name.startsWith("com.tyami.forlaism.magusevoker.MagusEvokerState")
                || name.startsWith("com.tyami.forlaism.magusevoker.MagusEvokerForm2Handler")
                || name.startsWith("com.tyami.forlaism.magusevoker.MagusPiercingDamage");
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (!childFirst(name)) return super.loadClass(name, resolve);
        Class<?> c = findLoadedClass(name);
        if (c == null) {
            try {
                c = findClass(name);
            } catch (ClassNotFoundException ignored) {
                c = super.loadClass(name, false);
            }
        }
        if (resolve) resolveClass(c);
        return c;
    }
}
