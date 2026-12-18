import { useEffect, useRef, useState } from "react";
import {
  cancelBooking, checkIn, createBooking, fetchBooking, fetchBookings, fetchHealth, fetchMonthlyReport,
  fetchTrainers, rescheduleBooking
} from "./api/bookingsApi";

const STATUS_LABELS = { BOOKED: "Đã đặt", CHECKED_IN: "Đã đến tập", CANCELLED: "Đã huỷ" };
const CATEGORY_LABELS = { YOGA: "Yoga", BOXING: "Boxing", FITNESS: "Thể hình" };
const PARTY_LABELS = { MEMBER: "Học viên", GYM: "Phòng tập" };
const money = (value) => `${value.toLocaleString("vi-VN")} ₫`;
const dateLabel = (date) => date ? date.split("-").reverse().join("/") : "—";

function addDays(date, days) {
  const value = new Date(date);
  value.setUTCDate(value.getUTCDate() + days);
  return value.toISOString().slice(0, 10);
}

function MonthlyReport({ month, onMonthChange }) {
  const [rows, setRows] = useState(null);
  const [error, setError] = useState("");
  useEffect(() => {
    let current = true;
    setRows(null);
    setError("");
    if (month) {
      fetchMonthlyReport(month).then(({ report }) => {
        if (current) setRows(report);
      }).catch((err) => {
        if (current) setError(err.message);
      });
    }
    return () => { current = false; };
  }, [month]);

  const total = (key) => rows.reduce((sum, row) => sum + row[key], 0);
  return (
    <section>
      <div className="row toolbar">
        <div>
          <h2>Doanh thu theo loại lớp</h2>
          <small>Tính theo ngày tập của các buổi đã đến tập hoặc đã huỷ.</small>
        </div>
        <input type="month" aria-label="Tháng báo cáo" value={month} onChange={(event) => onMonthChange(event.target.value)} />
      </div>
      {error && <p className="banner err" role="alert">{error}</p>}
      {!rows && !error && <p className="empty">{month ? "Đang tải…" : "Chọn tháng để xem báo cáo."}</p>}
      {rows && <div className="scroll">
        <table className="report">
          <thead><tr><th>Loại lớp</th><th>Đã đến tập</th><th>Đã huỷ</th><th>Doanh thu</th></tr></thead>
          <tbody>
            {rows.map((row) => (
              <tr key={row.classType}>
                <td>{CATEGORY_LABELS[row.classType]}</td>
                <td>{row.checkedInCount}</td><td>{row.cancelledCount}</td><td>{money(row.revenue)}</td>
              </tr>
            ))}
          </tbody>
          <tfoot><tr>
            <td>Tổng</td><td>{total("checkedInCount")}</td><td>{total("cancelledCount")}</td><td>{money(total("revenue"))}</td>
          </tr></tfoot>
        </table>
      </div>}
    </section>
  );
}

function BookingSummary({ booking }) {
  return (
    <div className="summary">
      <strong>{booking.memberName}</strong> · {booking.trainer.name}
      <p>{dateLabel(booking.sessionDate)} · {booking.startTime} – {booking.endTime}</p>
      <small>Giá {money(booking.price)} · Đã đổi {booking.rescheduleCount}/2 lần · Phí {money(booking.rescheduleFee)}</small>
      {booking.status === "CANCELLED" &&
        <p>{PARTY_LABELS[booking.cancelledBy]} huỷ ngày {dateLabel(booking.cancelledDate)} · Phạt {money(booking.cancelFee)} · Hoàn {money(booking.refundAmount)}</p>}
    </div>
  );
}

function BookingHistory({ id }) {
  const [detail, setDetail] = useState(null);
  const [error, setError] = useState("");
  useEffect(() => {
    let current = true;
    fetchBooking(id).then((data) => {
      if (current) setDetail(data);
    }).catch((err) => {
      if (current) setError(err.message);
    });
    return () => { current = false; };
  }, [id]);

  if (error) return <div role="alert" className="banner err">{error}</div>;
  if (!detail) return <p className="empty">Đang tải…</p>;
  return (
    <>
      <BookingSummary booking={detail.booking} />
      {!detail.history.length && <p>Chưa có bản ghi đổi lịch.</p>}
      {detail.history.map((entry) => (
        <div className="history" key={entry.id}>
          <div className="row"><strong>Ngày đổi {dateLabel(entry.createdAt)}</strong>{money(entry.fee)}</div>
          <small>{dateLabel(entry.oldDate)} {entry.oldStartTime} → {dateLabel(entry.newDate)} {entry.newStartTime}</small>
        </div>
      ))}
    </>
  );
}

function Modal({ title, onClose, children }) {
  const ref = useRef(null);
  useEffect(() => {
    const dialog = ref.current;
    dialog.showModal();
    return () => dialog.close();
  }, []);

  return (
    <dialog ref={ref} onCancel={(event) => { event.preventDefault(); onClose(); }} aria-labelledby="modal-title">
      <div className="row">
        <h2 id="modal-title">{title}</h2>
        <button type="button" className="close" aria-label="Đóng" onClick={onClose}>×</button>
      </div>
      {children}
    </dialog>
  );
}

