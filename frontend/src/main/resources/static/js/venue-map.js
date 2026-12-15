const venueMap = document.getElementById("venue-map");
const VENUE_ZOOM = 15;

if (venueMap && window.L) {
  const position = [Number(venueMap.dataset.lat), Number(venueMap.dataset.lng)];
  venueMap.textContent = "";
  const map = L.map(venueMap, { scrollWheelZoom: false }).setView(position, VENUE_ZOOM);
  L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
    maxZoom: 18,
    attribution: "&copy; OpenStreetMap",
  }).addTo(map);
  const pin = L.divIcon({ className: "", html: '<span class="pin origin"></span>', iconSize: [30, 30], iconAnchor: [15, 15] });
  const title = document.createElement("b");
  title.textContent = venueMap.dataset.title;
  L.marker(position, { icon: pin }).addTo(map).bindPopup(title);
} else if (venueMap) {
  venueMap.textContent = "Peta tidak bisa dimuat. Pakai tombol Google Maps di atas.";
}
