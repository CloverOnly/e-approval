package com.company.approval.paper;

/** 종이에 넣을 그림 한 장. 크기를 미리 계산해 화면과 PDF에서 똑같이 나오게 한다. */
public record PaperImage(String src, int width, int height) {

    /** 비율을 지키면서 상자 안에 들어가는 크기로 만든다. */
    public static PaperImage fit(String src, int width, int height, int boxWidth, int boxHeight) {
        double scale = Math.min((double) boxWidth / width, (double) boxHeight / height);
        return new PaperImage(src, Math.max(1, (int) (width * scale)), Math.max(1, (int) (height * scale)));
    }

    public String style() {
        return "width:" + width + "px;height:" + height + "px";
    }
}
