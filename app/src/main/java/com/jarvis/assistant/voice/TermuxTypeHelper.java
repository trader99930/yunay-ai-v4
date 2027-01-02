package com.jarvis.assistant.voice;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class TermuxTypeHelper {
    private static final String TAG = "TermuxTypeHelper";

    private TermuxTypeHelper() {
    }

    public static boolean tryFallbackType(AccessibilityService accessibilityService, String str) {
        return tryFallbackType(accessibilityService, str, null, false);
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r0v0 */
    /* JADX WARN: Type inference failed for: r0v10 */
    /* JADX WARN: Type inference failed for: r0v6, types: [int] */
    public static boolean tryFallbackType(AccessibilityService accessibilityService, String str, Rect rect, boolean z) {
        boolean z2 = 0;
        z2 = 0;
        if (accessibilityService == null || str == null || str.isEmpty()) {
            return false;
        }
        try {
            AccessibilityNodeInfo rootInActiveWindow = accessibilityService.getRootInActiveWindow();
            boolean zIsTermuxWindow = isTermuxWindow(rootInActiveWindow);
            if (zIsTermuxWindow && z && !str.endsWith("\n")) {
                str = str + "\n";
            }
            if (!setClipboardText(accessibilityService, str)) {
                Log.w(TAG, "Failed to set clipboard text");
                return false;
            }
            AccessibilityNodeInfo accessibilityNodeInfoFindFocus = null;
            if (rootInActiveWindow != null) {
                accessibilityNodeInfoFindFocus = rootInActiveWindow.findFocus(1);
                if (accessibilityNodeInfoFindFocus == null) {
                    accessibilityNodeInfoFindFocus = findTerminalNode(rootInActiveWindow);
                }
                if (accessibilityNodeInfoFindFocus == null) {
                    accessibilityNodeInfoFindFocus = rootInActiveWindow;
                }
            }
            if (accessibilityNodeInfoFindFocus != null) {
                try {
                    if (accessibilityNodeInfoFindFocus.performAction(32768)) {
                        Log.i(TAG, "ACTION_PASTE succeeded (termux=" + zIsTermuxWindow + ")");
                        if (z && !zIsTermuxWindow) {
                            z2 = Build.VERSION.SDK_INT;
                            if (z2 >= 30) {
                                try {
                                    accessibilityNodeInfoFindFocus.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
                                } catch (Throwable th) {
                                }
                            }
                        }
                        return true;
                    }
                } catch (Throwable th2) {
                    Log.d(TAG, "ACTION_PASTE error: " + th2.getMessage());
                }
            }
            if (!zIsTermuxWindow) {
                return false;
            }
            float[] fArrResolveTapPoint = resolveTapPoint(accessibilityService, rootInActiveWindow, rect);
            if (!performPressGesture(accessibilityService, fArrResolveTapPoint[0], fArrResolveTapPoint[1], 680L)) {
                Log.w(TAG, "Long-press gesture failed on Termux");
                return false;
            }
            try {
                Thread.sleep(240L);
            } catch (InterruptedException e) {
            }
            for (int i = 0; i < 6; i++) {
                AccessibilityNodeInfo accessibilityNodeInfoFindPasteNode = findPasteNode(accessibilityService.getRootInActiveWindow());
                if (accessibilityNodeInfoFindPasteNode != null && clickNodeOrBounds(accessibilityService, accessibilityNodeInfoFindPasteNode)) {
                    Log.i(TAG, "Clicked Termux Paste menu item on attempt " + i);
                    return true;
                }
                try {
                    Thread.sleep(180L);
                } catch (InterruptedException e2) {
                }
            }
            Log.w(TAG, "Termux Paste menu item not found after long press");
            return false;
        } catch (Throwable th3) {
            Log.e(TAG, "tryFallbackType failed", th3);
            return z2;
        }
    }

    private static boolean isTermuxWindow(AccessibilityNodeInfo accessibilityNodeInfo) {
        if (accessibilityNodeInfo == null) {
            return false;
        }
        CharSequence packageName = accessibilityNodeInfo.getPackageName();
        return (packageName != null && packageName.toString().toLowerCase(Locale.US).contains("termux")) || findTerminalNode(accessibilityNodeInfo) != null;
    }

    private static AccessibilityNodeInfo findTerminalNode(AccessibilityNodeInfo accessibilityNodeInfo) {
        if (accessibilityNodeInfo == null) {
            return null;
        }
        CharSequence className = accessibilityNodeInfo.getClassName();
        if (className != null) {
            String string = className.toString();
            if (string.contains("TerminalView") || string.contains("com.termux")) {
                return accessibilityNodeInfo;
            }
        }
        int childCount = accessibilityNodeInfo.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo accessibilityNodeInfoFindTerminalNode = findTerminalNode(accessibilityNodeInfo.getChild(i));
            if (accessibilityNodeInfoFindTerminalNode != null) {
                return accessibilityNodeInfoFindTerminalNode;
            }
        }
        return null;
    }

    private static AccessibilityNodeInfo findPasteNode(AccessibilityNodeInfo accessibilityNodeInfo) {
        if (accessibilityNodeInfo == null) {
            return null;
        }
        if (!matchesPasteText(accessibilityNodeInfo.getText()) && !matchesPasteText(accessibilityNodeInfo.getContentDescription())) {
            int childCount = accessibilityNodeInfo.getChildCount();
            for (int i = 0; i < childCount; i++) {
                AccessibilityNodeInfo accessibilityNodeInfoFindPasteNode = findPasteNode(accessibilityNodeInfo.getChild(i));
                if (accessibilityNodeInfoFindPasteNode != null) {
                    return accessibilityNodeInfoFindPasteNode;
                }
            }
            return null;
        }
        return accessibilityNodeInfo;
    }

    private static boolean matchesPasteText(CharSequence charSequence) {
        if (charSequence == null) {
            return false;
        }
        return "paste".equals(charSequence.toString().trim().toLowerCase(Locale.US));
    }

    private static boolean clickNodeOrBounds(AccessibilityService accessibilityService, AccessibilityNodeInfo accessibilityNodeInfo) {
        for (AccessibilityNodeInfo parent = accessibilityNodeInfo; parent != null; parent = parent.getParent()) {
            if (parent.isClickable() && parent.performAction(16)) {
                return true;
            }
        }
        Rect rect = new Rect();
        accessibilityNodeInfo.getBoundsInScreen(rect);
        if (rect.width() > 0 && rect.height() > 0) {
            return performPressGesture(accessibilityService, rect.centerX(), rect.centerY(), 60L);
        }
        return false;
    }

    private static float[] resolveTapPoint(AccessibilityService accessibilityService, AccessibilityNodeInfo accessibilityNodeInfo, Rect rect) {
        if (rect != null && rect.width() > 0 && rect.height() > 0) {
            return new float[]{rect.centerX(), rect.centerY()};
        }
        AccessibilityNodeInfo accessibilityNodeInfoFindTerminalNode = findTerminalNode(accessibilityNodeInfo);
        if (accessibilityNodeInfoFindTerminalNode != null) {
            Rect rect2 = new Rect();
            accessibilityNodeInfoFindTerminalNode.getBoundsInScreen(rect2);
            if (rect2.width() > 0 && rect2.height() > 0) {
                return new float[]{rect2.centerX(), Math.max(80.0f, rect2.height() * 0.3f) + rect2.top};
            }
        }
        DisplayMetrics displayMetrics = accessibilityService.getResources().getDisplayMetrics();
        return new float[]{displayMetrics.widthPixels * 0.5f, displayMetrics.heightPixels * 0.3f};
    }

    private static boolean setClipboardText(final Context context, final String str) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return doSetClipboard(context, str);
        }
        final boolean[] zArr = {false};
        final CountDownLatch countDownLatch = new CountDownLatch(1);
        new Handler(Looper.getMainLooper()).post(new Runnable() { // from class: com.jarvis.assistant.voice.TermuxTypeHelper.1
            @Override // java.lang.Runnable
            public void run() {
                try {
                    zArr[0] = TermuxTypeHelper.doSetClipboard(context, str);
                } finally {
                    countDownLatch.countDown();
                }
            }
        });
        try {
            countDownLatch.await(1500L, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
        }
        return zArr[0];
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean doSetClipboard(Context context, String str) {
        try {
            ClipboardManager clipboardManager = (ClipboardManager) context.getSystemService("clipboard");
            if (clipboardManager == null) {
                return false;
            }
            clipboardManager.setPrimaryClip(ClipData.newPlainText("yunay_cmd", str));
            return true;
        } catch (Throwable th) {
            Log.e(TAG, "doSetClipboard failed", th);
            return false;
        }
    }

    private static boolean performPressGesture(AccessibilityService accessibilityService, float f, float f2, long j) {
        if (Build.VERSION.SDK_INT < 24) {
            return false;
        }
        Path path = new Path();
        path.moveTo(f, f2);
        GestureDescription.Builder builder = new GestureDescription.Builder();
        builder.addStroke(new GestureDescription.StrokeDescription(path, 0L, j));
        final boolean[] zArr = {false};
        final CountDownLatch countDownLatch = new CountDownLatch(1);
        if (!accessibilityService.dispatchGesture(builder.build(), new AccessibilityService.GestureResultCallback() { // from class: com.jarvis.assistant.voice.TermuxTypeHelper.2
            @Override // android.accessibilityservice.AccessibilityService.GestureResultCallback
            public void onCompleted(GestureDescription gestureDescription) {
                zArr[0] = true;
                countDownLatch.countDown();
            }

            @Override // android.accessibilityservice.AccessibilityService.GestureResultCallback
            public void onCancelled(GestureDescription gestureDescription) {
                countDownLatch.countDown();
            }
        }, new Handler(Looper.getMainLooper()))) {
            return false;
        }
        try {
            countDownLatch.await(1200 + j, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
        }
        return zArr[0];
    }
}
