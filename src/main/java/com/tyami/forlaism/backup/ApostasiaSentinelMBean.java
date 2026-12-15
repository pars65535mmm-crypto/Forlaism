package com.tyami.forlaism.backup;

/** JMX経由で外部ウォッチャーから操作するインターフェース。 */
public interface ApostasiaSentinelMBean {

    boolean getSummonFlag();

    void setSummonFlag(boolean value);

    boolean isBossRunning();

    long getHeartbeatMs();

    String getStateJson();

    void writeBackup();

    void restoreFromBackup();

    boolean isUsingBackup();

    String getLastError();

    String ping();
}
