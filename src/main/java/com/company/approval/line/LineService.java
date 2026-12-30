package com.company.approval.line;

import com.company.approval.common.BusinessException;
import com.company.approval.document.DocumentType;
import com.company.approval.menu.MenuService;
import com.company.approval.user.User;
import com.company.approval.user.UserService;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 결재라인: 접수한 뒤 누가 승인하는지 문서 종류마다 정한다. 등록하지 않은 문서는 사장님 누구나 승인한다. */
@Service
public class LineService {

    private final LineMapper lineMapper;
    private final UserService userService;
    private final MenuService menuService;

    public LineService(LineMapper lineMapper, UserService userService, MenuService menuService) {
        this.lineMapper = lineMapper;
        this.userService = userService;
        this.menuService = menuService;
    }

    /** 접수 권한이 있는 사람이 한 명도 없으면 문서가 접수를 건너뛴다. */
    public boolean hasReceiver() {
        return userService.findAll().stream().anyMatch(user -> user.isEnabled() && user.isReceiver());
    }

    public List<User> approvers() {
        return userService.findAll().stream().filter(user -> user.isEnabled() && user.isCeo()).toList();
    }

    public List<LineView> findAll() {
        List<DocumentType> registered = lineMapper.findTypes();
        return Arrays.stream(DocumentType.values()).filter(registered::contains).map(this::load).toList();
    }

    public List<DocumentType> unregisteredTypes() {
        List<DocumentType> registered = lineMapper.findTypes();
        return menuService.visibleTypes().stream().filter(type -> !registered.contains(type)).toList();
    }

    public LineView find(DocumentType type) {
        checkRegistered(type);
        return load(type);
    }

    @Transactional
    public void register(LineForm form) {
        if (form.getType() == null) {
            throw new BusinessException("신청서를 골라주세요.");
        }
        if (lineMapper.findTypes().contains(form.getType())) {
            throw new BusinessException(form.getType().getLabel() + "의 결재라인은 이미 등록되어 있습니다. 목록에서 눌러 고쳐주세요.");
        }
        save(form.getType(), form);
    }

    /** 이미 올린 문서에는 영향을 주지 않는다. 다음에 올리는 문서부터 새 결재라인을 쓴다. */
    @Transactional
    public void update(DocumentType type, LineForm form) {
        checkRegistered(type);
        save(type, form);
    }

    @Transactional
    public void delete(DocumentType type) {
        lineMapper.delete(type);
    }

    private void save(DocumentType type, LineForm form) {
        if (!form.isWithoutApproval() && approvers().stream().noneMatch(user -> user.getId().equals(form.getApproverId()))) {
            throw new BusinessException("사장님 승인을 목록에서 골라주세요.");
        }
        delete(type);
        lineMapper.insert(type, form.isWithoutApproval() ? null : form.getApproverId());
    }

    private void checkRegistered(DocumentType type) {
        if (!lineMapper.findTypes().contains(type)) {
            throw new BusinessException("등록되지 않은 결재라인입니다. 먼저 등록해주세요.");
        }
    }

    private LineView load(DocumentType type) {
        return new LineView(type, lineMapper.findApprover(type), lineMapper.isWithoutApproval(type));
    }
}
