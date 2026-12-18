package com.fitslot.controller;

import com.fitslot.service.ReportService;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
  private final ReportService reports;

  public ReportController(ReportService reports) {
    this.reports = reports;
  }

  @GetMapping("/monthly")
  public Map<String, Object> monthly(@RequestParam(required = false) String month) {
    return Map.of("month", month, "report", reports.monthly(month));
  }
}
