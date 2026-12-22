const STORAGE_KEYS = {
  buses: "swiftbus_buses_v1",
  bookings: "swiftbus_bookings_v1",
  emails: "swiftbus_emails_v1",
  users: "swiftbus_users_v1",
  session: "swiftbus_session_v1"
};

const DEFAULT_BUSES = [
  {
    busNo: 1,
    ac: true,
    capacity: 12,
    driverName: "Ramesh Kumar",
    from: "Chennai",
    to: "Bengaluru",
    duration: "6h 30m",
    fare: 750
  },
  {
    busNo: 2,
    ac: true,
    capacity: 20,
    driverName: "Suresh Babu",
    from: "Chennai",
    to: "Madurai",
    duration: "8h 00m",
    fare: 850
  },
  {
    busNo: 3,
    ac: false,
    capacity: 16,
    driverName: "Karthik Raja",
    from: "Coimbatore",
    to: "Chennai",
    duration: "9h 15m",
    fare: 500
  }
];

const DEFAULT_USERS = [
  {
    username: "admin",
    password: "admin123",
    role: "ADMIN",
    fullName: "System Administrator",
    phone: "9000000001",
    email: "admin@swiftbus.local"
  },
  {
    username: "user",
    password: "user123",
    role: "USER",
    fullName: "Demo Passenger",
    phone: "9876543210",
    email: "user@swiftbus.local"
  }
];

let state = {
  apiMode: false,
  storageLabel: "Browser Local",
  buses: [],
  bookings: [],
  emails: [],
  users: [],
  currentUser: null,
  authMode: "user",
  selectedSeat: null,
  lastModalBooking: null
};

const todayIso = () => new Date().toISOString().split("T")[0];

async function detectApiServer() {
  if (window.location.protocol === "file:") {
    state.apiMode = false;
    state.storageLabel = "Browser Local";
    return;
  }
  try {
    const res = await fetch("/api/status");
    if (!res.ok) throw new Error("No API");
    const data = await res.json();
    if (data && data.ok) {
      state.apiMode = true;
      state.storageLabel = data.storage.includes("MySQL") ? "MySQL DB (Live)" : "Java Server DB";
    }
  } catch {
    state.apiMode = false;
    state.storageLabel = "Browser Local";
  }
}

async function apiPost(url, payload) {
  const res = await fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8" },
    body: new URLSearchParams(payload).toString()
  });
  const data = await res.json();
  if (!res.ok) {
    throw new Error(data.error || "Request failed");
  }
  return data;
}

function loadLocalState() {
  const savedBuses = localStorage.getItem(STORAGE_KEYS.buses);
  const savedBookings = localStorage.getItem(STORAGE_KEYS.bookings);
  const savedEmails = localStorage.getItem(STORAGE_KEYS.emails);
  const savedUsers = localStorage.getItem(STORAGE_KEYS.users);
  const savedSession = localStorage.getItem(STORAGE_KEYS.session);

  state.buses = savedBuses ? JSON.parse(savedBuses) : [...DEFAULT_BUSES];
  state.bookings = savedBookings ? JSON.parse(savedBookings) : [];
  state.emails = savedEmails ? JSON.parse(savedEmails) : [];
  state.users = savedUsers ? JSON.parse(savedUsers) : [...DEFAULT_USERS];

  if (savedSession) {
    const parsedSession = JSON.parse(savedSession);
    state.currentUser = state.users.find((u) => u.username === parsedSession.username) || parsedSession;
  } else {
    state.currentUser = null;
  }

  if (!savedBuses || !savedUsers) {
    saveLocalState();
  }
}

function saveLocalState() {
  if (!state.apiMode) {
    localStorage.setItem(STORAGE_KEYS.buses, JSON.stringify(state.buses));
    localStorage.setItem(STORAGE_KEYS.bookings, JSON.stringify(state.bookings));
    localStorage.setItem(STORAGE_KEYS.users, JSON.stringify(state.users));
  }
  localStorage.setItem(STORAGE_KEYS.emails, JSON.stringify(state.emails));
  if (state.currentUser) {
    localStorage.setItem(STORAGE_KEYS.session, JSON.stringify(state.currentUser));
  } else {
    localStorage.removeItem(STORAGE_KEYS.session);
  }
}

async function syncFromServer() {
  if (!state.apiMode) return;
  try {
    const busRes = await fetch("/api/buses");
    const busData = await busRes.json();
    state.buses = busData.buses || [];

    if (state.currentUser) {
      const bkUrl = `/api/bookings?username=${encodeURIComponent(state.currentUser.username)}&role=${encodeURIComponent(state.currentUser.role)}`;
      const bkRes = await fetch(bkUrl);
      const bkData = await bkRes.json();
      state.bookings = bkData.bookings || [];

      if (isAdmin()) {
        const usrRes = await fetch("/api/users?role=ADMIN");
        const usrData = await usrRes.json();
        state.users = usrData.users || [];
      }
    } else {
      state.bookings = [];
    }
  } catch (err) {
    showToast("Could not sync with server: " + err.message, true);
  }
}

