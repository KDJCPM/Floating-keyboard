/*
 * fkinject - root-side input injector for Floating-keyboard.
 *
 * Device model (measured on the target phone with
 *   cat /proc/bus/input/devices
 *   getevent -p
 *   dumpsys input):
 *
 *   event0..event8  gpio-keys, pmic_pwrkey/resin, oplus_fp_input, touchpanel,
 *                   ALSA jacks, uinput_nav. Only a handful of KEY_* codes exist
 *                   on these nodes, so injected broadcast keys are dropped, and
 *                   the touchpanel has no ABS_MT_POSITION slots at all, so
 *                   writing touch events there is not possible either.
 *   event8          "uinput_nav" is a *keyboard class* node (EV=3, KEY bitmap
 *                   without letters) that Android maps with
 *                   /system/usr/keylayout/Generic.kl and Generic.kcm, the full
 *                   US PC keyboard files. Typing over uinput therefore goes
 *                   through the same kl/kcm pipeline as a real USB keyboard.
 *
 * Modes:
 *   1. Preferred  - create a virtual keyboard + mouse with /dev/uinput and use
 *                   Generic.kl mapping (evdev 16..54 are QWERTY letters, 1..13
 *                   are ESC..EQUALS, 42/54 SHIFT, 29/97 CTRL, 56/100 ALT ...).
 *   2. Fallback   - no uinput: broadcast events to every /dev/input/event*
 *                   node found by scanning the directory (not just 0..8), still
 *                   using the Generic.kl code set.
 *
 * stdin commands, one per line:
 *   K <key-code> <1|0>     key down/up followed by SYN_REPORT
 *   R <rel-code> <value>   relative axis (REL_X/REL_Y/REL_WHEEL/REL_HWHEEL)
 *   M <dx> <dy>            relative mouse movement in one report
 *   B <btn-code> <1|0>     mouse button
 *   T <text>               type ASCII text with the US keyboard mapping
 *   C <shell-command>      run a root shell command
 *   Q                      quit
 *
 * Startup prints:  READY <keyboard> <mouse> <fallback-fds>
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
#define _GNU_SOURCE
#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <linux/input.h>
#include <linux/uinput.h>
#include <signal.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/time.h>
#include <unistd.h>

#define MAX_FDS 64
#define LINE_MAX_BYTES 8192

static int fds[MAX_FDS];
static int fd_count = 0;
static int keyboard_fd = -1;
static int mouse_fd = -1;

/* Generic.kl: unshifted ASCII key -> Linux key code. */
static const int8_t ascii_key[128] = {
        ['1'] = 2, ['2'] = 3, ['3'] = 4, ['4'] = 5, ['5'] = 6, ['6'] = 7,
        ['7'] = 8, ['8'] = 9, ['9'] = 10, ['0'] = 11, ['-'] = 12, ['='] = 13,
        ['\t'] = 15, ['q'] = 16, ['w'] = 17, ['e'] = 18, ['r'] = 19,
        ['t'] = 20, ['y'] = 21, ['u'] = 22, ['i'] = 23, ['o'] = 24, ['p'] = 25,
        ['['] = 26, [']'] = 27, ['\n'] = 28, ['a'] = 30, ['s'] = 31, ['d'] = 32,
        ['f'] = 33, ['g'] = 34, ['h'] = 35, ['j'] = 36, ['k'] = 37, ['l'] = 38,
        [';'] = 39, ['\''] = 40, ['`'] = 41, ['\\'] = 43, ['z'] = 44,
        ['x'] = 45, ['c'] = 46, ['v'] = 47, ['b'] = 48, ['n'] = 49,
        ['m'] = 50, [','] = 51, ['.'] = 52, ['/'] = 53, [' '] = 57,
};
/* Generic.kcm US layout: shifted symbol -> unshifted base key code. */
static const char* shifted_symbols = "!@#$%^&*()_+{}|:\"<>?~";
static const char* shifted_bases = "1234567890-=[]\\;',./`";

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

