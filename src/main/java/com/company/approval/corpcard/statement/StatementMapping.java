package com.company.approval.corpcard.statement;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 명세서의 어느 열이 무엇인지. headerRow는 제목 줄의 번호이고 1부터 센다. 열 번호는 0부터다.
 * 파일에 카드번호 열이 없으면 cardId의 카드로 본다.
 */
public record StatementMapping(int headerRow, Map<StatementField, Integer> columns, Long cardId) {

    /** 제목 줄을 찾아 열을 짐작한다. 짐작일 뿐이라 화면에서 고칠 수 있다. */
    static StatementMapping guess(List<List<String>> rows) {
        StatementMapping best = new StatementMapping(1, Map.of(), null);
        for (int i = 0; i < Math.min(rows.size(), 30); i++) {
            Map<StatementField, Integer> found = match(rows.get(i));
            if (found.size() > best.columns.size()) {
                best = new StatementMapping(i + 1, found, null);
            }
        }
        return best;
    }

    private static Map<StatementField, Integer> match(List<String> header) {
        Map<StatementField, Integer> found = new EnumMap<>(StatementField.class);
        for (StatementField field : StatementField.values()) {
            for (String word : field.getWords()) {
                int column = find(header, word, found);
                if (column >= 0) {
                    found.put(field, column);
                    break;
                }
            }
        }
        return found;
    }

    private static int find(List<String> header, String word, Map<StatementField, Integer> used) {
        for (int i = 0; i < header.size(); i++) {
            String title = header.get(i).replaceAll("[\\s()\\[\\]/·]", "");
            // "이용금액(현지금액)"은 원화와 외화가 섞인 열이라 외화 금액으로 읽지 않는다
            boolean mixed = word.equals("현지금액") && title.contains("이용금액");
            if (title.length() <= 20 && title.contains(word) && !mixed && !used.containsValue(i)) {
                return i;
            }
        }
        return -1;
    }

    /** 카드사에서 저장해 둔 설정이 이 파일에도 맞는지. 제목 줄에서 짐작한 열과 같으면 맞는 것으로 본다. */
    boolean fits(List<List<String>> rows) {
        return headerRow >= 1 && headerRow <= rows.size() && columns.values().stream().allMatch(c -> c < rows.get(headerRow - 1).size())
                && columns.keySet().stream().filter(StatementField::isRequired).count() == 2
                && match(rows.get(headerRow - 1)).size() >= 2;
    }

    String cell(List<String> row, StatementField field) {
        Integer column = columns.get(field);
        return column == null || column >= row.size() || row.get(column).isBlank() ? null : row.get(column).strip();
    }
}