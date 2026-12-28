'use strict';

// ---------- 종이 미리보기 크기 맞추기 ----------
// 종이는 항상 794px(A4)로 그리고, 보이는 너비에 맞춰 통째로 줄인다.
function fitSheet(sheet) {
  const paper = sheet.firstElementChild;
  const scale = sheet.clientWidth / 794;
  paper.style.transform = `scale(${scale})`;
  sheet.style.height = `${paper.offsetHeight * scale}px`;
}
const sheetObserver = new ResizeObserver(entries => entries.forEach(entry => fitSheet(entry.target)));
function fitAll(root) {
  root.querySelectorAll('.sheet').forEach(sheet => sheetObserver.observe(sheet));
}
document.querySelectorAll('.papers').forEach(fitAll);

// ---------- 두 번 누르기 막기 ----------
function sendOnce(event) {
  const form = event.target;
  if (form.dataset.sent) event.preventDefault();
  form.dataset.sent = 'yes';
}
document.querySelectorAll('form[data-once]').forEach(form => form.addEventListener('submit', sendOnce));
// 뒤로 가기로 돌아오면 다시 보낼 수 있게 한다
window.addEventListener('pageshow', () =>
  document.querySelectorAll('form').forEach(form => delete form.dataset.sent));

// ---------- 창 열고 닫기 ----------
document.querySelectorAll('[data-open]').forEach(button =>
  button.addEventListener('click', () => document.getElementById(button.dataset.open).showModal()));
document.querySelectorAll('[data-close]').forEach(button =>
  button.addEventListener('click', () => button.closest('dialog').close()));

// 위쪽 알림과 내 계정 메뉴는 바깥을 누르거나 Esc를 누르면 닫는다
const topbarMenus = [...document.querySelectorAll('.topbar-menu')];
document.addEventListener('click', event =>
  topbarMenus.forEach(menu => { if (!menu.contains(event.target)) menu.open = false; }));
topbarMenus.forEach(menu => menu.addEventListener('keydown', event => {
  if (event.key !== 'Escape' || !menu.open) return;
  menu.open = false;
  menu.querySelector('summary').focus();
}));

document.querySelectorAll('dialog[data-open-now]').forEach(dialog => dialog.showModal());
// 쓰다 만 비밀번호가 닫은 창에 남지 않게 한다
const passwordDialog = document.getElementById('password-dialog');
passwordDialog?.addEventListener('close', () => {
  passwordDialog.querySelector('form').reset();
  passwordDialog.querySelector('.error')?.remove();
});

// ---------- 서명판 ----------
const signDialog = document.getElementById('sign-dialog');
if (signDialog) {
  const canvas = document.getElementById('sign-canvas');
  const pen = canvas.getContext('2d');
  let targetForm, last, strokes, box;

  const clear = () => {
    pen.clearRect(0, 0, canvas.width, canvas.height);
    document.getElementById('sign-error').textContent = '';
    last = null;
    strokes = 0;
    box = { left: canvas.width, top: canvas.height, right: 0, bottom: 0 };
  };
  const position = event => {
    const area = canvas.getBoundingClientRect();
    return [(event.clientX - area.left) / area.width * canvas.width,
            (event.clientY - area.top) / area.height * canvas.height];
  };
  canvas.addEventListener('pointerdown', event => {
    canvas.setPointerCapture(event.pointerId);
    last = position(event);
  });
  canvas.addEventListener('pointermove', event => {
    if (!last) return;
    const [x, y] = position(event);
    pen.strokeStyle = '#14235f';
    pen.lineWidth = 11;
    pen.lineCap = 'round';
    pen.beginPath();
    pen.moveTo(...last);
    pen.lineTo(x, y);
    pen.stroke();
    last = [x, y];
    strokes++;
    box = { left: Math.min(box.left, x), top: Math.min(box.top, y),
            right: Math.max(box.right, x), bottom: Math.max(box.bottom, y) };
  });
  canvas.addEventListener('pointerup', () => { last = null; });
  canvas.addEventListener('pointercancel', () => { last = null; });

  // 빈 곳을 잘라내야 결재란의 작은 칸에서도 서명이 크게 보인다
  const cropped = () => {
    const margin = 14;
    const left = Math.max(0, box.left - margin), top = Math.max(0, box.top - margin);
    const width = Math.min(canvas.width, box.right + margin) - left;
    const height = Math.min(canvas.height, box.bottom + margin) - top;
    const result = document.createElement('canvas');
    result.width = width;
    result.height = height;
    result.getContext('2d').drawImage(canvas, left, top, width, height, 0, 0, result.width, result.height);
    return result.toDataURL('image/png');
  };

  document.querySelectorAll('[data-sign]').forEach(button => button.addEventListener('click', () => {
    targetForm = document.getElementById(button.dataset.sign);
    clear();
    signDialog.showModal();
  }));
  document.getElementById('sign-clear').addEventListener('click', clear);
  document.getElementById('sign-ok').addEventListener('click', () => {
    if (strokes < 5) {
      document.getElementById('sign-error').textContent = '서명을 먼저 그려주세요.';
      return;
    }
    targetForm.elements.signature.value = cropped();
    signDialog.close();
    targetForm.requestSubmit();
  });
}

