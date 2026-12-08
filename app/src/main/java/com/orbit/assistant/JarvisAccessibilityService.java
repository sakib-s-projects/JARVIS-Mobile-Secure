package com.orbit.assistant;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.KeyguardManager;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.DisplayMetrics;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * User-enabled local screen reader and action bridge.
 *
 * <p>Adapted in Java for JARVIS from the screen-observation and accessibility-action design in
 * judejulius/jarvis (MIT License; see third_party_licenses/JUDE_JULIUS_JARVIS_MIT.txt).
 *
 * <p>This service does not call an AI provider, upload screen content, capture screenshots, or
 * run actions on its own. It only exposes bounded screen observations and explicitly requested
 * actions to trusted in-app callers. Android requires the user to enable this service manually.
 */
public final class JarvisAccessibilityService extends AccessibilityService {
    public static final class ScreenSnapshot {
        public final String text;
        public final String foregroundPackage;
        public final int elementCount;

        ScreenSnapshot(String text, String foregroundPackage, int elementCount) {
            this.text = text == null ? "" : text;
            this.foregroundPackage = foregroundPackage == null ? "" : foregroundPackage;
            this.elementCount = elementCount;
        }
    }

    private static final int DEFAULT_MAX_ELEMENTS = 180;
    private static final int MAX_TEXT_CHARS = 100;
    private static final int MAX_TREE_DEPTH = 40;
    private static final int MAX_SENSITIVE_SCAN_NODES = 3000;
    private static final Pattern SENSITIVE_ACTION = Pattern.compile(
            "(?i)\\b(send|submit|delete|remove|pay|purchase|transfer|call|order|confirm)\\b");
    private static final Pattern PRIVATE_FIELD_HINT = Pattern.compile(
            "(?i)\\b(password|passcode|otp|one[- ]time(?: password| code)?|verification code|security code|pin)\\b");

    private static volatile JarvisAccessibilityService instance;
    private final Map<Integer, AccessibilityNodeInfo> nodes = new LinkedHashMap<>();
    private volatile String lastForegroundPackage = "";

    public static JarvisAccessibilityService getInstance() {
        return instance;
    }

