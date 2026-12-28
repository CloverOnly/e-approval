const currency = new Intl.NumberFormat('ko-KR');
const panels = document.querySelectorAll('[data-panel]');
const navigation = document.querySelectorAll('[data-view]');

navigation.forEach(button => button.addEventListener('click', () => {
  panels.forEach(panel => panel.hidden = panel.id !== button.dataset.view);
  navigation.forEach(item => item.removeAttribute('aria-current'));
  button.setAttribute('aria-current', 'page');
}));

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

[receiptForm, importForm, mappingForm].forEach(form => {
  form.querySelector('button[type=submit]').disabled = false;
});
showImportKind();
