// The server gives the seconds left in both countdowns; the clock of the browser is not trusted.
document.querySelectorAll("[data-seconds-left]").forEach((clock) => {
  let left = Number(clock.dataset.secondsLeft);
  const show = () => {
    if (left <= 0) {
      clock.textContent = "00:00";
      clock.closest(".clock")?.classList.add("over");
      return;
    }
    const minutes = String(Math.floor(left / 60)).padStart(2, "0");
    const seconds = String(left % 60).padStart(2, "0");
    clock.textContent = `${minutes}:${seconds}`;
  };
  show();
  const timer = setInterval(() => {
    left -= 1;
    show();
    if (left <= 0) {
      clearInterval(timer);
    }
  }, 1000);
});

const SECONDS_PER_DAY = 86400;
const twoDigits = (value) => String(value).padStart(2, "0");

// Counts down to the start of a paid session, from the seconds the server gives.
document.querySelectorAll("[data-seconds-to-start]").forEach((clock) => {
  let left = Number(clock.dataset.secondsToStart);
  const show = () => {
    if (left <= 0) {
      clock.textContent = "sekarang";
      return;
    }
    const days = Math.floor(left / SECONDS_PER_DAY);
    const rest = left % SECONDS_PER_DAY;
    const time = `${twoDigits(Math.floor(rest / 3600))}:${twoDigits(Math.floor((rest % 3600) / 60))}:${twoDigits(rest % 60)}`;
    clock.textContent = days > 0 ? `${days} hari ${time}` : time;
  };
  show();
  const timer = setInterval(() => {
    left -= 1;
    show();
    if (left <= 0) {
      clearInterval(timer);
    }
  }, 1000);
});
