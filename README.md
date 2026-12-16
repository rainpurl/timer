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
