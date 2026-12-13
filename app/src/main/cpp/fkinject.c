/*
 * fkinject - root HID injector for Floating-keyboard.
 *
 * Mirrors the HID service of the "蓝牙键盘和鼠标" app: a keyboard HID interface
 * using the boot-protocol report (modifiers, reserved, 6 key slots) and a mouse
 * HID interface (5 buttons, 8-bit relative X/Y, wheel, pan). Linux exposes both
 * through evdev, so fkinject creates one virtual keyboard and one virtual mouse
 * with /dev/uinput and writes the same report fields those devices carry.
 *
 * stdin commands (one per line):
 *   K <evdev-code> <1|0>   key down/up, followed by SYN_REPORT
 *   M <dx> <dy>            relative mouse move
 *   B <button> <1|0>       BTN_LEFT / BTN_RIGHT / BTN_MIDDLE ...
 *   W <wheel> <pan>        vertical / horizontal scroll ticks
 *   T <text>               type UTF-8 text as US keyboard HID keys
 *   C <shell-command>      run a root shell command
 *   Q                      quit
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
#define _GNU_SOURCE
#include <errno.h>
#include <fcntl.h>
#include <linux/input.h>
#include <linux/uinput.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <signal.h>
#include <sys/time.h>
#include <unistd.h>

#define DEVICE_COUNT 9
#define LINE_MAX_BYTES 8192

static int fds[DEVICE_COUNT];
static int fd_count = 0;
static int keyboard_fd = -1;
static int mouse_fd = -1;

/* US keyboard: ASCII (unshifted key) -> USB HID usage. */
static const int8_t ascii_usage[128] = {
        ['a'] = 0x04, ['b'] = 0x05, ['c'] = 0x06, ['d'] = 0x07, ['e'] = 0x08,
        ['f'] = 0x09, ['g'] = 0x0A, ['h'] = 0x0B, ['i'] = 0x0C, ['j'] = 0x0D,
        ['k'] = 0x0E, ['l'] = 0x0F, ['m'] = 0x10, ['n'] = 0x11, ['o'] = 0x12,
        ['p'] = 0x13, ['q'] = 0x14, ['r'] = 0x15, ['s'] = 0x16, ['t'] = 0x17,
        ['u'] = 0x18, ['v'] = 0x19, ['w'] = 0x1A, ['x'] = 0x1B, ['y'] = 0x1C,
        ['z'] = 0x1D, ['1'] = 0x1E, ['2'] = 0x1F, ['3'] = 0x20, ['4'] = 0x21,
        ['5'] = 0x22, ['6'] = 0x23, ['7'] = 0x24, ['8'] = 0x25, ['9'] = 0x26,
        ['0'] = 0x27, ['\n'] = 0x28, ['\t'] = 0x2B, [' '] = 0x2C, ['-'] = 0x2D,
        ['='] = 0x2E, ['['] = 0x2F, [']'] = 0x30, ['\\'] = 0x31, [';'] = 0x33,
        ['\''] = 0x34, ['`'] = 0x35, [','] = 0x36, ['.'] = 0x37, ['/'] = 0x38,
};
static const char* ascii_shifted = "!@#$%^&*()_+{}|:\"<>?~";

static void write_event(int type, int code, int value) {
    struct input_event ev;
    memset(&ev, 0, sizeof(ev));
    gettimeofday(&ev.time, NULL);
    ev.type = (unsigned short) type;
    ev.code = (unsigned short) code;
    ev.value = value;
    for (int i = 0; i < fd_count; ++i) {
        ssize_t ignored = write(fds[i], &ev, sizeof(ev));
        (void) ignored;
    }
}

static void sync_event(void) {
    write_event(EV_SYN, SYN_REPORT, 0);
}

static int open_uinput(void) {
    int fd = open("/dev/uinput", O_WRONLY | O_NONBLOCK | O_CLOEXEC);
    if (fd < 0) {
        int ignored = system("modprobe uinput >/dev/null 2>&1");
        (void) ignored;
        usleep(150000);
        fd = open("/dev/uinput", O_WRONLY | O_NONBLOCK | O_CLOEXEC);
    }
    return fd;
}

