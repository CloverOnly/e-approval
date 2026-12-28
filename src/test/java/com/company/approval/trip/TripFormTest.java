package com.company.approval.trip;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class TripFormTest {

    @Test
    void 복귀일이_출발일보다_빠르면_안_된다() {
        TripForm form = new TripForm();
        form.setStartDate(LocalDate.of(2027, 1, 12));
        form.setEndDate(LocalDate.of(2027, 1, 11));

        assertThat(form.isDateOrderValid()).isFalse();
    }

    @Test
    void 당일_출장은_된다() {
        TripForm form = new TripForm();
        form.setStartDate(LocalDate.of(2027, 1, 11));
        form.setEndDate(LocalDate.of(2027, 1, 11));

        assertThat(form.isDateOrderValid()).isTrue();
    }
}
