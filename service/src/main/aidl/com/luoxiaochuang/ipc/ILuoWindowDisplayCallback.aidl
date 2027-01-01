// ILuoWindowDisplayCallback.aidl
package com.luoxiaochuang.ipc;

oneway interface ILuoWindowDisplayCallback {
    void onDisplayPaused();
    void onDisplayResumed();
    void onDisplayStopped();
    void onDisplayAdd(int displayId);
}