static int write_one(int fd, int type, int code, int value) {
    struct input_event ev;
    memset(&ev, 0, sizeof(ev));
    gettimeofday(&ev.time, NULL);
    ev.type = (unsigned short) type;
    ev.code = (unsigned short) code;
    ev.value = value;
    return write(fd, &ev, sizeof(ev)) == (ssize_t) sizeof(ev) ? 0 : -1;
}

static int open_uinput(void) {
    int fd = open("/dev/uinput", O_WRONLY | O_NONBLOCK | O_CLOEXEC);
    if (fd < 0) {
        /* Some Android kernels build uinput as a loadable module. */
        int ignored = system("modprobe uinput >/dev/null 2>&1");
        (void) ignored;
        usleep(150000);
        fd = open("/dev/uinput", O_WRONLY | O_NONBLOCK | O_CLOEXEC);
    }
    return fd;
}

static int create_device(int product, const char* name, int keys, int relative) {
    int fd = open_uinput();
    if (fd < 0) {
        return -1;
    }
    ioctl(fd, UI_SET_EVBIT, EV_KEY);
    ioctl(fd, UI_SET_EVBIT, EV_SYN);
    if (keys) {
        /* Generic.kl covers the full PC key set, expose all of it. */
        for (int code = 1; code <= KEY_MAX; ++code) {
            ioctl(fd, UI_SET_KEYBIT, code);
        }
    }
    if (relative) {
        for (int code = BTN_MOUSE; code < BTN_JOYSTICK; ++code) {
            ioctl(fd, UI_SET_KEYBIT, code);
        }
        ioctl(fd, UI_SET_EVBIT, EV_REL);
        ioctl(fd, UI_SET_RELBIT, REL_X);
        ioctl(fd, UI_SET_RELBIT, REL_Y);
        ioctl(fd, UI_SET_RELBIT, REL_WHEEL);
        ioctl(fd, UI_SET_RELBIT, REL_HWHEEL);
    }
    struct uinput_user_dev setup;
    memset(&setup, 0, sizeof(setup));
    snprintf(setup.name, UINPUT_MAX_NAME_SIZE, "%s", name);
    setup.id.bustype = BUS_USB;
    setup.id.vendor = 0x1209;
    setup.id.product = product;
    setup.id.version = 0x0111;
    if (write(fd, &setup, sizeof(setup)) != (ssize_t) sizeof(setup)) {
        close(fd);
        return -1;
    }
    if (ioctl(fd, UI_DEV_CREATE) < 0) {
        close(fd);
        return -1;
    }
    usleep(120000);
    return fd;
}

static void open_devices(void) {
    DIR* dir = opendir("/dev/input");
    if (dir == NULL) {
        return;
    }
    struct dirent* entry;
    while ((entry = readdir(dir)) != NULL && fd_count < MAX_FDS) {
        if (strncmp(entry->d_name, "event", 5) != 0) {
            continue;
        }
        char path[PATH_MAX];
        snprintf(path, sizeof(path), "/dev/input/%s", entry->d_name);
        int fd = open(path, O_WRONLY | O_CLOEXEC);
        if (fd >= 0) {
            fds[fd_count++] = fd;
        }
    }
    closedir(dir);
}

/* One key transition, routed to the virtual keyboard when available. */
static void key_event(int code, int value) {
    if (keyboard_fd >= 0) {
        write_one(keyboard_fd, EV_KEY, code, value ? 1 : 0);
        write_one(keyboard_fd, EV_SYN, SYN_REPORT, 0);
    } else {
        write_event(EV_KEY, code, value ? 1 : 0);
        sync_event();
    }
}

static void mouse_motion(int dx, int dy) {
    if (dx == 0 && dy == 0) {
        return;
    }
    if (mouse_fd >= 0) {
        if (dx != 0) write_one(mouse_fd, EV_REL, REL_X, dx);
        if (dy != 0) write_one(mouse_fd, EV_REL, REL_Y, dy);
        write_one(mouse_fd, EV_SYN, SYN_REPORT, 0);
    } else {
        if (dx != 0) write_event(EV_REL, REL_X, dx);
        if (dy != 0) write_event(EV_REL, REL_Y, dy);
        sync_event();
    }
}

