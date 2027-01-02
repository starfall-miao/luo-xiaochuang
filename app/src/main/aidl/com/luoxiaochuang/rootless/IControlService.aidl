package com.luoxiaochuang.rootless;

interface IControlService {
    boolean init();

    String execShell(String command);

    void pressBack(int displayId);

    oneway void touch(
        long downTime,
        long eventTime,
        int action,
        in int[] pointerIds,
        in float[] xs,
        in float[] ys,
        int metaState,
        int source,
        int flags,
        int displayId
    );
}
