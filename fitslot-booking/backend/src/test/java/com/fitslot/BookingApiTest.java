package com.fitslot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fitslot.model.Booking;
import com.fitslot.model.BookingStatus;
import com.fitslot.model.ClassCategory;
import com.fitslot.model.Trainer;
import com.fitslot.repository.BookingRepository;
import com.fitslot.repository.RescheduleLogRepository;
import com.fitslot.repository.TrainerRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:booking;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=update", "fitslot.today=2031-03-29"
})
@AutoConfigureMockMvc
class BookingApiTest {
  static final LocalDate TODAY = LocalDate.of(2031, 3, 29);
  @Autowired MockMvc http;
  @Autowired BookingRepository bookings;
  @Autowired TrainerRepository trainers;
  @Autowired RescheduleLogRepository logs;
  @Autowired JdbcTemplate jdbc;
  Trainer coach;

  @BeforeEach
  void setup() {
    logs.deleteAll();
    bookings.deleteAll();
    trainers.deleteAll();
    coach = trainer(ClassCategory.YOGA);
  }

  Trainer trainer(ClassCategory type) {
    Trainer trainer = new Trainer();
    trainer.setName("Coach");
    trainer.setCategory(type);
    trainer.setSessionMinutes(90);
    trainer.setSessionPrice(195000);
    return trainers.save(trainer);
  }

  Booking book(Trainer trainer, int days, String time, BookingStatus status) {
    Booking booking = new Booking();
    booking.setTrainer(trainer);
    booking.setMemberName("Test member");
    booking.setSessionDate(TODAY.plusDays(days));
    booking.setStartTime(LocalTime.parse(time));
    booking.setStatus(status);
    booking.setPrice(trainer.getSessionPrice());
    return bookings.save(booking);
  }

  @Test
  void ordersByDayTimeAndNumericIdWithOrWithoutFilters() throws Exception {
    Booking later = book(coach, 1, "06:00", BookingStatus.BOOKED);
    Booking first = book(coach, 0, "17:00", BookingStatus.BOOKED);
    Booking second = book(trainer(ClassCategory.YOGA), 0, "17:00", BookingStatus.BOOKED);
    book(coach, 0, "08:00", BookingStatus.CANCELLED);
    book(trainer(ClassCategory.BOXING), 0, "09:00", BookingStatus.BOOKED);
    http.perform(get("/api/bookings")).andExpect(status().isOk())
        .andExpect(jsonPath("$.bookings.length()").value(5))
        .andExpect(jsonPath("$.bookings[0].startTime").value("08:00"))
        .andExpect(jsonPath("$.bookings[4].id").value(later.getId()));
    http.perform(get("/api/bookings?classType=YOGA&status=BOOKED"))
        .andExpect(jsonPath("$.bookings.length()").value(3))
        .andExpect(jsonPath("$.bookings[0].id").value(first.getId()))
        .andExpect(jsonPath("$.bookings[1].id").value(second.getId()))
        .andExpect(jsonPath("$.bookings[2].id").value(later.getId()));
    for (String query : new String[]{"classType=yoga", "status=UNKNOWN"}) {
      http.perform(get("/api/bookings?" + query))
          .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").isString());
    }
  }

  ResultActions cancel(long id, String party) throws Exception {
    return http.perform(post("/api/bookings/{id}/cancel", id).contentType("application/json")
        .content(party == null ? "{}" : "{\"cancelledBy\":\"" + party + "\"}"));
  }

  @ParameterizedTest
  @CsvSource({"MEMBER,-1,195000,0", "MEMBER,0,98000,97000", "MEMBER,1,59000,136000",
      "MEMBER,2,59000,136000", "MEMBER,3,0,195000", "GYM,-1,0,228000", "GYM,2,0,228000"})
  void cancelsByNoticeAndParty(String party, int days, int fee, int refund) throws Exception {
    Booking booking = book(coach, days, "11:00", BookingStatus.BOOKED);
    booking.setRescheduleFee(33000);
    bookings.save(booking);
    cancel(booking.getId(), party).andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.status").value("CANCELLED"))
        .andExpect(jsonPath("$.booking.cancelledBy").value(party))
        .andExpect(jsonPath("$.booking.cancelledDate").value(TODAY.toString()))
        .andExpect(jsonPath("$.booking.cancelFee").value(fee))
        .andExpect(jsonPath("$.booking.refundAmount").value(refund))
        .andExpect(jsonPath("$.booking.rescheduleFee").value(33000));
    cancel(booking.getId(), party).andExpect(status().isConflict());
    assertThat(bookings.findById(booking.getId()).orElseThrow().getRefundAmount()).isEqualTo(refund);
  }

