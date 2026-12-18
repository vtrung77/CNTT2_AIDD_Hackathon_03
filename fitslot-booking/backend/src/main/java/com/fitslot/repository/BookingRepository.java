package com.fitslot.repository;

import com.fitslot.dto.MonthlyRow;
import com.fitslot.model.Booking;
import com.fitslot.model.BookingStatus;
import com.fitslot.model.ClassCategory;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface BookingRepository extends JpaRepository<Booking, Long> {
  @Query("""
      select b from Booking b join fetch b.trainer t
      where (:status is null or b.status = :status)
        and (:classType is null or t.category = :classType)
      order by b.sessionDate, b.startTime, b.id
      """)
  List<Booking> listBookings(BookingStatus status, ClassCategory classType);

  @Query("""
      select new com.fitslot.dto.MonthlyRow(b.trainer.category,
          sum(case when b.status = :checkedIn then 1 else 0 end),
          sum(case when b.status = :cancelled then 1 else 0 end),
          sum(b.price + b.rescheduleFee - b.refundAmount))
      from Booking b
      where b.sessionDate between :firstDay and :lastDay
        and b.status in (:checkedIn, :cancelled)
      group by b.trainer.category
      """)
  List<MonthlyRow> monthlyReport(LocalDate firstDay, LocalDate lastDay,
      BookingStatus checkedIn, BookingStatus cancelled);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select b from Booking b where b.id = :id")
  Optional<Booking> findForUpdate(Long id);

  List<Booking> findByTrainerIdAndSessionDateAndStatusIn(Long trainerId, LocalDate sessionDate, List<BookingStatus> statuses);
}
