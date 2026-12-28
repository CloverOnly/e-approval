package com.company.approval.corpcard;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 가려지지 않은 전체 카드번호를 찾는다. 회사에는 끝 네 자리만 저장한다. */
public final class CardNumbers {

    private static final Pattern LONG_NUMBER = Pattern.compile("(?<![0-9])[0-9](?:[ -]?[0-9]){14,15}(?![0-9])");

    private CardNumbers() {
    }

    public static boolean containsFullNumber(String text) {
        if (text == null) {
            return false;
        }
        Matcher matcher = LONG_NUMBER.matcher(text);
        while (matcher.find()) {
            if (passesLuhn(matcher.group().replaceAll("[^0-9]", ""))) {
                return true;
            }
        }
        return false;
    }

    /** 승인번호 같은 다른 긴 숫자와 구별하려고 카드번호의 검사 숫자를 확인한다. */
    private static boolean passesLuhn(String digits) {
        int sum = 0;
        for (int i = 0; i < digits.length(); i++) {
            int digit = digits.charAt(digits.length() - 1 - i) - '0';
            if (i % 2 == 1) {
                digit = digit * 2 > 9 ? digit * 2 - 9 : digit * 2;
            }
            sum += digit;
        }
        return sum > 0 && sum % 10 == 0;
    }
}