// ---------- 합계 ----------
// 합계는 보여주기만 한다. 저장되는 합계는 서버가 다시 계산한다.
const number = text => Number(String(text).replace(/\D/g, '')) || 0;
const won = value => value.toLocaleString('ko-KR') + '원';
const sumOf = (root, name) => [...root.querySelectorAll(`[data-sum="${name}"]`)].reduce((total, input) => {
  const quantity = input.closest('.line').querySelector('[data-quantity]');
  return total + number(input.value) * (quantity ? number(quantity.value) : 1);
}, 0);
function showTotals(root) {
  root.querySelectorAll('[data-total]').forEach(e => { e.textContent = won(sumOf(root, e.dataset.total)); });
  const difference = root.querySelector('[data-difference]');
  if (difference) {
    const gap = Math.abs(sumOf(root, 'debit') - sumOf(root, 'credit'));
    difference.textContent = gap === 0 ? '일치' : `차이 ${won(gap)}`;
    difference.classList.toggle('hot', gap !== 0);
  }
}

// ---------- 접수 화면: 문서와 신청서 바꿔 보기 ----------
const switchButton = document.querySelector('[data-switch]');
if (switchButton) {
  showTotals(document.querySelector('.read-form'));
  switchButton.addEventListener('click', () => {
    document.querySelectorAll('[data-view]').forEach(view => { view.hidden = !view.hidden; });
    switchButton.textContent = document.querySelector('.read-form').hidden ? '입력전환' : '문서 보기';
  });
  // 휴대폰에서는 목록이 위에 있으므로 고른 문서가 바로 보이게 내린다
  if (matchMedia('(max-width: 919px)').matches) document.getElementById('selected').scrollIntoView();
}

