/*
 * HyperLight SFG API 参考客户端（跨进程只读，API v1）
 *
 * 直接复制本文件到模块源码目录即可使用，零外部依赖；只需把下面的 package 改成你的包名。
 * 协议、42 槽映射与偏移算法见 ./SOFT_GLASS_API.md，本类与 HyperLight 的
 * SoftGlassApiContract 逐位对齐（API_VERSION = 1）。
 *
 * 注意：applySystemGlass 会为 View 打上 0x484C5347（ASCII "HLSG"）标记，
 * 声明该 View 由调用方接管，HyperLight 见到标记即放行、不再改写该 View 的参数。
 */

package com.example.yourmodule;

import android.app.Application;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class HyperLightSoftGlassClient {

    public static final int API_VERSION = 1;
    public static final String AUTHORITY = "com.kiminonawa.HyperLight.provider.softglass";
    public static final Uri CALL_URI = Uri.parse("content://" + AUTHORITY);
    public static final Uri NOTIFY_URI = Uri.parse("content://" + AUTHORITY + "/snapshot");
    public static final String METHOD_GET_SNAPSHOT = "get_snapshot";
    public static final String METHOD_UNREGISTER_CLIENT = "unregister_client";
    public static final String EXTRA_CLIENT_PACKAGE = "client_package";
    public static final String EXTRA_CLIENT_NAME = "client_name";
    public static final String EXTRA_CLIENT_VERSION = "client_version";
    public static final String EXTRA_CLIENT_PROCESS = "client_process";
    public static final int VIEW_TAG_EXTERNAL_MANAGED = 0x484C5347;
    public static final int GLASS_PARAMS_SIZE = 42;
    public static final long DEFAULT_SLOT_MASK = 0x0000001FFFFFC4FFL;

    public enum Scene {
        DEFAULT,
        NOTIFICATION,
        LOCKSCREEN,
        AOD,
        PIN_KEY,
        HEADS_UP,
        VOLUME,
        APP_VAULT,
        SIDEBAR,
        SIDEBAR_VIDEO,
        SIDEBAR_GAME,
        RAW_GLOBAL
    }

    public enum Tint {
        NONE,
        NOTIFICATION,
        CONTROL_CENTER_OFF
    }

    public interface OnSnapshotChangedListener {
        void onSnapshotChanged(Snapshot snapshot);
    }

    public static final class TintSpec {
        public final boolean enabled;
        public final int color;
        public final float strength;
        public final boolean active;

        TintSpec(boolean enabled, int color, float strength) {
            this.enabled = enabled;
            this.color = color;
            this.strength = strength;
            this.active = enabled && strength > 0f;
        }
    }

    public static final class Snapshot {
        public final boolean available;
        public final int apiVersion;
        public final long revision;
        public final int hlVersionCode;
        public final boolean softGlassEnabled;
        public final boolean liquidGlassEnabled;
        public final boolean forceUnderTheme;
        public final boolean unifyEnabled;
        public final String currentPresetId;
        public final boolean materialActive;
        public final long slotMask;
        public final float[] slotOffsets;
        public final float[] unifiedBaseParams;
        public final int glassBlurPercent;
        public final int backgroundBlurPercent;
        public final int shadeBlendBionicsColor;
        public final float bgBrightnessDefault;
        public final float bgBrightnessLockscreen;
        public final float bgBrightnessAod;
        public final float bgBrightnessPinKey;
        public final float bgBrightnessHeadsUp;
        public final float bgBrightnessVolume;
        public final float bgBrightnessAppVault;
        public final float bgBrightnessSidebar;
        public final float bgBrightnessSidebarVideo;
        public final float bgBrightnessSidebarGame;
        public final boolean sceneAutoEnabled;
        public final float sceneAutoDarken;
        public final float offsetLockscreen;
        public final float offsetHeadsUp;
        public final float offsetVolume;
        public final float offsetSidePanel;
        public final float offsetPinKeyFallback;
        public final TintSpec notificationTint;
        public final TintSpec controlCenterOffTint;
        public final Bundle rawParams;

        static Snapshot empty() {
            return new Snapshot(false, 0, 0L, 0, false, false, false, false, "",
                    false, DEFAULT_SLOT_MASK, new float[GLASS_PARAMS_SIZE], defaultUnifiedBase(),
                    100, 100, 0xFF0D8000,
                    0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, -0.5f,
                    false, 0.3f, 0.48f, 0.2f, 0.3f, 0.6f, 1.0f,
                    new TintSpec(false, 0xFFFFFFFF, 0f),
                    new TintSpec(false, 0xFFFFFFFF, 0f),
                    Bundle.EMPTY);
        }

        static Snapshot fromBundle(Bundle b) {
            if (b == null) {
                return empty();
            }
            float[] offsets = b.getFloatArray("slot_offsets");
            if (offsets == null || offsets.length < GLASS_PARAMS_SIZE) {
                offsets = new float[GLASS_PARAMS_SIZE];
            }
            float[] base = b.getFloatArray("unified_base_params");
            if (base == null || base.length < GLASS_PARAMS_SIZE) {
                base = defaultUnifiedBase();
            }
            Bundle scene = b.getBundle("scene_brightness");
            if (scene == null) {
                scene = Bundle.EMPTY;
            }
            Bundle nTint = b.getBundle("tint_notification");
            Bundle cTint = b.getBundle("tint_cc_off");
            Bundle raw = b.getBundle("raw_params");
            return new Snapshot(
                    true,
                    b.getInt("api_version", API_VERSION),
                    b.getLong("revision", 0L),
                    b.getInt("hl_version_code", 0),
                    b.getBoolean("soft_glass_enabled", false),
                    b.getBoolean("liquid_glass_enabled", false),
                    b.getBoolean("force_under_theme", false),
                    b.getBoolean("unify_enabled", false),
                    b.getString("current_preset_id", ""),
                    b.getBoolean("material_active", false),
                    b.getLong("slot_mask", DEFAULT_SLOT_MASK),
                    offsets,
                    base,
                    b.getInt("glass_blur_percent", 100),
                    b.getInt("background_blur_percent", 100),
                    b.getInt("shade_blend_bionics_color", 0xFF0D8000),
                    scene.getFloat("default", offsets[34]),
                    scene.getFloat("lockscreen", 0f),
                    scene.getFloat("aod", 0f),
                    scene.getFloat("pin_key", 0f),
                    scene.getFloat("heads_up", 0f),
                    scene.getFloat("volume", 0f),
                    scene.getFloat("app_vault", 0f),
                    scene.getFloat("sidebar", 0f),
                    scene.getFloat("sidebar_video", 0f),
                    scene.getFloat("sidebar_game", -0.5f),
                    scene.getBoolean("auto_enabled", false),
                    scene.getFloat("auto_darken", 0.3f),
                    scene.getFloat("offset_lockscreen", 0.48f),
                    scene.getFloat("offset_heads_up", 0.2f),
                    scene.getFloat("offset_volume", 0.3f),
                    scene.getFloat("offset_side_panel", 0.6f),
                    scene.getFloat("offset_pin_key_fallback", 1.0f),
                    readTint(nTint),
                    readTint(cTint),
                    raw != null ? raw : Bundle.EMPTY
            );
        }

        private static TintSpec readTint(Bundle b) {
            if (b == null) {
                return new TintSpec(false, 0xFFFFFFFF, 0f);
            }
            return new TintSpec(
                    b.getBoolean("enabled", false),
                    b.getInt("color", 0xFFFFFFFF),
                    b.getFloat("strength", 0f)
            );
        }

        private Snapshot(
                boolean available, int apiVersion, long revision, int hlVersionCode,
                boolean softGlassEnabled, boolean liquidGlassEnabled, boolean forceUnderTheme,
                boolean unifyEnabled, String currentPresetId, boolean materialActive,
                long slotMask, float[] slotOffsets, float[] unifiedBaseParams,
                int glassBlurPercent, int backgroundBlurPercent, int shadeBlendBionicsColor,
                float bgBrightnessDefault, float bgBrightnessLockscreen, float bgBrightnessAod,
                float bgBrightnessPinKey, float bgBrightnessHeadsUp, float bgBrightnessVolume,
                float bgBrightnessAppVault, float bgBrightnessSidebar, float bgBrightnessSidebarVideo,
                float bgBrightnessSidebarGame, boolean sceneAutoEnabled, float sceneAutoDarken,
                float offsetLockscreen, float offsetHeadsUp, float offsetVolume,
                float offsetSidePanel, float offsetPinKeyFallback,
                TintSpec notificationTint, TintSpec controlCenterOffTint, Bundle rawParams
        ) {
            this.available = available;
            this.apiVersion = apiVersion;
            this.revision = revision;
            this.hlVersionCode = hlVersionCode;
            this.softGlassEnabled = softGlassEnabled;
            this.liquidGlassEnabled = liquidGlassEnabled;
            this.forceUnderTheme = forceUnderTheme;
            this.unifyEnabled = unifyEnabled;
            this.currentPresetId = currentPresetId;
            this.materialActive = materialActive;
            this.slotMask = slotMask;
            this.slotOffsets = slotOffsets;
            this.unifiedBaseParams = unifiedBaseParams;
            this.glassBlurPercent = glassBlurPercent;
            this.backgroundBlurPercent = backgroundBlurPercent;
            this.shadeBlendBionicsColor = shadeBlendBionicsColor;
            this.bgBrightnessDefault = bgBrightnessDefault;
            this.bgBrightnessLockscreen = bgBrightnessLockscreen;
            this.bgBrightnessAod = bgBrightnessAod;
            this.bgBrightnessPinKey = bgBrightnessPinKey;
            this.bgBrightnessHeadsUp = bgBrightnessHeadsUp;
            this.bgBrightnessVolume = bgBrightnessVolume;
            this.bgBrightnessAppVault = bgBrightnessAppVault;
            this.bgBrightnessSidebar = bgBrightnessSidebar;
            this.bgBrightnessSidebarVideo = bgBrightnessSidebarVideo;
            this.bgBrightnessSidebarGame = bgBrightnessSidebarGame;
            this.sceneAutoEnabled = sceneAutoEnabled;
            this.sceneAutoDarken = sceneAutoDarken;
            this.offsetLockscreen = offsetLockscreen;
            this.offsetHeadsUp = offsetHeadsUp;
            this.offsetVolume = offsetVolume;
            this.offsetSidePanel = offsetSidePanel;
            this.offsetPinKeyFallback = offsetPinKeyFallback;
            this.notificationTint = notificationTint;
            this.controlCenterOffTint = controlCenterOffTint;
            this.rawParams = rawParams;
        }
    }

    private final Context appContext;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "HLSoftGlassClient");
        t.setDaemon(true);
        return t;
    });
    private final OnSnapshotChangedListener listener;
    private final String clientProcess;
    private volatile String clientPackage = "";
    private volatile String clientName = "";
    private volatile String clientVersion = "";
    private volatile Snapshot snapshot = Snapshot.empty();
    private volatile boolean started = false;
    private ContentObserver observer;

    private static final Map<View, long[]> sAppliedHash =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static volatile Method sSetMiGlass;
    private static volatile Method sSetMiGlassBlurRadius;
    private static volatile Method sSetMiViewMaterialType;
    private static volatile Method sSetMiGlassSdfMaxSize;
    private static volatile Method sSetMiBackgroundBlurRadius;
    private static volatile Method sSetMiBackgroundBlurMode;
    private static volatile Method sSetMiViewBlurMode;
    private static volatile Method sSetPassWindowBlurEnabled;

    public HyperLightSoftGlassClient(Context context, OnSnapshotChangedListener listener) {
        this(context, null, null, null, listener);
    }

    public HyperLightSoftGlassClient(Context context,
                                     String clientPackage,
                                     String clientName,
                                     String clientVersion,
                                     OnSnapshotChangedListener listener) {
        this.appContext = context.getApplicationContext();
        this.listener = listener;
        this.clientProcess = resolveProcessName(this.appContext);
        setClientIdentity(clientPackage, clientName, clientVersion);
        autoDetectIdentityIfMissing();
    }

    public HyperLightSoftGlassClient setClientIdentity(String clientPackage,
                                                     String clientName,
                                                     String clientVersion) {
        this.clientPackage = clientPackage != null ? clientPackage.trim() : "";
        this.clientName = clientName != null ? clientName.trim() : "";
        this.clientVersion = clientVersion != null ? clientVersion.trim() : "";
        return this;
    }

    private void autoDetectIdentityIfMissing() {
        if (!clientPackage.isEmpty() && !clientName.isEmpty()) {
            return;
        }
        try {
            PackageManager pm = appContext.getPackageManager();
            if (pm == null) {
                return;
            }
            String hostPkg = appContext.getPackageName();
            if (!clientPackage.isEmpty()) {
                fillFromPackage(pm, clientPackage, hostPkg);
                return;
            }
            ClassLoader loader = HyperLightSoftGlassClient.class.getClassLoader();
            if (loader != null) {
                String loaderText = loader.toString();
                String apkPath = extractApkPathFromText(loaderText);
                if (!apkPath.isEmpty()) {
                    PackageInfo archive = pm.getPackageArchiveInfo(apkPath, 0);
                    if (archive != null && archive.packageName != null
                            && !archive.packageName.equals(hostPkg)) {
                        if (fillFromPackage(pm, archive.packageName, hostPkg)) {
                            return;
                        }
                        clientPackage = archive.packageName;
                        ApplicationInfo ai = archive.applicationInfo;
                        if (ai != null) {
                            ai.sourceDir = apkPath;
                            ai.publicSourceDir = apkPath;
                            CharSequence label = ai.loadLabel(pm);
                            if (label != null && clientName.isEmpty()) {
                                clientName = label.toString().trim();
                            }
                        }
                        if (clientVersion.isEmpty() && archive.versionName != null) {
                            clientVersion = archive.versionName.trim();
                        }
                        return;
                    }
                }
                String dataAppPkg = extractPackageFromDataAppText(loaderText);
                if (!dataAppPkg.isEmpty() && fillFromPackage(pm, dataAppPkg, hostPkg)) {
                    return;
                }
            }
            String className = HyperLightSoftGlassClient.class.getName();
            int lastDot = className.lastIndexOf('.');
            if (lastDot > 0) {
                String pkg = className.substring(0, lastDot);
                while (true) {
                    int dot = pkg.indexOf('.');
                    if (dot <= 0) {
                        break;
                    }
                    if (!"com.example.yourmodule".equals(pkg) && fillFromPackage(pm, pkg, hostPkg)) {
                        return;
                    }
                    int prevDot = pkg.lastIndexOf('.');
                    if (prevDot <= dot) {
                        break;
                    }
                    pkg = pkg.substring(0, prevDot);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean fillFromPackage(PackageManager pm, String pkgName, String hostPkg) {
        if (pkgName == null || pkgName.isEmpty() || pkgName.equals(hostPkg)) {
            return false;
        }
        try {
            PackageInfo pkgInfo = pm.getPackageInfo(pkgName, 0);
            if (pkgInfo != null) {
                if (clientPackage.isEmpty()) {
                    clientPackage = pkgName;
                }
                if (clientName.isEmpty() && pkgInfo.applicationInfo != null) {
                    CharSequence label = pm.getApplicationLabel(pkgInfo.applicationInfo);
                    if (label != null) {
                        clientName = label.toString().trim();
                    }
                }
                if (clientVersion.isEmpty() && pkgInfo.versionName != null) {
                    clientVersion = pkgInfo.versionName.trim();
                }
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static String extractApkPathFromText(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        int end = text.indexOf(".apk");
        if (end < 0) {
            return "";
        }
        end += 4;
        int start = end - 1;
        while (start >= 0) {
            char c = text.charAt(start);
            if (c == '"' || c == '\'' || c == '[' || c == '(' || c == '=' || c == ' ' || c == ',') {
                start++;
                break;
            }
            start--;
        }
        if (start < 0) {
            start = 0;
        }
        String candidate = text.substring(start, end);
        return candidate.startsWith("/") ? candidate : "";
    }

    private static String extractPackageFromDataAppText(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        int idx = text.indexOf("/data/app/");
        while (idx >= 0) {
            int pos = idx + "/data/app/".length();
            for (int seg = 0; seg < 2 && pos < text.length(); seg++) {
                int slash = text.indexOf('/', pos);
                if (slash < 0) {
                    slash = text.length();
                }
                String segment = text.substring(pos, slash);
                int dash = segment.indexOf('-');
                if (dash > 0) {
                    String candidate = segment.substring(0, dash);
                    if (candidate.contains(".")) {
                        return candidate;
                    }
                }
                pos = slash + 1;
            }
            idx = text.indexOf("/data/app/", idx + 10);
        }
        return "";
    }

    public static void markExternalManaged(View view) {
        if (view != null) {
            view.setTag(VIEW_TAG_EXTERNAL_MANAGED, Boolean.TRUE);
        }
    }

    public void start() {
        if (started) {
            return;
        }
        started = true;
        try {
            ContentResolver cr = appContext.getContentResolver();
            observer = new ContentObserver(mainHandler) {
                @Override
                public void onChange(boolean selfChange) {
                    refreshAsync();
                }
            };
            cr.registerContentObserver(NOTIFY_URI, false, observer);
        } catch (Throwable ignored) {
        }
        refreshAsync();
    }

    public void stop() {
        started = false;
        if (observer != null) {
            try {
                appContext.getContentResolver().unregisterContentObserver(observer);
            } catch (Throwable ignored) {
            }
            observer = null;
        }
        executor.execute(() -> {
            try {
                appContext.getContentResolver().call(
                        CALL_URI, METHOD_UNREGISTER_CLIENT, null, buildCallExtras());
            } catch (Throwable ignored) {
            }
        });
    }

    public Snapshot getSnapshot() {
        return snapshot;
    }

    public void refreshAsync() {
        executor.execute(this::refreshNow);
    }

    public Snapshot refreshNow() {
        try {
            Bundle res = appContext.getContentResolver().call(
                    CALL_URI, METHOD_GET_SNAPSHOT, null, buildCallExtras());
            if (res != null) {
                Snapshot next = Snapshot.fromBundle(res);
                boolean changed = next.revision != snapshot.revision || !snapshot.available;
                snapshot = next;
                if (changed && listener != null) {
                    mainHandler.post(() -> listener.onSnapshotChanged(next));
                }
                return next;
            }
        } catch (Throwable ignored) {
        }
        return snapshot;
    }

    private Bundle buildCallExtras() {
        Bundle extras = new Bundle();
        if (!clientPackage.isEmpty()) {
            extras.putString(EXTRA_CLIENT_PACKAGE, clientPackage);
        }
        if (!clientName.isEmpty()) {
            extras.putString(EXTRA_CLIENT_NAME, clientName);
        }
        if (!clientVersion.isEmpty()) {
            extras.putString(EXTRA_CLIENT_VERSION, clientVersion);
        }
        if (!clientProcess.isEmpty()) {
            extras.putString(EXTRA_CLIENT_PROCESS, clientProcess);
        }
        return extras;
    }

    private static String resolveProcessName(Context context) {
        try {
            String processName = Application.getProcessName();
            if (processName != null && !processName.isEmpty()) {
                return processName;
            }
        } catch (Throwable ignored) {
        }
        return context != null ? context.getPackageName() : "";
    }

    public float[] tuneGlassParams(float[] original, Scene scene, Tint tint,
                                   float dozeAmount, boolean isLightBackground, boolean followUnifyBase) {
        float[] out = new float[GLASS_PARAMS_SIZE];
        tuneInto(original, out, scene, tint, dozeAmount, isLightBackground, followUnifyBase);
        return out;
    }

    public void tuneInto(float[] original, float[] out, Scene scene, Tint tint,
                         float dozeAmount, boolean isLightBackground, boolean followUnifyBase) {
        Snapshot s = snapshot;
        float[] base = (original == null || original.length < GLASS_PARAMS_SIZE
                || (followUnifyBase && s.unifyEnabled))
                ? s.unifiedBaseParams : original;
        System.arraycopy(base, 0, out, 0, GLASS_PARAMS_SIZE);

        if (!s.available) {
            return;
        }

        if (s.materialActive) {
            long mask = s.slotMask;
            float[] offsets = s.slotOffsets;
            for (int i = 0; i < GLASS_PARAMS_SIZE; i++) {
                if (((mask >>> i) & 1L) != 0L) {
                    out[i] = applyParam(base[i], offsets[i]);
                }
            }
        }

        applySceneBrightness(out, base, s, scene, dozeAmount, isLightBackground);
        applyTint(out, s, tint);
    }

    public int[] tuneGlassBlurRadius(int smallRadius, int bigRadius) {
        int pct = snapshot.glassBlurPercent;
        if (!snapshot.available || pct == 100) {
            return new int[]{smallRadius, bigRadius};
        }
        return new int[]{scaleGlassRadius(smallRadius, pct), scaleGlassRadius(bigRadius, pct)};
    }

    public int tuneBackgroundBlurRadius(int radius) {
        int pct = snapshot.backgroundBlurPercent;
        if (!snapshot.available || pct == 100) {
            return radius;
        }
        return (int) (radius * (pct / 100f));
    }

    public int[] tuneBlendColors(int[] colors, Tint tint) {
        if (colors == null) {
            return null;
        }
        TintSpec spec = resolveTint(snapshot, tint);
        if (!snapshot.available || !spec.active) {
            return colors;
        }
        int[] out = colors.clone();
        for (int i = 0; i < out.length; i++) {
            int c = out[i];
            int a = Math.round(mix((c >> 24) & 0xFF, 255f, spec.strength));
            int r = Math.round(mix((c >> 16) & 0xFF, (spec.color >> 16) & 0xFF, spec.strength));
            int g = Math.round(mix((c >> 8) & 0xFF, (spec.color >> 8) & 0xFF, spec.strength));
            int b = Math.round(mix(c & 0xFF, spec.color & 0xFF, spec.strength));
            out[i] = (a << 24) | (r << 16) | (g << 8) | b;
        }
        return out;
    }

    public static boolean shouldApplyGlass(View view, float[] params) {
        if (view == null || params == null) {
            return false;
        }
        long hash = 1125899906842597L + params.length;
        for (float v : params) {
            hash = 31L * hash + Float.floatToIntBits(v);
        }
        long[] prev = sAppliedHash.get(view);
        if (prev != null && prev[0] == hash) {
            return false;
        }
        if (prev == null) {
            sAppliedHash.put(view, new long[]{hash});
        } else {
            prev[0] = hash;
        }
        return true;
    }

    public static void applySystemGlass(View view, float[] glassParams,
                                        int smallBlurRadius, int bigBlurRadius,
                                        int backgroundBlurRadius) {
        if (view == null || glassParams == null || glassParams.length < GLASS_PARAMS_SIZE) {
            return;
        }
        markExternalManaged(view);
        resolveMethods();
        invoke(sSetPassWindowBlurEnabled, view, true);
        invoke(sSetMiViewBlurMode, view, 1);
        invoke(sSetMiBackgroundBlurMode, view, 1);
        if (backgroundBlurRadius >= 0) {
            invoke(sSetMiBackgroundBlurRadius, view, backgroundBlurRadius);
        }
        invoke(sSetMiViewMaterialType, view, 1);
        if (view.getWidth() > 0 && view.getHeight() > 0) {
            invoke(sSetMiGlassSdfMaxSize, view, (float) view.getWidth(), (float) view.getHeight());
        }
        invoke(sSetMiGlassBlurRadius, view, smallBlurRadius, bigBlurRadius);
        invoke(sSetMiGlass, view, glassParams);
    }

    private static void applySceneBrightness(float[] out, float[] base, Snapshot s,
                                             Scene scene, float dozeAmount, boolean isLightBackground) {
        if (scene == null || scene == Scene.RAW_GLOBAL) {
            return;
        }
        switch (scene) {
            case DEFAULT:
            case NOTIFICATION:
                out[34] = applyParam(base[34], s.bgBrightnessDefault);
                if (s.sceneAutoEnabled && isLightBackground) {
                    out[34] -= s.sceneAutoDarken;
                }
                break;
            case LOCKSCREEN: {
                float b = dozeAmount <= 0f ? s.bgBrightnessLockscreen
                        : dozeAmount >= 1f ? s.bgBrightnessAod
                        : mix(s.bgBrightnessLockscreen, s.bgBrightnessAod, dozeAmount);
                out[34] = b + (s.unifyEnabled ? s.offsetLockscreen : 0f);
                break;
            }
            case AOD:
                out[34] = s.bgBrightnessAod + (s.unifyEnabled ? s.offsetLockscreen : 0f);
                break;
            case PIN_KEY:
                out[34] = s.bgBrightnessPinKey == 0f
                        ? out[34] + s.offsetPinKeyFallback
                        : s.bgBrightnessPinKey + (s.unifyEnabled ? s.offsetLockscreen : 0f);
                break;
            case HEADS_UP:
                out[34] = s.bgBrightnessHeadsUp + s.offsetHeadsUp;
                break;
            case VOLUME:
                out[34] = s.bgBrightnessVolume + s.offsetVolume;
                if (s.sceneAutoEnabled && isLightBackground) {
                    out[34] -= s.sceneAutoDarken;
                }
                break;
            case APP_VAULT:
                out[34] = s.bgBrightnessAppVault + (s.unifyEnabled ? s.offsetSidePanel : 0f);
                break;
            case SIDEBAR:
                out[34] = s.bgBrightnessSidebar + (s.unifyEnabled ? s.offsetSidePanel : 0f);
                break;
            case SIDEBAR_VIDEO:
                out[34] = s.bgBrightnessSidebarVideo + (s.unifyEnabled ? s.offsetSidePanel : 0f);
                break;
            case SIDEBAR_GAME:
                out[34] = s.bgBrightnessSidebarGame + (s.unifyEnabled ? s.offsetSidePanel : 0f);
                break;
        }
    }

    private static void applyTint(float[] out, Snapshot s, Tint tint) {
        TintSpec spec = resolveTint(s, tint);
        if (!spec.active) {
            return;
        }
        float r = ((spec.color >> 16) & 0xFF) / 255f;
        float g = ((spec.color >> 8) & 0xFF) / 255f;
        float b = (spec.color & 0xFF) / 255f;
        out[11] = mix(out[11], r, spec.strength);
        out[12] = mix(out[12], g, spec.strength);
        out[13] = mix(out[13], b, spec.strength);
        out[16] = mix(out[16], 1f, spec.strength);
        out[15] = mix(out[15], 0f, spec.strength);
    }

    private static TintSpec resolveTint(Snapshot s, Tint tint) {
        if (tint == Tint.NOTIFICATION) {
            return s.notificationTint;
        }
        if (tint == Tint.CONTROL_CENTER_OFF) {
            return s.controlCenterOffTint;
        }
        return new TintSpec(false, 0xFFFFFFFF, 0f);
    }

    private static float applyParam(float original, float slider) {
        return original == 0f ? slider : original * (1f + slider / 10f);
    }

    private static float mix(float from, float to, float amount) {
        return from + (to - from) * amount;
    }

    private static int scaleGlassRadius(int radius, int percent) {
        return percent == 0 ? 0 : Math.max(1, Math.round(radius * percent / 100f));
    }

    private static float[] defaultUnifiedBase() {
        return new float[]{
                0.67f, 0.16f, 0.09f, 0.0f, 0.24f, 1.4f, -0.02f, 0.30f, 0.6f, 1.0f,
                0.03f, 1.0f, 1.0f, 1.0f, 0.10f, 0.2f, 0.3f, 1.0f, 1.0f, 72.0f,
                3.8f, 80.0f, 800.0f, 1.2f, 1.0f, -0.4f, 0.6f, -0.8f, 1.4f, 0.7f,
                0.8f, 1.15f, 4.0f, 2.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f,
                0.0f, 0.0f
        };
    }

    private static void resolveMethods() {
        if (sSetMiGlass != null) {
            return;
        }
        try {
            sSetMiGlass = View.class.getMethod("setMiGlass", float[].class);
            sSetMiGlassBlurRadius = View.class.getMethod("setMiGlassBlurRadius", int.class, int.class);
            sSetMiViewMaterialType = View.class.getMethod("setMiViewMaterialType", int.class);
            sSetMiGlassSdfMaxSize = View.class.getMethod("setMiGlassSdfMaxSize", float.class, float.class);
            sSetMiBackgroundBlurRadius = View.class.getMethod("setMiBackgroundBlurRadius", int.class);
            sSetMiBackgroundBlurMode = View.class.getMethod("setMiBackgroundBlurMode", int.class);
            sSetMiViewBlurMode = View.class.getMethod("setMiViewBlurMode", int.class);
            sSetPassWindowBlurEnabled = View.class.getMethod("setPassWindowBlurEnabled", boolean.class);
        } catch (Throwable ignored) {
        }
    }

    private static void invoke(Method m, View view, Object... args) {
        if (m == null) {
            return;
        }
        try {
            m.invoke(view, args);
        } catch (Throwable ignored) {
        }
    }
}
