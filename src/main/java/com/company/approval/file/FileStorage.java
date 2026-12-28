package com.company.approval.file;

/** 파일 저장소. 나중에 Cloudflare R2로 바꿀 수 있게 나눠 둔다. */
public interface FileStorage {

    /** 새 이름으로 저장하고 그 이름을 돌려준다. 한 번 저장한 파일은 바꾸지 않는다. */
    String save(byte[] content, String extension);

    byte[] read(String storedName);
}
