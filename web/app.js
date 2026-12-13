/**
 * SmartParking - giao diện SPA (Single Page Application) viết bằng JavaScript thuần, không framework.
 *
 * Luồng chung: người dùng thao tác => hàm trong `actions` / `forms` => gọi REST API `/api/...` bằng api()
 * => backend Java trả JSON {ok, data | error} => hàm render...() vẽ lại vùng #view.
 * Định tuyến theo phần "#/" của URL (vd #/gate), mỗi màn hình khai báo trong VIEWS kèm quyền cần có.
 *
 * Bảo mật phía giao diện:
 *  - Mọi chuỗi từ máy chủ đều qua esc() trước khi chèn vào HTML => chống XSS.
 *  - Không dùng onclick inline (CSP của máy chủ chặn script inline) => dùng event delegation theo data-action / data-form.
 *  - Việc ẩn menu theo quyền chỉ để tiện dùng; quyền thật sự được kiểm tra ở backend.
 */
'use strict';

/** Trạng thái dùng chung của giao diện. */
const state = { user: null, passFilter: 'PENDING', sessionTab: 'parked', lastTicket: null, checkout: null };
/** Viết tắt của querySelector. */
const $ = (sel, root = document) => root.querySelector(sel);
/** @returns {HTMLElement} vùng nội dung chính của trang */
const view = () => $('#view');

// ---------------- Tiện ích ----------------

/**
 * Thoát ký tự đặc biệt HTML để chèn an toàn vào innerHTML (chống XSS).
 * @param {*} v giá trị bất kỳ (null/undefined => chuỗi rỗng)
 * @returns {string} chuỗi đã thoát
 */
function esc(v) {
  return String(v ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}
/** @returns {string} số tiền định dạng Việt Nam, vd "70.000đ" */
const money = n => (Number(n) || 0).toLocaleString('vi-VN') + 'đ';
/** @returns {string} "yyyy-MM-dd..." => "dd/MM/yyyy" */
const fmtDate = d => (d ? d.substring(0, 10).split('-').reverse().join('/') : '—');
/** @returns {string} "yyyy-MM-ddTHH:mm..." => "HH:mm dd/MM/yyyy" */
const fmtTime = d => (d ? `${d.substring(11, 16)} ${fmtDate(d)}` : '—');
/** @returns {boolean} người dùng hiện tại có quyền perm không */
const can = perm => !!state.user && state.user.permissions.includes(perm);
/**
 * Đổi số phút thành chuỗi dễ đọc.
 * @param {number} min số phút
 * @returns {string} vd "1 ngày 2 giờ 5 phút"
 */
function duration(min) {
  const m = Number(min) || 0;
  const d = Math.floor(m / 1440), h = Math.floor((m % 1440) / 60), mm = m % 60;
  return [d ? `${d} ngày` : '', h ? `${h} giờ` : '', `${mm} phút`].filter(Boolean).join(' ');
}
/** @returns {string} HTML hiển thị biển số dạng thẻ */
const plate = p => `<span class="plate">${esc(p)}</span>`;

/**
 * Gọi REST API của backend. Dữ liệu gửi dạng application/x-www-form-urlencoded, cookie phiên tự đính kèm.
 * Gặp lỗi 401 khi đang đăng nhập (phiên hết hạn / bị khóa) thì tự quay về trạng thái Khách.
 * @param {string} method GET | POST | DELETE
 * @param {string} url đường dẫn API, vd "/api/slots"
 * @param {Object} [data] tham số gửi kèm
 * @returns {Promise<*>} trường "data" của phản hồi
 * @throws {Error} với thông báo tiếng Việt từ máy chủ khi ok = false
 */
async function api(method, url, data) {
  const opt = { method, headers: {}, credentials: 'same-origin' };
  if (data) {
    opt.headers['Content-Type'] = 'application/x-www-form-urlencoded;charset=UTF-8';
    opt.body = new URLSearchParams(data);
  }
  const res = await fetch(url, opt);
  const json = await res.json().catch(() => ({ ok: false, error: 'Phản hồi không hợp lệ từ máy chủ' }));
  if (!json.ok) {
    if (res.status === 401 && state.user) { state.user = null; renderShell(); }
    throw new Error(json.error || 'Có lỗi xảy ra');
  }
  return json.data;
}

let toastTimer;
/**
 * Hiện thông báo nổi góc màn hình trong 3,5 giây.
 * @param {string} msg nội dung
 * @param {'ok'|'error'} [type] kiểu thông báo (màu xanh / đỏ)
 */
function toast(msg, type = 'ok') {
  const t = $('#toast');
  t.textContent = msg;
  t.className = `toast show ${type}`;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => (t.className = 'toast'), 3500);
}

/**
 * Mở hộp thoại (thẻ <dialog>) và đặt con trỏ vào ô nhập đầu tiên.
 * @param {string} title tiêu đề
 * @param {string} html nội dung (đã thoát ký tự nếu có dữ liệu người dùng)
 */
function openModal(title, html) {
  $('#modal-title').textContent = title;
  $('#modal-body').innerHTML = html;
  $('#modal').showModal();
  const first = $('#modal-body input, #modal-body select');
  if (first) first.focus();
}
/** Đóng hộp thoại. */
const closeModal = () => $('#modal').close();
/** Hiện chữ "Đang tải..." trong lúc chờ API. */
const loadingView = () => (view().innerHTML = '<p class="muted">Đang tải...</p>');
/** @returns {string} các thẻ <option> chọn loại xe, chọn sẵn `selected` */
const typeOptions = (selected) => [['MOTORBIKE', 'Xe máy'], ['CAR', 'Ô tô'], ['BICYCLE', 'Xe đạp']]
  .map(([v, l]) => `<option value="${v}" ${v === selected ? 'selected' : ''}>${l}</option>`).join('');

/**
 * Nhãn màu cho trạng thái vé tháng.
 * @param {Object} p vé tháng (dùng displayStatus do backend tính)
 * @returns {string} HTML nhãn
 */
function passBadge(p) {
  const s = p.displayStatus;
  const color = s === 'Đang hiệu lực' ? 'green' : s === 'Chờ thanh toán' ? 'yellow' : s === 'Hết hạn' || s === 'Từ chối' ? 'red' : 'blue';
  return `<span class="badge badge-${color}">${esc(s)}</span>`;
}

// ---------------- Các màn hình ----------------
/**
 * Danh sách màn hình: khóa = tên trên URL (#/khoa).
 * perm: quyền cần có; login: chỉ cần đăng nhập; guest: chỉ hiện khi chưa đăng nhập; không khai báo = công khai.
 */
const VIEWS = {
  availability: { label: 'Chỗ trống', render: renderAvailability },
  pricing:      { label: 'Bảng giá', render: renderPricing },
  gate:         { label: 'Cổng vào / ra', perm: 'OPERATE_GATE', render: renderGate },
  sessions:     { label: 'Xe trong bãi', perm: 'VIEW_SESSIONS', render: renderSessions },
  sensors:      { label: 'Cảm biến', perm: 'MONITOR_SENSORS', render: renderSensors },
  alerts:       { label: 'Cảnh báo', perm: 'MONITOR_SENSORS', render: renderAlerts },
  passAdmin:    { label: 'Duyệt vé tháng', perm: 'PROCESS_PASSES', render: renderPassAdmin },
  passes:       { label: 'Vé tháng của tôi', perm: 'REQUEST_PASS', render: renderMyPasses },
  vehicles:     { label: 'Xe của tôi', perm: 'MANAGE_OWN_VEHICLES', render: renderMyVehicles },
  history:      { label: 'Lịch sử gửi xe', perm: 'REQUEST_PASS', render: renderHistory },
  slots:        { label: 'Chỗ đỗ', perm: 'MANAGE_SLOTS', render: renderSlots },
  users:        { label: 'Người dùng', perm: 'MANAGE_USERS', render: renderUsers },
  reports:      { label: 'Doanh thu', perm: 'VIEW_REPORTS', render: renderReports },
  account:      { label: 'Tài khoản', login: true, render: renderAccount },
  about:        { label: 'Giới thiệu', render: renderAbout },
  login:        { label: 'Đăng nhập', guest: true, render: renderLogin },
  register:     { label: 'Đăng ký', guest: true, render: renderRegister },
};

