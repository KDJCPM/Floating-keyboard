/*
 * fkinject - tiny root-side event injector for Floating-keyboard.
 *
 * It opens /dev/input/event0 .. /dev/input/event8 directly and writes Linux
 * input_event structures through evdev.  The process is started through the
 * user's configured su command and talks to the Android app over stdin:
 *
 *   K <evdev-code> <1|0>   key down/up, followed by SYN_REPORT
 *   R <evdev-code> <value> relative axis event, followed by SYN_REPORT
 *   M <dx> <dy>            relative mouse movement in one report
 *   B <btn-code> <1|0>     mouse button down/up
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
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/time.h>
#include <unistd.h>

#define DEVICE_COUNT 9
#define LINE_MAX_BYTES 4096

static int fds[DEVICE_COUNT];
static int fd_count = 0;
static int mouse_fd = -1;
static int keyboard_fd = -1;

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

/*
 * Android phones do not normally have a physical mouse device. Writing EV_REL
 * to the touchscreen event nodes therefore does nothing. Create a virtual USB
 * mouse through /dev/uinput so TrackPoint / Touchpad / scrollbars can actually
 * move the system pointer. This is exactly how an external Bluetooth/USB mouse
 * appears to Android's InputReader.
 */
static int open_uinput(void) {
    int fd = open("/dev/uinput", O_WRONLY | O_NONBLOCK | O_CLOEXEC);
    if (fd < 0) {
        // Some Android kernels build uinput as a loadable module.
        int ignored = system("modprobe uinput >/dev/null 2>&1");
        (void) ignored;
        usleep(150000);
        fd = open("/dev/uinput", O_WRONLY | O_NONBLOCK | O_CLOEXEC);
    }
    return fd;
}

