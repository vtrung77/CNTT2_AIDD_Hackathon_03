package com.fitslot.service;

import com.fitslot.dto.CreateBookingRequest;
import com.fitslot.dto.RescheduleRequest;
import com.fitslot.exception.ApiException;
import com.fitslot.model.Booking;
import com.fitslot.model.BookingStatus;
import com.fitslot.model.CancelledBy;
import com.fitslot.model.ClassCategory;
import com.fitslot.model.RescheduleLog;
import com.fitslot.model.Trainer;
import com.fitslot.repository.BookingRepository;
import com.fitslot.repository.RescheduleLogRepository;
import com.fitslot.repository.TrainerRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
  public static final LocalTime OPENING_TIME = LocalTime.of(6, 0);
  public static final LocalTime CLOSING_TIME = LocalTime.of(22, 0);
  private static final List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.BOOKED, BookingStatus.CHECKED_IN);

  private final BookingRepository bookingRepository;
  private final TrainerRepository trainerRepository;
  private final RescheduleLogRepository logs;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      TrainerRepository trainerRepository,
      RescheduleLogRepository logs,
      @Value("${fitslot.today}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.trainerRepository = trainerRepository;
    this.logs = logs;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  /** HH:mm, minutes 00 or 30, the session starts at 06:00 or later and ends at 22:00 or earlier. */
  public LocalTime parseStartTime(String rawTime, String fieldName, int sessionMinutes) {
    if (rawTime == null || !rawTime.matches("^\\d{2}:\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid HH:mm time");
    }
    LocalTime time;
    try {
      time = LocalTime.parse(rawTime);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid time");
    }
    if (time.getMinute() != 0 && time.getMinute() != 30) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must start on the hour or half hour");
    }
    if (time.isBefore(OPENING_TIME) || time.isAfter(CLOSING_TIME.minusMinutes(sessionMinutes))) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "The session must start at 06:00 or later and end by 22:00");
    }
    return time;
  }

  /** Each session runs from its start (included) to its end (excluded): 08:00-09:00 and 09:00-10:00 do not overlap. */
  public static boolean timesOverlap(LocalTime startA, LocalTime endA, LocalTime startB, LocalTime endB) {
    return startA.isBefore(endB) && startB.isBefore(endA);
  }

  public List<Trainer> listTrainers() {
    return trainerRepository.findAllByOrderByIdAsc();
  }

  /** Sessions are listed by session date, then start time (earliest first), then id. */
  public List<Booking> listBookings(String status, String classType) {
    return bookingRepository.listBookings(
        parseFilter(BookingStatus.class, status, "status"),
        parseFilter(ClassCategory.class, classType, "classType"));
  }

  private <E extends Enum<E>> E parseFilter(Class<E> type, String value, String name) {
    if (value == null || value.isEmpty()) return null;
    try {
      return Enum.valueOf(type, value);
    } catch (IllegalArgumentException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid " + name + " filter");
    }
  }

  private Booking requireBooked(Long id) {
    Booking booking = bookingRepository.findForUpdate(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED sessions can be updated");
    }
    return booking;
  }

  @Transactional
  public Booking checkIn(Long id) {
    Booking booking = requireBooked(id);
    if (!booking.getSessionDate().equals(getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "Check-in is only allowed on the session date");
    }
    booking.setStatus(BookingStatus.CHECKED_IN);
    return booking;
  }

  @Transactional
  public Booking cancel(Long id, String cancelledBy) {
    CancelledBy party;
    try {
      party = CancelledBy.valueOf(cancelledBy == null ? "" : cancelledBy);
    } catch (IllegalArgumentException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "cancelledBy must be MEMBER or GYM");
    }
    Booking booking = requireBooked(id);
    LocalDate today = getToday();
    int price = booking.getPrice();
    if (party == CancelledBy.GYM) {
      booking.setCancelFee(0);
      booking.setRefundAmount(price + booking.getRescheduleFee());
    } else {
      long days = ChronoUnit.DAYS.between(today, booking.getSessionDate());
      int fee = memberCancelFee(price, days);
      booking.setCancelFee(fee);
      booking.setRefundAmount(price - fee);
    }
    booking.setCancelledBy(party);
    booking.setCancelledDate(today);
    booking.setStatus(BookingStatus.CANCELLED);
    return booking;
  }

  private int memberCancelFee(int price, long days) {
    if (days < 0) return price;
    if (days == 0) return roundedFee(price, 50);
    if (days <= 2) return roundedFee(price, 30);
    return 0;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> detail(Long id) {
    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    return Map.of("booking", booking, "history", logs.findByBooking_IdOrderByIdAsc(id));
  }

  static int roundedFee(int price, int percent) {
    return Math.toIntExact(((price * (long) percent + 50_000L) / 100_000L) * 1_000L);
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Map<String, Object> reschedule(Long id, RescheduleRequest request) {
    Booking booking = requireBooked(id);
    LocalDate today = getToday();
    if (!booking.getSessionDate().isAfter(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Reschedule at least one day before the session");
    }
    if (booking.getRescheduleCount() >= 2) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum of two reschedules reached");
    }
    LocalDate date = parseStrictDate(request.newDate(), "newDate");
    if (!date.isAfter(today) || date.isAfter(booking.getSessionDate().plusDays(7))) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Choose a future date within 7 days after the current session");
    }
    Trainer trainer = lockTrainer(booking.getTrainer().getId());
    LocalTime time = parseStartTime(request.newStartTime(), "newStartTime", trainer.getSessionMinutes());
    if (date.equals(booking.getSessionDate()) && time.equals(booking.getStartTime())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Choose a different date or time");
    }
    ensureAvailable(trainer, date, time, id);

    int percent = time.getHour() < 12 ? 10 : time.getHour() < 17 ? 20 : 30;
    int fee = roundedFee(booking.getPrice(), percent);
    RescheduleLog log = new RescheduleLog(booking, date, time, fee, today);
    booking.setSessionDate(date);
    booking.setStartTime(time);
    booking.setRescheduleCount(booking.getRescheduleCount() + 1);
    booking.setRescheduleFee(booking.getRescheduleFee() + fee);
    logs.save(log);
    return Map.of("booking", booking, "fee", fee, "history", logs.findByBooking_IdOrderByIdAsc(id));
  }

  // Serialize slot allocation per trainer for both creation and rescheduling.
  private Trainer lockTrainer(Long id) {
    return trainerRepository.findForUpdate(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Trainer not found"));
  }

  private void ensureAvailable(Trainer trainer, LocalDate date, LocalTime start, Long excludedId) {
    LocalTime end = start.plusMinutes(trainer.getSessionMinutes());
    boolean busy = bookingRepository.findByTrainerIdAndSessionDateAndStatusIn(trainer.getId(), date, ACTIVE_STATUSES).stream()
        .filter(other -> !other.getId().equals(excludedId))
        .anyMatch(other -> timesOverlap(start, end, other.getStartTime(), other.getEndTime()));
    if (busy) {
      throw new ApiException(HttpStatus.CONFLICT, "The trainer already has a session at this time");
    }
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Booking createBooking(CreateBookingRequest request) {
    if (request == null || request.getMemberName() == null || request.getMemberName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "memberName is required");
    }
    if (request.getTrainerId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "trainerId is required");
    }
    Trainer trainer = lockTrainer(request.getTrainerId());
    LocalDate sessionDate = parseStrictDate(request.getSessionDate(), "sessionDate");
    if (sessionDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "sessionDate cannot be in the past");
    }
    LocalTime startTime = parseStartTime(request.getStartTime(), "startTime", trainer.getSessionMinutes());
    ensureAvailable(trainer, sessionDate, startTime, null);

    Booking booking = new Booking();
    booking.setTrainer(trainer);
    booking.setMemberName(request.getMemberName().trim());
    booking.setSessionDate(sessionDate);
    booking.setStartTime(startTime);
    booking.setPrice(trainer.getSessionPrice());
    booking.setStatus(BookingStatus.BOOKED);
    return bookingRepository.save(booking);
  }
}