/**
 * @param {Object} v cấu hình màn hình trong VIEWS
 * @returns {boolean} người dùng hiện tại có được xem màn hình này không
 */
function canSee(v) {
  if (v.guest) return !state.user;
  if (v.perm) return can(v.perm);
  if (v.login) return !!state.user;
  return true;
}

/**
 * Xác định màn hình cần hiện theo URL; không có quyền thì về màn hình mặc định của vai trò (homeView).
 * @returns {string} tên màn hình
 */
function currentViewName() {
  const name = location.hash.replace(/^#\/?/, '') || 'availability';
  return VIEWS[name] && canSee(VIEWS[name]) ? name : (state.user ? state.user.homeView : 'availability');
}

/** Vẽ thanh menu (chỉ các màn hình được phép) và ô người dùng / nút Đăng nhập. */
function renderShell() {
  const active = currentViewName();
  $('#nav').innerHTML = Object.entries(VIEWS).filter(([, v]) => canSee(v))
    .map(([k, v]) => `<a href="#/${k}" class="${k === active ? 'active' : ''}">${esc(v.label)}${k === 'alerts' ? '<span class="count" id="alert-count" hidden></span>' : ''}</a>`).join('');
  $('#userbox').innerHTML = state.user
    ? `<div class="who"><strong>${esc(state.user.fullName)}</strong><small>${esc(state.user.roleLabel)}</small></div>
       <button class="btn btn-sm" data-action="logout">Đăng xuất</button>`
    : `<a class="btn btn-sm btn-primary" href="#/login">Đăng nhập</a>`;
}

/** Bộ định tuyến phía giao diện: vẽ menu rồi gọi hàm render của màn hình hiện tại; lỗi thì hiện thông báo. */
async function route() {
  renderShell();
  $('#nav').classList.remove('open');
  const name = currentViewName();
  if (location.hash !== `#/${name}`) history.replaceState(null, '', `#/${name}`);
  try {
    await VIEWS[name].render();
  } catch (e) {
    view().innerHTML = `<div class="card empty">${esc(e.message)}</div>`;
  }
  refreshAlertCount();
}

/** Cập nhật số cảnh báo chưa xử lý trên menu "Cảnh báo" (chỉ với người có quyền MONITOR_SENSORS). */
async function refreshAlertCount() {
  const badge = $('#alert-count');
  if (!badge || !can('MONITOR_SENSORS')) return;
  try {
    const { open } = await api('GET', '/api/alerts/count');
    badge.textContent = open;
    badge.hidden = open === 0;
  } catch { /* lỗi mạng tạm thời: giữ nguyên số cũ */ }
}

/**
 * Vẽ sơ đồ chỗ đỗ, nhóm theo khu; mỗi chỗ tô màu theo trạng thái.
 * @param {Array<Object>} slots danh sách chỗ đỗ từ /api/slots
 * @param {boolean} clickable true = cho bấm vào từng chỗ (màn hình Quản lý chỗ đỗ)
 * @returns {string} HTML sơ đồ
 */
function slotGrid(slots, clickable) {
  const zones = {};
  slots.forEach(s => (zones[s.zone] = zones[s.zone] || []).push(s));
  return Object.entries(zones).map(([zone, list]) => `
    <div class="zone">
      <h3>Khu ${esc(zone)} – ${esc(list[0].vehicleTypeLabel)}
        <span class="muted">(${list.filter(s => s.status === 'AVAILABLE').length}/${list.length} trống)</span></h3>
      <div class="slot-grid">
        ${list.map(s => clickable
          ? `<button class="slot ${s.status}" data-action="slot-menu" data-id="${s.id}" data-code="${esc(s.code)}" data-status="${s.status}">${esc(s.code)}<small>${esc(s.statusLabel)}</small></button>`
          : `<div class="slot ${s.status}">${esc(s.code)}<small>${esc(s.statusLabel)}</small></div>`).join('')}
      </div>
    </div>`).join('');
}
/** Chú thích màu của sơ đồ chỗ đỗ. */
const legend = '<div class="legend"><span class="l-free">Trống</span><span class="l-busy">Đang có xe</span><span class="l-off">Bảo trì</span></div>';

// ================= KHÁCH: Chỗ trống =================
/** Màn hình công khai: số chỗ trống theo loại xe và sơ đồ bãi (GET /api/slots). */
async function renderAvailability() {
  loadingView();
  const data = await api('GET', '/api/slots');
  view().innerHTML = `
    <div class="page-head"><h1>Tình trạng bãi xe</h1><span class="muted">Cập nhật trực tiếp từ cảm biến tại từng chỗ đỗ</span>
      <button class="btn" data-action="refresh">↻ Làm mới</button></div>
    <div class="grid grid-stats">
      ${data.summary.map(s => `
        <div class="card stat ${s.available === 0 ? 'bad' : ''}">
          <div class="num">${s.available}<span class="muted"> / ${s.total}</span></div>
          <div class="lbl">Chỗ trống – ${esc(s.label)}${s.maintenance ? ` · ${s.maintenance} bảo trì` : ''}</div>
        </div>`).join('')}
    </div>
    ${!state.user ? '<br><div class="card muted">Bạn đang xem với tư cách <b>Khách</b>. <a href="#/register">Đăng ký tài khoản</a> để mua vé tháng và xem lịch sử gửi xe.</div>' : ''}
    <br>
    <div class="card"><h2>Sơ đồ chỗ đỗ</h2>${legend}${slotGrid(data.slots, false)}</div>`;
}

// ================= KHÁCH: Bảng giá =================
/** Màn hình công khai: bảng giá do backend sinh từ các lớp xe (GET /api/pricing). */
async function renderPricing() {
  loadingView();
  const rows = await api('GET', '/api/pricing');
  view().innerHTML = `
    <div class="page-head"><h1>Bảng giá gửi xe</h1></div>
    <div class="card table-wrap">
      <table>
        <thead><tr><th>Loại xe</th><th>Gửi theo lượt / giờ</th><th>Vé tháng</th></tr></thead>
        <tbody>${rows.map(r => `<tr><td><b>${esc(r.label)}</b></td><td>${esc(r.pricing)}</td><td><b>${money(r.monthlyPassPrice)}</b>/tháng</td></tr>`).join('')}</tbody>
      </table>
    </div>
    <p class="muted">Xe có vé tháng còn hiệu lực được vào/ra không giới hạn, không tính phí lượt. Vé tháng thanh toán tại quầy và được nhân viên xác nhận.</p>`;
}

// ================= NHÂN VIÊN: Cổng vào / ra =================
/**
 * Màn hình nhân viên: bên trái form xe vào (hiện vé vừa in, kèm khu và chỗ gợi ý), bên phải tra cứu xe ra và phí phải thu.
 * Số chỗ trống lấy theo cảm biến. Dùng state.lastTicket (vé vừa in) và state.checkout (xe đang tra để cho ra).
 */
async function renderGate() {
  loadingView();
  const data = await api('GET', '/api/slots');
  const t = state.lastTicket, c = state.checkout;
  view().innerHTML = `
    <div class="page-head"><h1>Cổng vào / ra</h1>
      <span class="muted">Còn trống theo cảm biến: ${data.summary.map(s => `${esc(s.label)} <b>${s.available}</b>`).join(' · ')}</span></div>
    <div class="grid grid-2">
      <div class="card">
        <h2>🚗 Xe vào</h2>
        <form data-form="checkin">
          <div class="field"><label>Loại xe *</label><select name="vehicleType">${typeOptions('MOTORBIKE')}</select></div>
          <div class="field"><label>Biển số <small class="muted">(xe đạp có thể để trống)</small></label>
            <input name="plate" placeholder="vd: 51F-123.45" autocomplete="off"></div>
          <button class="btn btn-primary btn-block">Ghi nhận xe vào & in vé</button>
        </form>
        <p class="muted">Vé in khu và một chỗ gợi ý đang trống. Khách đỗ chỗ trống bất kỳ trong khu, cảm biến tự cập nhật sơ đồ.</p>
        ${t ? `
          <div class="ticket">
            <div class="muted">VÉ GỬI XE</div>
            <div class="code">${esc(t.ticketCode)}</div>
            <div>${plate(t.plate)} · ${esc(t.vehicleTypeLabel)} · Khu <b>${esc(t.zone)}</b> · gợi ý chỗ <b>${esc(t.slotCode)}</b></div>
            <div class="muted">Vào lúc ${fmtTime(t.checkInTime)}</div>
            ${t.monthlyPass ? '<span class="badge badge-green">Xe có vé tháng – miễn phí</span>' : ''}
          </div>` : ''}
      </div>
      <div class="card">
        <h2>🏁 Xe ra</h2>
        <form data-form="lookup" class="toolbar">
          <input type="search" name="q" placeholder="Mã vé (T123456) hoặc biển số" value="${esc(c ? c.ticketCode : '')}" autocomplete="off">
          <button class="btn btn-primary">Tìm</button>
        </form>
        ${c ? `
          <dl class="info-list">
            <dt>Mã vé</dt><dd><b>${esc(c.ticketCode)}</b></dd>
            <dt>Xe</dt><dd>${plate(c.plate)} · ${esc(c.vehicleTypeLabel)} · khu ${esc(c.zone)}</dd>
            <dt>Vào lúc</dt><dd>${fmtTime(c.checkInTime)}</dd>
            <dt>Thời gian gửi</dt><dd>${duration(c.durationMinutes)}</dd>
            <dt>Phí phải thu</dt><dd><span class="fee-big">${money(c.currentFee)}</span>${c.monthlyPass ? ' <span class="badge badge-green">Vé tháng</span>' : ''}</dd>
          </dl><br>
          <button class="btn btn-primary btn-block" data-action="checkout" data-id="${c.id}">Xác nhận thu ${money(c.currentFee)} & cho xe ra</button>`
          : '<p class="muted">Nhập mã vé hoặc biển số để tính phí.</p>'}
      </div>
    </div>`;
}

// ================= NHÂN VIÊN: Xe trong bãi =================
/** Màn hình nhân viên: tab "Đang trong bãi" (phí tạm tính) và "Đã ra hôm nay" (phí đã thu). */
async function renderSessions() {
  loadingView();
  const parked = state.sessionTab === 'parked';
  const list = await api('GET', parked ? '/api/sessions/parked' : '/api/sessions/today');
  const total = list.reduce((s, x) => s + (parked ? x.currentFee : x.fee), 0);
  view().innerHTML = `
    <div class="page-head"><h1>${parked ? 'Xe đang trong bãi' : 'Xe đã ra hôm nay'}</h1>
      <span class="muted">${list.length} xe · ${parked ? 'phí tạm tính' : 'đã thu'} ${money(total)}</span></div>
    <div class="tabs">
      <button data-action="session-tab" data-tab="parked" class="${parked ? 'active' : ''}">Đang trong bãi</button>
      <button data-action="session-tab" data-tab="today" class="${!parked ? 'active' : ''}">Đã ra hôm nay</button>
    </div>
    <div class="card table-wrap">
      <table>
        <thead><tr><th>Mã vé</th><th>Xe</th><th>Chỗ gợi ý</th><th>Vào</th>${parked ? '' : '<th>Ra</th>'}<th>Thời gian</th><th>Phí</th>${parked ? '<th></th>' : ''}</tr></thead>
        <tbody>${list.map(s => `
          <tr>
            <td><b>${esc(s.ticketCode)}</b></td>
            <td>${plate(s.plate)}<small>${esc(s.vehicleTypeLabel)}</small></td>
            <td>${esc(s.slotCode)}</td>
            <td>${fmtTime(s.checkInTime)}</td>
            ${parked ? '' : `<td>${fmtTime(s.checkOutTime)}</td>`}
            <td>${duration(s.durationMinutes)}</td>
            <td>${s.monthlyPass ? '<span class="badge badge-green">Vé tháng</span>' : money(parked ? s.currentFee : s.fee)}</td>
            ${parked ? `<td><button class="btn btn-sm btn-primary" data-action="goto-checkout" data-code="${esc(s.ticketCode)}">Cho ra</button></td>` : ''}
          </tr>`).join('') || '<tr><td colspan="8" class="empty">Không có xe nào</td></tr>'}
        </tbody>
      </table>
    </div>`;
}

// ================= NHÂN VIÊN: Cảm biến =================
/**
 * Màn hình nhân viên: tình trạng từng cảm biến (có xe / trống, còn tín hiệu / mất tín hiệu).
 * Khi bộ giả lập gateway đang bật, bấm vào một ô để mô phỏng xe đỗ vào / rời chỗ hoặc ngắt tín hiệu cảm biến.
 */
async function renderSensors() {
  loadingView();
  const d = await api('GET', '/api/sensors');
  const list = d.sensors, offline = list.filter(s => !s.online).length;
  const zones = {};
  list.forEach(s => (zones[s.zone] = zones[s.zone] || []).push(s));
  view().innerHTML = `
    <div class="page-head"><h1>Cảm biến chỗ đỗ</h1>
      <span class="muted">${d.simulator ? 'Bộ giả lập gateway đang bật – bấm vào một ô để mô phỏng' : 'Đang nhận dữ liệu từ thiết bị thật'}</span>
      <button class="btn" data-action="refresh">↻ Làm mới</button></div>
    <div class="grid grid-stats">
      <div class="card stat"><div class="num">${list.length - offline}<span class="muted"> / ${list.length}</span></div><div class="lbl">Cảm biến còn tín hiệu</div></div>
      <div class="card stat ${offline ? 'bad' : ''}"><div class="num">${offline}</div><div class="lbl">Mất tín hiệu (quá ${d.offlineTimeoutMinutes} phút)</div></div>
      <div class="card stat"><div class="num">${list.filter(s => s.sensorOccupied).length}</div><div class="lbl">Chỗ cảm biến báo có xe</div></div>
    </div><br>
    <div class="card">
      <div class="legend"><span class="l-free">Trống</span><span class="l-busy">Có xe</span><span class="l-off">Bảo trì</span><span class="l-lost">Mất tín hiệu</span></div>
      ${Object.entries(zones).map(([zone, items]) => `
        <div class="zone"><h3>Khu ${esc(zone)} – ${esc(items[0].vehicleTypeLabel)}</h3>
          <div class="slot-grid">${items.map(s => `
            <button class="slot ${s.online ? s.status : 'offline'}" data-action="sensor-menu" data-code="${esc(s.code)}"
              data-occupied="${s.sensorOccupied}" data-cut="${s.signalCut}" data-sim="${d.simulator}">
              ${esc(s.code)}<small>${s.sensorOccupied ? 'Có xe' : 'Trống'}${s.status === 'MAINTENANCE' ? ' · BT' : ''}</small>
              <span class="sig">${!s.online ? '✕ mất tín hiệu' : s.signalCut ? '✂ đang ngắt' : '📶 ' + (s.sensorSeenAt ? s.sensorSeenAt.substring(11, 16) : '')}</span>
            </button>`).join('')}</div></div>`).join('')}
    </div>
    <div class="card">
      <h2>Kết nối thiết bị thật</h2>
      <p class="muted">Cảm biến / gateway gửi giá trị đo mỗi khi có thay đổi và định kỳ mỗi phút (heartbeat), xác thực bằng khóa thiết bị (biến môi trường <code>SENSOR_KEY</code>):</p>
      <pre class="code">POST /api/iot/sensors/A-05
X-Device-Key: &lt;SENSOR_KEY&gt;
Content-Type: application/x-www-form-urlencoded

occupied=1</pre>
    </div>`;
}

// ================= NHÂN VIÊN: Cảnh báo =================
/** Màn hình nhân viên: cảnh báo bất thường từ cảm biến chờ xử lý (nút "Đã xử lý") và 20 cảnh báo đã xử lý gần nhất. */
async function renderAlerts() {
  loadingView();
  const d = await api('GET', '/api/alerts');
  const color = { MAINTENANCE_OCCUPIED: 'yellow', SENSOR_OFFLINE: 'blue', UNTICKETED_VEHICLE: 'red' };
  view().innerHTML = `
    <div class="page-head"><h1>Cảnh báo từ cảm biến</h1><span class="muted">${d.open.length} cảnh báo chờ xử lý</span>
      <button class="btn" data-action="refresh">↻ Quét lại</button></div>
    <div class="card table-wrap">
      <table>
        <thead><tr><th>Thời điểm</th><th>Loại</th><th>Vị trí</th><th>Nội dung</th><th></th></tr></thead>
        <tbody>${d.open.map(a => `
          <tr>
            <td>${fmtTime(a.createdAt)}</td>
            <td><span class="badge badge-${color[a.type]}">${esc(a.typeLabel)}</span></td>
            <td>${a.slotCode ? `Chỗ <b>${esc(a.slotCode)}</b>` : `Khu ${esc((a.vehicleTypeLabel || '').toLowerCase())}`}</td>
            <td>${esc(a.message)}</td>
            <td><button class="btn btn-sm btn-success" data-action="resolve-alert" data-id="${a.id}">Đã xử lý</button></td>
          </tr>`).join('') || '<tr><td colspan="5" class="empty">Không có bất thường – mọi cảm biến hoạt động bình thường</td></tr>'}
        </tbody>
      </table>
    </div>
    <h2>Đã xử lý gần đây</h2>
    <div class="card table-wrap">
      <table>
        <thead><tr><th>Phát hiện</th><th>Loại</th><th>Nội dung</th><th>Xử lý</th></tr></thead>
        <tbody>${d.resolved.map(a => `
          <tr>
            <td>${fmtTime(a.createdAt)}</td>
            <td>${esc(a.typeLabel)}</td>
            <td>${esc(a.message)}</td>
            <td>${fmtTime(a.resolvedAt)}<small>${esc(a.resolvedByName || '')}</small></td>
          </tr>`).join('') || '<tr><td colspan="4" class="empty">Chưa có</td></tr>'}
        </tbody>
      </table>
    </div>`;
}

// ================= NHÂN VIÊN: Duyệt vé tháng =================
/** Màn hình nhân viên: danh sách vé theo trạng thái, nút "Đã thu tiền" / "Từ chối" cho vé chờ thanh toán. */
async function renderPassAdmin() {
  loadingView();
  const list = await api('GET', `/api/passes?status=${state.passFilter}`);
  const tabs = [['PENDING', 'Chờ thanh toán'], ['ACTIVE', 'Đã thanh toán'], ['REJECTED', 'Từ chối'], ['ALL', 'Tất cả']];
  view().innerHTML = `
    <div class="page-head"><h1>Vé tháng</h1><span class="muted">${list.length} vé</span></div>
    <div class="tabs">${tabs.map(([k, v]) => `<button data-action="pass-filter" data-filter="${k}" class="${k === state.passFilter ? 'active' : ''}">${v}</button>`).join('')}</div>
    <div class="card table-wrap">
      <table>
        <thead><tr><th>#</th><th>Khách hàng</th><th>Xe</th><th>Hiệu lực</th><th>Giá</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
        <tbody>${list.map(p => `
          <tr>
            <td>${p.id}</td>
            <td><b>${esc(p.customerName)}</b><small>${esc(p.customerPhone || '')}</small></td>
            <td>${plate(p.plate)}<small>${esc(p.vehicleTypeLabel)}</small></td>
            <td>${fmtDate(p.startDate)} => ${fmtDate(p.endDate)}</td>
            <td>${money(p.price)}</td>
            <td>${passBadge(p)}${p.paidAt ? `<small>TT: ${fmtTime(p.paidAt)}</small>` : ''}${p.note ? `<small>${esc(p.note)}</small>` : ''}</td>
            <td class="actions">${p.status === 'PENDING' ? `
              <button class="btn btn-sm btn-success" data-action="confirm-pass" data-id="${p.id}" data-price="${p.price}">Đã thu tiền</button>
              <button class="btn btn-sm btn-danger" data-action="reject-pass" data-id="${p.id}">Từ chối</button>` : ''}</td>
          </tr>`).join('') || '<tr><td colspan="7" class="empty">Không có vé nào</td></tr>'}
        </tbody>
      </table>
    </div>`;
}

// ================= KHÁCH HÀNG: Xe của tôi =================
/** Màn hình khách hàng: form đăng ký xe + danh sách xe kèm tình trạng vé tháng, nút Mua / Gia hạn / Xóa. */
async function renderMyVehicles() {
  loadingView();
  const [vehicles, passes] = await Promise.all([api('GET', '/api/vehicles/my'), api('GET', '/api/passes/my')]);
  const passOf = id => passes.find(p => p.vehicleId === id && (p.displayStatus === 'Đang hiệu lực' || p.status === 'PENDING'));
  view().innerHTML = `
    <div class="page-head"><h1>Xe của tôi</h1></div>
    <div class="grid grid-2">
      <div class="card">
        <h2>Đăng ký xe mới</h2>
        <form data-form="vehicle">
          <div class="field-row">
            <div class="field"><label>Loại xe *</label><select name="vehicleType">${typeOptions('MOTORBIKE')}</select></div>
            <div class="field"><label>Biển số / mã tem *</label><input name="plate" required placeholder="vd: 59X1-234.56"></div>
          </div>
          <div class="field-row">
            <div class="field"><label>Hãng xe</label><input name="brand" placeholder="vd: Honda Vision"></div>
            <div class="field"><label>Màu</label><input name="color"></div>
          </div>
          <button class="btn btn-primary">Thêm xe</button>
        </form>
      </div>
      <div class="card table-wrap">
        <table>
          <thead><tr><th>Xe</th><th>Vé tháng</th><th></th></tr></thead>
          <tbody>${vehicles.map(v => {
            const p = passOf(v.id);
            return `<tr>
              <td>${plate(v.plate)}<small>${esc(v.vehicleTypeLabel)} ${esc(v.brand || '')} ${esc(v.color || '')}</small></td>
              <td>${p ? passBadge(p) + `<small>đến ${fmtDate(p.endDate)}</small>` : '<span class="muted">Chưa có</span>'}</td>
              <td class="actions">
                <button class="btn btn-sm btn-primary" data-action="request-pass" data-id="${v.id}" data-plate="${esc(v.plate)}" data-price="${v.monthlyPassPrice}">${p ? 'Gia hạn' : 'Mua vé tháng'}</button>
                <button class="btn btn-sm btn-danger" data-action="delete-vehicle" data-id="${v.id}">Xóa</button>
              </td></tr>`;
          }).join('') || '<tr><td colspan="3" class="empty">Chưa có xe nào</td></tr>'}
          </tbody>
        </table>
      </div>
    </div>`;
}

// ================= KHÁCH HÀNG: Vé tháng =================
/** Màn hình khách hàng: số vé hiệu lực, số ngày còn lại (đỏ khi còn 3 ngày trở xuống), danh sách vé. */
async function renderMyPasses() {
  loadingView();
  const passes = await api('GET', '/api/passes/my');
  const active = passes.filter(p => p.displayStatus === 'Đang hiệu lực');
  view().innerHTML = `
    <div class="page-head"><h1>Vé tháng của tôi</h1><a class="btn btn-primary" href="#/vehicles">+ Mua / gia hạn vé</a></div>
    <div class="grid grid-stats">
      <div class="card stat"><div class="num">${active.length}</div><div class="lbl">Vé đang hiệu lực</div></div>
      <div class="card stat warn"><div class="num">${passes.filter(p => p.status === 'PENDING').length}</div><div class="lbl">Vé chờ thanh toán</div></div>
      ${active.map(p => `<div class="card stat ${p.daysLeft <= 3 ? 'bad' : ''}"><div class="num">${p.daysLeft} ngày</div><div class="lbl">Còn lại – ${esc(p.plate)}</div></div>`).join('')}
    </div>
    <p class="muted">Vé "Chờ thanh toán": vui lòng thanh toán tại quầy, nhân viên xác nhận xong vé sẽ có hiệu lực.</p>
    <div class="card table-wrap">
      <table>
        <thead><tr><th>#</th><th>Xe</th><th>Hiệu lực</th><th>Giá</th><th>Trạng thái</th><th></th></tr></thead>
        <tbody>${passes.map(p => `
          <tr>
            <td>${p.id}</td>
            <td>${plate(p.plate)}<small>${esc(p.vehicleTypeLabel)}</small></td>
            <td>${fmtDate(p.startDate)} => ${fmtDate(p.endDate)}</td>
            <td>${money(p.price)}</td>
            <td>${passBadge(p)}${p.note ? `<small>${esc(p.note)}</small>` : ''}</td>
            <td>${p.status === 'PENDING' ? `<button class="btn btn-sm btn-danger" data-action="cancel-pass" data-id="${p.id}">Hủy</button>` : ''}</td>
          </tr>`).join('') || '<tr><td colspan="6" class="empty">Bạn chưa có vé tháng. Vào "Xe của tôi" để đăng ký xe và mua vé.</td></tr>'}
        </tbody>
      </table>
    </div>`;
}

// ================= KHÁCH HÀNG: Lịch sử gửi xe =================
/** Màn hình khách hàng: các lượt vào/ra của xe thuộc tài khoản (GET /api/sessions/my). */
async function renderHistory() {
  loadingView();
  const list = await api('GET', '/api/sessions/my');
  view().innerHTML = `
    <div class="page-head"><h1>Lịch sử gửi xe</h1><span class="muted">${list.length} lượt · tổng phí ${money(list.reduce((s, x) => s + x.currentFee, 0))}</span></div>
    <div class="card table-wrap">
      <table>
        <thead><tr><th>Mã vé</th><th>Xe</th><th>Vào</th><th>Ra</th><th>Thời gian</th><th>Phí</th></tr></thead>
        <tbody>${list.map(s => `
          <tr>
            <td>${esc(s.ticketCode)}</td>
            <td>${plate(s.plate)}<small>${esc(s.vehicleTypeLabel)} · khu ${esc(s.zone)}</small></td>
            <td>${fmtTime(s.checkInTime)}</td>
            <td>${s.checkOutTime ? fmtTime(s.checkOutTime) : '<span class="badge badge-blue">Đang gửi</span>'}</td>
            <td>${duration(s.durationMinutes)}</td>
            <td>${s.monthlyPass ? '<span class="badge badge-green">Vé tháng</span>' : money(s.currentFee)}</td>
          </tr>`).join('') || '<tr><td colspan="6" class="empty">Chưa có lượt gửi nào cho các xe của bạn</td></tr>'}
        </tbody>
      </table>
    </div>`;
}

// ================= QUẢN LÝ: Chỗ đỗ =================
/** Màn hình quản lý: form thêm chỗ đỗ + sơ đồ bấm được (bật/tắt bảo trì, xóa). */
async function renderSlots() {
  loadingView();
  const data = await api('GET', '/api/slots');
  view().innerHTML = `
    <div class="page-head"><h1>Quản lý chỗ đỗ</h1><span class="muted">Bấm vào 1 chỗ để bật/tắt bảo trì hoặc xóa</span></div>
    <div class="card">
      <h2>Thêm chỗ đỗ</h2>
      <form data-form="slot" class="toolbar">
        <input name="zone" placeholder="Khu (vd: A)" required maxlength="20">
        <input name="code" placeholder="Mã chỗ (vd: A-21)" required maxlength="20">
        <select name="vehicleType">${typeOptions('MOTORBIKE')}</select>
        <button class="btn btn-primary">Thêm</button>
      </form>
    </div>
    <div class="card">${legend}${slotGrid(data.slots, true)}</div>`;
}

// ================= QUẢN LÝ: Người dùng =================
/** Màn hình quản lý: danh sách tài khoản, nút Khóa / Mở khóa / Đặt lại mật khẩu, nút thêm tài khoản. */
async function renderUsers() {
  loadingView();
  const users = await api('GET', '/api/users');
  view().innerHTML = `
    <div class="page-head"><h1>Quản lý người dùng</h1><button class="btn btn-primary" data-action="user-form">+ Thêm tài khoản</button></div>
    <div class="card table-wrap">
      <table>
        <thead><tr><th>Tên đăng nhập</th><th>Họ tên</th><th>Vai trò</th><th>Liên hệ</th><th>Trạng thái</th><th></th></tr></thead>
        <tbody>${users.map(u => `
          <tr>
            <td><b>${esc(u.username)}</b></td>
            <td>${esc(u.fullName)}</td>
            <td><span class="badge badge-blue">${esc(u.roleLabel)}</span></td>
            <td>${esc(u.email || '')}<small>${esc(u.phone || '')}</small></td>
            <td>${u.active ? '<span class="badge badge-green">Hoạt động</span>' : '<span class="badge badge-red">Đã khóa</span>'}</td>
            <td class="actions">
              ${u.id !== state.user.id ? `<button class="btn btn-sm ${u.active ? 'btn-danger' : 'btn-success'}" data-action="toggle-user" data-id="${u.id}">${u.active ? 'Khóa' : 'Mở khóa'}</button>` : '<span class="muted">(bạn)</span>'}
              <button class="btn btn-sm" data-action="reset-password" data-id="${u.id}" data-name="${esc(u.username)}">Đặt lại MK</button>
            </td>
          </tr>`).join('')}
        </tbody>
      </table>
    </div>`;
}

/** @returns {string} HTML form tạo tài khoản (hiện trong hộp thoại) */
const userFormHtml = () => `
  <form data-form="user">
    <div class="field-row">
      <div class="field"><label>Vai trò *</label>
        <select name="role"><option value="ATTENDANT">Nhân viên bãi xe</option><option value="CUSTOMER">Khách hàng</option><option value="ADMIN">Quản lý bãi xe</option></select></div>
      <div class="field"><label>Tên đăng nhập *</label><input name="username" required></div>
    </div>
    <div class="field-row">
      <div class="field"><label>Mật khẩu *</label><input name="password" type="password" required minlength="6"></div>
      <div class="field"><label>Họ tên *</label><input name="fullName" required></div>
    </div>
    <div class="field-row">
      <div class="field"><label>Email</label><input name="email" type="email"></div>
      <div class="field"><label>Số điện thoại</label><input name="phone"></div>
    </div>
    <button class="btn btn-primary btn-block">Tạo tài khoản</button>
  </form>`;

// ================= QUẢN LÝ: Doanh thu =================
/** Màn hình quản lý: thẻ số liệu, biểu đồ cột 7 ngày (vé lượt + vé tháng), bảng theo loại xe, thanh lấp đầy theo khu. */
async function renderReports() {
  loadingView();
  const r = await api('GET', '/api/reports/summary');
  const maxDay = Math.max(1, ...r.last7Days.map(d => d.sessions + d.passes));
  view().innerHTML = `
    <div class="page-head"><h1>Doanh thu & vận hành</h1><span class="muted">Ngày ${fmtDate(r.today)}</span></div>
    <div class="grid grid-stats">
      <div class="card stat"><div class="num">${money(r.revenueToday)}</div><div class="lbl">Doanh thu hôm nay</div></div>
      <div class="card stat"><div class="num">${money(r.revenueMonth)}</div><div class="lbl">Doanh thu tháng này</div></div>
      <div class="card stat"><div class="num">${r.parkedNow}</div><div class="lbl">Xe đang trong bãi</div></div>
      <div class="card stat"><div class="num">${r.entriesToday}</div><div class="lbl">Lượt xe vào hôm nay</div></div>
      <div class="card stat"><div class="num">${r.activePasses}</div><div class="lbl">Vé tháng hiệu lực</div></div>
      <div class="card stat warn"><div class="num">${r.pendingPasses}</div><div class="lbl">Vé chờ thanh toán</div></div>
    </div>
    <br>
    <div class="grid grid-2">
      <div class="card">
        <h2>Doanh thu 7 ngày gần nhất</h2>
        <div class="legend"><span class="l-a">Vé lượt</span><span class="l-b">Vé tháng</span></div>
        <div class="chart">${r.last7Days.map(d => `
          <div class="col" title="${money(d.sessions)} vé lượt + ${money(d.passes)} vé tháng">
            <span class="val">${Math.round((d.sessions + d.passes) / 1000)}k</span>
            <div class="stack"><span class="seg-a" data-h="${(d.sessions / maxDay) * 150}"></span><span class="seg-b" data-h="${(d.passes / maxDay) * 150}"></span></div>
            <span>${d.date.substring(8, 10)}/${d.date.substring(5, 7)}</span>
          </div>`).join('')}</div>
      </div>
      <div class="card table-wrap">
        <h2>Tháng này theo loại xe</h2>
        <table>
          <thead><tr><th>Loại xe</th><th>Lượt vào</th><th>Vé lượt</th><th>Vé tháng</th></tr></thead>
          <tbody>${r.byType.map(t => `<tr><td><b>${esc(t.label)}</b></td><td>${t.count}</td><td>${money(t.sessions)}</td><td>${money(t.passes)}</td></tr>`).join('')}</tbody>
        </table>
        <br>
        <h2>Lấp đầy theo khu</h2>
        ${r.byZone.map(z => `<div class="bar-row"><span>Khu ${esc(z.zone)}</span><div class="bar"><span data-w="${(z.occupied / z.total) * 100}"></span></div><b>${z.occupied}/${z.total}</b></div>`).join('')}
      </div>
    </div>`;
  // CSP không cho style inline trong HTML => gán kích thước cột / thanh bằng JS sau khi vẽ
  requestAnimationFrame(() => {
    view().querySelectorAll('[data-w]').forEach(el => (el.style.width = el.dataset.w + '%'));
    view().querySelectorAll('[data-h]').forEach(el => (el.style.height = el.dataset.h + 'px'));
  });
}

// ================= Tài khoản =================
/** Màn hình mọi vai trò: thông tin tài khoản, danh sách quyền, form đổi mật khẩu. */
async function renderAccount() {
  const u = state.user;
  view().innerHTML = `
    <div class="page-head"><h1>Tài khoản của tôi</h1></div>
    <div class="grid grid-2">
      <div class="card">
        <h2>Thông tin</h2>
        <dl class="info-list">
          <dt>Tên đăng nhập</dt><dd>${esc(u.username)}</dd>
          <dt>Họ tên</dt><dd>${esc(u.fullName)}</dd>
          <dt>Vai trò</dt><dd>${esc(u.roleLabel)}</dd>
          <dt>Email</dt><dd>${esc(u.email || '—')}</dd>
          <dt>Điện thoại</dt><dd>${esc(u.phone || '—')}</dd>
          <dt>Quyền</dt><dd>${u.permissions.map(p => `<span class="badge">${esc(p)}</span>`).join(' ')}</dd>
        </dl>
      </div>
      <div class="card">
        <h2>Đổi mật khẩu</h2>
        <form data-form="password">
          <div class="field"><label>Mật khẩu hiện tại</label><input type="password" name="oldPassword" required></div>
          <div class="field"><label>Mật khẩu mới (≥ 6 ký tự)</label><input type="password" name="newPassword" required minlength="6"></div>
          <button class="btn btn-primary">Đổi mật khẩu</button>
        </form>
      </div>
    </div>`;
}

// ================= Đăng nhập / Đăng ký =================
/** Tài khoản demo hiển thị ở trang đăng nhập (dữ liệu mẫu do DataSeeder tạo). */
const DEMO = [
  ['admin', 'admin123', 'Quản lý bãi xe'],
  ['nhanvien', 'nhanvien123', 'Nhân viên bãi xe'],
  ['khachhang', 'khachhang123', 'Khách hàng – có vé tháng xe máy, 1 vé ô tô chờ thanh toán'],
  ['khachhang2', 'khachhang2', 'Khách hàng – vé tháng sắp hết hạn'],
];

/** Màn hình đăng nhập kèm các nút điền nhanh tài khoản demo. */
async function renderLogin() {
  view().innerHTML = `
    <div class="card narrow">
      <h2>Đăng nhập</h2>
      <form data-form="login">
        <div class="field"><label>Tên đăng nhập</label><input name="username" required autocomplete="username"></div>
        <div class="field"><label>Mật khẩu</label><input name="password" type="password" required autocomplete="current-password"></div>
        <button class="btn btn-primary btn-block">Đăng nhập</button>
      </form>
      <p class="muted">Chưa có tài khoản? <a href="#/register">Đăng ký khách hàng</a></p>
      <hr>
      <b>Tài khoản demo</b> <span class="muted">(bấm để điền sẵn)</span>
      <div class="demo-accounts">
        ${DEMO.map(([u, p, r]) => `<button class="btn" data-action="fill-login" data-u="${u}" data-p="${p}"><span><code>${u}</code> / <code>${p}</code> — ${r}</span></button>`).join('')}
      </div>
    </div>`;
}

/** Màn hình khách vãng lai đăng ký tài khoản khách hàng. */
async function renderRegister() {
  view().innerHTML = `
    <div class="card narrow">
      <h2>Đăng ký tài khoản khách hàng</h2>
      <form data-form="register">
        <div class="field"><label>Họ tên *</label><input name="fullName" required></div>
        <div class="field"><label>Tên đăng nhập * <small class="muted">(3-30 ký tự, không dấu)</small></label><input name="username" required></div>
        <div class="field"><label>Mật khẩu * <small class="muted">(≥ 6 ký tự)</small></label><input name="password" type="password" required minlength="6"></div>
        <div class="field"><label>Email</label><input name="email" type="email"></div>
        <div class="field"><label>Số điện thoại</label><input name="phone"></div>
        <button class="btn btn-primary btn-block">Đăng ký</button>
      </form>
    </div>`;
}

// ================= Giới thiệu đề tài =================
/** Màn hình công khai tóm tắt đề tài (phục vụ thuyết trình). */
async function renderAbout() {
  view().innerHTML = `
    <div class="about">
      <div class="page-head"><h1>Giới thiệu đề tài: Hệ thống quản lý bãi đỗ xe thông minh SmartParking</h1></div>
      <div class="card">
        <h2>1. Mô tả chung</h2>
        <p>SmartParking số hóa vận hành bãi gửi xe: mỗi chỗ đỗ gắn <b>cảm biến phát hiện xe</b>, sơ đồ chỗ trống cập nhật theo cảm biến
        nên không cần bắt xe đỗ đúng chỗ. Nhân viên ghi nhận xe vào/ra, hệ thống in mã vé kèm khu và chỗ gợi ý, cảnh báo bất thường
        (xe không vé, xe đỗ chỗ bảo trì, cảm biến mất tín hiệu) và <b>tự tính phí theo từng loại xe</b> (xe đạp, xe máy theo lượt ngày/đêm; ô tô theo giờ có mức trần).
        Khách hàng xem chỗ trống trực tuyến, đăng ký xe và <b>mua / gia hạn vé tháng</b>; xe có vé tháng hợp lệ ra vào miễn phí.
        Quản lý cấu hình chỗ đỗ, tài khoản và theo dõi doanh thu.</p>
      </div>
      <div class="card table-wrap">
        <h2>2. Actors và chức năng</h2>
        <table>
          <tr><td>Khách vãng lai</td><td><ul><li>Xem số chỗ trống, sơ đồ bãi</li><li>Xem bảng giá</li><li>Đăng ký tài khoản</li></ul></td></tr>
          <tr><td>Khách hàng</td><td><ul><li>Đăng ký xe của mình</li><li>Mua / gia hạn / hủy vé tháng</li><li>Xem vé còn bao nhiêu ngày, lịch sử gửi xe</li></ul></td></tr>
          <tr><td>Nhân viên bãi xe</td><td><ul><li>Ghi nhận xe vào: kiểm tra còn chỗ, in mã vé kèm chỗ gợi ý, nhận diện vé tháng</li><li>Ghi nhận xe ra: tra mã vé/biển số, tính phí</li><li>Xem xe trong bãi, xác nhận thanh toán vé tháng</li><li>Theo dõi cảm biến, xử lý cảnh báo bất thường</li></ul></td></tr>
          <tr><td>Cảm biến / gateway (thiết bị)</td><td><ul><li>Gửi giá trị đo có xe / trống của từng chỗ qua API thiết bị</li><li>Gửi tín hiệu định kỳ để hệ thống phát hiện cảm biến hỏng</li></ul></td></tr>
          <tr><td>Quản lý bãi xe</td><td><ul><li>Toàn bộ quyền của nhân viên</li><li>Thêm chỗ đỗ, đặt bảo trì</li><li>Quản lý tài khoản</li><li>Thống kê doanh thu</li></ul></td></tr>
        </table>
      </div>
      <div class="grid grid-2">
        <div class="card"><h2>3. Dạng sản phẩm &amp; công nghệ</h2><ul>
          <li><b>Dạng sản phẩm:</b> Web App (responsive, dùng được trên điện thoại)</li>
          <li><b>Frontend:</b> HTML5, CSS3, JavaScript ES6 (SPA, gọi REST API)</li>
          <li><b>Backend:</b> Java 21 thuần, JDK HttpServer, JDBC – Controller => Service => Repository</li>
          <li><b>Triển khai:</b> chạy local bằng <code>run.bat</code> hoặc Docker trên Render (miễn phí)</li></ul></div>
        <div class="card"><h2>4. Cơ sở dữ liệu</h2><ul>
          <li><b>Hệ QTCSDL:</b> SQLite (<code>data/smartparking.db</code>), chuyển được sang MySQL/PostgreSQL</li>
          <li><b>Bảng:</b> users, vehicles, parking_slots, monthly_passes, parking_sessions, sensor_alerts</li>
          <li>Khóa ngoại, CHECK, UNIQUE, chỉ mục; transaction khi xe vào/ra</li></ul></div>
      </div>
      <div class="card"><h2>5. Thể hiện lập trình hướng đối tượng</h2><ul>
        <li><b>Trừu tượng:</b> <code>Vehicle</code>, <code>MotorVehicle</code>, <code>User</code>, <code>AbstractPricingPolicy</code>, <code>AbstractRepository</code>; interface <code>PricingPolicy</code>, <code>Repository</code></li>
        <li><b>Kế thừa:</b> <code>Bicycle</code>, <code>Motorbike</code>, <code>Car</code> kế thừa <code>Vehicle</code>; <code>Admin</code>, <code>Attendant</code>, <code>Customer</code> kế thừa <code>User</code></li>
        <li><b>Đa hình:</b> <code>vehicle.calculateFee()</code>, <code>getMonthlyPassPrice()</code>, <code>normalizePlate()</code> khác nhau theo loại xe</li>
        <li><b>Đóng gói:</b> <code>ParkingSlot</code> (trạng thái chỉ đổi qua <code>applySensorReading()</code>), <code>MonthlyPass</code>, <code>ParkingSession</code>, <code>SensorAlert</code> tự kiểm soát chuyển trạng thái</li>
        <li><b>Mẫu thiết kế:</b> Strategy, Template Method, Factory, Singleton, Repository</li></ul></div>
    </div>`;
}

// ---------------- Xử lý sự kiện (event delegation, không dùng onclick inline) ----------------
/**
 * Các hành động khi bấm nút có thuộc tính data-action="ten".
 * Mỗi hàm nhận phần tử được bấm (đọc dữ liệu qua el.dataset), gọi API rồi vẽ lại màn hình.
 */
const actions = {
  'toggle-menu': () => $('#nav').classList.toggle('open'),
  'close-modal': closeModal,
  refresh: () => route(),
  logout: async () => {
    await api('POST', '/api/auth/logout', {});
    state.user = null;
    toast('Đã đăng xuất');
    location.hash = '#/availability';
    route();
  },
  'fill-login': el => {
    $('[name=username]').value = el.dataset.u;
    $('[name=password]').value = el.dataset.p;
  },
  checkout: async el => {
    const s = await api('POST', `/api/sessions/${el.dataset.id}/check-out`, {});
    toast(`Xe ${s.plate} đã ra. Thu ${money(s.fee)}`);
    state.checkout = null;
    renderGate();
  },
  'goto-checkout': async el => {
    state.checkout = await api('GET', `/api/sessions/lookup?q=${encodeURIComponent(el.dataset.code)}`);
    location.hash = '#/gate';
  },
  'session-tab': el => { state.sessionTab = el.dataset.tab; renderSessions(); },
  'pass-filter': el => { state.passFilter = el.dataset.filter; renderPassAdmin(); },
  'confirm-pass': async el => {
    if (!confirm(`Xác nhận đã thu ${money(el.dataset.price)} tiền vé tháng?`)) return;
    await api('POST', `/api/passes/${el.dataset.id}/confirm`, {});
    toast('Vé tháng đã có hiệu lực');
    renderPassAdmin();
  },
  'reject-pass': async el => {
    const reason = prompt('Lý do từ chối:', 'Khách không đến thanh toán');
    if (reason === null) return;
    await api('POST', `/api/passes/${el.dataset.id}/reject`, { reason });
    toast('Đã từ chối vé tháng');
    renderPassAdmin();
  },
  'request-pass': async el => {
    if (!confirm(`Đăng ký vé tháng cho xe ${el.dataset.plate}, giá ${money(el.dataset.price)}?`)) return;
    const p = await api('POST', '/api/passes', { vehicleId: el.dataset.id });
    toast(`Đã tạo vé ${fmtDate(p.startDate)} => ${fmtDate(p.endDate)}. Vui lòng thanh toán tại quầy.`);
    renderMyVehicles();
  },
  'cancel-pass': async el => {
    if (!confirm('Hủy vé tháng đang chờ thanh toán?')) return;
    await api('POST', `/api/passes/${el.dataset.id}/cancel`, {});
    toast('Đã hủy vé');
    renderMyPasses();
  },
  'delete-vehicle': async el => {
    if (!confirm('Xóa xe này khỏi tài khoản?')) return;
    await api('DELETE', `/api/vehicles/${el.dataset.id}`);
    toast('Đã xóa xe');
    renderMyVehicles();
  },
  'sensor-menu': el => {
    const { code, occupied, cut, sim } = el.dataset;
    if (sim !== 'true') return toast('Bộ giả lập đã tắt, dữ liệu đến từ cảm biến thật', 'error');
    const isCut = cut === 'true', occ = occupied === 'true';
    openModal(`Giả lập cảm biến ${code}`, `
      <p>Giá trị đo hiện tại: <b>${occ ? 'Có xe' : 'Trống'}</b> · Tín hiệu: <b>${isCut ? 'Đang bị ngắt' : 'Bình thường'}</b></p>
      <div class="modal-actions">
        ${isCut ? '' : `<button class="btn btn-primary" data-action="sensor-set" data-code="${esc(code)}" data-occupied="${!occ}">
          ${occ ? '🚙 Xe rời chỗ (báo Trống)' : '🚗 Xe đỗ vào (báo Có xe)'}</button>`}
        <button class="btn ${isCut ? 'btn-success' : 'btn-danger'}" data-action="sensor-signal" data-code="${esc(code)}" data-online="${isCut}">
          ${isCut ? 'Khôi phục tín hiệu' : 'Ngắt tín hiệu (mô phỏng cảm biến hỏng)'}</button>
      </div>`);
  },
  'sensor-set': async el => {
    const s = await api('POST', `/api/sensors/${encodeURIComponent(el.dataset.code)}/simulate`, { occupied: el.dataset.occupied });
    closeModal();
    toast(`Cảm biến ${s.code}: ${s.sensorOccupied ? 'có xe' : 'trống'}`);
    route();
  },
  'sensor-signal': async el => {
    const online = el.dataset.online === 'true';
    await api('POST', `/api/sensors/${encodeURIComponent(el.dataset.code)}/signal`, { online });
    closeModal();
    toast(online ? 'Đã khôi phục tín hiệu' : 'Đã ngắt tín hiệu – sau thời gian chờ sẽ sinh cảnh báo mất tín hiệu');
    route();
  },
  'resolve-alert': async el => {
    await api('POST', `/api/alerts/${el.dataset.id}/resolve`, {});
    toast('Đã đánh dấu xử lý');
    route();
  },
  'slot-menu': async el => {
    const { id, code, status } = el.dataset;
    if (status === 'OCCUPIED') return toast(`Cảm biến báo chỗ ${code} đang có xe`, 'error');
    const choice = prompt(`Chỗ ${code} (${status === 'MAINTENANCE' ? 'đang bảo trì' : 'đang trống'})\nGõ 1 = ${status === 'MAINTENANCE' ? 'Mở lại' : 'Chuyển bảo trì'}, 2 = Xóa chỗ`, '1');
    if (choice === '1') {
      await api('POST', `/api/slots/${id}/maintenance`, {});
      toast('Đã cập nhật trạng thái');
    } else if (choice === '2') {
      await api('DELETE', `/api/slots/${id}`);
      toast('Đã xóa chỗ đỗ');
    } else return;
    renderSlots();
  },
  'user-form': () => openModal('Thêm tài khoản', userFormHtml()),
  'toggle-user': async el => {
    const u = await api('POST', `/api/users/${el.dataset.id}/toggle-active`, {});
    toast(u.active ? 'Đã mở khóa tài khoản' : 'Đã khóa tài khoản');
    renderUsers();
  },
  'reset-password': async el => {
    const password = prompt(`Mật khẩu mới cho "${el.dataset.name}" (≥ 6 ký tự):`);
    if (!password) return;
    await api('POST', `/api/users/${el.dataset.id}/reset-password`, { password });
    toast('Đã đặt lại mật khẩu');
  },
};

/** Các hàm xử lý khi gửi form có thuộc tính data-form="ten"; nhận phần tử form, gọi API rồi cập nhật giao diện. */
const forms = {
  login: async f => {
    state.user = await api('POST', '/api/auth/login', { username: f.username.value, password: f.password.value });
    toast(`Xin chào ${state.user.fullName}`);
    location.hash = `#/${state.user.homeView}`;
    route();
  },
  register: async f => {
    await api('POST', '/api/auth/register', Object.fromEntries(new FormData(f)));
    toast('Đăng ký thành công, mời bạn đăng nhập');
    location.hash = '#/login';
  },
  password: async f => {
    await api('POST', '/api/auth/password', Object.fromEntries(new FormData(f)));
    f.reset();
    toast('Đổi mật khẩu thành công');
  },
  checkin: async f => {
    state.lastTicket = await api('POST', '/api/sessions/check-in', Object.fromEntries(new FormData(f)));
    toast(`Đã ghi nhận xe vào – vé ${state.lastTicket.ticketCode}`);
    renderGate();
  },
  lookup: async f => {
    state.checkout = await api('GET', `/api/sessions/lookup?q=${encodeURIComponent(f.q.value)}`);
    renderGate();
  },
  vehicle: async f => {
    await api('POST', '/api/vehicles', Object.fromEntries(new FormData(f)));
    toast('Đã thêm xe');
    renderMyVehicles();
  },
  slot: async f => {
    await api('POST', '/api/slots', Object.fromEntries(new FormData(f)));
    toast('Đã thêm chỗ đỗ');
    renderSlots();
  },
  user: async f => {
    await api('POST', '/api/users', Object.fromEntries(new FormData(f)));
    closeModal();
    toast('Đã tạo tài khoản');
    renderUsers();
  },
};

/** Bắt mọi cú bấm trên trang, tìm phần tử gần nhất có data-action và gọi hàm tương ứng; khóa nút trong lúc chờ để tránh bấm đúp. */
document.addEventListener('click', async e => {
  const el = e.target.closest('[data-action]');
  if (!el || !actions[el.dataset.action]) return;
  e.preventDefault();
  try {
    el.disabled = true;
    await actions[el.dataset.action](el);
  } catch (err) {
    toast(err.message, 'error');
  } finally {
    el.disabled = false;
  }
});

/** Bắt mọi lần gửi form có data-form; chặn tải lại trang, khóa nút gửi trong lúc chờ, báo lỗi bằng toast. */
document.addEventListener('submit', async e => {
  const f = e.target.closest('form[data-form]');
  if (!f || !forms[f.dataset.form]) return;
  e.preventDefault();
  const btn = f.querySelector('button:not([type=button])');
  try {
    if (btn) btn.disabled = true;
    await forms[f.dataset.form](f);
  } catch (err) {
    toast(err.message, 'error');
  } finally {
    if (btn) btn.disabled = false;
  }
});

/** Đổi phần "#/" trên URL (bấm menu, nút Back) => vẽ màn hình mới. */
window.addEventListener('hashchange', route);

/** Khởi động: hỏi máy chủ người dùng hiện tại (cookie phiên còn hạn không) rồi vẽ màn hình đầu tiên. */
(async function init() {
  try {
    state.user = (await api('GET', '/api/auth/me')).user;
  } catch {
    state.user = null;
  }
  route();
})();