export default function App() {
  const [today, setToday] = useState("");
  const [showReport, setShowReport] = useState(false);
  const [month, setMonth] = useState("");
  const [trainers, setTrainers] = useState([]);
  const [bookings, setBookings] = useState(null);
  const [filters, setFilters] = useState({ status: "", classType: "" });
  const [revision, setRevision] = useState(0);
  const [banner, setBanner] = useState(null);
  const [modal, setModal] = useState(null);
  const [busy, setBusy] = useState(false);
  const [formError, setFormError] = useState("");

  useEffect(() => {
    Promise.all([fetchHealth(), fetchTrainers()]).then(([health, data]) => {
      setToday(health.today);
      setMonth(health.today.slice(0, 7));
      setTrainers(data.trainers);
    }).catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  useEffect(() => {
    let current = true;
    fetchBookings(filters).then((data) => {
      if (current) setBookings(data.bookings);
    }).catch((err) => {
      if (current) {
        setBookings([]);
        setBanner({ type: "err", text: err.message });
      }
    });
    return () => { current = false; };
  }, [filters, revision]);

  function openModal(type, booking) {
    setFormError("");
    setModal({ type, booking });
  }

  async function submit(action, message) {
    setBusy(true);
    setFormError("");
    try {
      const result = await action();
      setBanner({ type: "ok", text: message(result) });
      setModal(null);
      setRevision((value) => value + 1);
    } catch (err) {
      if (modal) setFormError(err.message);
      else setBanner({ type: "err", text: err.message });
    } finally {
      setBusy(false);
    }
  }

  function handleCreate(event) {
    event.preventDefault();
    const data = Object.fromEntries(new FormData(event.currentTarget));
    submit(() => createBooking({ ...data, trainerId: Number(data.trainerId) }),
      ({ booking }) => `Đã đặt buổi #${booking.id}`);
  }

  function handleReschedule(event) {
    event.preventDefault();
    const data = Object.fromEntries(new FormData(event.currentTarget));
    submit(() => rescheduleBooking(modal.booking.id, data),
      ({ booking, fee }) => `Đã đổi buổi #${booking.id} · Phí lần này ${money(fee)} · Tổng phí ${money(booking.rescheduleFee)}`);
  }

  function handleCancel(event) {
    event.preventDefault();
    const party = new FormData(event.currentTarget).get("cancelledBy");
    submit(() => cancelBooking(modal.booking.id, party), ({ booking }) =>
      `Đã huỷ buổi #${booking.id} · Phạt ${money(booking.cancelFee)} · Hoàn ${money(booking.refundAmount)}`);
  }

  function filterSelect(name, label, options) {
    return (
      <select aria-label={label} value={filters[name]} onChange={(event) => {
        setFilters({ ...filters, [name]: event.target.value });
        setBanner(null);
      }}>
        <option value="">{label}</option>
        {Object.entries(options).map(([key, text]) => <option key={key} value={key}>{text}</option>)}
      </select>
    );
  }

  return (
    <>
      <header>
        <div className="brand"><span aria-hidden="true">F</span> FitSlot</div>
        <div className="today">Hôm nay · {dateLabel(today)}</div>
      </header>
      <main>
        <div className="row heading">
          <h1>{showReport ? "Báo cáo tháng" : "Lịch tập"}</h1>
          <div className="controls">
            <button className="secondary" disabled={busy} onClick={() => { setShowReport(!showReport); setBanner(null); }}>
              {showReport ? "← Lịch tập" : "Báo cáo tháng"}
            </button>
            {!showReport && <button disabled={busy || !today || !trainers.length} onClick={() => openModal("create")}>＋ Đặt buổi tập</button>}
          </div>
        </div>
        {banner && <div role="status" className={`banner ${banner.type}`}>{banner.text}</div>}
        {showReport ? <MonthlyReport month={month} onMonthChange={setMonth} /> : (
          <section>
            <div className="row toolbar">
              <h2>Danh sách buổi tập <span className="count">{bookings?.length}</span></h2>
              <div className="controls">
                {filterSelect("classType", "Tất cả loại lớp", CATEGORY_LABELS)}
                {filterSelect("status", "Tất cả trạng thái", STATUS_LABELS)}
              </div>
            </div>
            <div className="scroll">
              <table className="bookings">
                <thead><tr>
                  <th>Buổi</th><th>Ngày & giờ</th><th>Học viên</th><th>Huấn luyện viên</th>
                  <th>Giá buổi</th><th>Trạng thái</th><th>Thao tác</th>
                </tr></thead>
                <tbody>
                  {bookings?.map((booking) => (
                    <tr key={booking.id}>
                      <td>#{booking.id}</td>
                      <td><strong>{dateLabel(booking.sessionDate)}</strong><small>{booking.startTime} – {booking.endTime}</small></td>
                      <td data-label="Học viên">{booking.memberName}</td>
                      <td data-label="Huấn luyện viên">{booking.trainer.name}<small>{CATEGORY_LABELS[booking.trainer.category]}</small></td>
                      <td>{money(booking.price)}</td>
                      <td><span className={`badge ${booking.status}`}>{STATUS_LABELS[booking.status]}</span></td>
                      <td><div className="actions">
                        {booking.status === "BOOKED" && booking.sessionDate === today &&
                          <button disabled={busy} onClick={() => submit(() => checkIn(booking.id),
                            () => `Đã check-in buổi #${booking.id}`)}>Check-in</button>}
                        {booking.status === "BOOKED" && today && booking.sessionDate > today && booking.rescheduleCount < 2 &&
                          <button disabled={busy} onClick={() => openModal("move", booking)}>Đổi lịch</button>}
                        <button className="secondary" disabled={busy} onClick={() => openModal("history", booking)}>Lịch sử</button>
                        {booking.status === "BOOKED" &&
                          <button className="danger" disabled={busy} onClick={() => openModal("cancel", booking)}>Huỷ buổi</button>}
                      </div></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            {!bookings?.length && <p className="empty">{bookings ? "Không có buổi tập phù hợp." : "Đang tải…"}</p>}
          </section>)}
      </main>
      {modal?.type === "cancel" &&
        <Modal title={`Huỷ buổi #${modal.booking.id}`} onClose={() => !busy && setModal(null)}>
          <BookingSummary booking={modal.booking} />
          <form onSubmit={handleCancel}>
            <label>Bên yêu cầu huỷ
              <select name="cancelledBy" defaultValue="" required>
                <option value="" disabled>Chọn bên huỷ</option>
                {Object.entries(PARTY_LABELS).map(([key, label]) => <option key={key} value={key}>{label} ({key})</option>)}
              </select>
            </label>
            <small>
              {modal.booking.sessionDate < today
                ? "Buổi đã quá hạn. Nếu học viên huỷ, toàn bộ giá và phí đổi lịch sẽ được giữ lại."
                : "Học viên huỷ có thể chịu phí phạt và không được hoàn phí đổi lịch."}
              {" "}Phòng tập huỷ sẽ hoàn đủ giá buổi và phí đổi lịch.
            </small>
            {formError && <div role="alert" className="banner err">{formError}</div>}
            <button className="confirm-cancel" disabled={busy}>Xác nhận huỷ</button>
          </form>
        </Modal>}
      {modal?.type === "history" &&
        <Modal title={`Lịch sử đổi lịch #${modal.booking.id}`} onClose={() => setModal(null)}>
          <BookingHistory id={modal.booking.id} />
        </Modal>}
      {modal?.type === "move" &&
        <Modal title={`Đổi lịch #${modal.booking.id}`} onClose={() => !busy && setModal(null)}>
          <BookingSummary booking={modal.booking} />
          <form onSubmit={handleReschedule}>
            <div className="fields">
              <label>Ngày mới<input type="date" name="newDate" defaultValue={modal.booking.sessionDate}
                min={addDays(today, 1)} max={addDays(modal.booking.sessionDate, 7)} required /></label>
              <label>Giờ mới<input type="time" name="newStartTime" defaultValue={modal.booking.startTime}
                min="06:00" step="1800" required /></label>
            </div>
            <small>Buổi tập kéo dài {modal.booking.trainer.sessionMinutes} phút và phải kết thúc trước hoặc đúng 22:00.
              Phí đổi theo giờ mới là 10% trước 12:00, 20% từ 12:00 đến trước 17:00 và 30% từ 17:00.</small>
            {formError && <div role="alert" className="banner err">{formError}</div>}
            <button disabled={busy}>Xác nhận đổi lịch</button>
          </form>
        </Modal>}
      {modal?.type === "create" &&
        <Modal title="Đặt buổi tập" onClose={() => !busy && setModal(null)}>
          <form onSubmit={handleCreate}>
            <label>Huấn luyện viên
              <select name="trainerId" required>
                {trainers.map((t) => <option key={t.id} value={t.id}>
                  {t.name} · {CATEGORY_LABELS[t.category]} · {money(t.sessionPrice)} · {t.sessionMinutes} phút
                </option>)}
              </select>
            </label>
            <label>Học viên<input name="memberName" placeholder="Họ và tên" maxLength={100} required /></label>
            <div className="fields">
              <label>Ngày tập<input name="sessionDate" type="date" defaultValue={today} min={today} required /></label>
              <label>Giờ bắt đầu<input name="startTime" type="time" step="1800" min="06:00" required /></label>
            </div>
            {formError && <div role="alert" className="banner err">{formError}</div>}
            <button disabled={busy}>Đặt buổi</button>
          </form>
        </Modal>}
    </>
  );
}
