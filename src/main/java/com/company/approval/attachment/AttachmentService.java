package com.company.approval.attachment;

import com.company.approval.common.BusinessException;
import com.company.approval.common.Hashes;
import com.company.approval.file.FileStorage;
import java.io.IOException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AttachmentService {

    private static final int MAX_PHOTOS = 10;

    private final AttachmentMapper attachmentMapper;
    private final FileStorage fileStorage;
    private final PhotoProcessor photoProcessor;

    public AttachmentService(AttachmentMapper attachmentMapper, FileStorage fileStorage,
                             PhotoProcessor photoProcessor) {
        this.attachmentMapper = attachmentMapper;
        this.fileStorage = fileStorage;
        this.photoProcessor = photoProcessor;
    }

    public void add(Long documentId, List<MultipartFile> files) {
        if (files == null) {
            return;
        }
        // 파일을 고르지 않아도 브라우저는 빈 파일 하나를 보낸다
        List<MultipartFile> photos = files.stream().filter(file -> !file.isEmpty()).toList();
        if (photos.isEmpty()) {
            return;
        }
        if (attachmentMapper.count(documentId) + photos.size() > MAX_PHOTOS) {
            throw new BusinessException("사진은 " + MAX_PHOTOS + "장까지 올릴 수 있습니다.");
        }
        photos.forEach(photo -> addOne(documentId, photo));
    }

    /** 목록에서만 뺀다. 복사한 문서가 같은 파일을 쓰고 있을 수 있어 파일은 남긴다. */
    public void remove(Long documentId, List<Long> photoIds) {
        photoIds.forEach(id -> attachmentMapper.delete(documentId, id));
    }

    public void copy(Long fromDocumentId, Long toDocumentId) {
        attachmentMapper.copy(fromDocumentId, toDocumentId);
    }

    public List<Attachment> findByDocument(Long documentId) {
        return attachmentMapper.findByDocument(documentId);
    }

    public byte[] read(Attachment attachment) {
        return fileStorage.read(attachment.getStoredName());
    }

    private void addOne(Long documentId, MultipartFile file) {
        PhotoProcessor.Photo photo = photoProcessor.process(readBytes(file));
        String name = file.getOriginalFilename() == null ? "사진" : file.getOriginalFilename();
        Attachment attachment = new Attachment();
        attachment.setDocumentId(documentId);
        attachment.setOriginalName(name.substring(0, Math.min(name.length(), 255)));
        attachment.setStoredName(fileStorage.save(photo.jpeg(), "jpg"));
        attachment.setSizeBytes(photo.jpeg().length);
        attachment.setSha256(Hashes.sha256(photo.jpeg()));
        attachment.setWidth(photo.width());
        attachment.setHeight(photo.height());
        attachmentMapper.insert(attachment);
    }

    private byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new BusinessException("사진을 받지 못했습니다. 다시 올려주세요.");
        }
    }
}
