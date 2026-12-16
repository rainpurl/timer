// Runs after each page load. When the live page already talks to the
// app (window.timerNative), this does nothing. Otherwise it reads the
// timer from the page's saved state, so the notification works with
// any version of the site.
(() => {
  if (window.timerNative || window.timerBridge) return;
  window.timerBridge = true;

  const KEY = "pomodoro.minimal.v1";
  const MIN = 60000;
  const NAMES = { work: "Focus", short: "Short break", long: "Long break" };
  let last = null;
  let theme = "";

  function view() {
    let saved;

    try {
      saved = JSON.parse(localStorage.getItem(KEY));
    } catch {
      return null;
    }

    if (!saved) return null;

    const p = saved.preferences || {};
    if (p.lockScreen === false) return null;

    if (p.kind === "interval") {
      const v = saved.interval || {};
      if (v.mode !== "running" && v.mode !== "paused") return null;
      if (!(v.total > 0)) return null;

      const run = v.mode === "running" && v.deadline > 0;
      const limit = p.ivRounds > 0 ? " of " + p.ivRounds : "";

      return {
        run,
        end: run ? v.deadline : 0,
        left: run ? 0 : Math.max(0, v.remaining || 0),
        total: v.total,
        name: v.phase === "break" ? "Break" : "Interval",
        detail: "Round " + (v.round || 1) + limit,
        kind: "Interval timer"
      };
    }

    const s = saved.state || {};
    const mode = NAMES[s.mode] ? s.mode : "work";
    const total = (p[mode] || 25) * MIN;
    const run = s.deadline > 0;

    if (!run && !(s.remaining < total)) return null;

    return {
      run,
      end: run ? s.deadline : 0,
      left: run ? 0 : Math.max(0, s.remaining || 0),
      total,
      name: NAMES[mode],
      detail: (s.cycle || 0) + " of " + (p.rounds || 4) + " sessions done",
      kind: "Pomodoro"
    };
  }

  function sync() {
    const v = view();
    const json = v ? JSON.stringify(v) : "";

    if (json !== last) {
      last = json;
      try { AndroidTimer.update(json); } catch {}
    }

    const t = document.documentElement.dataset.theme || "";
    if (t && t !== theme) {
      theme = t;
      try { AndroidTimer.theme(t); } catch {}
    }
  }

  const click = id => {
    const el = document.getElementById(id);
    if (el) el.click();
    setTimeout(sync, 50);
  };

  // The page moves to the next phase when it becomes visible, so the
  // alarm makes it look visible for a moment.
  function wake() {
    try {
      Object.defineProperty(document, "hidden", { get: () => false, configurable: true });
      Object.defineProperty(document, "visibilityState", { get: () => "visible", configurable: true });
      document.dispatchEvent(new Event("visibilitychange"));
    } catch {}

    delete document.hidden;
    delete document.visibilityState;
    setTimeout(sync, 50);
  }

  window.timerNative = {
    tick: wake,
    toggle: () => click("toggle"),
    skip: () => click("skip"),
    reset: () => click("reset")
  };

  document.addEventListener("click", () => setTimeout(sync, 50), true);
  document.addEventListener("submit", () => setTimeout(sync, 50), true);
  setInterval(sync, 1000);
  sync();
})();
