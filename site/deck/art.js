(() => {
  const INK = "#1e1e24", PAPER = "#f4f4f1", CONCRETE = "#cfcfca", LINE = "#c4c4be";
  const SURF = "#19c3cf", SKATE = "#ff6b1a", SOCCER = "#3fbf55", SWIM = "#7aa0ff";
  const OUTLINE = `stroke="${INK}" stroke-width="3" stroke-linejoin="round" stroke-linecap="round"`;
  let uid = 0;

  const at = (x, y, rotate = 0, scale = 1, body = "", lift = true) =>
    `<g transform="translate(${x} ${y}) rotate(${rotate}) scale(${scale})"${lift ? ' class="lift"' : ""}>${body}</g>`;

  const dots = (cx, cy, r, color) => {
    const id = `art-dots-${uid++}`;
    return `<defs><pattern id="${id}" width="9" height="9" patternUnits="userSpaceOnUse"><circle cx="4.5" cy="4.5" r="1.7" fill="${color}"/></pattern></defs>
      <circle cx="${cx}" cy="${cy}" r="${r}" fill="url(#${id})"/>`;
  };

  const surfboard = `<path d="M0 -120C44 -78 44 64 0 120C-44 64 -44 -78 0 -120Z" fill="${SURF}" ${OUTLINE}/>
    <path d="M0 -112V112" stroke="${INK}" stroke-width="2"/>
    <path d="M-24 -52H24M-26 -40H26" stroke="${PAPER}" stroke-width="6"/>`;

  const skateboard = `<rect x="-112" y="-12" width="224" height="18" rx="9" fill="${SKATE}" ${OUTLINE}/>
    <path d="M-100 -12H100" stroke="${INK}" stroke-width="5"/>
    <path d="M-80 6H-56L-60 14H-76ZM56 6H80L76 14H60Z" fill="${CONCRETE}" ${OUTLINE}/>
    <circle cx="-68" cy="24" r="12" fill="${PAPER}" ${OUTLINE}/><circle cx="-68" cy="24" r="3" fill="${INK}"/>
    <circle cx="68" cy="24" r="12" fill="${PAPER}" ${OUTLINE}/><circle cx="68" cy="24" r="3" fill="${INK}"/>`;

  const ball = `<g transform="scale(3.4) translate(-16 -16)">
      <circle cx="16" cy="16" r="12" fill="${PAPER}" stroke="${INK}" stroke-width="1"/>
      <path d="M16 10l5 3.6-1.9 5.9h-6.2L11 13.6z" fill="${INK}"/>
      <path d="M16 4v6M21 13.6l6-2M19.1 19.5l3.7 5M12.9 19.5l-3.7 5M11 13.6l-6-2" stroke="${INK}" stroke-width=".9"/>
    </g>`;

  const goggles = `<path d="M-64 -2C-96 -40 96 -40 64 -2" fill="none" stroke="${INK}" stroke-width="7"/>
    <ellipse cx="-36" cy="0" rx="30" ry="21" fill="${SWIM}" ${OUTLINE}/>
    <ellipse cx="36" cy="0" rx="30" ry="21" fill="${SWIM}" ${OUTLINE}/>
    <path d="M-6 -2Q0 -9 6 -2" fill="none" ${OUTLINE}/>
    <path d="M-50 -8Q-44 -14 -36 -14M22 -8Q28 -14 36 -14" fill="none" stroke="${PAPER}" stroke-width="4" stroke-linecap="round"/>`;

  const whistle = `<path d="M-30 -60Q-10 -90 10 -60" fill="none" stroke="currentColor" stroke-width="4"/>
    <rect x="-6" y="-34" width="76" height="26" rx="3" fill="${SOCCER}" ${OUTLINE}/>
    <circle cx="-14" cy="0" r="32" fill="${SOCCER}" ${OUTLINE}/>
    <circle cx="-14" cy="0" r="9" fill="${INK}"/>
    <rect x="40" y="-34" width="10" height="10" fill="${INK}"/>`;

  const ticketScreen = (status) => `<rect x="-72" y="-132" width="144" height="264" rx="18" fill="${INK}" ${OUTLINE}/>
    <rect x="-60" y="-116" width="120" height="232" rx="6" fill="${PAPER}"/>
    <rect x="-60" y="-116" width="120" height="34" fill="${SKATE}"/>
    <text x="-48" y="-93" font-family="Archivo" font-weight="900" font-stretch="125%" font-size="14" fill="${INK}">TIKET</text>
    <rect x="-48" y="-66" width="72" height="9" fill="${INK}"/>
    <rect x="-48" y="-50" width="96" height="7" fill="${LINE}"/>
    <rect x="-48" y="-38" width="80" height="7" fill="${LINE}"/>
    <rect x="-48" y="-20" width="96" height="22" rx="11" fill="${INK}"/>
    <text x="0" y="-5" text-anchor="middle" font-family="Archivo" font-weight="700" font-size="10" fill="${PAPER}">${status}</text>
    <path d="M-60 16H60" stroke="${INK}" stroke-width="2" stroke-dasharray="5 5"/>
    <g fill="${INK}">${[0, 1, 2, 3, 4].flatMap((r) => [0, 1, 2, 3, 4].map((c) => ((r * 7 + c * 3) % 5 < 3 ? `<rect x="${-30 + c * 12}" y="${32 + r * 12}" width="10" height="10"/>` : ""))).join("")}</g>
    <rect x="-20" y="104" width="40" height="5" rx="2.5" fill="${INK}"/>`;

  const calendar = `<rect x="-84" y="-70" width="168" height="150" rx="4" fill="${PAPER}" ${OUTLINE}/>
    <rect x="-84" y="-70" width="168" height="32" fill="${INK}"/>
    <path d="M-50 -82V-58M50 -82V-58" stroke="${INK}" stroke-width="6" stroke-linecap="round"/>
    ${[0, 1, 2].flatMap((r) => [0, 1, 2, 3].map((c) => {
      const fill = [[SURF, null, null, SWIM], [null, SKATE, null, null], [SOCCER, null, PAPER, null]][r][c];
      return `<rect x="${-72 + c * 37}" y="${-28 + r * 34}" width="31" height="28" fill="${fill || CONCRETE}" stroke="${INK}" stroke-width="2"/>`;
    })).join("")}
    <path d="M7 46l6 7 12-14" fill="none" stroke="${INK}" stroke-width="4" stroke-linecap="round" stroke-linejoin="round"/>`;

  const laptop = (screen) => `<rect x="-120" y="-92" width="240" height="156" rx="8" fill="${INK}" ${OUTLINE}/>
    <rect x="-108" y="-80" width="216" height="132" rx="3" fill="${PAPER}"/>
    ${screen}
    <path d="M-140 64H140L156 84H-156Z" fill="${CONCRETE}" ${OUTLINE}/>
    <rect x="-24" y="64" width="48" height="7" rx="3" fill="${INK}"/>`;

  const adminTable = `<rect x="-108" y="-80" width="56" height="132" fill="${INK}"/>
    <rect x="-100" y="-62" width="40" height="10" rx="2" fill="${SKATE}"/>
    <rect x="-100" y="-44" width="34" height="6" fill="#6a6a70"/><rect x="-100" y="-32" width="38" height="6" fill="#6a6a70"/>
    ${[0, 1, 2, 3, 4].map((r) => `<rect x="-42" y="${-66 + r * 22}" width="${[86, 70, 92, 64, 80][r]}" height="8" fill="${r ? LINE : INK}"/>
      <rect x="${60}" y="${-68 + r * 22}" width="34" height="12" rx="6" fill="${r ? [SURF, SKATE, SOCCER, SWIM][r - 1] : INK}" stroke="${INK}" stroke-width="1.5"/>`).join("")}`;

  const pin = (color) => `<path d="M0 -44C-17 -44 -30 -31 -30 -15C-30 6 0 30 0 30S30 6 30 -15C30 -31 17 -44 0 -44Z" fill="${color}" ${OUTLINE}/>
    <circle cx="0" cy="-15" r="10" fill="${PAPER}" ${OUTLINE}/>`;

  const venueScreen = `<rect x="-108" y="-80" width="216" height="132" fill="#e6e6e1"/>
    <path d="M-108 -10H108M-20 -80V52M40 -80L108 6" stroke="${PAPER}" stroke-width="10"/>
    <path d="M-100 20Q-70 0 -40 22T10 30L10 52H-100Z" fill="${SWIM}" opacity=".7"/>
    <rect x="52" y="-72" width="48" height="34" fill="${SOCCER}" opacity=".7"/>
    <g transform="translate(-20 -8) scale(.8)">${pin(SKATE)}</g>
    <rect x="-100" y="-72" width="70" height="20" rx="3" fill="${PAPER}" stroke="${INK}" stroke-width="2"/>
    <rect x="-94" y="-65" width="44" height="6" fill="${INK}"/>`;

  const card = `<rect x="-90" y="-56" width="180" height="112" rx="10" fill="${SWIM}" ${OUTLINE}/>
    <rect x="-90" y="-30" width="180" height="20" fill="${INK}"/>
    <rect x="-70" y="4" width="34" height="24" rx="4" fill="${PAPER}" stroke="${INK}" stroke-width="2"/>
    <rect x="-24" y="20" width="96" height="8" fill="${PAPER}"/>
    <text x="72" y="-38" text-anchor="end" font-family="Archivo" font-weight="900" font-stretch="125%" font-size="13" fill="${INK}">MOCKPAY</text>`;

  const map = `<rect x="-170" y="-110" width="340" height="220" rx="4" fill="#e6e6e1" ${OUTLINE}/>
    <path d="M-170 -30H170M-60 -110V110M60 -110L170 40M-170 70Q-60 50 40 110" stroke="${PAPER}" stroke-width="12" fill="none"/>
    <path d="M90 -110Q110 -60 170 -70V-110Z" fill="${SWIM}" opacity=".75"/>
    <rect x="-150" y="-94" width="70" height="46" fill="${SOCCER}" opacity=".65"/>
    <rect x="-36" y="14" width="74" height="40" fill="${SOCCER}" opacity=".65"/>
    <path d="M-104 30L74 -38" stroke="${INK}" stroke-width="3" stroke-dasharray="8 7"/>
    <path d="M-104 30L-36 -70" stroke="${INK}" stroke-width="2" stroke-dasharray="3 6" opacity=".55"/>
    <path d="M-104 30L130 66" stroke="${INK}" stroke-width="2" stroke-dasharray="3 6" opacity=".55"/>
    <g transform="translate(-104 30)">${pin(INK)}</g>
    <g transform="translate(74 -38)">${pin(SKATE)}</g>
    <g transform="translate(-36 -70) scale(.7)">${pin(SURF)}</g>
    <g transform="translate(130 66) scale(.7)">${pin(SWIM)}</g>
    <g transform="translate(-8 -24) rotate(-21)"><rect x="-44" y="-15" width="88" height="26" fill="${SKATE}" stroke="${INK}" stroke-width="2.5"/>
      <text x="0" y="4" text-anchor="middle" font-family="Archivo" font-weight="800" font-size="14" fill="${INK}">4,92 km</text></g>`;

  const clipboard = `<rect x="-96" y="-122" width="192" height="244" rx="8" fill="${INK}" ${OUTLINE}/>
    <rect x="-80" y="-104" width="160" height="212" fill="${PAPER}"/>
    <rect x="-36" y="-132" width="72" height="30" rx="5" fill="${CONCRETE}" ${OUTLINE}/>
    ${[0, 1, 2, 3, 4].map((r) => `<rect x="-64" y="${-80 + r * 38}" width="22" height="22" fill="${r === 4 ? PAPER : SOCCER}" stroke="${INK}" stroke-width="2.5"/>
      ${r === 4 ? "" : `<path d="M-59 ${-69 + r * 38}l5 5 9-11" fill="none" stroke="${INK}" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>`}
      <rect x="-32" y="${-75 + r * 38}" width="${[92, 70, 84, 60, 76][r]}" height="9" fill="${r === 4 ? LINE : INK}"/>`).join("")}`;

  const sticker = (text, color, w = 120) => `<rect x="${-w / 2}" y="-20" width="${w}" height="40" fill="${color}" stroke="${INK}" stroke-width="3"/>
    <text x="0" y="8" text-anchor="middle" font-family="Archivo" font-weight="900" font-stretch="125%" font-size="21" fill="${INK}">${text}</text>`;

  const shield = `<path d="M0 -120L96 -88V-4C96 58 50 98 0 122C-50 98 -96 58 -96 -4V-88Z" fill="${PAPER}" ${OUTLINE}/>
    <path d="M0 -96L74 -72V-6C74 42 38 74 0 94C-38 74 -74 42 -74 -6V-72Z" fill="${INK}"/>
    <rect x="-30" y="-14" width="60" height="50" rx="5" fill="${SKATE}" ${OUTLINE}/>
    <path d="M-18 -14V-30A18 18 0 0 1 18 -30V-14" fill="none" stroke="${PAPER}" stroke-width="8"/>
    <circle cx="0" cy="6" r="6" fill="${INK}"/><rect x="-3" y="6" width="6" height="16" fill="${INK}"/>`;

  const key = `<circle cx="-46" cy="0" r="24" fill="${SURF}" ${OUTLINE}/><circle cx="-46" cy="0" r="8" fill="${PAPER}" ${OUTLINE}/>
    <path d="M-22 -7H64V7H52V22H40V7H28V18H16V7H-22Z" fill="${SURF}" ${OUTLINE}/>`;

  const token = `<rect x="-78" y="-30" width="156" height="60" rx="4" fill="${PAPER}" ${OUTLINE}/>
    <text x="-64" y="-6" font-family="IBM Plex Mono, monospace" font-weight="600" font-size="13" fill="${INK}">JWT</text>
    <rect x="-64" y="4" width="34" height="8" fill="${SKATE}"/><rect x="-26" y="4" width="46" height="8" fill="${SWIM}"/><rect x="24" y="4" width="40" height="8" fill="${SOCCER}"/>`;

  const bubble = `<path d="M-90 -70H90V40H-10L-50 78V40H-90Z" fill="${PAPER}" ${OUTLINE}/>
    <text x="0" y="22" text-anchor="middle" font-family="Archivo" font-weight="900" font-stretch="125%" font-size="96" fill="${INK}">?</text>`;

  const BODY_FONT = 'font-family="Bricolage Grotesque, sans-serif"';
  const TITLE_FONT = 'font-family="Archivo, sans-serif" font-weight="900" font-stretch="125%"';

  const service = (x, y, w, h, fill, ink, title, lines) => `<g class="lift">
      <rect x="${x - w / 2}" y="${y - h / 2}" width="${w}" height="${h}" rx="4" fill="${fill}" ${OUTLINE}/>
      <text x="${x}" y="${y - h / 2 + 30}" text-anchor="middle" ${TITLE_FONT} font-size="19" fill="${ink}">${title}</text>
      ${lines.map((line, i) => `<text x="${x}" y="${y - h / 2 + 54 + i * 19}" text-anchor="middle" ${BODY_FONT} font-size="15" fill="${ink}">${line}</text>`).join("")}
    </g>`;

  const cylinder = (x, y, w, h, fill, title, lines) => `<g class="lift">
      <path d="M${x - w / 2} ${y - h / 2 + 12}V${y + h / 2 - 12}A${w / 2} 12 0 0 0 ${x + w / 2} ${y + h / 2 - 12}V${y - h / 2 + 12}Z" fill="${fill}" ${OUTLINE}/>
      <ellipse cx="${x}" cy="${y - h / 2 + 12}" rx="${w / 2}" ry="12" fill="${fill}" ${OUTLINE}/>
      <text x="${x}" y="${y + 8}" text-anchor="middle" ${TITLE_FONT} font-size="19" fill="${INK}">${title}</text>
      ${lines.map((line, i) => `<text x="${x}" y="${y + 30 + i * 19}" text-anchor="middle" ${BODY_FONT} font-size="15" fill="${INK}">${line}</text>`).join("")}
    </g>`;

  const cloud = (x, y, fill, title, sub) => `<g transform="translate(${x} ${y})"><g class="lift">
      <path d="M-70 34H70C92 34 99 2 80 -7C84 -36 53 -48 36 -34C26 -58 -17 -60 -26 -31C-53 -41 -75 -19 -65 2C-89 7 -87 34 -70 34Z" fill="${fill}" ${OUTLINE}/>
      <text x="0" y="12" text-anchor="middle" ${TITLE_FONT} font-size="13" fill="${INK}">${title}</text></g>
      <text x="0" y="60" text-anchor="middle" ${BODY_FONT} font-size="15" fill="currentColor">${sub}</text>
    </g>`;

  const pill = (x, y, text) => {
    const w = text.length * 8.4 + 22;
    return `<g><rect x="${x - w / 2}" y="${y - 14}" width="${w}" height="28" rx="14" fill="${PAPER}" stroke="${INK}" stroke-width="2"/>
      <text x="${x}" y="${y + 5}" text-anchor="middle" ${BODY_FONT} font-weight="700" font-size="14" fill="${INK}">${text}</text></g>`;
  };

  const system = () => {
    const arrow = `art-arrow-${uid++}`;
    const wire = (points, dashed = false) => `<polyline points="${points}" fill="none" stroke="${INK}" stroke-width="3" stroke-linejoin="round"${dashed ? ' stroke-dasharray="9 7"' : ""} marker-end="url(#${arrow})"/>`;
    return scene("0 96 1190 534",`<defs><marker id="${arrow}" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="5" markerHeight="5" orient="auto"><path d="M0 0L10 5L0 10Z" fill="${INK}"/></marker></defs>
      <rect x="590" y="122" width="580" height="500" rx="6" fill="rgba(30,30,36,.05)" stroke="${INK}" stroke-width="2.5" stroke-dasharray="10 8"/>
      <rect x="606" y="106" width="420" height="32" fill="${INK}"/>
      <text x="620" y="128" ${TITLE_FONT} font-size="15" fill="${PAPER}">K3D DI HOMELAB</text>
      <text x="800" y="128" ${BODY_FONT} font-size="15" fill="${PAPER}">ArgoCD sync, secret dari Vault</text>
      ${dots(100, 360, 110, SKATE)}
      ${wire("196,360 230,360")}
      ${wire("428,372 444,372")}
      ${wire("562,380 604,380")}
      ${wire("506,322 506,205 884,205")}
      ${wire("792,380 884,380")}
      ${wire("945,322 945,260")}
      ${wire("1015,260 1015,322", true)}
      ${wire("980,438 980,496")}
      ${wire("700,438 700,560 418,560")}
      ${at(100, 352, 0, .58, laptop(adminTable))}
      <text x="100" y="448" text-anchor="middle" ${TITLE_FONT} font-size="19" fill="${INK}">BROWSER</text>
      <text x="100" y="470" text-anchor="middle" ${BODY_FONT} font-size="15" fill="${INK}">admin, coach, pelanggan</text>
      ${cloud(332, 352, PAPER, "CLOUDFLARE", "DNS + proxy")}
      ${service(506, 380, 112, 84, CONCRETE, INK, "CADDY", ["VPS lalu", "WireGuard"])}
      ${service(700, 380, 180, 112, SKATE, INK, "FRONTEND", ["Spring Boot", "Thymeleaf, sesi"])}
      ${service(980, 380, 180, 112, INK, PAPER, "BACKEND", ["REST API", "JWT, aturan bisnis"])}
      ${service(980, 205, 180, 104, SWIM, INK, "MOCKPAY", ["gateway tiruan", "halaman bayar"])}
      ${cylinder(980, 550, 170, 96, SOCCER, "MYSQL 8", ["schema coachbook"])}
      ${service(330, 560, 170, 84, "#ffffff", INK, "GOOGLE", ["OAuth 2.0"])}
      ${pill(213, 328, "HTTPS")}
      ${pill(690, 205, "coachbook-pay: bayar")}
      ${pill(838, 350, "REST + JWT")}
      ${pill(880, 291, "tagihan")}
      ${pill(1090, 291, "webhook HMAC")}
      ${pill(1066, 467, "JPA + Flyway")}
      ${pill(560, 560, "login")}`);
  };

  const scene = (viewBox, body) => `<svg viewBox="${viewBox}" role="img" aria-hidden="true">${body}</svg>`;

  const ART = {
    hero: () => scene("0 0 520 440", `${dots(270, 220, 190, SKATE)}
      ${at(118, 196, -24, 1.18, surfboard)}
      ${at(392, 102, 14, 1, goggles)}
      ${at(268, 214, 6, 1, ticketScreen("TERKONFIRMASI"))}
      ${at(420, 280, -14, 1, whistle)}
      ${at(140, 366, 0, 1, ball)}
      ${at(318, 396, -8, 1, skateboard)}`),
    closing: () => scene("0 0 520 440", `${dots(270, 220, 190, SURF)}
      ${at(84, 236, -26, 1, surfboard)}
      ${at(270, 170, -4, 1.25, bubble)}
      ${at(440, 92, 10, .85, goggles)}
      ${at(440, 300, 12, 1, whistle)}
      ${at(276, 386, 4, 1.05, skateboard)}
      ${at(150, 60, 0, .75, ball)}`),
    customer: () => scene("0 0 300 190", `${dots(150, 95, 86, SKATE)}
      ${at(118, 96, -8, .62, ticketScreen("TERKONFIRMASI"))}
      ${at(214, 128, 10, .55, card)}`),
    coach: () => scene("0 0 300 190", `${dots(150, 95, 86, SOCCER)}
      ${at(130, 100, -4, .82, calendar)}
      ${at(232, 66, 18, .72, whistle)}`),
    admin: () => scene("0 0 300 190", `${dots(150, 95, 86, SWIM)}
      ${at(150, 96, 0, .7, laptop(adminTable))}`),
    demoMaster: () => scene("0 0 460 400", `${dots(230, 200, 180, SURF)}
      ${at(60, 250, -18, .72, surfboard)}
      ${at(240, 170, -3, 1.12, laptop(venueScreen))}
      ${at(372, 316, 8, .78, calendar)}`),
    demoBooking: () => scene("0 0 460 400", `${dots(230, 200, 180, SKATE)}
      ${at(186, 196, -6, 1.12, ticketScreen("TERKONFIRMASI"))}
      ${at(340, 128, 12, .9, card)}
      ${at(330, 330, -10, .9, skateboard)}`),
    system,
    nearest: () => scene("0 0 400 280", `${at(200, 140, -2, 1.08, map)}`),
    tests: () => scene("0 0 340 340", `${dots(170, 170, 150, SOCCER)}
      ${at(160, 176, -4, 1, clipboard)}
      ${at(262, 62, 8, 1, sticker("200+ TEST", SKATE, 150))}`),
    security: () => scene("0 0 340 360", `${dots(170, 180, 150, SWIM)}
      ${at(164, 160, 0, 1, shield)}
      ${at(214, 300, -10, .9, token)}
      ${at(92, 300, -32, .85, key)}`),
  };

  const draw = () => document.querySelectorAll("[data-art]").forEach((el) => {
    const make = ART[el.dataset.art];
    if (make) el.innerHTML = make();
  });
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", draw);
  else draw();
})();
