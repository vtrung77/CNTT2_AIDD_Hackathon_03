package com.fitslot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fitslot.model.Booking;
import com.fitslot.model.BookingStatus;
import com.fitslot.model.ClassCategory;
import com.fitslot.model.Trainer;
import com.fitslot.repository.BookingRepository;
import com.fitslot.repository.TrainerRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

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
  Trainer coach;

  @BeforeEach
  void setup() {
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
