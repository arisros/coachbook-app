// Draws the starting venue and the coaches' venues on an OpenStreetMap map. The list next to it works without it.
const element = document.getElementById("map");
if (element && window.L) {
  const points = JSON.parse(element.dataset.points || "[]");
  const map = L.map(element, { scrollWheelZoom: false });
  L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
    maxZoom: 18,
    attribution: "&copy; OpenStreetMap",
  }).addTo(map);
  const bounds = [];
  points.forEach((point) => {
    const icon = L.divIcon({
      className: "",
      html: `<span class="pin ${point.kind}">${point.kind === "origin" ? "" : point.rank}</span>`,
      iconSize: [30, 30],
      iconAnchor: [15, 15],
    });
    const popup = document.createElement("div");
    const title = document.createElement("b");
    title.textContent = point.title;
    popup.append(title, document.createElement("br"), document.createTextNode(point.detail));
    L.marker([point.lat, point.lng], { icon }).addTo(map).bindPopup(popup);
    bounds.push([point.lat, point.lng]);
  });
  if (bounds.length > 1) {
    map.fitBounds(bounds, { padding: [30, 30], maxZoom: 15 });
  } else if (bounds.length === 1) {
    map.setView(bounds[0], 14);
  }
} else if (element) {
  element.textContent = "Peta tidak bisa dimuat. Daftar di samping tetap benar.";
}
