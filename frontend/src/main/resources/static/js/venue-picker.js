const picker = document.getElementById("venuePicker");
const latitudeInput = document.getElementById("latitude");
const longitudeInput = document.getElementById("longitude");
const gmapsInput = document.getElementById("gmapsUrl");
const searchInput = document.getElementById("placeSearch");
const searchButton = document.getElementById("placeSearchButton");
const statusText = document.getElementById("placeStatus");
const resultList = document.getElementById("placeResults");

const JAKARTA = [-6.2, 106.8166];
const CITY_ZOOM = 11;
const PLACE_ZOOM = 17;
const COORDINATE_DECIMALS = 6;
const NOMINATIM_SEARCH = "https://nominatim.openstreetmap.org/search";
const GMAPS_NUMBER = "(-?\\d{1,3}(?:\\.\\d+)?)";
const GMAPS_PATTERNS = [
  new RegExp("!3d" + GMAPS_NUMBER + "!4d" + GMAPS_NUMBER),
  new RegExp("@" + GMAPS_NUMBER + "," + GMAPS_NUMBER),
  new RegExp("[?&](?:q|query|ll|destination)=" + GMAPS_NUMBER + ",\\s*" + GMAPS_NUMBER),
];

function readCoordinate() {
  const latitude = parseFloat(latitudeInput.value);
  const longitude = parseFloat(longitudeInput.value);
  return Number.isFinite(latitude) && Number.isFinite(longitude) ? [latitude, longitude] : null;
}

function writeCoordinate([latitude, longitude]) {
  latitudeInput.value = latitude.toFixed(COORDINATE_DECIMALS);
  longitudeInput.value = longitude.toFixed(COORDINATE_DECIMALS);
}

function parseGmapsUrl(url) {
  let decoded = url.trim();
  try {
    decoded = decodeURIComponent(decoded);
  } catch {}
  for (const pattern of GMAPS_PATTERNS) {
    const match = decoded.match(pattern);
    if (match) return [Number(match[1]), Number(match[2])];
  }
  return null;
}

function fillWhenEmpty(id, value) {
  const input = document.getElementById(id);
  if (input && !input.value.trim() && value) input.value = value;
}

// In Jakarta, OSM puts the province in city and the administrative city (Jakarta Selatan) in city_district.
const isJakarta = (address) => /jakarta/i.test(address.city || "") && /jakarta/i.test(address.city_district || "");

function streetAddress(address) {
  const street = [address.road, address.house_number].filter(Boolean).join(" ");
  const area = address.neighbourhood || address.village || address.suburb;
  const district = isJakarta(address) ? null : address.city_district;
  return [street, area, district].filter(Boolean).join(", ");
}

function cityOf(address) {
  if (isJakarta(address)) return address.city_district;
  return address.city || address.town || address.municipality || address.county || address.state;
}

if (picker && window.L) {
  picker.textContent = "";
  const start = readCoordinate();
  const map = L.map(picker).setView(start || JAKARTA, start ? PLACE_ZOOM : CITY_ZOOM);
  L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
    maxZoom: 19,
    attribution: "&copy; OpenStreetMap",
  }).addTo(map);
  const pinIcon = L.divIcon({ className: "", html: '<span class="pin origin"></span>', iconSize: [30, 30], iconAnchor: [15, 15] });
  const marker = L.marker(start || JAKARTA, { icon: pinIcon, draggable: true });
  if (start) marker.addTo(map);

  const placePin = (coordinate, { zoom = false, keepLink = false } = {}) => {
    marker.setLatLng(coordinate);
    if (!map.hasLayer(marker)) marker.addTo(map);
    if (zoom) map.setView(coordinate, PLACE_ZOOM);
    writeCoordinate(coordinate);
    if (!keepLink && gmapsInput) gmapsInput.value = "";
  };

  marker.on("dragend", () => {
    const { lat, lng } = marker.getLatLng();
    placePin([lat, lng]);
  });
  map.on("click", (event) => placePin([event.latlng.lat, event.latlng.lng]));

  const followManualInput = () => {
    const coordinate = readCoordinate();
    if (!coordinate) return;
    marker.setLatLng(coordinate);
    if (!map.hasLayer(marker)) marker.addTo(map);
    map.setView(coordinate, Math.max(map.getZoom(), CITY_ZOOM));
  };
  latitudeInput.addEventListener("change", followManualInput);
  longitudeInput.addEventListener("change", followManualInput);

  gmapsInput?.addEventListener("change", () => {
    if (!gmapsInput.value.trim()) return;
    const coordinate = parseGmapsUrl(gmapsInput.value);
    if (coordinate) {
      placePin(coordinate, { zoom: true, keepLink: true });
      statusText.textContent = "Titik diambil dari link Google Maps.";
    } else {
      latitudeInput.value = "";
      longitudeInput.value = "";
      statusText.textContent = "Titik dari link ini tidak terbaca. Link pendek tidak didukung.";
    }
  });

  const showResults = (places) => {
    resultList.replaceChildren();
    resultList.hidden = places.length === 0;
    for (const place of places) {
      const button = document.createElement("button");
      button.type = "button";
      const name = document.createElement("b");
      name.textContent = place.name || place.display_name.split(",")[0];
      const detail = document.createElement("small");
      detail.textContent = place.display_name;
      button.append(name, detail);
      button.addEventListener("click", () => {
        const address = place.address || {};
        placePin([Number(place.lat), Number(place.lon)], { zoom: true });
        fillWhenEmpty("venueName", place.name);
        fillWhenEmpty("address", streetAddress(address));
        fillWhenEmpty("city", cityOf(address));
        resultList.hidden = true;
        statusText.textContent = "Titik dipasang. Geser pin jika kurang pas.";
      });
      const item = document.createElement("li");
      item.append(button);
      resultList.append(item);
    }
  };

  let searching = false;
  const search = async () => {
    const query = searchInput.value.trim();
    if (!query || searching) return;
    searching = true;
    searchButton.disabled = true;
    statusText.textContent = "Mencari...";
    const params = new URLSearchParams({
      q: query,
      format: "jsonv2",
      addressdetails: "1",
      limit: "5",
      countrycodes: "id",
      "accept-language": "id",
    });
    try {
      const response = await fetch(`${NOMINATIM_SEARCH}?${params}`);
      if (!response.ok) throw new Error(String(response.status));
      const places = await response.json();
      showResults(places);
      statusText.textContent = places.length
        ? "Pilih salah satu hasil."
        : "Tidak ketemu. Coba nama jalan, atau klik langsung di peta.";
    } catch {
      statusText.textContent = "Pencarian gagal. Klik langsung di peta atau tempel link Google Maps.";
    } finally {
      searching = false;
      searchButton.disabled = false;
    }
  };

  searchButton.addEventListener("click", search);
  searchInput.addEventListener("keydown", (event) => {
    if (event.key !== "Enter") return;
    event.preventDefault();
    search();
  });
} else if (picker) {
  picker.textContent = "Peta tidak bisa dimuat. Tempel link Google Maps atau isi koordinat manual.";
  searchInput?.closest(".field")?.setAttribute("hidden", "");
}
