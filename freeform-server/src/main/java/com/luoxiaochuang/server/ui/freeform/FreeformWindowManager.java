package com.luoxiaochuang.server.ui.freeform;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.os.Handler;
import android.util.ArrayMap;
import android.util.Log;

import java.util.HashMap;

import com.luoxiaochuang.server.ui.freeform.AppConfig;
import com.luoxiaochuang.server.ui.freeform.FreeformConfig;
import com.luoxiaochuang.server.ui.freeform.FreeformWindow;
import com.luoxiaochuang.server.ui.freeform.UIConfig;
import com.luoxiaochuang.server.util.DataHelper;
import com.luoxiaochuang.server.util.Settings;

public class FreeformWindowManager {
    static String topWindow = "";
    public static Settings settings = DataHelper.INSTANCE.getSettings();
    private static final HashMap<String, FreeformWindow> freeformWindows = new HashMap<>();
    public static void addWindow(
            Handler handler, Context context,
            String packageName, String activityName, int userId, PendingIntent pendingIntent,
            int width, int height, int densityDpi, float refreshRate,
            boolean secure, boolean ownContentOnly, boolean shouldShowSystemDecorations,
            String resPkg, String layoutName) {
        AppConfig appConfig = new AppConfig(packageName, activityName, pendingIntent, userId);
        FreeformConfig freeformConfig = new FreeformConfig(width, height, densityDpi, secure, ownContentOnly, shouldShowSystemDecorations, refreshRate);
        UIConfig uiConfig = new UIConfig(resPkg, layoutName);
        FreeformWindow window = new FreeformWindow(handler, context, appConfig, freeformConfig, uiConfig);
        //if freeform exist, remove old
        FreeformWindow oldWindow = freeformWindows.get(window.getFreeformId());
        if (oldWindow != null) oldWindow.destroy("addWindow:destroy old window", false);
        freeformWindows.put(window.getFreeformId(), window);
    }

    /**
     * @param freeformId packageName,activityName,userId
     */
    public static void removeWindow(String freeformId) {
        FreeformWindow removedWindow = freeformWindows.remove(freeformId);
        if (removedWindow != null) removedWindow.destroy("FreeformWindowManager#removeWindow", false);
    }
}
