package com.company.approval.trip;

import com.company.approval.document.DocumentDetailService;
import com.company.approval.document.DocumentType;
import java.util.List;
import org.springframework.stereotype.Service;

/** 출장신청서에만 있는 내용. 트랜잭션은 이 클래스를 부르는 DocumentService가 시작한다. */
@Service
public class TripService implements DocumentDetailService<TripForm> {

    private final TripMapper tripMapper;

    public TripService(TripMapper tripMapper) {
        this.tripMapper = tripMapper;
    }

    @Override
    public DocumentType type() {
        return DocumentType.TRIP;
    }

    @Override
    public TripForm emptyForm() {
        return new TripForm();
    }

    @Override
    public TripForm newForm() {
        TripForm form = new TripForm();
        for (String name : List.of("교통비", "숙박비", "식비", "기타")) {
            TripExpense expense = new TripExpense();
            expense.setItemName(name);
            form.getExpenses().add(expense);
        }
        return form;
    }

    @Override
    public TripForm load(Long documentId) {
        TripForm form = tripMapper.findDetail(documentId);
        form.setExpenses(tripMapper.findExpenses(documentId));
        return form;
    }

    @Override
    public void save(Long documentId, TripForm form) {
        tripMapper.deleteExpenses(documentId);
        tripMapper.deleteDetail(documentId);
        tripMapper.insertDetail(documentId, form);
        for (int i = 0; i < form.getExpenses().size(); i++) {
            tripMapper.insertExpense(documentId, i + 1, form.getExpenses().get(i));
        }
    }
}
