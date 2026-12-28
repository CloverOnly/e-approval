package com.company.approval.card;

import com.company.approval.attachment.PhotoProcessor;
import com.company.approval.file.FileStorage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** 내 정보 화면의 인사카드와 증명사진. */
@Service
public class EmployeeCardService {

    private static final String EDUCATION = "EDUCATION";
    private static final String CAREER = "CAREER";
    private static final String LICENSE = "LICENSE";

    private final EmployeeCardMapper cardMapper;
    private final PhotoProcessor photoProcessor;
    private final FileStorage fileStorage;

    public EmployeeCardService(EmployeeCardMapper cardMapper, PhotoProcessor photoProcessor,
                               FileStorage fileStorage) {
        this.cardMapper = cardMapper;
        this.photoProcessor = photoProcessor;
        this.fileStorage = fileStorage;
    }

    /** 아직 쓴 적이 없으면 빈 카드를 돌려준다. */
    public EmployeeCard load(Long userId) {
        EmployeeCard card = cardMapper.findCard(userId);
        if (card == null) {
            return new EmployeeCard();
        }
        card.setEducations(cardMapper.findHistories(userId, EDUCATION));
        card.setCareers(cardMapper.findHistories(userId, CAREER));
        card.setLicenses(cardMapper.findHistories(userId, LICENSE));
        return card;
    }

    /** 사진을 고르지 않았으면 전에 올린 사진을 그대로 둔다. */
    @Transactional
    public void save(Long userId, EmployeeCard card, MultipartFile photo) {
        cardMapper.saveCard(userId, card);
        cardMapper.deleteHistories(userId);
        insertHistories(userId, EDUCATION, card.getEducations());
        insertHistories(userId, CAREER, card.getCareers());
        insertHistories(userId, LICENSE, card.getLicenses());
        if (photo != null && !photo.isEmpty()) {
            byte[] jpeg = photoProcessor.process(bytesOf(photo)).jpeg();
            cardMapper.updatePhotoName(userId, fileStorage.save(jpeg, "jpg"));
        }
    }

    public boolean hasPhoto(Long userId) {
        return cardMapper.findPhotoName(userId) != null;
    }

    public byte[] readPhoto(Long userId) {
        String storedName = cardMapper.findPhotoName(userId);
        return storedName == null ? null : fileStorage.read(storedName);
    }

    /** 아무것도 쓰지 않은 줄은 저장하지 않는다. */
    private void insertHistories(Long userId, String kind, List<CardHistory> lines) {
        int lineNo = 1;
        for (CardHistory line : lines) {
            if (!line.isEmpty()) {
                cardMapper.insertHistory(userId, kind, lineNo++, line);
            }
        }
    }

    private byte[] bytesOf(MultipartFile photo) {
        try {
            return photo.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