function isAdmin() {
  return Boolean(state.currentUser && state.currentUser.role === "ADMIN");
}

function getBus(busNo) {
  return state.buses.find((b) => b.busNo === Number(busNo)) || null;
}

function getFilteredBookBuses() {
  const fromFilter = document.getElementById("route-filter-from").value.trim().toLowerCase();
  const toFilter = document.getElementById("route-filter-to").value.trim().toLowerCase();
  return state.buses.filter((b) => {
    const okFrom = !fromFilter || b.from.toLowerCase().includes(fromFilter);
    const okTo = !toFilter || b.to.toLowerCase().includes(toFilter);
    return okFrom && okTo;
  });
}

async function fetchBookedSeatsFor(busNo, date) {
  if (!busNo || !date) return [];
  if (state.apiMode) {
    try {
      const res = await fetch(`/api/seats?busNo=${encodeURIComponent(busNo)}&date=${encodeURIComponent(date)}`);
      const data = await res.json();
      return data.bookedSeats || [];
    } catch {
      return [];
    }
  }
  return state.bookings
    .filter((bk) => bk.busNo === Number(busNo) && bk.date === date)
    .map((bk) => bk.seatNo);
}

function getVisibleBookings() {
  if (!state.currentUser) return [];
  if (isAdmin()) return state.bookings;
  return state.bookings.filter((bk) => (bk.bookedBy || "guest") === state.currentUser.username);
}

function getVisibleEmails() {
  if (!state.currentUser) return [];
  if (isAdmin()) return state.emails;
  return state.emails.filter((em) => em.ownerUsername === state.currentUser.username);
}

function generateBookingNumber() {
  let maxNum = 1000;
  for (const bk of state.bookings) {
    if (bk.bookingNumber && bk.bookingNumber.startsWith("BK")) {
      const parsed = Number.parseInt(bk.bookingNumber.slice(2), 10);
      if (!Number.isNaN(parsed) && parsed > maxNum) {
        maxNum = parsed;
      }
    }
  }
  return `BK${maxNum + 1}`;
}

function formatDisplayDate(isoDate) {
  if (!isoDate) return "";
  const [y, m, d] = isoDate.split("-");
  return `${d}/${m}/${y}`;
}

function showToast(message, isError = false) {
  const toast = document.getElementById("toast");
  toast.textContent = message;
  toast.className = isError ? "toast error" : "toast";
  toast.hidden = false;
  clearTimeout(showToast.timer);
  showToast.timer = setTimeout(() => {
    toast.hidden = true;
  }, 4500);
}

function setFormError(elementId, message) {
  const el = document.getElementById(elementId);
  if (!message) {
    el.hidden = true;
    el.textContent = "";
    return;
  }
  el.textContent = message;
  el.hidden = false;
}

function setAuthMode(mode) {
  state.authMode = mode;
  document.querySelectorAll(".auth-mode-btn").forEach((btn) => {
    const active = btn.dataset.authMode === mode;
    btn.classList.toggle("active", active);
    btn.setAttribute("aria-selected", String(active));
  });

  setFormError("login-error", "");
  setFormError("register-error", "");

  const loginForm = document.getElementById("login-form");
  const registerForm = document.getElementById("register-form");

  if (mode === "register") {
    loginForm.hidden = true;
    registerForm.hidden = false;
    return;
  }

  loginForm.hidden = false;
  registerForm.hidden = true;

  const isAdminMode = mode === "admin";
  document.getElementById("login-username-label").textContent = isAdminMode ? "Admin Username" : "User Username";
  document.getElementById("login-submit-btn").textContent = isAdminMode ? "Login as Admin" : "Login as User";
  document.getElementById("demo-hint-text").innerHTML = isAdminMode
    ? "Demo Admin: <strong>admin</strong> / <strong>admin123</strong>"
    : "Demo User: <strong>user</strong> / <strong>user123</strong>";
}

async function handleLoginSubmit(event) {
  event.preventDefault();
  setFormError("login-error", "");

  const username = document.getElementById("login-username").value.trim().toLowerCase();
  const password = document.getElementById("login-password").value;
  const requiredRole = state.authMode === "admin" ? "ADMIN" : "USER";

  if (!username || !password) {
    setFormError("login-error", "Please enter both username and password.");
    return;
  }

  if (state.apiMode) {
    try {
      const data = await apiPost("/api/login", { username, password, role: requiredRole });
      state.currentUser = data.user;
    } catch (err) {
      setFormError("login-error", err.message);
      return;
    }
  } else {
    const found = state.users.find(
      (u) => u.username.toLowerCase() === username && u.password === password && u.role === requiredRole
    );
    if (!found) {
      const roleLabel = requiredRole === "ADMIN" ? "Admin" : "User";
      setFormError("login-error", `Invalid ${roleLabel} credentials. Please check your username, password, and login tab.`);
      return;
    }
    state.currentUser = found;
  }

  state.selectedSeat = null;
  saveLocalState();
  await syncFromServer();
  event.target.reset();
  prefillPassengerFromUser();
  await renderAll();
  showToast(`Signed in as ${state.currentUser.fullName} (${state.currentUser.role}).`);
}

