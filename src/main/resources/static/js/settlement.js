const exampleMonth = '2026-12';
const currency = new Intl.NumberFormat('ko-KR');
const panels = document.querySelectorAll('[data-panel]');
const navigation = document.querySelectorAll('[data-view]');
const month = document.querySelector('#month');
const source = document.querySelector('#source-filter');
const statusFilter = document.querySelector('#status-filter');
const transactionRows = document.querySelectorAll('#transaction-rows [data-source]');
const summary = document.querySelectorAll('[data-summary]');
const initialTotals = Array.from(summary, item => item.textContent);

navigation.forEach(button => button.addEventListener('click', () => {
  panels.forEach(panel => panel.hidden = panel.id !== button.dataset.view);
  navigation.forEach(item => item.removeAttribute('aria-current'));
  button.setAttribute('aria-current', 'page');
}));

function filterTransactions() {
  const hasExample = month.value === exampleMonth;
  let visible = 0;
  transactionRows.forEach(row => {
    row.hidden = !hasExample || (source.value !== '' && source.value !== row.dataset.source)
      || (statusFilter.value !== '' && statusFilter.value !== row.dataset.status);
    if (!row.hidden) visible++;
  });
  document.querySelector('#row-count').textContent = `${visible}건`;
  document.querySelector('#empty-transactions').hidden = visible > 0;
  document.querySelector('#own-example-receipts').hidden = !hasExample;
  document.querySelector('#empty-own-receipts').hidden = hasExample;
  summary.forEach((item, index) => {
    item.textContent = hasExample ? initialTotals[index] : item.dataset.summary === 'evidence' ? '0건' : '0원';
  });
}

[month, source, statusFilter].forEach(input => input.addEventListener('change', filterTransactions));

const receiptForm = document.querySelector('#receipt-form');
const receiptTotal = document.querySelector('#receipt-total');
const receiptFeedback = document.querySelector('#receipt-feedback');
receiptForm.addEventListener('input', () => {
  const fields = receiptForm.elements;
  const total = (fields.supplyAmount.valueAsNumber || 0) + (fields.taxAmount.valueAsNumber || 0);
  receiptTotal.value = `${currency.format(total)}원`;
  document.querySelector('#original-note').hidden = !fields.evidenceType.selectedOptions[0].hasAttribute('data-original');
  receiptFeedback.hidden = true;
});
receiptForm.addEventListener('submit', event => {
  event.preventDefault();
  receiptFeedback.hidden = false;
});

const importForm = document.querySelector('#import-form');
const mappingForm = document.querySelector('#mapping-form');
const mappingFeedback = document.querySelector('#mapping-feedback');
const columnExamples = {
  BANK: ['거래일시', '적요', '출금액', '입금액', '거래번호'],
  CARD: ['이용일시', '가맹점', '이용금액', '취소금액', '승인번호']
};

const importButton = importForm.querySelector('button[type=submit]');
function showImportKind() {
  importForm.elements.file.setCustomValidity('');
  const kind = importForm.elements.kind.value;
  document.querySelectorAll('#import [data-kind]').forEach(part => {
    part.hidden = part.dataset.kind !== kind;
    part.querySelectorAll('#import-form input').forEach(input => input.disabled = part.hidden);
  });
  importButton.textContent = kind === 'CARD' ? '올리고 미리보기' : '열 지정 화면 보기';
  importButton.disabled = kind === 'CARD' && importForm.dataset.accountant !== 'true';
}
importForm.elements.kind.addEventListener('change', showImportKind);
importForm.elements.file.addEventListener('change', () => {
  // PDF는 카드 명세서만 읽는다
  if (importForm.elements.file.files[0]?.name.toLowerCase().endsWith('.pdf')) {
    importForm.elements.kind.value = 'CARD';
  }
  showImportKind();
});

importForm.addEventListener('submit', event => {
  const fields = importForm.elements;
  if (fields.kind.value === 'CARD') return;   // 서버로 보내 미리보기 화면으로 간다
  event.preventDefault();
  const file = fields.file.files[0];
  if (file.name.toLowerCase().endsWith('.pdf')) {
    fields.file.setCustomValidity('PDF는 법인카드 명세서만 올릴 수 있습니다.');
    fields.file.reportValidity();
    return;
  }
  document.querySelector('#selected-filename').textContent = file.name;
  mappingForm.querySelectorAll('[data-column]').forEach(select => {
    select.replaceChildren(new Option(select.required ? '열을 선택하세요' : '지정 안 함', ''));
    columnExamples[fields.kind.value].forEach((name, index) => {
      select.add(new Option(`${index + 1}열 · ${name}`, String(index)));
    });
    select.value = select.dataset.column;
    select.setCustomValidity('');
  });
  document.querySelector('#column-intro').hidden = true;
  mappingFeedback.hidden = true;
  mappingForm.hidden = false;
  mappingForm.elements.dateColumn.focus();
});