static int emit_uinput(int fd, int type, int code, int value) {
    struct input_event ev;
    memset(&ev, 0, sizeof(ev));
    gettimeofday(&ev.time, NULL);
    ev.type = (unsigned short) type;
    ev.code = (unsigned short) code;
    ev.value = value;
    return write(fd, &ev, sizeof(ev)) == (ssize_t) sizeof(ev) ? 0 : -1;
}

static int create_keyboard(void) {
    int fd = open_uinput();
    if (fd < 0) return -1;
    ioctl(fd, UI_SET_EVBIT, EV_KEY);
    ioctl(fd, UI_SET_EVBIT, EV_MSC);
    ioctl(fd, UI_SET_MSCBIT, MSC_SCAN);
    for (int code = KEY_ESC; code <= KEY_MAX; ++code) {
        ioctl(fd, UI_SET_KEYBIT, code);
    }
    struct uinput_user_dev setup;
    memset(&setup, 0, sizeof(setup));
    snprintf(setup.name, UINPUT_MAX_NAME_SIZE, "Floating Keyboard HID Keyboard");
    setup.id.bustype = BUS_USB;
    setup.id.vendor = 0x1209;
    setup.id.product = 0x0002;
    setup.id.version = 0x0111;
    if (write(fd, &setup, sizeof(setup)) != (ssize_t) sizeof(setup)) {
        close(fd);
        return -1;
    }
    if (ioctl(fd, UI_DEV_CREATE) < 0) {
        close(fd);
        return -1;
    }
    usleep(100000);
    return fd;
}

static int create_mouse(void) {
    int fd = open_uinput();
    if (fd < 0) return -1;
    ioctl(fd, UI_SET_EVBIT, EV_KEY);
    for (int code = BTN_LEFT; code <= BTN_TASK; ++code) {
        ioctl(fd, UI_SET_KEYBIT, code);
    }
    ioctl(fd, UI_SET_EVBIT, EV_REL);
    ioctl(fd, UI_SET_RELBIT, REL_X);
    ioctl(fd, UI_SET_RELBIT, REL_Y);
    ioctl(fd, UI_SET_RELBIT, REL_WHEEL);
    ioctl(fd, UI_SET_RELBIT, REL_HWHEEL);
    struct uinput_user_dev setup;
    memset(&setup, 0, sizeof(setup));
    snprintf(setup.name, UINPUT_MAX_NAME_SIZE, "Floating Keyboard HID Mouse");
    setup.id.bustype = BUS_USB;
    setup.id.vendor = 0x1209;
    setup.id.product = 0x0001;
    setup.id.version = 0x0111;
    if (write(fd, &setup, sizeof(setup)) != (ssize_t) sizeof(setup)) {
        close(fd);
        return -1;
    }
    if (ioctl(fd, UI_DEV_CREATE) < 0) {
        close(fd);
        return -1;
    }
    usleep(100000);
    return fd;
}

static void open_devices(void) {
    char path[64];
    for (int i = 0; i < DEVICE_COUNT; ++i) {
        snprintf(path, sizeof(path), "/dev/input/event%d", i);
        int fd = open(path, O_WRONLY | O_CLOEXEC);
        if (fd >= 0) {
            fds[fd_count++] = fd;
        }
    }
}

static void press_key(int code, int value) {
    if (keyboard_fd >= 0) {
        emit_uinput(keyboard_fd, EV_KEY, code, value ? 1 : 0);
        emit_uinput(keyboard_fd, EV_SYN, SYN_REPORT, 0);
    } else {
        write_event(EV_KEY, code, value ? 1 : 0);
        sync_event();
    }
}

static void move_mouse(int dx, int dy) {
    if (dx == 0 && dy == 0) return;
    if (mouse_fd >= 0) {
        if (dx != 0) emit_uinput(mouse_fd, EV_REL, REL_X, dx);
        if (dy != 0) emit_uinput(mouse_fd, EV_REL, REL_Y, dy);
        emit_uinput(mouse_fd, EV_SYN, SYN_REPORT, 0);
    } else {
        if (dx != 0) write_event(EV_REL, REL_X, dx);
        if (dy != 0) write_event(EV_REL, REL_Y, dy);
        sync_event();
    }
}

static void mouse_button(int button, int value) {
    if (button < BTN_LEFT || button > BTN_TASK) return;
    if (mouse_fd >= 0) {
        emit_uinput(mouse_fd, EV_KEY, button, value ? 1 : 0);
        emit_uinput(mouse_fd, EV_SYN, SYN_REPORT, 0);
    } else {
        write_event(EV_KEY, button, value ? 1 : 0);
        sync_event();
    }
}