async function handleRegisterSubmit(event) {
  event.preventDefault();
  setFormError("register-error", "");

  const username = document.getElementById("reg-username").value.trim().toLowerCase();
  const password = document.getElementById("reg-password").value;
  const fullName = document.getElementById("reg-fullname").value.trim();
  const phone = document.getElementById("reg-phone").value.trim();
  const email = document.getElementById("reg-email").value.trim();

  if (!username || username.length < 3) {
    setFormError("register-error", "Username must be at least 3 characters.");
    return;
  }
  if (!password || password.length < 4) {
    setFormError("register-error", "Password must be at least 4 characters.");
    return;
  }
  if (!fullName) {
    setFormError("register-error", "Full name is required.");
    return;
  }
  if (!/^[0-9+\-\s]{7,15}$/.test(phone)) {
    setFormError("register-error", "Enter a valid phone number (7-15 digits).");
    return;
  }
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    setFormError("register-error", "Enter a valid email address.");
    return;
  }

  if (state.apiMode) {
    try {
      const data = await apiPost("/api/register", { username, password, fullName, phone, email });
      state.currentUser = data.user;
    } catch (err) {
      setFormError("register-error", err.message);
      return;
    }
  } else {
    if (state.users.some((u) => u.username.toLowerCase() === username)) {
      setFormError("register-error", `Username "${username}" is already taken.`);
      return;
    }
    const newUser = { username, password, role: "USER", fullName, phone, email };
    state.users.push(newUser);
    state.currentUser = newUser;
  }

  saveLocalState();
  await syncFromServer();
  event.target.reset();
  prefillPassengerFromUser();
  await renderAll();
  showToast(`Account created and signed in as ${fullName}!`);
}

function prefillPassengerFromUser() {
  if (!state.currentUser) return;
  document.getElementById("passenger-name").value = state.currentUser.fullName || "";
  document.getElementById("passenger-phone").value = state.currentUser.phone || "";
  document.getElementById("passenger-email").value = state.currentUser.email || "";
}

async function logout() {
  state.currentUser = null;
  state.selectedSeat = null;
  saveLocalState();
  await renderAll();
}

function switchTab(tabName) {
  document.querySelectorAll(".tab-btn").forEach((btn) => {
    const active = btn.dataset.tab === tabName;
    btn.classList.toggle("active", active);
    btn.setAttribute("aria-selected", String(active));
  });
  document.querySelectorAll(".tab-panel").forEach((panel) => {
    const active = panel.id === `tab-${tabName}`;
    panel.classList.toggle("active", active);
    panel.hidden = !active;
  });
}

function renderAuthView() {
  const authScreen = document.getElementById("auth-screen");
  const appShell = document.getElementById("app-shell");
  const sessionPill = document.getElementById("session-pill");

  document.getElementById("storage-mode-badge").textContent = state.storageLabel;
  document.getElementById("reset-demo-btn").hidden = state.apiMode;

  if (!state.currentUser) {
    authScreen.hidden = false;
    appShell.hidden = true;
    sessionPill.hidden = true;
    return;
  }

  authScreen.hidden = true;
  appShell.hidden = false;
  sessionPill.hidden = false;

  const badge = document.getElementById("session-role-badge");
  badge.textContent = state.currentUser.role;
  badge.className = isAdmin() ? "badge badge-success" : "badge badge-info";
  document.getElementById("session-username").textContent = state.currentUser.username;

  document.getElementById("bookings-tab-label").textContent = isAdmin() ? "All Bookings" : "My Bookings";
  document.getElementById("bookings-panel-heading").textContent = isAdmin()
    ? "Manage & Cancel All Bookings (Admin)"
    : "My Bookings & Cancellation";
  document.getElementById("buses-tab-label").textContent = isAdmin() ? "Buses & Add Bus" : "Buses & Routes";
  document.getElementById("emails-panel-heading").textContent = isAdmin()
    ? "All Confirmation & Cancellation Emails"
    : "My Confirmation Emails";

  document.getElementById("admin-bus-panel").hidden = !isAdmin();
  document.getElementById("user-bus-notice").hidden = isAdmin();
}

function renderStats() {
  document.getElementById("stat-buses").textContent = state.buses.length;
  document.getElementById("stat-bookings").textContent = state.currentUser ? getVisibleBookings().length : state.bookings.length;
  document.getElementById("stat-emails").textContent = state.currentUser ? getVisibleEmails().length : state.emails.length;
}

