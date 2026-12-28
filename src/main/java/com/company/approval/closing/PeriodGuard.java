package com.company.approval.closing;

import com.company.approval.common.BusinessException;
import java.time.LocalDate;
import java.util.Collection;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 마감한 달의 자료를 고치지 못하게 한다.
 * 고치는 쪽은 그 달의 행을 함께 쓰는 잠금(FOR SHARE)으로, 마감하는 쪽은 혼자 쓰는 잠금(FOR UPDATE)으로 잡는다.
 * 그래서 고치는 도중에 마감되거나, 마감하는 도중에 고쳐지지 않는다.
 */
@Component
public class PeriodGuard {

    private final PeriodMapper periodMapper;

    public PeriodGuard(PeriodMapper periodMapper) {
        this.periodMapper = periodMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void requireOpen(LocalDate day) {
        LocalDate month = day.withDayOfMonth(1);
        periodMapper.createIfMissing(month);
        if ("CLOSED".equals(periodMapper.lockShared(month))) {
            throw new BusinessException("%d년 %d월은 회계 마감되어 고칠 수 없습니다. 필요하면 마감을 먼저 해제해주세요."
                    .formatted(month.getYear(), month.getMonthValue()));
        }
    }

    /** 여러 달을 잠글 때는 늘 이른 달부터 잠가 서로 기다리며 멈추지 않게 한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void requireOpen(Collection<LocalDate> days) {
        days.stream().map(day -> day.withDayOfMonth(1)).distinct().sorted().forEach(this::requireOpen);
    }
}