    public static boolean isConnected() {
        return instance != null;
    }

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        int type = event.getEventType();
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || type == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            clearSnapshot();
        }
    }

    @Override public void onInterrupt() {
        clearSnapshot();
    }

    @Override public void onDestroy() {
        clearSnapshot();
        if (instance == this) instance = null;
        super.onDestroy();
    }

    /** Reads at most maxElements visible, non-sensitive UI elements from the current windows. */
    public synchronized ScreenSnapshot readScreen(int maxElements) {
        requireUnlocked();
        clearSnapshot();
        int limit = Math.max(1, Math.min(maxElements, DEFAULT_MAX_ELEMENTS));
        StringBuilder out = new StringBuilder();
        List<AccessibilityWindowInfo> windows;
        try {
            windows = new ArrayList<>(getWindows());
        } catch (Exception e) {
            return new ScreenSnapshot("Screen windows are unavailable. Open the target app and try again.", "", 0);
        }
        Collections.sort(windows, (a, b) -> Integer.compare(b.getLayer(), a.getLayer()));

        DisplayMetrics metrics = getResources().getDisplayMetrics();
        Rect screen = new Rect(0, 0, metrics.widthPixels, metrics.heightPixels);
        String foreground = "";
        for (AccessibilityWindowInfo window : windows) {
            if (window == null || window.getType() == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) continue;
            AccessibilityNodeInfo root = null;
            try {
                root = window.getRoot();
                if (root == null) continue;
                String packageName = root.getPackageName() == null ? "" : root.getPackageName().toString();
                if (getPackageName().equals(packageName)) continue;
                if (window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION
                        && window.isActive() && foreground.isEmpty()) foreground = packageName;
                out.append("-- ").append(windowType(window.getType())).append(" window: ")
                        .append(packageName.isEmpty() ? "unknown" : packageName).append(" --\n");
                if (containsSensitiveNode(root)) {
                    out.append("(private window omitted because it contains a password or sensitive field)\n");
                    continue;
                }
                walk(root, 0, out, screen, limit);
                if (nodes.size() >= limit) break;
            } catch (Exception ignored) {
                // One inaccessible window must not prevent reading other visible windows.
            } finally {
                if (root != null) root.recycle();
            }
        }
        lastForegroundPackage = foreground;
        if (nodes.isEmpty() && out.length() == 0) out.append("No supported app window is available.");
        if (nodes.size() >= limit) out.append("(element limit reached; read the screen again after scrolling)\n");
        return new ScreenSnapshot(out.toString().trim(), foreground, nodes.size());
    }

    public ScreenSnapshot readScreen() {
        return readScreen(DEFAULT_MAX_ELEMENTS);
    }

    /** Performs one bounded action against an element from the latest screen snapshot. */
    public synchronized String performNodeAction(int id, String action, String value,
                                                  boolean userConfirmed) {
        requireUnlocked();
        AccessibilityNodeInfo node = nodes.get(id);
        if (node == null || !node.refresh() || !node.isVisibleToUser()) {
            return "The screen changed. Read the screen again before acting.";
        }
        String verb = action == null ? "" : action.trim().toLowerCase(Locale.ROOT);
        String label = nodeLabel(node);
        switch (verb) {
            case "tap": {
                AccessibilityNodeInfo target = clickableAncestor(node);
                String targetLabel = target == null ? label : nodeLabel(target);
                if (isSensitiveAction(targetLabel) && !userConfirmed) {
                    return "This control may send, submit, delete, purchase, call or confirm something. Explicit user approval is required.";
                }
                if (target != null) {
                    try {
                        if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return "Tap action sent.";
                    } finally {
                        target.recycle();
                    }
                }
                return "This element could not be tapped through Accessibility.";
            }
            case "long_click": {
                AccessibilityNodeInfo target = longClickableAncestor(node);
                if (target == null) return "This element does not support a long press.";
                try {
                    return target.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
                            ? "Long press action sent." : "This element does not support a long press.";
                } finally {
                    target.recycle();
                }
            }
            case "scroll_forward":
                return node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                        ? "Scrolled forward." : "This element could not scroll forward.";
            case "scroll_backward":
                return node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
                        ? "Scrolled backward." : "This element could not scroll backward.";
            case "focus":
                return node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                        ? "Element focused." : "Could not focus this element.";
            case "type": {
                if (!userConfirmed) return "Typing requires explicit approval of the exact text.";
                if (!node.isEditable() || isSensitiveField(node)) {
                    return "Typing is blocked for this element. It may be protected or not editable.";
                }
                if (value == null || value.length() > 2000) return "Text is missing or exceeds the 2,000 character limit.";
                Bundle args = new Bundle();
                args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value);
                return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                        ? "Text entered." : "The app did not accept the text.";
            }
            default:
                return "Unsupported Accessibility action.";
        }
    }

    /** Performs a user-approved swipe gesture in screen coordinates. */
    public synchronized boolean swipe(float startX, float startY, float endX, float endY,
                                       long durationMs, boolean userConfirmed) {
        requireUnlocked();
        if (!userConfirmed) return false;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false;
        DisplayMetrics m = getResources().getDisplayMetrics();
        if (!inside(startX, startY, m) || !inside(endX, endY, m)) return false;
        long duration = Math.max(80L, Math.min(durationMs, 1200L));
        Path path = new Path();
        path.moveTo(startX, startY);
        path.lineTo(endX, endY);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, duration))
                .build();
        return dispatchGesture(gesture, null, null);
    }

    /** Global navigation actions are deliberately separate from app-specific element actions. */
    public synchronized String performGlobalAction(String action, boolean userConfirmed) {
        requireUnlocked();
        String verb = action == null ? "" : action.trim().toLowerCase(Locale.ROOT);
        switch (verb) {
            case "back": return performGlobalAction(GLOBAL_ACTION_BACK) ? "Back action sent." : "Back action failed.";
            case "home": return performGlobalAction(GLOBAL_ACTION_HOME) ? "Home action sent." : "Home action failed.";
            case "recents": return performGlobalAction(GLOBAL_ACTION_RECENTS) ? "Recents action sent." : "Recents action failed.";
            default: return "Unsupported global action.";
        }
    }

    /** Returns only the label of a visible element from the latest screen snapshot. */
    public synchronized String labelOf(int id) {
        AccessibilityNodeInfo node = nodes.get(id);
        if (node == null || !node.refresh() || !node.isVisibleToUser()) return "";
        return nodeLabel(node);
    }

    public String getLastForegroundPackage() {
        return lastForegroundPackage;
    }

    private void walk(AccessibilityNodeInfo node, int depth, StringBuilder out,
                      Rect screen, int maxElements) {
        if (node == null || depth > MAX_TREE_DEPTH || nodes.size() >= maxElements
                || !node.isVisibleToUser() || isSensitiveField(node)) return;
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        if (!Rect.intersects(bounds, screen)) return;

        CharSequence rawText = node.getText();
        CharSequence rawDesc = node.getContentDescription();
        String text = clean(rawText == null ? "" : rawText.toString());
        String desc = clean(rawDesc == null ? "" : rawDesc.toString());
        boolean interesting = node.isClickable() || node.isLongClickable() || node.isEditable()
                || node.isScrollable() || node.isCheckable() || !text.isEmpty() || !desc.isEmpty();
        int childDepth = depth;
        if (interesting) {
            int id = nodes.size() + 1;
            nodes.put(id, AccessibilityNodeInfo.obtain(node));
            out.append("  ").append(depth).append(" [").append(id).append("] ")
                    .append(shortClass(node.getClassName()));
            if (!text.isEmpty()) out.append(" \"").append(text).append("\"");
            if (!desc.isEmpty() && !desc.equals(text)) out.append(" desc=\"").append(desc).append("\"");
            if (node.isClickable()) out.append(" {click}");
            if (node.isLongClickable()) out.append(" {longclick}");
            if (node.isEditable()) out.append(" {editable}");
            if (node.isScrollable()) out.append(" {scrollable}");
            if (node.isCheckable()) out.append(node.isChecked() ? " {checked}" : " {unchecked}");
            if (!node.isEnabled()) out.append(" {disabled}");
            out.append(" @(").append(bounds.centerX()).append(',').append(bounds.centerY()).append(")\n");
            childDepth++;
        }
        for (int i = 0; i < node.getChildCount() && nodes.size() < maxElements; i++) {
            AccessibilityNodeInfo child = null;
            try {
                child = node.getChild(i);
                if (child != null) walk(child, childDepth, out, screen, maxElements);
            } catch (Exception ignored) {
            } finally {
                if (child != null) child.recycle();
            }
        }
    }

    private boolean containsSensitiveNode(AccessibilityNodeInfo root) {
        ArrayDeque<AccessibilityNodeInfo> pending = new ArrayDeque<>();
        pending.add(AccessibilityNodeInfo.obtain(root));
        int inspected = 0;
        while (!pending.isEmpty() && inspected++ < MAX_SENSITIVE_SCAN_NODES) {
            AccessibilityNodeInfo node = pending.removeLast();
            boolean sensitive = isSensitiveField(node);
            if (!sensitive) {
                for (int i = 0; i < node.getChildCount(); i++) {
                    AccessibilityNodeInfo child = node.getChild(i);
                    if (child != null) pending.add(child);
                }
            }
            node.recycle();
            if (sensitive) {
                while (!pending.isEmpty()) pending.removeLast().recycle();
                return true;
            }
        }
        while (!pending.isEmpty()) pending.removeLast().recycle();
        return false;
    }

    private static boolean isSensitiveField(AccessibilityNodeInfo node) {
        if (node == null) return true;
        if (node.isPassword()) return true;
        String hint = node.getText() == null ? "" : node.getText().toString();
        CharSequence description = node.getContentDescription();
        if (description != null) hint += " " + description;
        if (Build.VERSION.SDK_INT >= 26 && node.getHintText() != null) hint += " " + node.getHintText();
        if (node.getViewIdResourceName() != null) hint += " " + node.getViewIdResourceName();
        if (PRIVATE_FIELD_HINT.matcher(hint).find()) return true;
        int inputType = node.getInputType();
        int cls = inputType & InputType.TYPE_MASK_CLASS;
        int variation = inputType & InputType.TYPE_MASK_VARIATION;
        if (cls == InputType.TYPE_CLASS_TEXT
                && (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) return true;
        if (cls == InputType.TYPE_CLASS_NUMBER
                && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD) return true;
        return Build.VERSION.SDK_INT >= 34 && node.isAccessibilityDataSensitive();
    }

    private static AccessibilityNodeInfo clickableAncestor(AccessibilityNodeInfo node) {
        AccessibilityNodeInfo current = AccessibilityNodeInfo.obtain(node);
        for (int depth = 0; current != null && depth < 12; depth++) {
            if (current.isClickable()) return current;
            AccessibilityNodeInfo parent = current.getParent();
            current.recycle();
            current = parent;
        }
        if (current != null) current.recycle();
        return null;
    }

    private static AccessibilityNodeInfo longClickableAncestor(AccessibilityNodeInfo node) {
        AccessibilityNodeInfo current = AccessibilityNodeInfo.obtain(node);
        for (int depth = 0; current != null && depth < 12; depth++) {
            if (current.isLongClickable()) return current;
            AccessibilityNodeInfo parent = current.getParent();
            current.recycle();
            current = parent;
        }
        if (current != null) current.recycle();
        return null;
    }

    private static String nodeLabel(AccessibilityNodeInfo node) {
        CharSequence text = node.getText();
        if (text == null || text.length() == 0) text = node.getContentDescription();
        return text == null ? "" : clean(text.toString());
    }

    private static boolean isSensitiveAction(String label) {
        return label != null && SENSITIVE_ACTION.matcher(label).find();
    }

    private static String clean(String value) {
        String result = value == null ? "" : value.replace('\n', ' ').replace('\r', ' ').trim();
        return result.length() > MAX_TEXT_CHARS ? result.substring(0, MAX_TEXT_CHARS) + "…" : result;
    }

    private static String shortClass(CharSequence value) {
        if (value == null) return "View";
        String s = value.toString();
        int dot = s.lastIndexOf('.');
        return dot >= 0 ? s.substring(dot + 1) : s;
    }

    private static String windowType(int type) {
        if (type == AccessibilityWindowInfo.TYPE_APPLICATION) return "App";
        if (type == AccessibilityWindowInfo.TYPE_INPUT_METHOD) return "Keyboard";
        if (type == AccessibilityWindowInfo.TYPE_SYSTEM) return "System";
        return "Other";
    }

    private static boolean inside(float x, float y, DisplayMetrics m) {
        return x >= 0 && y >= 0 && x < m.widthPixels && y < m.heightPixels;
    }

    private void requireUnlocked() {
        KeyguardManager manager = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        if (manager != null && manager.isKeyguardLocked()) {
            throw new IllegalStateException("Unlock the device before using JARVIS Screen Control.");
        }
    }

    private synchronized void clearSnapshot() {
        for (AccessibilityNodeInfo node : nodes.values()) {
            try { node.recycle(); } catch (Exception ignored) {}
        }
        nodes.clear();
    }
}