function renderBusSelects() {
  const bookSelect = document.getElementById("book-bus");
  const prevBook = bookSelect.value;
  const filteredBuses = getFilteredBookBuses();

  bookSelect.innerHTML = "";
  if (filteredBuses.length === 0) {
    const opt = document.createElement("option");
    opt.value = "";
    opt.textContent = "No buses match this route";
    bookSelect.appendChild(opt);
  } else {
    for (const b of filteredBuses) {
      const opt = document.createElement("option");
      opt.value = b.busNo;
      opt.textContent = `Bus #${b.busNo} — ${b.from} → ${b.to} (${b.ac ? "AC" : "Non-AC"}, Rs. ${b.fare})`;
      bookSelect.appendChild(opt);
    }
    if (prevBook && filteredBuses.some((b) => String(b.busNo) === String(prevBook))) {
      bookSelect.value = prevBook;
    }
  }

  const checkSelect = document.getElementById("check-bus");
  const prevCheck = checkSelect.value;
  checkSelect.innerHTML = "";
  for (const b of state.buses) {
    const opt = document.createElement("option");
    opt.value = b.busNo;
    opt.textContent = `Bus #${b.busNo} — ${b.from} → ${b.to} (${b.ac ? "AC" : "Non-AC"}, Rs. ${b.fare})`;
    checkSelect.appendChild(opt);
  }
  if (prevCheck && getBus(prevCheck)) {
    checkSelect.value = prevCheck;
  }
}

function renderBusMeta(targetId, bus) {
  const el = document.getElementById(targetId);
  if (!bus) {
    el.innerHTML = "<span>No bus matches your filter.</span>";
    return;
  }
  el.innerHTML = `
    <span><strong>Route:</strong> ${escapeHtml(bus.from)} → ${escapeHtml(bus.to)}</span>
    <span><strong>Duration:</strong> ${escapeHtml(bus.duration)}</span>
    <span><strong>Driver:</strong> ${escapeHtml(bus.driverName)}</span>
    <span><strong>Coach:</strong> ${bus.ac ? "AC" : "Non-AC"}</span>
    <span><strong>Fare:</strong> Rs. ${bus.fare}</span>
  `;
}

async function renderSeatMap(containerId, bus, date, options = {}) {
  const container = document.getElementById(containerId);
  container.innerHTML = "";
  if (!bus || !date) {
    if (options.badgeId) {
      document.getElementById(options.badgeId).textContent = "0 / 0 available";
    }
    return [];
  }

  const booked = await fetchBookedSeatsFor(bus.busNo, date);
  const available = bus.capacity - booked.length;

  if (options.badgeId) {
    document.getElementById(options.badgeId).textContent = `${available} / ${bus.capacity} available`;
  }

  for (let seat = 1; seat <= bus.capacity; seat++) {
    if ((seat - 1) % 4 === 2) {
      const aisle = document.createElement("div");
      aisle.className = "seat-aisle";
      aisle.setAttribute("aria-hidden", "true");
      container.appendChild(aisle);
    }

    const isBooked = booked.includes(seat);
    const isSelected = options.interactive && state.selectedSeat === seat && !isBooked;
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "seat-btn" + (isBooked ? " booked" : "") + (isSelected ? " selected" : "");
    btn.textContent = String(seat).padStart(2, "0");
    btn.disabled = isBooked;
    btn.title = isBooked ? `Seat ${seat} (Booked)` : `Seat ${seat} (Available)`;

    btn.addEventListener("click", async () => {
      if (options.interactive) {
        state.selectedSeat = seat;
        updateSelectedSeatBadge();
        await renderBookSection();
      } else if (options.jumpToBook) {
        document.getElementById("route-filter-from").value = "";
        document.getElementById("route-filter-to").value = "";
        renderBusSelects();
        document.getElementById("book-bus").value = bus.busNo;
        document.getElementById("book-date").value = date;
        state.selectedSeat = seat;
        updateSelectedSeatBadge();
        await renderBookSection();
        switchTab("book");
      }
    });

    container.appendChild(btn);
  }
  return booked;
}

function updateSelectedSeatBadge() {
  const pill = document.getElementById("selected-seat-pill");
  if (state.selectedSeat) {
    pill.textContent = `Seat #${String(state.selectedSeat).padStart(2, "0")} selected`;
    pill.className = "badge badge-info";
  } else {
    pill.textContent = "No seat selected";
    pill.className = "badge badge-neutral";
  }
}

async function renderBookSection() {
  const busNo = Number(document.getElementById("book-bus").value);
  const date = document.getElementById("book-date").value;
  const bus = getBus(busNo);

  document.getElementById("book-fare-amount").textContent = bus ? `Rs. ${bus.fare}` : "Rs. 0";
  document.getElementById("confirm-booking-btn").textContent = bus
    ? `Confirm Booking (Rs. ${bus.fare}) & Send Email`
    : "Confirm Booking & Send Email";

  renderBusMeta("book-bus-meta", bus);
  const booked = await renderSeatMap("book-seat-map", bus, date, {
    interactive: true,
    badgeId: "book-availability-badge"
  });

  if (state.selectedSeat && (!bus || state.selectedSeat > bus.capacity || booked.includes(state.selectedSeat))) {
    state.selectedSeat = null;
    updateSelectedSeatBadge();
  }
}

