package com.company.approval.document;

import java.util.List;

public record DocumentPage(List<Document> documents, boolean hasNext) {
}
