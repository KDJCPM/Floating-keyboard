package com.kdjcp.floatingkeyboard;

import android.content.Context;
import android.util.Log;

import com.kdjcp.floatingkeyboard.hid.HidKeyCodes;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Root input bridge.
 *
 * <p>Preferred mode executes {@code libfkinject.so} under the configured su
 * command. That helper opens {@code /dev/input/event0..event8} directly and
 * writes Linux {@code input_event} structures, avoiding one shell process per
 * key. If the helper cannot run, the bridge falls back to a one-shot su command
 * that uses Android's {@code sendevent} against the same nine event nodes.</p>
 */
public final class RootInput {
    private static final String TAG = "FloatingKeyboardRoot";
    private static final int MAX_EVENT_NODE = 8;
    private static volatile RootInput instance;

    private final Context appContext;
    private final ExecutorService queue = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "floating-keyboard-root");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicBoolean starting = new AtomicBoolean(false);
    private final Object processLock = new Object();

    private Process process;
    private BufferedWriter processInput;
    private volatile boolean ready;
    private volatile boolean nativeMode;
    private volatile boolean virtualMouseReady;
    private volatile boolean virtualKeyboardReady;
    private volatile int openedDevices;
    private volatile String statusText = "未连接";
    private volatile String activeSu = "su";
    private float mouseAccumX;
    private float mouseAccumY;

    private RootInput(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public static RootInput get(Context context) {
        if (instance == null) {
            synchronized (RootInput.class) {
                if (instance == null) {
                    instance = new RootInput(context);
                }
            }
        }
        return instance;
    }

    public boolean isReady() {
        return ready;
    }

    public String getStatusText() {
        return statusText;
    }

    public String getModeText() {
        if (!ready) {
            return "";
        }
        if (nativeMode) {
            return "虚拟 HID 键盘" + (virtualKeyboardReady ? "已就绪（含左右 Ctrl/Alt/Shift）" : "回退物理节点")
                    + " · 鼠标" + (virtualMouseReady ? "已就绪" : "回退物理节点");
        }
        return "sendevent Shell 模式";
    }

    public void ensureStarted() {
        String su = HudRepository.getSuCommand(appContext);
        if (ready && su.equals(activeSu)) {
            return;
        }
        start(su);
    }

    public void restart(String suCommand) {
        String su = suCommand == null || suCommand.trim().isEmpty()
                ? "su" : suCommand.trim();
        queue.execute(() -> startBlocking(su));
    }

    public void start(String suCommand) {
        String su = suCommand == null || suCommand.trim().isEmpty()
                ? "su" : suCommand.trim();
        if (ready && su.equals(activeSu) && process != null && process.isAlive()) {
            return;
        }
        if (!starting.compareAndSet(false, true)) {
            return;
        }
        queue.execute(() -> {
            try {
                startBlocking(su);
            } finally {
                starting.set(false);
            }
        });
    }

    private void startBlocking(String su) {
        closeProcess();
        ready = false;
        nativeMode = false;
        virtualMouseReady = false;
        virtualKeyboardReady = false;
        openedDevices = 0;
        activeSu = su;
        statusText = "正在请求 Root…";

        String helper = resolveHelperPath();
        if (helper != null) {
            if (startNativeHelper(su, helper)) {
                statusText = "Root 已连接 · " + openedDevices + " 个输入节点";
                return;
            }
        }

        Log.w(TAG, "Native helper unavailable, trying shell fallback");
        statusText = "正在检测 su Shell…";
        String result = runOneShotSync(su, "id", 6);
        if (result != null && result.contains("uid=0")) {
            nativeMode = false;
            ready = true;
            statusText = "Root 已连接 · sendevent 模式";
        } else {
            ready = false;
            nativeMode = false;
            statusText = "Root 不可用，请检查 su 授权";
        }
    }

    private String resolveHelperPath() {
        try {
            File helper = new File(appContext.getApplicationInfo().nativeLibraryDir,
                    "libfkinject.so");
            if (helper.isFile()) {
                return helper.getAbsolutePath();
            }
        } catch (Exception exception) {
            Log.w(TAG, "Cannot locate native helper", exception);
        }
        return null;
    }

    private boolean startNativeHelper(String su, String helper) {
        try {
            Process candidate = new ProcessBuilder("/system/bin/sh", "-c",
                    buildSuCommand(su, helper)).redirectErrorStream(true).start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    candidate.getInputStream(), StandardCharsets.UTF_8));
            CountDownLatch latch = new CountDownLatch(1);
            Thread outputThread = new Thread(() -> {
                try {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        Log.d(TAG, "helper: " + line);
                        if (line.startsWith("READY")) {
                            String[] parts = line.trim().split("\\s+");
                            openedDevices = parts.length > 1 ? parseSafe(parts[1]) : 0;
                            virtualMouseReady = parts.length > 2 && parseSafe(parts[2]) == 1;
                            virtualKeyboardReady = parts.length > 3 && parseSafe(parts[3]) == 1;
                            latch.countDown();
                        }
                    }
                } catch (IOException ignored) {
                    // Process exited.
                }
            }, "floating-keyboard-helper-output");
            outputThread.setDaemon(true);
            outputThread.start();

            boolean started = false;
            for (int i = 0; i < 100 && candidate.isAlive(); i++) {
                if (latch.await(100, TimeUnit.MILLISECONDS)) {
                    started = true;
                    break;
                }
            }
            if (!started || openedDevices <= 0 || !candidate.isAlive()) {
                candidate.destroyForcibly();
                return false;
            }

            synchronized (processLock) {
                process = candidate;
                processInput = new BufferedWriter(new OutputStreamWriter(
                        candidate.getOutputStream(), StandardCharsets.UTF_8));
            }
            nativeMode = true;
            ready = true;
            return true;
        } catch (Exception exception) {
            Log.w(TAG, "Native helper launch failed", exception);
            return false;
        }
    }

    private static int parseSafe(String value) {
        try {
            return Integer.parseInt(value);
        } catch (Exception ignored) {
            return 0;
        }
    }

    /**
     * Writes key down/up events. The native bridge writes to all nine event
     * nodes exactly as requested; unsupported key codes are ignored by the
     * kernel on devices without that capability.
     */
    /**
     * Presses / releases one key. HUD layouts store Android key codes (the
     * supplied app's HID key space), which are converted to the Linux evdev
     * code the virtual HID keyboard expects. Raw evdev codes (anything the HID
     * translation does not know) are passed through unchanged.
     */
    public void injectKey(int storedCode, boolean down) {
        if (storedCode < 0) {
            return;
        }
        int evdevCode = HidKeyCodes.toEvdev(storedCode);
        if (!ready) {
            ensureStarted();
        }
        if (nativeMode) {
            writeNative("K " + evdevCode + " " + (down ? 1 : 0));
        } else if (ready) {
            queue.execute(() -> runOneShotSilently(activeSu,
                    buildSendEventCommand(new int[]{evdevCode}, down)));
        }
    }

    public void injectCombo(List<Integer> codes, boolean down) {
        if (codes == null || codes.isEmpty()) {
            return;
        }
        int[] values = new int[codes.size()];
        for (int i = 0; i < codes.size(); i++) {
            values[i] = HidKeyCodes.toEvdev(codes.get(i));
        }
        if (!ready) {
            ensureStarted();
        }
        if (nativeMode) {
            if (down) {
                for (int code : values) {
                    writeNative("K " + code + " 1");
                }
            } else {
                for (int i = values.length - 1; i >= 0; i--) {
                    writeNative("K " + values[i] + " 0");
                }
            }
        } else if (ready) {
            queue.execute(() -> runOneShotSilently(activeSu,
                    buildSendEventCommand(values, down)));
        }
    }

    /** Mouse HID axis codes follow the Linux REL_* constants. */
    private static final int REL_HWHEEL = 6;
    private static final int REL_WHEEL = 8;

    public void injectRelative(int relCode, int value) {
        if (relCode < 0 || value == 0) {
            return;
        }
        if (!ready) {
            ensureStarted();
        }
        if (nativeMode) {
            if (relCode == REL_WHEEL) {
                writeNative("W " + value + " 0");
            } else if (relCode == REL_HWHEEL) {
                writeNative("W 0 " + value);
            } else {
                writeNative("R " + relCode + " " + value);
            }
        } else if (ready) {
            queue.execute(() -> runOneShotSilently(activeSu,
                    buildRelativeCommand(relCode, value)));
        }
    }

    public void injectMouseMotion(float dx, float dy) {
        int x;
        int y;
        synchronized (this) {
            mouseAccumX += dx;
            mouseAccumY += dy;
            x = (int) mouseAccumX;
            y = (int) mouseAccumY;
            if (x != 0) mouseAccumX -= x;
            if (y != 0) mouseAccumY -= y;
        }
        if (x == 0 && y == 0) {
            return;
        }
        if (!ready) {
            ensureStarted();
        }
        if (nativeMode) {
            writeNative("M " + x + " " + y);
        } else if (ready) {
            if (x != 0) injectRelative(0, x);
            if (y != 0) injectRelative(1, y);
        }
    }

    public void injectMouseButton(int button, boolean down) {
        if (!ready) {
            ensureStarted();
        }
        if (nativeMode) {
            writeNative("B " + button + " " + (down ? 1 : 0));
        } else if (ready) {
            injectKey(button, down);
        }
    }

    public boolean isVirtualMouseReady() {
        return virtualMouseReady;
    }

    public boolean isVirtualKeyboardReady() {
        return virtualKeyboardReady;
    }

    public void injectScroll(int axis, float amount) {
        int ticks = Math.round(amount);
        if (axis == 0) {
            if (ticks != 0) injectRelative(8, ticks); // REL_WHEEL
        } else {
            if (ticks != 0) injectRelative(6, ticks); // REL_HWHEEL
        }
    }

    /**
     * Types text as US keyboard HID keys. The supplied app's HID keyboard has no
     * IME or composition support, so characters are typed key by key (Shift is
     * added automatically for capitals and shifted symbols).
     */
    public void sendText(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        String flat = text.replace("\r", "\n").replace("\n", " ");
        if (!ready) {
            ensureStarted();
        }
        if (nativeMode) {
            writeNative("T " + flat);
        } else {
            runRootCommand("input text " + shellQuote(flat.replace(" ", "%s")));
        }
    }

    private static String buildRelativeCommand(int code, int value) {
        return "for i in 0 1 2 3 4 5 6 7 8; do d=/dev/input/event$i; "
                + "[ -e \"$d\" ] || continue; "
                + "/system/bin/sendevent \"$d\" 2 " + code + " " + value + "; "
                + "/system/bin/sendevent \"$d\" 0 0 0; done";
    }

    public void runRootCommand(String command) {
        if (command == null || command.trim().isEmpty()) {
            return;
        }
        String trimmed = command.trim();
        if (trimmed.indexOf('\n') >= 0 || trimmed.indexOf('\r') >= 0) {
            return;
        }
        if (!ready) {
            ensureStarted();
        }
        if (nativeMode) {
            writeNative("C " + trimmed);
        } else {
            queue.execute(() -> runOneShotSilently(activeSu, trimmed));
        }
    }

    private void writeNative(String line) {
        synchronized (processLock) {
            if (processInput == null || process == null || !process.isAlive()) {
                ready = false;
                statusText = "Root 进程已断开";
                return;
            }
            try {
                processInput.write(line);
                processInput.newLine();
                processInput.flush();
            } catch (IOException exception) {
                ready = false;
                statusText = "写入 Root 进程失败";
                Log.w(TAG, "Cannot write helper command", exception);
            }
        }
    }

    private static String buildSendEventCommand(int[] codes, boolean down) {
        StringBuilder command = new StringBuilder();
        command.append("for i in 0 1 2 3 4 5 6 7 8; do d=/dev/input/event$i; ")
                .append("[ -e \"$d\" ] || continue; ");
        if (down) {
            for (int code : codes) {
                command.append("/system/bin/sendevent \"$d\" 1 ").append(code).append(" 1; ");
                command.append("/system/bin/sendevent \"$d\" 0 0 0; ");
            }
        } else {
            for (int i = codes.length - 1; i >= 0; i--) {
                command.append("/system/bin/sendevent \"$d\" 1 ").append(codes[i]).append(" 0; ");
                command.append("/system/bin/sendevent \"$d\" 0 0 0; ");
            }
        }
        command.append("done");
        return command.toString();
    }

    private void runOneShotSilently(String su, String command) {
        runOneShotSync(su, command, 5);
    }

    private String runOneShotSync(String su, String command, int timeoutSeconds) {
        Process shell = null;
        final java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
        try {
            shell = new ProcessBuilder("/system/bin/sh", "-c", buildSuCommand(su, command))
                    .redirectErrorStream(true).start();
            final Process started = shell;
            Thread drain = new Thread(() -> {
                byte[] buffer = new byte[512];
                try (java.io.InputStream stream = started.getInputStream()) {
                    int read;
                    while ((read = stream.read(buffer)) >= 0) {
                        int remaining = 4096 - output.size();
                        if (remaining > 0) {
                            output.write(buffer, 0, Math.min(read, remaining));
                        }
                    }
                } catch (IOException ignored) {
                    // Process was killed or closed.
                }
            }, "floating-keyboard-su-output");
            drain.setDaemon(true);
            drain.start();

            boolean exited = shell.waitFor(Math.max(1, timeoutSeconds), TimeUnit.SECONDS);
            if (!exited) {
                shell.destroyForcibly();
            }
            drain.join(500);
            return output.toString(StandardCharsets.UTF_8.name());
        } catch (Exception exception) {
            Log.w(TAG, "su command failed", exception);
            return null;
        } finally {
            if (shell != null && shell.isAlive()) {
                shell.destroyForcibly();
            }
        }
    }

    private static String buildSuCommand(String su, String command) {
        String base = su == null ? "su" : su.trim();
        if (base.isEmpty()) {
            base = "su";
        }
        if (base.endsWith(" -c")) {
            base = base.substring(0, base.length() - 3).trim();
        }
        return base + " -c " + shellQuote(command);
    }

    private static String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private void closeProcess() {
        synchronized (processLock) {
            try {
                if (processInput != null) {
                    processInput.write("Q");
                    processInput.newLine();
                    processInput.flush();
                }
            } catch (IOException ignored) {
                // Process is already gone.
            }
            if (process != null) {
                process.destroy();
            }
            processInput = null;
            process = null;
        }
        ready = false;
    }

    public void shutdown() {
        ready = false;
        statusText = "未连接";
        queue.execute(this::closeProcess);
    }

    public static int maxEventNode() {
        return MAX_EVENT_NODE;
    }
}