async function renderCheckSeatsSection() {
  const busNo = Number(document.getElementById("check-bus").value);
  const date = document.getElementById("check-date").value;
  const bus = getBus(busNo);
  renderBusMeta("check-bus-meta", bus);
  await renderSeatMap("check-seat-map", bus, date, {
    interactive: false,
    jumpToBook: true,
    badgeId: "check-availability-badge"
  });
}

function renderBookingsTable() {
  const tbody = document.getElementById("bookings-table-body");
  const filter = document.getElementById("booking-search").value.trim().toLowerCase();

  const rows = getVisibleBookings().filter((bk) => {
    const bus = getBus(bk.busNo);
    const route = bus ? `${bus.from} ${bus.to}` : "";
    const haystack = `${bk.bookingNumber} ${bk.passenger.name} ${bk.passenger.email} ${bk.busNo} ${route} ${bk.date} ${bk.bookedBy || ""}`.toLowerCase();
    return haystack.includes(filter);
  });

  if (rows.length === 0) {
    tbody.innerHTML = `<tr><td colspan="8" class="empty-state">No matching bookings found.</td></tr>`;
    return;
  }

  tbody.innerHTML = "";
  for (const bk of rows) {
    const bus = getBus(bk.busNo);
    const tr = document.createElement("tr");
    tr.innerHTML = `
      <td><strong>${escapeHtml(bk.bookingNumber)}</strong></td>
      <td>${formatDisplayDate(bk.date)}</td>
      <td>
        <div><strong>Bus #${bk.busNo}</strong></div>
        <small>${bus ? `${escapeHtml(bus.from)} → ${escapeHtml(bus.to)} (${escapeHtml(bus.duration)})` : "Route N/A"}</small>
      </td>
      <td>
        <div>Seat ${String(bk.seatNo).padStart(2, "0")}</div>
        <small>${bus ? `Rs. ${bus.fare}` : ""}</small>
      </td>
      <td>
        <div>${escapeHtml(bk.passenger.name)}</div>
        <small>${bk.passenger.age} yrs, ${escapeHtml(bk.passenger.gender)}</small>
      </td>
      <td>
        <div>${escapeHtml(bk.passenger.phone)}</div>
        <small>${escapeHtml(bk.passenger.email)}</small>
      </td>
      <td><span class="badge badge-neutral">${escapeHtml(bk.bookedBy || "guest")}</span></td>
      <td>
        <div class="action-cell">
          <button class="btn btn-outline btn-sm" type="button" data-print="${escapeHtml(bk.bookingNumber)}">Print</button>
          <button class="btn btn-danger btn-sm" type="button" data-cancel="${escapeHtml(bk.bookingNumber)}">Cancel</button>
        </div>
      </td>
    `;
    tr.querySelector("[data-print]").addEventListener("click", () => printBookingTicket(bk));
    tr.querySelector("[data-cancel]").addEventListener("click", () => cancelBookingByNumber(bk.bookingNumber));
    tbody.appendChild(tr);
  }
}

function renderBusesList() {
  const container = document.getElementById("buses-list");
  const filter = document.getElementById("fleet-route-search").value.trim().toLowerCase();
  const visible = state.buses.filter((b) => {
    const text = `${b.busNo} ${b.from} ${b.to} ${b.driverName}`.toLowerCase();
    return text.includes(filter);
  });

  if (visible.length === 0) {
    container.innerHTML = `<p class="empty-state">No buses match your search.</p>`;
    return;
  }

  container.innerHTML = "";
  for (const b of visible) {
    const item = document.createElement("div");
    item.className = "bus-item";
    item.innerHTML = `
      <div class="bus-item-top">
        <strong>Bus #${b.busNo} — ${escapeHtml(b.from)} → ${escapeHtml(b.to)}</strong>
        <span class="badge ${b.ac ? "badge-info" : "badge-neutral"}">${b.ac ? "AC" : "Non-AC"} · Rs. ${b.fare}</span>
      </div>
      <div>Driver: <strong>${escapeHtml(b.driverName)}</strong> | Duration: <strong>${escapeHtml(b.duration)}</strong> | Capacity: <strong>${b.capacity} seats</strong></div>
    `;
    container.appendChild(item);
  }
}

function renderAdminUsersList() {
  const container = document.getElementById("admin-users-list");
  if (!isAdmin()) {
    container.innerHTML = "";
    return;
  }
  container.innerHTML = "";
  for (const u of state.users) {
    const row = document.createElement("div");
    row.className = "user-mini-row";
    row.innerHTML = `
      <div>
        <strong>${escapeHtml(u.username)}</strong> — ${escapeHtml(u.fullName)}
        <br /><small>${escapeHtml(u.email)}</small>
      </div>
      <span class="badge ${u.role === "ADMIN" ? "badge-success" : "badge-info"}">${u.role}</span>
    `;
    container.appendChild(row);
  }
}