mappingForm.addEventListener('change', () => {
  mappingForm.querySelectorAll('select').forEach(select => select.setCustomValidity(''));
  mappingFeedback.hidden = true;
});
mappingForm.addEventListener('submit', event => {
  event.preventDefault();
  const selected = Array.from(mappingForm.querySelectorAll('select')).filter(select => select.value !== '');
  const duplicate = selected.find((select, index) => selected.slice(0, index).some(other => other.value === select.value));
  if (duplicate) {
    duplicate.setCustomValidity('각 항목에 서로 다른 열을 선택해주세요.');
    duplicate.reportValidity();
    return;
  }
  mappingFeedback.hidden = false;
});

const dialog = document.querySelector('#transaction-dialog');
const candidatePanel = document.querySelector('#candidate-panel');
const candidateList = document.querySelector('#candidate-list');
const decision = document.querySelector('#evidence-decision');
const evidenceForm = document.querySelector('#evidence-form');
const evidenceFeedback = document.querySelector('#evidence-feedback');
const candidateExamples = {
  stationery: [['한빛문구', '12.17 · 156,000원 · 소모품비'], ['한빛문구', '12.19 · 156,000원 · 소모품비']],
  print: [['다온인쇄', '12.09 · 78,000원 · 지급수수료']]
};

function showTransaction(button) {
  const row = button.closest('tr');
  const key = button.dataset.transaction;
  const candidates = candidateExamples[key] ?? [];
  const classificationOnly = key === 'payment' || key === 'review';
  document.querySelector('#detail-title').textContent = row.cells[1].textContent;
  document.querySelector('#detail-meta').textContent = [0, 2, 3].map(index => row.cells[index].textContent).join(' · ');
  const note = document.querySelector('#detail-note');
  note.hidden = !classificationOnly;
  note.textContent = key === 'payment'
    ? '카드대금 출금은 비용 합계에서 제외됩니다. 카드 이용 건은 각각 지출에 표시됩니다.'
    : '통장 출금을 지출 또는 카드대금으로 분류할 때까지 비용 집계를 보류합니다.';
  decision.replaceChildren(new Option('선택', ''));
  candidatePanel.hidden = classificationOnly;
  candidateList.replaceChildren();
  if (classificationOnly) {
    document.querySelector('#decision-label span').textContent = '출금 분류';
    decision.add(new Option('지출', 'EXPENSE'));
    decision.add(new Option('카드대금 출금 (집계 제외)', 'CARD_PAYMENT'));
    decision.value = key === 'payment' ? 'CARD_PAYMENT' : '';
  } else {
    document.querySelector('#decision-label span').textContent = '증빙 상태';
    if (candidates.length === 0) {
      const empty = document.createElement('p');
      empty.className = 'sub';
      empty.textContent = '조건에 맞는 영수증 후보가 없습니다.';
      candidateList.append(empty);
    } else {
      decision.add(new Option('영수증 있음', 'MATCHED'));
    }
    candidates.forEach(([merchant, context], index) => {
      const label = document.createElement('label');
      label.className = 'settlement-candidate';
      const option = document.createElement('input');
      option.type = 'radio';
      option.name = 'receipt';
      option.value = String(index + 1);
      option.checked = key === 'print';
      option.addEventListener('change', () => {
        decision.value = 'MATCHED';
        decision.setCustomValidity('');
      });
      const description = document.createElement('span');
      const title = document.createElement('b');
      const detail = document.createElement('small');
      title.textContent = merchant;
      detail.textContent = context;
      detail.className = 'sub';
      description.append(title, detail);
      label.append(option, description);
      candidateList.append(label);
    });
    decision.add(new Option('영수증 없음', 'MISSING'));
    decision.add(new Option('증빙 불필요', 'NOT_REQUIRED'));
    if (key === 'print') decision.value = 'MATCHED';
    if (key === 'phone') decision.value = 'NOT_REQUIRED';
  }
  decision.setCustomValidity('');
  evidenceFeedback.hidden = true;
  dialog.showModal();
}

document.querySelectorAll('[data-transaction]').forEach(button => {
  button.addEventListener('click', () => showTransaction(button));
});
decision.addEventListener('change', () => {
  decision.setCustomValidity('');
  evidenceFeedback.hidden = true;
});
evidenceForm.addEventListener('submit', event => {
  event.preventDefault();
  if (decision.value === 'MATCHED' && !candidateList.querySelector('input:checked')) {
    decision.setCustomValidity('연결할 영수증 후보를 선택해주세요.');
    decision.reportValidity();
    return;
  }
  evidenceFeedback.hidden = false;
});

[receiptForm, importForm, mappingForm, evidenceForm].forEach(form => {
  form.querySelector('button[type=submit]').disabled = false;
});
showImportKind();
