const sportLinks = document.querySelectorAll(".pick a");
const highlightSport = (link) => {
  document.body.dataset.sport = link.dataset.mode;
  sportLinks.forEach((other) => other.classList.toggle("on", other === link));
};
sportLinks.forEach((link) => {
  link.addEventListener("pointerenter", () => highlightSport(link));
  link.addEventListener("focus", () => highlightSport(link));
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
