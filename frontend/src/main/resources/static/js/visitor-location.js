const LOCATION_TIMEOUT_MS = 15000;
const LOCATION_MAX_AGE_MS = 300000;
// Three decimals is about 100 m: enough to sort by distance, and the URL with it ends up in access logs.
const LOCATION_DECIMALS = 3;

function readVisitorLocation() {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) {
      reject(new Error("Browser ini tidak mendukung lokasi. Ini coach yang tersedia."));
      return;
    }
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => resolve({
        latitude: coords.latitude.toFixed(LOCATION_DECIMALS),
        longitude: coords.longitude.toFixed(LOCATION_DECIMALS),
      }),
      (error) => reject(new Error(error.code === error.PERMISSION_DENIED
        ? "Akses lokasi tidak diizinkan. Ini coach yang tersedia."
        : "Lokasi kamu belum terbaca. Ini coach yang tersedia.")),
      { timeout: LOCATION_TIMEOUT_MS, maximumAge: LOCATION_MAX_AGE_MS },
    );
  });
}
