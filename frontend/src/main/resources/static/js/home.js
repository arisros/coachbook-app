document.querySelectorAll(".pick button").forEach((button) => {
  button.addEventListener("click", () => {
    document.body.dataset.sport = button.dataset.mode;
    document.querySelectorAll(".pick button").forEach((other) => {
      other.setAttribute("aria-pressed", String(other === button));
    });
  });
});
