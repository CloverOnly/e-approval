package com.company.approval.voucher;

import com.company.approval.document.DocumentDetailService;
import com.company.approval.document.DocumentType;
import org.springframework.stereotype.Service;

/** 출금전표에만 있는 내용. */
@Service
public class PaymentService implements DocumentDetailService<PaymentForm> {

    private final VoucherMapper voucherMapper;

    public PaymentService(VoucherMapper voucherMapper) {
        this.voucherMapper = voucherMapper;
    }

    @Override
    public DocumentType type() {
        return DocumentType.PAYMENT;
    }

    @Override
    public PaymentForm emptyForm() {
        return new PaymentForm();
    }

    @Override
    public PaymentForm load(Long documentId) {
        PaymentForm form = voucherMapper.findPayment(documentId);
        form.setLines(voucherMapper.findLines(documentId, "CREDIT"));
        return form;
    }

    @Override
    public void save(Long documentId, PaymentForm form) {
        voucherMapper.deleteLines(documentId);
        voucherMapper.deleteDetail(documentId);
        voucherMapper.insertDetail(documentId, form.getAccountName(), form.getPayee());
        for (int i = 0; i < form.getLines().size(); i++) {
            voucherMapper.insertLine(documentId, "CREDIT", i + 1, form.getLines().get(i));
        }
    }
}
