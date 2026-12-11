/*
 * fkinject - tiny root-side event injector for Floating-keyboard.
 *
 * It opens /dev/input/event0 .. /dev/input/event8 directly and writes Linux
 * input_event structures through evdev.  The process is started through the
 * user's configured su command and talks to the Android app over stdin:
 *
 *   K <evdev-code> <1|0>   key down/up, followed by SYN_REPORT
 *   R <evdev-code> <value> relative axis event, followed by SYN_REPORT
 *   C <shell-command>      run a root shell command
 *   Q                      quit
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
#define _GNU_SOURCE
#include <errno.h>
#include <fcntl.h>
#include <linux/input.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/time.h>
#include <unistd.h>

#define DEVICE_COUNT 9
#define LINE_MAX_BYTES 4096

static int fds[DEVICE_COUNT];
static int fd_count = 0;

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
    printf("READY %d\n", fd_count);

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
                write_event(EV_KEY, code, value ? 1 : 0);
                sync_event();
            }
        } else if (line[0] == 'R') {
            int code = 0;
            int value = 0;
            if (sscanf(line + 1, "%d %d", &code, &value) == 2
                    && code >= 0 && code <= REL_MAX) {
                write_event(EV_REL, code, value);
                sync_event();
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
    return 0;
}