// ---------- 문서 작성 화면 ----------
const form = document.getElementById('document-form');
if (form) {
  const MAX_LINES = 8, MAX_PHOTOS = 10, MAX_PHOTO_BYTES = 15 * 1024 * 1024;
  const preview = document.getElementById('preview');
  const photoInput = document.getElementById('photos');
  const errorText = document.getElementById('form-error');

  // 입력이 잠깐 멈추면 서버에서 A4 모습을 받아온다. 늦게 온 예전 응답은 버린다.
  let timer, request;
  const refresh = () => {
    showTotals(form);
    clearTimeout(timer);
    timer = setTimeout(async () => {
      request?.abort();
      request = new AbortController();
      const values = new URLSearchParams([...new FormData(form)].filter(([, value]) => typeof value === 'string'));
      try {
        const response = await fetch(form.dataset.preview, { method: 'POST', body: values, signal: request.signal });
        if (!response.ok || response.redirected) throw new Error('preview');
        preview.innerHTML = await response.text();
        fitAll(preview);
      } catch (error) {
        if (error.name !== 'AbortError') preview.textContent = '미리보기를 불러오지 못했습니다. 로그인이 끊겼는지 확인해주세요.';
      }
    }, 300);
  };

  // 줄을 더하거나 지운 뒤 expenses[0], expenses[1]처럼 번호를 다시 붙인다
  // 대체전표는 차변과 대변이 저마다 줄 묶음을 갖는다
  form.querySelectorAll('[data-lines]').forEach(lines => {
    const addButton = lines.nextElementSibling;
    const renumber = () => {
      const rows = [...lines.children];
      rows.forEach((row, index) => row.querySelectorAll('input').forEach(input => {
        input.name = input.name.replace(/\[\d+]/, `[${index}]`);
        input.id = input.name;
      }));
      rows.forEach(row => { row.querySelector('[data-remove-line]').hidden = rows.length === 1; });
      addButton.hidden = rows.length >= MAX_LINES;
    };
    // 차변과 대변의 줄 수가 다르면 서버가 짧은 쪽 끝을 빈 줄로 채워 보내므로 덜어낸다
    const isBlank = row => [...row.querySelectorAll('input')].every(input => !input.value && !input.classList.contains('bad'));
    if (lines.closest('.personnel-section')) {
      while (lines.children.length > 1 && isBlank(lines.lastElementChild)) lines.lastElementChild.remove();
    }
    renumber();
    addButton.addEventListener('click', () => {
      const row = lines.lastElementChild.cloneNode(true);
      row.querySelectorAll('input').forEach(input => { input.value = ''; input.classList.remove('bad'); });
      lines.append(row);
      renumber();
      row.querySelector('input').focus();
    });
    lines.addEventListener('click', event => {
      if (!event.target.matches('[data-remove-line]')) return;
      event.target.closest('.line').remove();
      renumber();
      refresh();
    });
  });

  const start = form.elements.startDate, end = form.elements.endDate;
  const kind = form.querySelector('[data-leave-kind]');
  const syncDates = () => {
    if (!start) return;
    const half = kind && kind.value.endsWith('_HALF');
    if (start.value && (half || !end.value || end.value < start.value)) end.value = start.value;
    end.min = start.value;
    end.readOnly = Boolean(half);
  };
  syncDates();

  const checkPhotos = () => {
    const files = [...photoInput.files];
    const saved = form.querySelectorAll('[name="removePhotoIds"]:not(:checked)').length;
    if (files.some(file => !['image/jpeg', 'image/png'].includes(file.type))) return '사진은 JPG나 PNG만 올릴 수 있습니다.';
    if (files.some(file => file.size > MAX_PHOTO_BYTES)) return '한 장에 15MB가 넘는 사진이 있습니다. 크기를 줄여주세요.';
    if (files.length + saved > MAX_PHOTOS) return `사진은 ${MAX_PHOTOS}장까지 올릴 수 있습니다.`;
    return '';
  };
  const showPhotos = () => {
    const area = document.getElementById('new-photos');
    area.querySelectorAll('img').forEach(image => URL.revokeObjectURL(image.src));
    area.replaceChildren(...[...photoInput.files].map(file => {
      const figure = document.createElement('figure');
      const image = document.createElement('img');
      image.src = URL.createObjectURL(file);
      image.alt = file.name;
      figure.append(image, '저장하면 올라갑니다');
      return figure;
    }));
    errorText.textContent = checkPhotos();
  };
  photoInput.addEventListener('change', showPhotos);

  form.addEventListener('input', event => {
    event.target.classList.remove('bad');
    if (event.target === start || event.target === kind) syncDates();
    if (event.target !== photoInput) refresh();
  });
  form.addEventListener('change', event => {
    if (event.target.matches('[data-number]') && event.target.value) {
      event.target.value = number(event.target.value).toLocaleString('ko-KR');
    }
  });
  // 입력칸에서 Enter를 눌러 실수로 결재가 올라가지 않게 한다
  form.addEventListener('keydown', event => {
    if (event.key === 'Enter' && event.target.matches('input')) event.preventDefault();
  });
  form.addEventListener('submit', event => {
    let problem = checkPhotos();
    if (!problem && event.submitter?.value === 'submit') {
      if (form.querySelector('[data-difference]') && sumOf(form, 'debit') !== sumOf(form, 'credit')) problem = '차변과 대변 합계가 달라 올릴 수 없습니다.';
    }
    errorText.textContent = problem;
    if (problem) event.preventDefault();
    else sendOnce(event);
  });
  refresh();
}

