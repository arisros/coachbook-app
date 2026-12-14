const searchForm = document.getElementById("nearest-search");
const useLocationButton = document.getElementById("use-location");
const locationStatus = document.getElementById("location-status");

function sortFromVisitorLocation() {
  return readVisitorLocation()
    .then((visitor) => {
      const target = new URL(searchForm.action);
      const sportId = document.getElementById("sportId").value;
      target.search = new URLSearchParams(sportId ? { ...visitor, sportId } : visitor);
      window.location.replace(target);
    })
    .catch((error) => {
      locationStatus.textContent = error.message;
    });
}

useLocationButton.addEventListener("click", sortFromVisitorLocation);
if (searchForm.dataset.hasOrigin === "false") {
  sortFromVisitorLocation();
}