  @Test
  void roundsDownBelowHalfButKeepsTheExactPriceForNoShows() throws Exception {
    Booking upcoming = book(coach, 0, "08:00", BookingStatus.BOOKED);
    upcoming.setPrice(196998);
    bookings.save(upcoming);
    cancel(upcoming.getId(), "MEMBER").andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.cancelFee").value(98000))
        .andExpect(jsonPath("$.booking.refundAmount").value(98998));
    Booking missed = book(coach, -1, "08:00", BookingStatus.BOOKED);
    missed.setPrice(196998);
    bookings.save(missed);
    cancel(missed.getId(), "MEMBER").andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.cancelFee").value(196998))
        .andExpect(jsonPath("$.booking.refundAmount").value(0));
  }

  @Test
  void rejectsInvalidCancellations() throws Exception {
    Long id = book(coach, 0, "08:00", BookingStatus.BOOKED).getId();
    for (String party : new String[]{null, "", "gym", "TRAINER"}) {
      cancel(id, party).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").isString());
    }
    cancel(-1, "GYM").andExpect(status().isNotFound()).andExpect(jsonPath("$.error").isString());
    cancel(book(coach, 0, "10:00", BookingStatus.CHECKED_IN).getId(), "MEMBER")
        .andExpect(status().isConflict()).andExpect(jsonPath("$.error").isString());
    assertThat(bookings.findById(id).orElseThrow().getStatus()).isEqualTo(BookingStatus.BOOKED);
  }

