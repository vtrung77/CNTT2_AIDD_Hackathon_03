async function parseResponse(res) {
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `Request failed (${res.status})`);
  }
  return data;
}

export async function fetchHealth() {
  return parseResponse(await fetch("/api/health"));
}

export async function fetchTrainers() {
  return parseResponse(await fetch("/api/trainers"));
}

export async function fetchBookings({ status = "", classType = "" } = {}) {
  const params = new URLSearchParams();
  if (status) params.set("status", status);
  if (classType) params.set("classType", classType);
  const query = params.toString();
  return parseResponse(await fetch(`/api/bookings${query ? `?${query}` : ""}`));
}

export async function checkIn(id) {
  return parseResponse(await fetch(`/api/bookings/${id}/check-in`, { method: "POST" }));
}

export async function fetchBooking(id) {
  return parseResponse(await fetch(`/api/bookings/${id}`));
}

export async function fetchMonthlyReport(month) {
  return parseResponse(await fetch(`/api/reports/monthly?month=${encodeURIComponent(month)}`));
}

export function cancelBooking(id, cancelledBy) {
  return postBooking(`/${id}/cancel`, { cancelledBy });
}

export function rescheduleBooking(id, payload) {
  return postBooking(`/${id}/reschedule`, payload);
}

export function createBooking(payload) {
  return postBooking("", payload);
}

async function postBooking(path, payload) {
  return parseResponse(
    await fetch(`/api/bookings${path}`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    })
  );
}
