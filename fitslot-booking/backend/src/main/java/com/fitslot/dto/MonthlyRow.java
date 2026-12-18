package com.fitslot.dto;

import com.fitslot.model.ClassCategory;

public record MonthlyRow(ClassCategory classType, long checkedInCount, long cancelledCount, long revenue) {}