static void mouse_scroll(int wheel, int pan) {
    if (wheel == 0 && pan == 0) return;
    if (mouse_fd >= 0) {
        if (wheel) emit_uinput(mouse_fd, EV_REL, REL_WHEEL, wheel);
        if (pan) emit_uinput(mouse_fd, EV_REL, REL_HWHEEL, pan);
        emit_uinput(mouse_fd, EV_SYN, SYN_REPORT, 0);
    } else {
        if (wheel) write_event(EV_REL, REL_WHEEL, wheel);
        if (pan) write_event(EV_REL, REL_HWHEEL, pan);
        sync_event();
    }
}

/* Base US keys of the shifted symbols, in the same order as ascii_shifted. */
static const char* ascii_shifted_base = "1234567890-=[]\\;',./`";

static int usage_for_ascii(int c, int* shift) {
    *shift = 0;
    if (c >= 'a' && c <= 'z') return ascii_usage[c];
    if (c >= 'A' && c <= 'Z') { *shift = 1; return ascii_usage[c - 'A' + 'a']; }
    if (c < 128 && ascii_usage[c]) return ascii_usage[c];
    if (c >= 32 && c < 127) {
        const char* hit = strchr(ascii_shifted, c);
        if (hit) {
            int idx = (int) (hit - ascii_shifted);
            *shift = 1;
            return ascii_usage[(unsigned char) ascii_shifted_base[idx]];
        }
    }
    return 0;
}

/* Type ASCII text with SHIFT as needed, matching a US keyboard. */
static void type_text(const char* text) {
    for (const unsigned char* p = (const unsigned char*) text; *p; ++p) {
        int shift = 0;
        int usage = usage_for_ascii(*p, &shift);
        if (!usage) continue;
        if (shift) press_key(KEY_LEFTSHIFT, 1);
        press_key(usage, 1);
        press_key(usage, 0);
        if (shift) press_key(KEY_LEFTSHIFT, 0);
    }
}

int main(void) {
    signal(SIGPIPE, SIG_IGN);
    setvbuf(stdout, NULL, _IOLBF, 0);

    open_devices();
    keyboard_fd = create_keyboard();
    mouse_fd = create_mouse();
    printf("READY %d %d %d\n", fd_count, mouse_fd >= 0 ? 1 : 0, keyboard_fd >= 0 ? 1 : 0);

    char line[LINE_MAX_BYTES];
    while (fgets(line, sizeof(line), stdin) != NULL) {
        size_t len = strlen(line);
        while (len > 0 && (line[len - 1] == '\n' || line[len - 1] == '\r')) line[--len] = '\0';
        if (len == 0) continue;
        switch (line[0]) {
            case 'K': {
                int code = 0;
                int value = 0;
                if (sscanf(line + 1, "%d %d", &code, &value) == 2 && code > 0 && code <= KEY_MAX)
                    press_key(code, value);
                break;
            }
            case 'M': {
                int dx = 0;
                int dy = 0;
                if (sscanf(line + 1, "%d %d", &dx, &dy) == 2) move_mouse(dx, dy);
                break;
            }
            case 'B': {
                int button = 0;
                int value = 0;
                if (sscanf(line + 1, "%d %d", &button, &value) == 2) mouse_button(button, value);
                break;
            }
            case 'W': {
                int wheel = 0;
                int pan = 0;
                if (sscanf(line + 1, "%d %d", &wheel, &pan) == 2) mouse_scroll(wheel, pan);
                break;
            }
            case 'T':
                if (len > 2) type_text(line + 2);
                break;
            case 'C':
                if (len > 2) {
                    int rc = system(line + 2);
                    printf("CMD %d\n", rc);
                }
                break;
            case 'Q':
                goto done;
            default:
                break;
        }
    }

done:
    for (int i = 0; i < fd_count; ++i) close(fds[i]);
    if (keyboard_fd >= 0) {
        ioctl(keyboard_fd, UI_DEV_DESTROY);
        close(keyboard_fd);
    }
    if (mouse_fd >= 0) {
        ioctl(mouse_fd, UI_DEV_DESTROY);
        close(mouse_fd);
    }
    return 0;
}