function renderEmailsList() {
  const container = document.getElementById("emails-list");
  const visible = getVisibleEmails();
  if (visible.length === 0) {
    container.innerHTML = `<p class="empty-state">No confirmation emails yet. Book or cancel a ticket to generate one.</p>`;
    return;
  }

  container.innerHTML = "";
  for (const email of visible) {
    const item = document.createElement("div");
    item.className = "email-item";
    item.innerHTML = `
      <div class="email-item-top">
        <strong>${escapeHtml(email.subject)}</strong>
        <span class="badge badge-neutral">${escapeHtml(email.timestamp)}</span>
      </div>
      <div>To: <strong>${escapeHtml(email.to)}</strong></div>
      <pre class="email-preview-body">${escapeHtml(email.body)}</pre>
    `;
    container.appendChild(item);
  }
}

function printBookingTicket(booking) {
  const bus = getBus(booking.busNo);
  const sheet = document.getElementById("print-ticket-sheet");
  sheet.innerHTML = `
    <div class="ticket-print-header">
      <div>
        <h2 style="margin:0;">SwiftBus E-Ticket</h2>
        <small>Booking Reference: <strong>${escapeHtml(booking.bookingNumber)}</strong></small>
      </div>
      <div><strong>CONFIRMED</strong></div>
    </div>
    <div class="ticket-print-grid">
      <div><strong>Passenger:</strong> ${escapeHtml(booking.passenger.name)}</div>
      <div><strong>Age / Gender:</strong> ${booking.passenger.age} / ${escapeHtml(booking.passenger.gender)}</div>
      <div><strong>Phone:</strong> ${escapeHtml(booking.passenger.phone)}</div>
      <div><strong>Email:</strong> ${escapeHtml(booking.passenger.email)}</div>
      <div><strong>Travel Date:</strong> ${formatDisplayDate(booking.date)}</div>
      <div><strong>Seat No:</strong> Seat ${String(booking.seatNo).padStart(2, "0")}</div>
      <div><strong>Bus No:</strong> #${booking.busNo} (${bus ? (bus.ac ? "AC" : "Non-AC") : "N/A"})</div>
      <div><strong>Route:</strong> ${bus ? `${escapeHtml(bus.from)} → ${escapeHtml(bus.to)}` : "N/A"}</div>
      <div><strong>Duration:</strong> ${bus ? escapeHtml(bus.duration) : "N/A"}</div>
      <div><strong>Driver:</strong> ${bus ? escapeHtml(bus.driverName) : "N/A"}</div>
      <div><strong>Total Fare:</strong> ${bus ? `Rs. ${bus.fare}` : "N/A"}</div>
      <div><strong>Booked By:</strong> ${escapeHtml(booking.bookedBy || "guest")}</div>
    </div>
  `;
  window.print();
}

function recordEmail(to, subject, body, ownerUsername, bookingForPrint = null, openModal = true) {
  const timestamp = new Date().toLocaleString();
  const entry = { to, subject, body, timestamp, ownerUsername };
  state.emails.unshift(entry);
  saveLocalState();
  renderStats();
  renderEmailsList();

  if (openModal) {
    state.lastModalBooking = bookingForPrint;
    document.getElementById("modal-subject").textContent = subject;
    document.getElementById("modal-recipient").textContent = `Sent to: ${to} at ${timestamp}`;
    document.getElementById("modal-body").textContent = body;
    document.getElementById("modal-print-btn").hidden = !bookingForPrint;
    document.getElementById("email-modal").hidden = false;
  }
}

