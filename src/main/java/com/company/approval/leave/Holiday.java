package com.company.approval.leave;

import java.time.LocalDate;

public class Holiday {

    private LocalDate holidayOn;
    private String name;

    public LocalDate getHolidayOn() { return holidayOn; }
    public void setHolidayOn(LocalDate holidayOn) { this.holidayOn = holidayOn; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
