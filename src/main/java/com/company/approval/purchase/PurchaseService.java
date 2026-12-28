package com.company.approval.purchase;

import com.company.approval.document.DocumentDetailService;
import com.company.approval.document.DocumentType;
import org.springframework.stereotype.Service;

/** 구매신청서에만 있는 내용. */
@Service
public class PurchaseService implements DocumentDetailService<PurchaseForm> {

    private final PurchaseMapper purchaseMapper;

    public PurchaseService(PurchaseMapper purchaseMapper) {
        this.purchaseMapper = purchaseMapper;
    }

    @Override
    public DocumentType type() {
        return DocumentType.PURCHASE;
    }

    @Override
    public PurchaseForm emptyForm() {
        return new PurchaseForm();
    }

    @Override
    public PurchaseForm load(Long documentId) {
        PurchaseForm form = purchaseMapper.findDetail(documentId);
        form.setItems(purchaseMapper.findItems(documentId));
        return form;
    }

    @Override
    public void save(Long documentId, PurchaseForm form) {
        purchaseMapper.deleteItems(documentId);
        purchaseMapper.deleteDetail(documentId);
        purchaseMapper.insertDetail(documentId, form);
        for (int i = 0; i < form.getItems().size(); i++) {
            purchaseMapper.insertItem(documentId, i + 1, form.getItems().get(i));
        }
    }
}
