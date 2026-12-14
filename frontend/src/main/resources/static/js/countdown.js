// Counts down the payment deadline. The server gives the seconds left; the clock of the browser is not trusted.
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
