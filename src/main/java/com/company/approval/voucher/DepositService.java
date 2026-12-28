package com.company.approval.voucher;

import com.company.approval.document.DocumentDetailService;
import com.company.approval.document.DocumentType;
import org.springframework.stereotype.Service;

/** 입금전표에만 있는 내용. */
@Service
public class DepositService implements DocumentDetailService<DepositForm> {

    private final VoucherMapper voucherMapper;

    public DepositService(VoucherMapper voucherMapper) {
        this.voucherMapper = voucherMapper;
    }

    @Override
    public DocumentType type() {
        return DocumentType.DEPOSIT;
    }

    @Override
    public DepositForm emptyForm() {
        return new DepositForm();
    }

    @Override
    public DepositForm load(Long documentId) {
        DepositForm form = voucherMapper.findDeposit(documentId);
        form.setLines(voucherMapper.findLines(documentId, "DEBIT"));
        return form;
    }

    @Override
    public void save(Long documentId, DepositForm form) {
        voucherMapper.deleteLines(documentId);
        voucherMapper.deleteDetail(documentId);
        voucherMapper.insertDetail(documentId, form.getAccountName(), form.getPayer());
        for (int i = 0; i < form.getLines().size(); i++) {
            voucherMapper.insertLine(documentId, "DEBIT", i + 1, form.getLines().get(i));
        }
    }
}