// ---------- 내 정보의 인사카드 ----------
const cardForm = document.getElementById('card-form');
if (cardForm) {
  const MAX_ROWS = 10;
  // 학력, 경력, 자격증이 저마다 줄 묶음을 갖는다. 줄이 바뀌면 careers[0], careers[1]처럼 번호를 다시 붙인다
  cardForm.querySelectorAll('[data-line-group]').forEach(group => {
    const rows = group.querySelector('[data-lines]');
    const addButton = group.querySelector('[data-add-line]');
    const renumber = () => {
      [...rows.children].forEach((row, index) => {
        row.querySelectorAll('input').forEach(input => {
          input.name = input.name.replace(/\[\d+]/, `[${index}]`);
          input.id = input.name;
        });
        row.querySelector('[data-remove-line]').hidden = rows.children.length === 1;
      });
      addButton.hidden = rows.children.length >= MAX_ROWS;
    };
    renumber();
    addButton.addEventListener('click', () => {
      const row = rows.lastElementChild.cloneNode(true);
      row.querySelectorAll('input').forEach(input => { input.value = ''; input.classList.remove('bad'); });
      rows.append(row);
      renumber();
      row.querySelector('input').focus();
    });
    rows.addEventListener('click', event => {
      if (!event.target.matches('[data-remove-line]')) return;
      event.target.closest('.line').remove();
      renumber();
    });
  });

  // 고른 사진을 저장하기 전에 미리 보여준다
  const photo = cardForm.elements.photo;
  const frame = cardForm.querySelector('.frame');
  const savedContent = [...frame.childNodes];
  let photoUrl;
  photo.addEventListener('change', () => {
    const file = photo.files[0];
    let problem = '';
    if (file && !['image/jpeg', 'image/png'].includes(file.type)) problem = '사진은 JPG나 PNG만 올릴 수 있습니다.';
    else if (file && file.size > 15 * 1024 * 1024) problem = '15MB가 넘는 사진입니다. 크기를 줄여주세요.';
    photo.setCustomValidity(problem);   // 문제가 있으면 브라우저가 저장을 막고 이유를 보여준다
    photo.reportValidity();
    if (photoUrl) URL.revokeObjectURL(photoUrl);
    photoUrl = null;
    if (!file || problem) {
      frame.replaceChildren(...savedContent);
      return;
    }
    const image = document.createElement('img');
    image.src = photoUrl = URL.createObjectURL(file);
    image.alt = '새로 고른 증명사진';
    frame.replaceChildren(image);
  });
}

// ---------- 신청서 팝업 ----------
// 창 이름은 저장 후 다른 주소로 넘어가도 남아 있어서, 이름으로 팝업인지 알아본다 (fragments.html의 head).
const inPopup = document.documentElement.classList.contains('popup');
const popups = new Map();

function openPopup(url) {
  const opened = popups.get(url);
  // 이미 열어 둔 신청서를 다시 불러오면 쓰던 내용이 사라지므로 앞으로 꺼내기만 한다
  if (opened && !opened.closed && opened.location.href === url) {
    opened.focus();
    return true;
  }
  const width = Math.min(1240, screen.availWidth);
  const height = Math.min(900, screen.availHeight);
  const left = screenX + Math.max(0, (outerWidth - width) / 2);
  const top = screenY + Math.max(0, (outerHeight - height) / 2);
  const popup = window.open(url, `popup-${Date.now()}`,
    `popup,width=${width},height=${height},left=${Math.round(left)},top=${Math.round(top)}`);
  if (popup) popups.set(url, popup);
  return Boolean(popup);
}

