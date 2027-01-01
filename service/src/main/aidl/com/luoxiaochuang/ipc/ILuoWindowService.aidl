package com.luoxiaochuang.ipc;

import android.content.ComponentName;
import android.view.InputEvent;
import android.view.Surface;
import android.os.IBinder;
import com.luoxiaochuang.ipc.ILuoWindowDisplayCallback;

interface ILuoWindowService {
    // start freeform in system
    void startAppInFreeform(String packageName, String activityName, int userId, in PendingIntent pendingIntent,
                       int width, int height, int densityDpi, float refreshRate,
                       boolean secure, boolean ownContentOnly, boolean shouldShowSystemDecorations,
                       String resPkg, String layoutName) = 0;
    // remove freeform by freeformId: packageName,activityName,userId
    void removeFreeform(String freeformId) = 1;
    // create freeform in user
    void createFreeformInUser(String name, int width, int height, int densityDpi, float refreshRate,
                       boolean secure, boolean ownContentOnly, boolean shouldShowSystemDecorations,
                       in Surface surface, ILuoWindowDisplayCallback callback) = 2;
    void resizeFreeform(IBinder appToken, int width, int height, int densityDpi) = 3;
    void releaseFreeform(IBinder appToken) = 4;
    boolean ping() = 5;
    String getSettings() = 6;
    void setSettings(String settings) = 7;
    String getLog() = 8;
    void clearLog() = 9;
    void collapseStatusBar() = 10;
    void cancelNotification(String key) = 11;
}