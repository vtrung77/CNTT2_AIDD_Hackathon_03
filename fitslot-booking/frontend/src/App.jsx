import { useEffect, useRef, useState } from "react";
import { checkIn, createBooking, fetchBookings, fetchHealth, fetchTrainers } from "./api/bookingsApi";

const STATUS_LABELS = { BOOKED: "Đã đặt", CHECKED_IN: "Đã đến tập", CANCELLED: "Đã huỷ" };
const CATEGORY_LABELS = { YOGA: "Yoga", BOXING: "Boxing", FITNESS: "Thể hình" };
const money = (value) => `${value.toLocaleString("vi-VN")} ₫`;
const dateLabel = (date) => date.split("-").reverse().join("/");

function Modal({ title, onClose, children }) {
  const ref = useRef(null);
  useEffect(() => {
    const dialog = ref.current;
    dialog.showModal();
    return () => dialog.close();
  }, []);

  return (
    <dialog ref={ref} onCancel={onClose} aria-labelledby="modal-title">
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
          <h1>Lịch tập</h1>
          <button disabled={!today || !trainers.length} onClick={() => openModal("create")}>＋ Đặt buổi tập</button>
        </div>
        {banner && <div role="status" className={`banner ${banner.type}`}>{banner.text}</div>}
        <section>
          <div className="row toolbar">
            <h2>Danh sách buổi tập <span className="count">{bookings?.length}</span></h2>
            <div className="controls">
              {filterSelect("classType", "Tất cả loại lớp", CATEGORY_LABELS)}
              {filterSelect("status", "Tất cả trạng thái", STATUS_LABELS)}
            </div>
          </div>
          <div className="scroll">
            <table>
              <thead><tr>
                <th>Buổi</th><th>Ngày & giờ</th><th>Học viên</th><th>Huấn luyện viên</th>
                <th>Giá buổi</th><th>Trạng thái</th><th>Thao tác</th>
              </tr></thead>
              <tbody>
                {bookings?.map((booking) => (
                  <tr key={booking.id}>
                    <td>#{booking.id}</td>
                    <td><strong>{dateLabel(booking.sessionDate)}</strong><small>{booking.startTime} – {booking.endTime}</small></td>
                    <td>{booking.memberName}</td>
                    <td>{booking.trainer.name}<small>{CATEGORY_LABELS[booking.trainer.category]}</small></td>
                    <td>{money(booking.price)}</td>
                    <td><span className={`badge ${booking.status}`}>{STATUS_LABELS[booking.status]}</span></td>
                    <td><div className="actions">
                      {booking.status === "BOOKED" && booking.sessionDate === today &&
                        <button disabled={busy} onClick={() => submit(() => checkIn(booking.id),
                          () => `Đã check-in buổi #${booking.id}`)}>Check-in</button>}
                    </div></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {!bookings?.length && <p className="empty">{bookings ? "Không có buổi tập phù hợp." : "Đang tải…"}</p>}
        </section>
      </main>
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