// 팝업에서 서명 관리로 가면 쓰던 신청서가 사라지므로 그것도 새 팝업으로 연다
document.querySelectorAll('[data-popup], [data-popup-list] .list a, .popup a[href="/profile"]').forEach(link =>
  link.addEventListener('click', event => {
    if (event.ctrlKey || event.shiftKey || event.metaKey) return;
    // 브라우저가 팝업을 막으면 원래 링크대로 이 창에서 연다
    if (openPopup(link.href)) event.preventDefault();
  }));

if (inPopup) {
  document.querySelectorAll('[data-popup-close]').forEach(link => {
    link.textContent = '닫기';
    link.addEventListener('click', event => {
      event.preventDefault();
      window.close();
    });
  });
  // 저장, 상신, 취소가 끝나면 안내 문구가 나온다. 이때 뒤에 있는 목록도 새로 읽는다.
  // 뒤의 창이 그사이 다른 화면으로 갔다면 쓰던 내용이 사라질 수 있어 건드리지 않는다.
  if (document.querySelector('.message[role=status]') && window.opener && !window.opener.closed
      && window.opener.document.querySelector('[data-popup-list]')) {
    window.opener.location.reload();
  }
}


// ---------- 회계관리: 표에서 여러 줄 고르기 ----------
document.querySelectorAll('[data-check-all]').forEach(all => {
  const name = all.dataset.checkAll;
  const boxes = [...document.querySelectorAll(`input[type=checkbox][name="${name}"]`)];
  const show = () => {
    const count = boxes.filter(box => box.checked).length;
    all.checked = count > 0 && count === boxes.length;
    all.indeterminate = count > 0 && count < boxes.length;
    document.querySelectorAll(`[data-check-count="${name}"]`).forEach(e => { e.textContent = `${count}건 고름`; });
    document.querySelectorAll(`[data-needs-check="${name}"]`).forEach(button => { button.disabled = count === 0; });
  };
  all.addEventListener('change', () => { boxes.forEach(box => { box.checked = all.checked; }); show(); });
  boxes.forEach(box => box.addEventListener('change', show));
  window.addEventListener('pageshow', show);   // 뒤로 가면 브라우저가 체크를 되살린다
  show();
});

// ---------- 영수증 올리기 미리보기 ----------
document.querySelectorAll('form[data-upload]').forEach(uploadForm => {
  const inputs = [...uploadForm.querySelectorAll('input[type=file]')];
  const area = uploadForm.querySelector('[data-upload-preview]');
  const message = uploadForm.querySelector('[data-upload-error]');
  const problem = () => {
    const files = inputs.flatMap(input => [...input.files]);
    if (files.some(file => !['image/jpeg', 'image/png', 'application/pdf'].includes(file.type))) return 'JPG, PNG, PDF만 올릴 수 있습니다.';
    if (files.some(file => file.size > 15 * 1024 * 1024)) return '15MB가 넘는 파일이 있습니다. 크기를 줄여주세요.';
    return '';
  };
  inputs.forEach(input => input.addEventListener('change', () => {
    area.querySelectorAll('img').forEach(image => URL.revokeObjectURL(image.src));
    area.replaceChildren(...inputs.flatMap(i => [...i.files]).map(file => {
      const figure = document.createElement('figure');
      if (file.type.startsWith('image/')) {
        const image = document.createElement('img');
        image.src = URL.createObjectURL(file);
        image.alt = '';
        figure.append(image);
      }
      figure.append(file.name);
      return figure;
    }));
    message.textContent = problem();
  }));
  uploadForm.addEventListener('submit', event => {
    message.textContent = problem() || (inputs.some(input => input.files.length) ? '' : '영수증 사진이나 PDF를 골라주세요.');
    if (message.textContent) {
      event.preventDefault();
      delete uploadForm.dataset.sent;
    }
  });
});