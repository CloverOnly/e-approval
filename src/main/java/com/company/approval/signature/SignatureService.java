package com.company.approval.signature;

import com.company.approval.common.BusinessException;
import com.company.approval.file.FileStorage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.springframework.stereotype.Service;

@Service
public class SignatureService {

    private static final String PREFIX = "data:image/png;base64,";
    private static final int MAX_LENGTH = 1_000_000;

    private final SignatureMapper signatureMapper;
    private final FileStorage fileStorage;

    public SignatureService(SignatureMapper signatureMapper, FileStorage fileStorage) {
        this.signatureMapper = signatureMapper;
        this.fileStorage = fileStorage;
    }

    /**
     * 서명판에서 그린 PNG를 저장한다.
     * 예전 파일은 지우지 않는다. 이미 승인된 문서가 그 파일을 가리키고 있기 때문이다.
     */
    public void register(Long userId, String dataUrl) {
        signatureMapper.save(userId, fileStorage.save(decode(dataUrl), "png"));
    }

    /** 접수하거나 승인할 때 문서에 넣을 서명. 새로 그린 서명이 있으면 먼저 등록한다. */
    public String signatureForSigning(Long userId, String newSignature) {
        if (newSignature != null && !newSignature.isBlank()) {
            register(userId, newSignature);
        }
        String signature = findStoredName(userId);
        if (signature == null) {
            throw new BusinessException("서명을 먼저 등록해주세요.");
        }
        return signature;
    }

    public String findStoredName(Long userId) {
        return signatureMapper.findStoredName(userId);
    }

    public byte[] read(Long userId) {
        String storedName = findStoredName(userId);
        return storedName == null ? null : fileStorage.read(storedName);
    }

    private byte[] decode(String dataUrl) {
        if (dataUrl == null || !dataUrl.startsWith(PREFIX) || dataUrl.length() > MAX_LENGTH) {
            throw invalid();
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(dataUrl.substring(PREFIX.length()));
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null || image.getWidth() > 1000 || image.getHeight() > 1000) {
                throw invalid();
            }
            // 받은 파일을 그대로 두지 않고 다시 그려, 이미지가 아닌 내용이 섞이지 않게 한다
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException | IllegalArgumentException e) {
            throw invalid();
        }
    }

    private BusinessException invalid() {
        return new BusinessException("서명을 읽지 못했습니다. 다시 그려주세요.");
    }
}
