package com.company.approval.leave;

import com.company.approval.common.BusinessException;
import com.company.approval.document.DocumentDetailService;
import com.company.approval.document.DocumentType;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * 휴가신청서에만 있는 내용.
 * 사용한 연차는 따로 빼 두지 않고 승인된 문서를 더해서 구한다. 그래서 두 번 차감될 수 없다.
 */
@Service
public class LeaveService implements DocumentDetailService<LeaveForm> {

    private static final BigDecimal HALF = new BigDecimal("0.5");
    private static final BigDecimal DEFAULT_GRANTED = new BigDecimal("15");

    private final LeaveMapper leaveMapper;

    public LeaveService(LeaveMapper leaveMapper) {
        this.leaveMapper = leaveMapper;
    }

    @Override
    public DocumentType type() {
        return DocumentType.LEAVE;
    }

    @Override
    public LeaveForm emptyForm() {
        return new LeaveForm();
    }

    @Override
    public LeaveForm load(Long documentId) {
        return leaveMapper.findDetail(documentId);
    }

    @Override
    public void save(Long documentId, LeaveForm form) {
        leaveMapper.deleteDetail(documentId);
        leaveMapper.insertDetail(documentId, form);
    }

    @Override
    public void calculate(Long writerId, LeaveForm form) {
        if (form.getKind() == null) {   // 미리보기는 검증하지 않으므로 비어 있을 수 있다
            form.setKind(LeaveKind.ANNUAL);
        }
        if (form.getKind().isHalf()) {
            form.setEndDate(form.getStartDate());
        }
        form.setDays(countDays(form));
        int year = (form.getStartDate() == null ? LocalDate.now() : form.getStartDate()).getYear();
        fillBalance(writerId, year, form);
    }

    public void fillBalance(Long writerId, int year, LeaveForm form) {
        BigDecimal granted = leaveMapper.findGrantedDays(writerId, year);
        form.setGrantedDays(granted == null ? DEFAULT_GRANTED : granted);
        form.setUsedDays(leaveMapper.sumDays(writerId, year, "APPROVED"));
        form.setPendingDays(leaveMapper.sumDays(writerId, year, "RECEIVING")
                .add(leaveMapper.sumDays(writerId, year, "PENDING")));
    }

    @Override
    public void checkBeforeSubmit(LeaveForm form) {
        if (form.getDays().signum() == 0) {
            throw new BusinessException("주말이나 공휴일만 골라 휴가 일수가 0일입니다. 날짜를 다시 골라주세요.");
        }
    }

    private BigDecimal countDays(LeaveForm form) {
        LocalDate start = form.getStartDate();
        LocalDate end = form.getEndDate();
        if (start == null || end == null || !form.isDateOrderValid() || !form.isPeriodValid()) {
            return BigDecimal.ZERO;
        }
        List<LocalDate> holidays = leaveMapper.findHolidaysBetween(start, end);
        long workingDays = start.datesUntil(end.plusDays(1))
                .filter(day -> !isWeekend(day) && !holidays.contains(day))
                .count();
        return form.getKind().isHalf() ? HALF.multiply(BigDecimal.valueOf(workingDays)) : BigDecimal.valueOf(workingDays);
    }

    private boolean isWeekend(LocalDate day) {
        return day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY;
    }
}