async function handleBookingSubmit(event) {
  event.preventDefault();
  setFormError("booking-form-error", "");

  if (!state.currentUser) {
    setFormError("booking-form-error", "Please sign in first.");
    return;
  }

  const busNo = Number(document.getElementById("book-bus").value);
  const date = document.getElementById("book-date").value;
  const bus = getBus(busNo);

  if (!bus) {
    setFormError("booking-form-error", "Please select a valid bus.");
    return;
  }
  if (!date) {
    setFormError("booking-form-error", "Please select a travel date.");
    return;
  }
  if (!state.selectedSeat) {
    setFormError("booking-form-error", "Please choose an available seat from the seat map.");
    return;
  }

  const name = document.getElementById("passenger-name").value.trim();
  const age = Number(document.getElementById("passenger-age").value);
  const gender = document.getElementById("passenger-gender").value;
  const phone = document.getElementById("passenger-phone").value.trim();
  const email = document.getElementById("passenger-email").value.trim();

  if (!name) {
    setFormError("booking-form-error", "Passenger name is required.");
    return;
  }
  if (!Number.isInteger(age) || age < 1 || age > 120) {
    setFormError("booking-form-error", "Age must be a whole number between 1 and 120.");
    return;
  }
  if (!gender) {
    setFormError("booking-form-error", "Please select a gender.");
    return;
  }
  if (!/^[0-9+\-\s]{7,15}$/.test(phone)) {
    setFormError("booking-form-error", "Enter a valid phone number (7-15 digits).");
    return;
  }
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    setFormError("booking-form-error", "Enter a valid email address.");
    return;
  }

  let booking;
  let body;

  if (state.apiMode) {
    try {
      const data = await apiPost("/api/bookings", {
        busNo,
        seatNo: state.selectedSeat,
        date,
        name,
        age,
        gender,
        phone,
        email,
        bookedBy: state.currentUser.username
      });
      booking = data.booking;
      body = data.emailBody;
      await syncFromServer();
    } catch (err) {
      setFormError("booking-form-error", err.message);
      await renderBookSection();
      return;
    }
  } else {
    const booked = await fetchBookedSeatsFor(busNo, date);
    if (booked.includes(state.selectedSeat)) {
      setFormError("booking-form-error", `Seat ${state.selectedSeat} is already booked on this date.`);
      await renderBookSection();
      return;
    }

    booking = {
      bookingNumber: generateBookingNumber(),
      busNo,
      seatNo: state.selectedSeat,
      date,
      bookedBy: state.currentUser.username,
      passenger: { name, age, gender, phone, email }
    };

    state.bookings.push(booking);
    body = [
      `Hello ${name},`,
      "",
      "Your bus reservation is CONFIRMED:",
      `  Booking Number : ${booking.bookingNumber}`,
      `  Travel Date    : ${formatDisplayDate(date)}`,
      `  Bus No         : ${bus.busNo} (${bus.ac ? "AC" : "Non-AC"})`,
      `  Seat Number    : ${booking.seatNo}`,
      `  Route          : ${bus.from} -> ${bus.to}`,
      `  Duration       : ${bus.duration}`,
      `  Ticket Fare    : Rs. ${bus.fare}`,
      `  Driver Name    : ${bus.driverName}`,
      `  Passenger      : ${name} (${age}, ${gender})`,
      `  Phone          : ${phone}`,
      "",
      "Thank you for travelling with SwiftBus!"
    ].join("\n");
  }

  state.selectedSeat = null;
  saveLocalState();
  recordEmail(email, `Bus Ticket Confirmed - ${booking.bookingNumber}`, body, state.currentUser.username, booking, true);
  event.target.reset();
  prefillPassengerFromUser();
  await renderAll();
  showToast(`Booking ${booking.bookingNumber} confirmed!`);
}

async function cancelBookingByNumber(rawNumber) {
  setFormError("cancel-form-error", "");
  const code = rawNumber.trim().toUpperCase();

  let cancelled;
  let body;

  if (state.apiMode) {
    try {
      const data = await apiPost("/api/bookings/cancel", {
        bookingNumber: code,
        username: state.currentUser.username,
        role: state.currentUser.role
      });
      cancelled = data.cancelled;
      body = data.emailBody;
      await syncFromServer();
    } catch (err) {
      setFormError("cancel-form-error", err.message);
      return;
    }
  } else {
    const index = state.bookings.findIndex((bk) => bk.bookingNumber.toUpperCase() === code);
    if (index === -1) {
      setFormError("cancel-form-error", `No booking found with number "${rawNumber}".`);
      return;
    }

    const target = state.bookings[index];
    if (!isAdmin() && (target.bookedBy || "guest") !== state.currentUser.username) {
      setFormError("cancel-form-error", "Permission denied: you can only cancel bookings made under your account.");
      return;
    }

    [cancelled] = state.bookings.splice(index, 1);
    const bus = getBus(cancelled.busNo);
    body = [
      `Hello ${cancelled.passenger.name},`,
      "",
      "Your bus reservation has been CANCELLED:",
      `  Booking Number : ${cancelled.bookingNumber}`,
      `  Travel Date    : ${formatDisplayDate(cancelled.date)}`,
      `  Bus No         : ${cancelled.busNo}`,
      `  Seat Number    : ${cancelled.seatNo}`,
      `  Route          : ${bus ? `${bus.from} -> ${bus.to}` : "N/A"}`,
      "",
      "Your seat has been released."
    ].join("\n");
  }

  saveLocalState();
  recordEmail(
    cancelled.passenger.email,
    `Bus Ticket Cancelled - ${cancelled.bookingNumber}`,
    body,
    cancelled.bookedBy || state.currentUser.username,
    null,
    true
  );
  await renderAll();
  showToast(`Booking ${cancelled.bookingNumber} cancelled and seat ${cancelled.seatNo} released.`);
}

