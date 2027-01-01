package com.luoxiaochuang.server.util;

import android.os.Binder;
import android.os.IBinder;
import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;

/**
 * Small reflection-based sandbox around {@code ServiceManager.sServiceManager}.
 *
 * Adapted from Kr328/MagicLibrary (MIT License, Copyright (c) 2021 Kr328).
 * The original project is no longer published to a reachable Maven repository, so the
 * ~70 lines required by LuoWindow are kept in-tree instead of adding a dead dependency.
 */
public final class ServiceManagerProxy {
    private static final String TAG = "LuoWindow/ServiceManagerProxy";

    private ServiceManagerProxy() {
    }

    public interface Interceptor {
        default IBinder getService(String name, IBinder service) {
            return service;
        }

        default Binder addService(String name, Binder service) {
            return service;
        }
    }

    public static void install(final Interceptor interceptor) throws ReflectiveOperationException {
        final Class<?> serviceManagerClass = Class.forName("android.os.ServiceManager");
        final Method getIServiceManager = serviceManagerClass.getDeclaredMethod("getIServiceManager");
        final Field serviceManagerField = serviceManagerClass.getDeclaredField("sServiceManager");
        getIServiceManager.setAccessible(true);
        serviceManagerField.setAccessible(true);

        final Object original = getIServiceManager.invoke(null);
        final InvocationHandler handler = (proxy, method, args) -> {
            if ("getService".equals(method.getName())
                    && args != null
                    && args.length >= 1
                    && args[0] instanceof String
                    && method.getReturnType().isAssignableFrom(IBinder.class)) {
                try {
                    return interceptor.getService((String) args[0], (IBinder) method.invoke(original, args));
                } catch (InvocationTargetException e) {
                    throw e.getTargetException();
                } catch (Throwable throwable) {
                    Log.e(TAG, "getService hook failed", throwable);
                }
            }
            if ("addService".equals(method.getName())
                    && args != null
                    && args.length >= 2
                    && args[0] instanceof String
                    && args[1] instanceof Binder) {
                try {
                    final Object[] newArgs = Arrays.copyOf(args, args.length);
                    newArgs[1] = interceptor.addService((String) newArgs[0], (Binder) newArgs[1]);
                    return method.invoke(original, newArgs);
                } catch (InvocationTargetException e) {
                    throw e.getTargetException();
                } catch (Throwable throwable) {
                    Log.e(TAG, "addService hook failed", throwable);
                }
            }
            try {
                return method.invoke(original, args);
            } catch (InvocationTargetException e) {
                throw e.getTargetException();
            }
        };

        final Class<?> serviceManagerInterface = Class.forName("android.os.IServiceManager");
        ClassLoader loader = ServiceManagerProxy.class.getClassLoader();
        if (loader == null) {
            loader = ClassLoader.getSystemClassLoader();
        }
        final Object proxy = Proxy.newProxyInstance(
                loader,
                new Class<?>[]{serviceManagerInterface},
                handler
        );
        serviceManagerField.set(null, proxy);
    }
}
