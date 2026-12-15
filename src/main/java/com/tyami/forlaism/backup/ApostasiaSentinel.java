package com.tyami.forlaism.backup;

import com.tyami.forlaism.magusevoker.ApostasiaRuntime;

/** ApostasiaSentinelMBean の実装。 */
public final class ApostasiaSentinel implements ApostasiaSentinelMBean {

    private volatile String lastError = "";

    @Override
    public boolean getSummonFlag() {
        return ApostasiaExternalStore.isFlagOn();
    }

    @Override
    public void setSummonFlag(boolean value) {
        ApostasiaExternalStore.setFlag(value);
    }

    @Override
    public boolean isBossRunning() {
        return ApostasiaExternalStore.isBossRunning();
    }

    @Override
    public long getHeartbeatMs() {
        return ApostasiaExternalStore.getHeartbeatMs();
    }

    @Override
    public String getStateJson() {
        return ApostasiaExternalStore.getStateJson();
    }

    @Override
    public void writeBackup() {
        try {
            ApostasiaRuntime.writeExternalBackup();
            lastError = "";
        } catch (Throwable t) {
            lastError = String.valueOf(t);
            ApostasiaExternalStore.log("writeBackup failed: " + t);
        }
    }

    @Override
    public void restoreFromBackup() {
        try {
            ApostasiaExternalStore.restoreFromBackup();
            lastError = "";
        } catch (Throwable t) {
            lastError = String.valueOf(t);
            ApostasiaExternalStore.log("restoreFromBackup failed: " + t);
        }
    }

    @Override
    public boolean isUsingBackup() {
        return ApostasiaRuntime.usingBackup();
    }

    @Override
    public String getLastError() {
        return lastError;
    }

    @Override
    public String ping() {
        return "pong";
    }
}
