package com.company.approval.document;

/** 문서 종류마다 다른 부분. 공통 흐름은 DocumentService가 맡고, 종류별로 다른 것만 만든다. */
public interface DocumentDetailService<F extends DocumentForm> {

    DocumentType type();

    /** 화면에서 보낸 값을 담을 빈 폼. */
    F emptyForm();

    /** 새로 쓸 때 처음 보여줄 폼. */
    default F newForm() {
        return emptyForm();
    }

    F load(Long documentId);

    /** 이미 있으면 지우고 다시 넣는다. */
    void save(Long documentId, F form);

    /** 화면에서 받지 않고 서버가 계산하는 값을 채운다. */
    default void calculate(Long writerId, F form) {
    }

    /** 입력칸 하나만 봐서는 알 수 없는 규칙을 상신할 때 검사한다. */
    default void checkBeforeSubmit(F form) {
    }

    /** 문서와 이어진 다른 자료가 문서 내용과 맞는지 상신할 때 검사한다. */
    default void checkLinks(Long documentId, F form) {
    }

    /** 복사해서 새로 써도 되는 문서인지 검사한다. */
    default void checkBeforeCopy(Long documentId) {
    }

    /** 결재가 끝난 바로 뒤에, 같은 트랜잭션에서 부른다. */
    default void afterApproved(Long documentId, Long userId) {
    }
}
