package com.company.approval.voucher;

import com.company.approval.corpcard.voucher.CardVoucherCheck;
import com.company.approval.document.DocumentDetailService;
import com.company.approval.document.DocumentType;
import org.springframework.stereotype.Service;

/** 대체전표에만 있는 내용. */
@Service
public class TransferService implements DocumentDetailService<TransferForm> {

    private final VoucherMapper voucherMapper;
    private final CardVoucherCheck cardVoucherCheck;

    public TransferService(VoucherMapper voucherMapper, CardVoucherCheck cardVoucherCheck) {
        this.voucherMapper = voucherMapper;
        this.cardVoucherCheck = cardVoucherCheck;
    }

    @Override
    public void checkLinks(Long documentId, TransferForm form) {
        cardVoucherCheck.beforeSubmit(documentId, form);
    }

    @Override
    public void checkBeforeCopy(Long documentId) {
        cardVoucherCheck.beforeCopy(documentId);
    }

    @Override
    public void afterApproved(Long documentId, Long userId) {
        cardVoucherCheck.afterApproved(documentId, userId);
    }

    @Override
    public DocumentType type() {
        return DocumentType.TRANSFER;
    }

    @Override
    public TransferForm emptyForm() {
        return new TransferForm();
    }

    @Override
    public TransferForm newForm() {
        TransferForm form = new TransferForm();
        form.getRows().add(new TransferRow());
        form.getRows().add(new TransferRow());
        return form;
    }

    @Override
    public TransferForm load(Long documentId) {
        TransferForm form = new TransferForm();
        form.setRows(voucherMapper.findTransferRows(documentId));
        return form;
    }

    /** 한쪽이 비어 있어도 두 줄을 함께 저장해 화면에서 본 줄 위치를 지킨다. */
    @Override
    public void save(Long documentId, TransferForm form) {
        voucherMapper.deleteLines(documentId);
        voucherMapper.deleteDetail(documentId);
        voucherMapper.insertDetail(documentId, null, null);
        for (int i = 0; i < form.getRows().size(); i++) {
            voucherMapper.insertLine(documentId, "DEBIT", i + 1, form.getRows().get(i).getDebit());
            voucherMapper.insertLine(documentId, "CREDIT", i + 1, form.getRows().get(i).getCredit());
        }
    }
}
