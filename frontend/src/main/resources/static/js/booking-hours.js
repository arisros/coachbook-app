const slotPanel = document.getElementById("slot-panel");

if (slotPanel) {
  // Long enough to hop between days without asking again, short enough that a slot taken meanwhile shows up.
  const HOURS_CACHE_MS = 60000;
  const cachedHours = new Map();
  const bookingDate = document.getElementById("booking-date");
  const otherDate = document.getElementById("date");
  const summaryDate = document.getElementById("summary-date");
  const submitBooking = document.getElementById("submit-booking");
  const dayLinks = [...document.querySelectorAll(".day-strip .day")];
  let shownDate = bookingDate.value;

  const fetchHours = (date) => {
    const cached = cachedHours.get(date);
    if (cached && Date.now() - cached.fetchedAt < HOURS_CACHE_MS) {
      return cached.request;
    }
    const request = fetch(`${slotPanel.dataset.url}&date=${encodeURIComponent(date)}`).then((response) => {
      if (!response.ok) {
        throw new Error(String(response.status));
      }
      return response.text();
    });
    cachedHours.set(date, { fetchedAt: Date.now(), request });
    request.catch(() => cachedHours.delete(date));
    return request;
  };

  const markDay = (date) => {
    dayLinks.forEach((link) => {
      if (link.dataset.date === date) {
        link.setAttribute("aria-current", "date");
      } else {
        link.removeAttribute("aria-current");
      }
    });
    bookingDate.value = date;
    otherDate.value = date;
    const address = new URL(window.location.href);
    address.searchParams.set("date", date);
    history.replaceState(null, "", address);
  };

  const showHours = async (date) => {
    shownDate = date;
    markDay(date);
    submitBooking.disabled = true;
    slotPanel.classList.add("is-loading");
    slotPanel.setAttribute("aria-busy", "true");
    try {
      const html = await fetchHours(date);
      if (date !== shownDate) {
        return;
      }
      slotPanel.innerHTML = html;
      summaryDate.textContent = slotPanel.firstElementChild?.dataset.dateLabel ?? date;
    } catch {
      if (date !== shownDate) {
        return;
      }
      slotPanel.innerHTML =
        '<p class="note error-box" role="alert">Jam kosong belum bisa dimuat. Periksa koneksi, lalu pilih harinya lagi.</p>';
    } finally {
      if (date === shownDate) {
        slotPanel.classList.remove("is-loading");
        slotPanel.removeAttribute("aria-busy");
        submitBooking.disabled = !slotPanel.querySelector('input[name="startTime"]:not(:disabled)');
      }
    }
  };

  dayLinks.forEach((link) => {
    link.addEventListener("click", (event) => {
      event.preventDefault();
      showHours(link.dataset.date);
    });
    link.addEventListener("pointerenter", () => fetchHours(link.dataset.date).catch(() => {}), { once: true });
  });
  otherDate.addEventListener("change", () => {
    if (otherDate.value) {
      showHours(otherDate.value);
    }
  });
}
