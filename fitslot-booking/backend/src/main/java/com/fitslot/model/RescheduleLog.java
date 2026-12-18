package com.fitslot.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "reschedule_logs", indexes = @Index(columnList = "booking_id"))
public class RescheduleLog {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "booking_id", nullable = false)
  private Booking booking;

  @Column(nullable = false)
  private LocalDate oldDate;
  @JsonFormat(pattern = "HH:mm")
  @Column(nullable = false)
  private LocalTime oldStartTime;
  @Column(nullable = false)
  private LocalDate newDate;
  @JsonFormat(pattern = "HH:mm")
  @Column(nullable = false)
  private LocalTime newStartTime;
  @Column(nullable = false)
  private int fee;
  @Column(nullable = false)
  private LocalDate createdAt;

  protected RescheduleLog() {}

  public RescheduleLog(Booking booking, LocalDate newDate, LocalTime newStartTime, int fee, LocalDate today) {
    this.booking = booking;
    this.oldDate = booking.getSessionDate();
    this.oldStartTime = booking.getStartTime();
    this.newDate = newDate;
    this.newStartTime = newStartTime;
    this.fee = fee;
    this.createdAt = today;
  }

  public Long getId() { return id; }
  public Long getBookingId() { return booking.getId(); }
  public LocalDate getOldDate() { return oldDate; }
  public LocalTime getOldStartTime() { return oldStartTime; }
  public LocalDate getNewDate() { return newDate; }
  public LocalTime getNewStartTime() { return newStartTime; }
  public int getFee() { return fee; }
  public LocalDate getCreatedAt() { return createdAt; }
}
