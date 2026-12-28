package com.company.approval.attachment;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AttachmentMapper {

    List<Attachment> findByDocument(@Param("documentId") Long documentId);

    int count(@Param("documentId") Long documentId);

    void insert(Attachment attachment);

    void copy(@Param("fromId") Long fromId, @Param("toId") Long toId);

    void delete(@Param("documentId") Long documentId, @Param("id") Long id);
}
