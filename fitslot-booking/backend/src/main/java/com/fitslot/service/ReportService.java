package com.fitslot.service;

import com.fitslot.dto.MonthlyRow;
import com.fitslot.exception.ApiException;
import com.fitslot.model.BookingStatus;
import com.fitslot.model.ClassCategory;
import com.fitslot.repository.BookingRepository;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ReportService {
  private final BookingRepository bookings;

  public ReportService(BookingRepository bookings) {
    this.bookings = bookings;
  }

  public List<MonthlyRow> monthly(String month) {
    if (month == null || !month.matches("[0-9]{4}-(0[1-9]|1[0-2])") || month.startsWith("0000")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month must be a valid YYYY-MM month");
    }
    YearMonth period = YearMonth.parse(month);
    var rows = new EnumMap<ClassCategory, MonthlyRow>(ClassCategory.class);
    for (ClassCategory type : ClassCategory.values()) {
      rows.put(type, new MonthlyRow(type, 0, 0, 0));
    }
    for (MonthlyRow row : bookings.monthlyReport(period.atDay(1), period.atEndOfMonth(),
        BookingStatus.CHECKED_IN, BookingStatus.CANCELLED)) {
      rows.put(row.classType(), row);
    }
    return List.copyOf(rows.values());
  }
}