static int create_virtual_keyboard(void) {
    int fd = open_uinput();
    if (fd < 0) {
        return -1;
    }
    ioctl(fd, UI_SET_EVBIT, EV_KEY);
    // Let the input core / Android generate typematic repeats for held keys, so
    // a long press behaves like holding a physical keyboard key in text fields
    // too (games get the continuous held state either way).
    ioctl(fd, UI_SET_EVBIT, EV_REP);
    // Expose the full Linux key range so imported Anland layouts can bind any
    // standard key, not just the keys present on a phone's physical keyboard.
    for (int code = 1; code <= KEY_MAX; ++code) {
        ioctl(fd, UI_SET_KEYBIT, code);
    }
    struct uinput_user_dev setup;
    memset(&setup, 0, sizeof(setup));
    snprintf(setup.name, UINPUT_MAX_NAME_SIZE, "Floating Keyboard Virtual HID Keyboard");
    setup.id.bustype = BUS_USB;
    setup.id.vendor = 0x1209;
    setup.id.product = 0x0002;
    setup.id.version = 1;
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

static int create_virtual_mouse(void) {
    int fd = open_uinput();
    if (fd < 0) {
        return -1;
    }

    ioctl(fd, UI_SET_EVBIT, EV_KEY);
    ioctl(fd, UI_SET_KEYBIT, BTN_LEFT);
    ioctl(fd, UI_SET_KEYBIT, BTN_RIGHT);
    ioctl(fd, UI_SET_KEYBIT, BTN_MIDDLE);
    ioctl(fd, UI_SET_EVBIT, EV_REL);
    ioctl(fd, UI_SET_RELBIT, REL_X);
    ioctl(fd, UI_SET_RELBIT, REL_Y);
    ioctl(fd, UI_SET_RELBIT, REL_WHEEL);
    ioctl(fd, UI_SET_RELBIT, REL_HWHEEL);

    struct uinput_user_dev setup;
    memset(&setup, 0, sizeof(setup));
    snprintf(setup.name, UINPUT_MAX_NAME_SIZE, "Floating Keyboard Virtual Mouse");
    setup.id.bustype = BUS_USB;
    setup.id.vendor = 0x1209;
    setup.id.product = 0x0001;
    setup.id.version = 1;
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

static void write_mouse(int type, int code, int value) {
    struct input_event ev;
    memset(&ev, 0, sizeof(ev));
    gettimeofday(&ev.time, NULL);
    ev.type = (unsigned short) type;
    ev.code = (unsigned short) code;
    ev.value = value;
    ssize_t ignored = write(mouse_fd, &ev, sizeof(ev));
    (void) ignored;
}

static void sync_mouse(void) {
    write_mouse(EV_SYN, SYN_REPORT, 0);
}

static void write_relative(int code, int value) {
    if (mouse_fd >= 0) {
        write_mouse(EV_REL, code, value);
        sync_mouse();
    } else {
        write_event(EV_REL, code, value);
        sync_event();
    }
}

static void write_mouse_button(int code, int value) {
    if (mouse_fd >= 0) {
        write_mouse(EV_KEY, code, value ? 1 : 0);
        sync_mouse();
    } else {
        write_event(EV_KEY, code, value ? 1 : 0);
        sync_event();
    }
}

static void write_virtual_key(int code, int value) {
    struct input_event ev;
    memset(&ev, 0, sizeof(ev));
    gettimeofday(&ev.time, NULL);
    ev.type = EV_KEY;
    ev.code = (unsigned short) code;
    ev.value = value ? 1 : 0;
    if (keyboard_fd >= 0) {
        ssize_t ignored = write(keyboard_fd, &ev, sizeof(ev));
        (void) ignored;
        struct input_event sync;
        memset(&sync, 0, sizeof(sync));
        gettimeofday(&sync.time, NULL);
        sync.type = EV_SYN;
        sync.code = SYN_REPORT;
        sync.value = 0;
        ignored = write(keyboard_fd, &sync, sizeof(sync));
        (void) ignored;
    } else {
        write_event(EV_KEY, code, value ? 1 : 0);
        sync_event();
    }
}

static void move_mouse(int dx, int dy) {
    if (mouse_fd >= 0) {
        if (dx != 0) write_mouse(EV_REL, REL_X, dx);
        if (dy != 0) write_mouse(EV_REL, REL_Y, dy);
        sync_mouse();
    } else {
        if (dx != 0) write_event(EV_REL, REL_X, dx);
        if (dy != 0) write_event(EV_REL, REL_Y, dy);
        sync_event();
    }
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

int main(void) {
    signal(SIGPIPE, SIG_IGN);
    setvbuf(stdout, NULL, _IOLBF, 0);

    open_devices();
    keyboard_fd = create_virtual_keyboard();
    mouse_fd = create_virtual_mouse();
    printf("READY %d %d %d\n", fd_count,
           mouse_fd >= 0 ? 1 : 0, keyboard_fd >= 0 ? 1 : 0);

    char line[LINE_MAX_BYTES];
    while (fgets(line, sizeof(line), stdin) != NULL) {
        size_t len = strlen(line);
        while (len > 0 && (line[len - 1] == '\n' || line[len - 1] == '\r')) {
            line[--len] = '\0';
        }
        if (len == 0) {
            continue;
        }
        if (line[0] == 'K') {
            int code = 0;
            int value = 0;
            if (sscanf(line + 1, "%d %d", &code, &value) == 2
                    && code >= 0 && code <= KEY_MAX) {
                write_virtual_key(code, value);
            }
        } else if (line[0] == 'R') {
            int code = 0;
            int value = 0;
            if (sscanf(line + 1, "%d %d", &code, &value) == 2
                    && code >= 0 && code <= REL_MAX) {
                write_relative(code, value);
            }
        } else if (line[0] == 'M') {
            int dx = 0;
            int dy = 0;
            if (sscanf(line + 1, "%d %d", &dx, &dy) == 2) {
                move_mouse(dx, dy);
            }
        } else if (line[0] == 'B') {
            int code = 0;
            int value = 0;
            if (sscanf(line + 1, "%d %d", &code, &value) == 2
                    && code >= BTN_MOUSE && code <= BTN_JOYSTICK) {
                write_mouse_button(code, value);
            }
        } else if (line[0] == 'S') {
            sync_event();
        } else if (line[0] == 'C' && len > 2) {
            int rc = system(line + 2);
            printf("CMD %d\n", rc);
            fflush(stdout);
        } else if (line[0] == 'Q') {
            break;
        }
    }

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
