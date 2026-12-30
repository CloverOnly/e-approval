package com.company.approval.document;

import java.time.OffsetDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/DocumentMapper.xml에 있다. */
@Mapper
public interface DocumentMapper {

    record StatusCount(DocumentStatus status, long total) {}

    void insert(Document document);

    Document findById(@Param("id") Long id);

    /** 트랜잭션이 끝날 때까지 이 문서를 다른 요청이 바꾸지 못하게 잠근다. */
    Document findByIdForUpdate(@Param("id") Long id);

    int updateContent(Document document);

    int submit(@Param("id") Long id, @Param("docNo") String docNo, @Param("status") DocumentStatus status,
               @Param("approverId") Long approverId, @Param("needsApproval") boolean needsApproval);

    int changeStatus(@Param("id") Long id, @Param("from") DocumentStatus from, @Param("to") DocumentStatus to);

    /** "승인 없음"으로 올린 문서를 사장님 승인이 필요한 문서로 바꾼다. */
    void requireApproval(@Param("id") Long id);

    default int nextNumber(DocumentType type, int year) {
        advanceNumber(type, year);
        return readNumber(type, year);
    }
    void advanceNumber(@Param("type") DocumentType type, @Param("year") int year);
    int readNumber(@Param("type") DocumentType type, @Param("year") int year);

    int countPending(@Param("approverId") Long approverId);

    List<Document> search(@Param("s") DocumentSearch search, @Param("viewerId") Long viewerId,
                          @Param("seesAll") boolean seesAll, @Param("decidedOnly") boolean decidedOnly,
                          @Param("waitingOnly") boolean waitingOnly, @Param("submittedOnly") boolean submittedOnly,
                          @Param("limit") int limit);
    List<StatusCount> countByStatus(@Param("s") DocumentSearch search, @Param("viewerId") Long viewerId,
                                    @Param("seesAll") boolean seesAll);

    long countSubmittedSince(@Param("viewerId") Long viewerId, @Param("seesAll") boolean seesAll,
                             @Param("from") OffsetDateTime from);

    List<Document> searchReceiving(@Param("s") DocumentSearch search, @Param("limit") Integer limit);

    List<Document> searchReceived(@Param("s") DocumentSearch search, @Param("limit") int limit);
}
