package com.company.approval.menu;

import com.company.approval.document.DocumentType;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 왼쪽 메뉴의 숨김과 표시. 메뉴만 감추며, 화면에 들어올 권한은 SecurityConfig에서 따로 확인한다. */
@Service
public class MenuService {

    private final MenuMapper menuMapper;

    public MenuService(MenuMapper menuMapper) {
        this.menuMapper = menuMapper;
    }

    /** 숨긴 메뉴의 MenuItem 이름. */
    public Set<String> hidden() {
        return menuMapper.findHidden();
    }

    /** 메뉴와 고르는 목록에 보여줄 문서 종류. 숨긴 종류도 이미 쓴 문서는 그대로 열린다. */
    public List<DocumentType> visibleTypes() {
        return visibleTypes(hidden());
    }

    public List<DocumentType> visibleTypes(Set<String> hidden) {
        return Arrays.stream(DocumentType.values()).filter(type -> !hidden.contains(type.name())).toList();
    }

    /** 고른 메뉴만 표시하고 나머지는 숨긴다. */
    @Transactional
    public void showOnly(Collection<MenuItem> shown) {
        for (MenuItem item : MenuItem.values()) {
            if (shown.contains(item)) {
                menuMapper.show(item);
            } else {
                menuMapper.hide(item);
            }
        }
    }
}
