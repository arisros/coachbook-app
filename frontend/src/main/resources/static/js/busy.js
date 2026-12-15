// A spinner on the button that was pressed, and no second press while the next page loads.
const markBusy = (element) => {
  element.classList.add("is-busy");
  element.setAttribute("aria-busy", "true");
};

document.addEventListener("submit", (event) => {
  if (event.defaultPrevented) {
    return;
  }
  const button = event.submitter ?? event.target.querySelector('[type="submit"]');
  if (!button) {
    return;
  }
  markBusy(button);
  setTimeout(() => {
    button.disabled = true;
  });
});

document.addEventListener("click", (event) => {
  const link = event.target.closest("a.btn");
  const opensElsewhere = event.metaKey || event.ctrlKey || event.shiftKey || link?.target === "_blank";
  if (link && !event.defaultPrevented && !opensElsewhere) {
    markBusy(link);
  }
});

window.addEventListener("pageshow", () => {
  document.querySelectorAll(".is-busy").forEach((element) => {
    element.classList.remove("is-busy");
    element.removeAttribute("aria-busy");
    if (element.tagName === "BUTTON") {
      element.disabled = false;
    }
  });
});
