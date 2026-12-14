document.querySelectorAll(".pick button").forEach((button) => {
  button.addEventListener("click", () => {
    document.body.dataset.sport = button.dataset.mode;
    document.querySelectorAll(".pick button").forEach((other) => {
      other.setAttribute("aria-pressed", String(other === button));
    });
  });
});

const coachPreview = document.getElementById("coach-preview");
if (coachPreview) {
  const locationStatus = document.getElementById("location-status");
  readVisitorLocation()
    .then(async (visitor) => {
      const response = await fetch(`${coachPreview.dataset.url}?${new URLSearchParams(visitor)}`);
      if (!response.ok) {
        throw new Error("Jarak belum bisa dihitung. Ini coach yang tersedia.");
      }
      coachPreview.innerHTML = await response.text();
      locationStatus.textContent = "Diurutkan dari lokasi kamu, jarak garis lurus.";
    })
    .catch((error) => {
      locationStatus.textContent = error.message;
    });
}
