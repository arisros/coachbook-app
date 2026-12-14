(() => {
  const role = document.body.dataset.role || "admin";
  const page = document.body.dataset.page;
  const menus = {
    admin: [
      [null, [["dashboard", "Dashboard", "i-home", "09-admin-dashboard.html"], ["jadwal", "Jadwal", "i-calendar", "14-admin-jadwal.html"]]],
      ["Master", [
        ["sport", "Olahraga", "i-ball", "#"],
        ["lapangan", "Lapangan", "i-court", "10-admin-lapangan.html"],
        ["coach", "Coach", "i-whistle", "12-admin-coach.html"],
        ["pelanggan", "Pelanggan", "i-user", "#"]]],
      ["Transaksi", [
        ["paket", "Paket latihan", "i-box", "15-admin-paket.html"],
        ["booking", "Booking", "i-ticket", "16-admin-booking.html"],
        ["pembayaran", "Pembayaran", "i-card", "#"]]]
    ],
    coach: [
      [null, [["jadwal-saya", "Jadwal saya", "i-calendar", "17-coach-jadwal.html"], ["paket-saya", "Paket saya", "i-box", "#"], ["profil", "Profil", "i-user", "#"]]]
    ]
  };
  const items = menus[role].map(([title, links]) =>
    (title ? `<p>${title}</p>` : "") +
    links.map(([id, label, icon, href]) =>
      `<a class="item" href="${href}"${id === page ? ' aria-current="page"' : ""}><svg aria-hidden="true"><use href="#${icon}"/></svg>${label}</a>`).join("")
  ).join("");
  const who = role === "admin" ? "Admin" : "Coach Made";
  document.querySelector(".shell").insertAdjacentHTML("afterbegin",
    `<aside class="side"><a class="brand" href="01-beranda.html"><svg viewBox="0 0 64 64" aria-hidden="true"><use href="#logo-mark"/></svg>Coachbook</a>` +
    `<span class="role">${who}</span><nav aria-label="Menu ${who}">${items}</nav></aside>`);
})();