static void mouse_relative(int code, int value) {
    if (code < 0 || value == 0) {
        return;
    }
    if (mouse_fd >= 0) {
        write_one(mouse_fd, EV_REL, code, value);
        write_one(mouse_fd, EV_SYN, SYN_REPORT, 0);
    } else {
        write_event(EV_REL, code, value);
        sync_event();
    }
}

static void mouse_button(int code, int value) {
    if (code < BTN_MOUSE || code >= BTN_JOYSTICK) {
        return;
    }
    if (mouse_fd >= 0) {
        write_one(mouse_fd, EV_KEY, code, value ? 1 : 0);
        write_one(mouse_fd, EV_SYN, SYN_REPORT, 0);
    } else {
        write_event(EV_KEY, code, value ? 1 : 0);
        sync_event();
    }
}

static int key_for_ascii(int c, int* shift) {
    *shift = 0;
    if (c >= 'a' && c <= 'z') return ascii_key[c];
    if (c >= 'A' && c <= 'Z') { *shift = 1; return ascii_key[c - 'A' + 'a']; }
    if (c < 128 && ascii_key[c]) return ascii_key[c];
    if (c >= 32 && c < 127) {
        const char* hit = strchr(shifted_symbols, c);
        if (hit) {
            *shift = 1;
            return ascii_key[(unsigned char) shifted_bases[(int) (hit - shifted_symbols)]];
        }
    }
    return 0;
}

static void type_text(const char* text) {
    for (const unsigned char* p = (const unsigned char*) text; *p; ++p) {
        int shift = 0;
        int code = key_for_ascii(*p, &shift);
        if (!code) {
            continue;
        }
        if (shift) key_event(KEY_LEFTSHIFT, 1);
        key_event(code, 1);
        key_event(code, 0);
        if (shift) key_event(KEY_LEFTSHIFT, 0);
    }
}

int main(void) {
    signal(SIGPIPE, SIG_IGN);
    setvbuf(stdout, NULL, _IOLBF, 0);

    open_devices();
    keyboard_fd = create_device(0x0002, "Floating Keyboard HID Keyboard", 1, 0);
    mouse_fd = create_device(0x0001, "Floating Keyboard HID Mouse", 0, 1);
    printf("READY %d %d %d\n", keyboard_fd >= 0 ? 1 : 0, mouse_fd >= 0 ? 1 : 0,
           fd_count);

    char line[LINE_MAX_BYTES];
    while (fgets(line, sizeof(line), stdin) != NULL) {
        size_t len = strlen(line);
        while (len > 0 && (line[len - 1] == '\n' || line[len - 1] == '\r')) {
            line[--len] = '\0';
        }
        if (len == 0) {
            continue;
        }
        switch (line[0]) {
            case 'K': {
                int code = 0;
                int value = 0;
                if (sscanf(line + 1, "%d %d", &code, &value) == 2
                        && code > 0 && code <= KEY_MAX) {
                    key_event(code, value);
                }
                break;
            }
            case 'R': {
                int code = 0;
                int value = 0;
                if (sscanf(line + 1, "%d %d", &code, &value) == 2
                        && code >= 0 && code <= REL_MAX) {
                    mouse_relative(code, value);
                }
                break;
            }
            case 'M': {
                int dx = 0;
                int dy = 0;
                if (sscanf(line + 1, "%d %d", &dx, &dy) == 2) {
                    mouse_motion(dx, dy);
                }
                break;
            }
            case 'B': {
                int code = 0;
                int value = 0;
                if (sscanf(line + 1, "%d %d", &code, &value) == 2) {
                    mouse_button(code, value);
                }
                break;
            }
            case 'T':
                if (len > 2) {
                    type_text(line + 2);
                }
                break;
            case 'S':
                sync_event();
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
    for (int i = 0; i < fd_count; ++i) {
        close(fds[i]);
    }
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