  @Test
  void reportsBySessionMonthAcrossBoundariesAndFillsMissingTypes() throws Exception {
    Booking first = book(coach, -28, "09:00", BookingStatus.CHECKED_IN);
    first.setRescheduleFee(12000);
    bookings.save(first);
    book(coach, -29, "09:00", BookingStatus.CHECKED_IN);
    book(coach, -2, "09:00", BookingStatus.BOOKED);
    cancel(book(coach, 2, "09:00", BookingStatus.BOOKED).getId(), "MEMBER").andExpect(status().isOk());
    cancel(book(coach, 3, "09:00", BookingStatus.BOOKED).getId(), "GYM").andExpect(status().isOk());
    String url = "/api/reports/monthly";
    http.perform(get(url).param("month", "2031-03")).andExpect(status().isOk())
        .andExpect(jsonPath("$.report.length()").value(3))
        .andExpect(jsonPath("$.report[0].classType").value("YOGA"))
        .andExpect(jsonPath("$.report[0].checkedInCount").value(1))
        .andExpect(jsonPath("$.report[0].cancelledCount").value(1))
        .andExpect(jsonPath("$.report[0].revenue").value(266000))
        .andExpect(jsonPath("$.report[1].classType").value("BOXING"))
        .andExpect(jsonPath("$.report[1].revenue").value(0))
        .andExpect(jsonPath("$.report[2].classType").value("FITNESS"))
        .andExpect(jsonPath("$.report[2].cancelledCount").value(0));
    http.perform(get(url)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").isString());
    for (String month : new String[]{"", "2031-3", "2031-00", "2031-13", "2031-12-01"}) {
      http.perform(get(url).param("month", month)).andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.error").isString());
    }
  }

  ResultActions move(long id, String date, String time) throws Exception {
    return http.perform(post("/api/bookings/{id}/reschedule", id).contentType("application/json")
        .content("""
            {"newDate":"%s","newStartTime":"%s"}
            """.formatted(date, time)));
  }

  @Test
  void recordsBothChangesIncludingOldValuesAndLimitsFurtherChanges() throws Exception {
    Long id = book(coach, 1, "09:00", BookingStatus.BOOKED).getId();
    String next = TODAY.plusDays(8).toString();
    move(id, next, "11:30").andExpect(status().isOk()).andExpect(jsonPath("$.fee").value(20000))
        .andExpect(jsonPath("$.history[0].oldStartTime").value("09:00"))
        .andExpect(jsonPath("$.history[0].createdAt").value(TODAY.toString()));
    move(id, next, "12:00").andExpect(status().isOk()).andExpect(jsonPath("$.fee").value(39000))
        .andExpect(jsonPath("$.history[1].oldStartTime").value("11:30"))
        .andExpect(jsonPath("$.history[1].newStartTime").value("12:00"));
    move(id, next, "17:00").andExpect(status().isConflict());
    http.perform(get("/api/bookings/{id}", id)).andExpect(status().isOk())
        .andExpect(jsonPath("$.history.length()").value(2))
        .andExpect(jsonPath("$.booking.rescheduleCount").value(2))
        .andExpect(jsonPath("$.booking.rescheduleFee").value(59000));
  }

  @ParameterizedTest
  @CsvSource({"06:00,20000", "16:30,39000", "17:00,59000", "20:30,59000"})
  void acceptsBoundaryTimesAndChargesByNewStart(String time, int fee) throws Exception {
    Long id = book(coach, 2, "09:00", BookingStatus.BOOKED).getId();
    move(id, TODAY.plusDays(1).toString(), time).andExpect(status().isOk())
        .andExpect(jsonPath("$.fee").value(fee));
  }

  @Test
  void rejectsBadSlotsAndIneligibleBookingsWithoutLogging() throws Exception {
    String tomorrow = TODAY.plusDays(1).toString();
    Long id = book(coach, 1, "09:00", BookingStatus.BOOKED).getId();
    for (String time : new String[]{"05:30", "09:00", "9:30", "09:15", "12:00:00", "21:00", "24:00"}) {
      move(id, tomorrow, time).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").isString());
    }
    for (String date : new String[]{"2031-02-29", TODAY.toString(), TODAY.plusDays(9).toString()}) {
      move(id, date, "08:00").andExpect(status().isBadRequest());
    }
    move(-1, tomorrow, "08:00").andExpect(status().isNotFound());
    http.perform(get("/api/bookings/-1")).andExpect(status().isNotFound());
    for (Booking b : new Booking[]{book(coach, 0, "10:00", BookingStatus.BOOKED),
        book(coach, -1, "10:00", BookingStatus.BOOKED), book(coach, 1, "10:00", BookingStatus.CANCELLED),
        book(coach, 2, "10:00", BookingStatus.CHECKED_IN)}) {
      move(b.getId(), tomorrow, "12:00").andExpect(status().isConflict());
    }
    assertThat(logs.count()).isZero();
  }

  @Test
  void excludesCancelledAndSelfButBlocksPartialOverlap() throws Exception {
    Long id = book(coach, 1, "18:00", BookingStatus.BOOKED).getId();
    String next = TODAY.plusDays(2).toString();
    book(coach, 2, "13:00", BookingStatus.CHECKED_IN);
    book(coach, 2, "16:00", BookingStatus.BOOKED);
    book(coach, 2, "17:30", BookingStatus.CANCELLED);
    move(id, next, "14:00").andExpect(status().isConflict());
    move(id, next, "15:30").andExpect(status().isConflict());
    move(id, next, "17:30").andExpect(status().isOk());
    move(id, next, "18:00").andExpect(status().isOk());
  }

  @Test
  void rollsBackBookingWhenHistoryInsertFails() {
    Long id = book(coach, 1, "09:00", BookingStatus.BOOKED).getId();
    jdbc.execute("alter table reschedule_logs add constraint reject_fee check (fee = 0)");
    try {
      assertThatThrownBy(() -> move(id, TODAY.plusDays(2).toString(), "11:30"))
          .hasRootCauseInstanceOf(java.sql.SQLException.class);
    } finally {
      jdbc.execute("alter table reschedule_logs drop constraint reject_fee");
    }
    Booking original = bookings.findById(id).orElseThrow();
    assertThat(original.getSessionDate()).isEqualTo(TODAY.plusDays(1));
    assertThat(original.getRescheduleCount()).isZero();
    assertThat(original.getRescheduleFee()).isZero();
    assertThat(logs.count()).isZero();
  }

  @Test
  void checksInOnlyOnceOnConfiguredDate() throws Exception {
    String url = "/api/bookings/{id}/check-in";
    Long id = book(coach, 0, "06:00", BookingStatus.BOOKED).getId();
    http.perform(post(url, id)).andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.status").value("CHECKED_IN"));
    assertThat(bookings.findById(id).orElseThrow().getStatus()).isEqualTo(BookingStatus.CHECKED_IN);
    for (Long invalid : new Long[]{id, book(coach, 0, "11:00", BookingStatus.CANCELLED).getId(),
        book(coach, 1, "11:00", BookingStatus.BOOKED).getId(),
        book(coach, -1, "11:00", BookingStatus.BOOKED).getId()}) {
      http.perform(post(url, invalid)).andExpect(status().isConflict())
          .andExpect(jsonPath("$.error").isString());
    }
    http.perform(post(url, -1)).andExpect(status().isNotFound()).andExpect(jsonPath("$.error").isString());
  }
}