async function handleAddBusSubmit(event) {
  event.preventDefault();
  setFormError("bus-form-error", "");

  if (!isAdmin()) {
    setFormError("bus-form-error", "Only administrators can add buses.");
    return;
  }

  const busNo = Number(document.getElementById("new-bus-no").value);
  const capacity = Number(document.getElementById("new-bus-capacity").value);
  const ac = document.getElementById("new-bus-ac").value === "true";
  const fare = Number(document.getElementById("new-bus-fare").value);
  const driverName = document.getElementById("new-bus-driver").value.trim();
  const from = document.getElementById("new-bus-from").value.trim();
  const to = document.getElementById("new-bus-to").value.trim();
  const duration = document.getElementById("new-bus-duration").value.trim();

  if (!Number.isInteger(busNo) || busNo < 1) {
    setFormError("bus-form-error", "Bus number must be a positive whole number.");
    return;
  }
  if (!Number.isInteger(capacity) || capacity < 1 || capacity > 60) {
    setFormError("bus-form-error", "Capacity must be between 1 and 60 seats.");
    return;
  }
  if (!Number.isInteger(fare) || fare < 1) {
    setFormError("bus-form-error", "Ticket fare must be a positive number.");
    return;
  }
  if (!driverName || !from || !to || !duration) {
    setFormError("bus-form-error", "Driver name, origin, destination, and duration are required.");
    return;
  }

  if (state.apiMode) {
    try {
      await apiPost("/api/buses", {
        actorRole: state.currentUser.role,
        busNo,
        ac,
        capacity,
        fare,
        driverName,
        from,
        to,
        duration
      });
      await syncFromServer();
    } catch (err) {
      setFormError("bus-form-error", err.message);
      return;
    }
  } else {
    if (getBus(busNo)) {
      setFormError("bus-form-error", `Bus #${busNo} already exists.`);
      return;
    }
    state.buses.push({ busNo, ac, capacity, driverName, from, to, duration, fare });
    state.buses.sort((a, b) => a.busNo - b.busNo);
    saveLocalState();
  }

  event.target.reset();
  document.getElementById("new-bus-fare").value = "750";
  await renderAll();
  showToast(`Bus #${busNo} (${from} → ${to}) added to fleet!`);
}

function escapeHtml(value) {
  return String(value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

async function renderAll() {
  renderAuthView();
  renderStats();
  if (!state.currentUser) {
    return;
  }
  renderBusSelects();
  await renderBookSection();
  await renderCheckSeatsSection();
  renderBookingsTable();
  renderBusesList();
  renderAdminUsersList();
  renderEmailsList();
}

document.addEventListener("DOMContentLoaded", async () => {
  await detectApiServer();
  loadLocalState();
  await syncFromServer();

  const defaultDate = todayIso();
  document.getElementById("book-date").value = defaultDate;
  document.getElementById("check-date").value = defaultDate;

  setAuthMode("user");
  prefillPassengerFromUser();
  await renderAll();

  document.querySelectorAll(".auth-mode-btn").forEach((btn) => {
    btn.addEventListener("click", () => setAuthMode(btn.dataset.authMode));
  });

  document.getElementById("fill-demo-btn").addEventListener("click", () => {
    const isAdminMode = state.authMode === "admin";
    document.getElementById("login-username").value = isAdminMode ? "admin" : "user";
    document.getElementById("login-password").value = isAdminMode ? "admin123" : "user123";
  });

  document.getElementById("login-form").addEventListener("submit", handleLoginSubmit);
  document.getElementById("register-form").addEventListener("submit", handleRegisterSubmit);
  document.getElementById("logout-btn").addEventListener("click", logout);

  document.querySelectorAll(".tab-btn").forEach((btn) => {
    btn.addEventListener("click", () => switchTab(btn.dataset.tab));
  });

  document.getElementById("route-filter-from").addEventListener("input", async () => {
    renderBusSelects();
    await renderBookSection();
  });
  document.getElementById("route-filter-to").addEventListener("input", async () => {
    renderBusSelects();
    await renderBookSection();
  });

  document.getElementById("book-bus").addEventListener("change", renderBookSection);
  document.getElementById("book-date").addEventListener("change", renderBookSection);
  document.getElementById("check-bus").addEventListener("change", renderCheckSeatsSection);
  document.getElementById("check-date").addEventListener("change", renderCheckSeatsSection);

  document.getElementById("booking-form").addEventListener("submit", handleBookingSubmit);
  document.getElementById("add-bus-form").addEventListener("submit", handleAddBusSubmit);

  document.getElementById("quick-cancel-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const input = document.getElementById("quick-cancel-id");
    if (!input.value.trim()) {
      setFormError("cancel-form-error", "Please enter a booking number to cancel.");
      return;
    }
    await cancelBookingByNumber(input.value);
    input.value = "";
  });

  document.getElementById("booking-search").addEventListener("input", renderBookingsTable);
  document.getElementById("fleet-route-search").addEventListener("input", renderBusesList);

  document.getElementById("modal-print-btn").addEventListener("click", () => {
    if (state.lastModalBooking) {
      printBookingTicket(state.lastModalBooking);
    }
  });

  document.getElementById("close-modal-btn").addEventListener("click", () => {
    document.getElementById("email-modal").hidden = true;
  });

  document.getElementById("email-modal").addEventListener("click", (e) => {
    if (e.target.id === "email-modal") {
      document.getElementById("email-modal").hidden = true;
    }
  });

  document.getElementById("reset-demo-btn").addEventListener("click", async () => {
    localStorage.removeItem(STORAGE_KEYS.buses);
    localStorage.removeItem(STORAGE_KEYS.bookings);
    localStorage.removeItem(STORAGE_KEYS.emails);
    localStorage.removeItem(STORAGE_KEYS.users);
    localStorage.removeItem(STORAGE_KEYS.session);
    state.selectedSeat = null;
    loadLocalState();
    setAuthMode("user");
    await renderAll();
    showToast("Demo data reset.");
  });
});
