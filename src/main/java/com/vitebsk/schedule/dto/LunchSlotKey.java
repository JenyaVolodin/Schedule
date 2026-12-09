package com.vitebsk.schedule.dto;

import java.time.LocalTime;

public record LunchSlotKey(TimeSlot timeSlot, LocalTime time) {
}
