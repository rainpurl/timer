# timer

A minimal timer with two modes in one page, `index.html`.

- **Pomodoro**: focus, short break, and long break sessions that cycle automatically. Optional live radio, deep pink noise, and sound cues.
- **Interval**: repeating work and break intervals with presets (30 sec, 1 min, 10 min), custom lengths, a round limit, sound and flash alerts, and a screen wake lock.

Both modes share a light and dark theme, a settings dialog, and saved preferences. Space starts or pauses. R resets.

## Lock screen countdown

While a timer runs, the time left also shows outside the page: on the lock screen, in Control Center and in Now Playing on iPhone, and as a media notification on Android. The page plays a silent clip and uses the Media Session API to describe the current phase as a track whose length is the phase length, so the system counts down on its own even while the page is in the background. Play and pause there pause the timer, and next skips the phase. The title shows the phase and when it ends.

It is on by default and can be turned off in Settings with "Lock screen countdown". On iPhone it pauses music playing in other apps while the timer runs. If the live radio is on, the radio may take over the Now Playing controls.

A web app cannot add a pill to the status bar, a Live Activity, the Dynamic Island timer, or an Android Live Update chip. Those need a native app.

Live radio loads a YouTube embed, so serve the page over HTTP or HTTPS rather than opening the file directly.

## Android app

`android/` holds a small Android app that opens timer.katr.es and keeps the time left in view while you use other apps.

- While a timer runs, an ongoing notification shows the time left as its title, with a progress bar and Pause, Resume and Skip buttons. It redraws each second while the screen is on, and shows on the lock screen too.
- On Android 16 and later, the app also asks to show the countdown as a chip in the status bar (a Live Update). The first time you open the app it takes you to the setting to allow it. Samsung shows the chip for other apps from One UI 8.5, and only when the notification carries Samsung's `android.ongoingActivityNoti.automation` extra, which the app sets.
- At the end of each phase an alarm wakes the app, so the next phase starts and its sound plays on time even with the screen off.
- The app loads the live site, so changes to `index.html` reach it without a new APK. If the live page does not report its timer to the app yet, the app reads the timer from the page's saved state instead (`android/app/src/main/assets/bridge.js`).
- If notifications are off for the app, it opens its notification settings when a timer starts.
- The "Lock screen countdown" setting turns the notification off and on.

GitHub builds the app on every push to a `claude/` branch that changes `android/` and commits it as `android/timer.apk`. Builds on the same branch share a signing key kept in the Actions cache, so a newer build installs over the old one. The cache drops the key after 7 days without a build, or when the branch changes; the next build then has a new key, and you need to uninstall the old app before installing it.
