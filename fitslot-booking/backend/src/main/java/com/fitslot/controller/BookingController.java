package com.fitslot.controller;

import com.fitslot.dto.CancelRequest;
import com.fitslot.dto.CreateBookingRequest;
import com.fitslot.dto.RescheduleRequest;
import com.fitslot.model.Booking;
import com.fitslot.service.BookingService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {
  private final BookingService bookingService;

  public BookingController(BookingService bookingService) {
    this.bookingService = bookingService;
  }

  @GetMapping
  public Map<String, List<Booking>> listBookings(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String classType) {
    return Map.of("bookings", bookingService.listBookings(status, classType));
  }

  @GetMapping("/{id}")
  public Map<String, Object> detail(@PathVariable Long id) {
    return bookingService.detail(id);
  }

  @PostMapping("/{id}/reschedule")
  public Map<String, Object> reschedule(@PathVariable Long id, @RequestBody RescheduleRequest request) {
    return bookingService.reschedule(id, request);
  }

  @PostMapping("/{id}/cancel")
  public Map<String, Booking> cancel(@PathVariable Long id, @RequestBody CancelRequest request) {
    return Map.of("booking", bookingService.cancel(id, request.cancelledBy()));
  }

  @PostMapping("/{id}/check-in")
  public Map<String, Booking> checkIn(@PathVariable Long id) {
    return Map.of("booking", bookingService.checkIn(id));
  }

  @PostMapping
  public ResponseEntity<Map<String, Booking>> createBooking(@RequestBody CreateBookingRequest request) {
    Booking created = bookingService.createBooking(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("booking", created));
  }
}
