package com.company.approval.notice;

import com.company.approval.common.BusinessException;
import com.company.approval.user.User;
import java.util.List;
import org.springframework.stereotype.Service;

/** 공지사항. 읽기는 모든 직원, 쓰기는 관리자와 사장님만 한다. 쓰기 권한은 SecurityConfig에서 막는다. */
@Service
public class NoticeService {

    private static final int PAGE_SIZE = 20;

    private final NoticeMapper noticeMapper;

    public NoticeService(NoticeMapper noticeMapper) {
        this.noticeMapper = noticeMapper;
    }

    public record NoticePage(List<Notice> notices, boolean hasNext) {}

    public List<Notice> latest(int limit) {
        return noticeMapper.findLatest(limit, 0);
    }

    /** 한 건 더 읽어 다음 쪽이 있는지 알아낸다. */
    public NoticePage page(int page) {
        List<Notice> found = noticeMapper.findLatest(PAGE_SIZE + 1, (long) page * PAGE_SIZE);
        boolean hasNext = found.size() > PAGE_SIZE;
        return new NoticePage(hasNext ? found.subList(0, PAGE_SIZE) : found, hasNext);
    }

    public Notice getById(Long id) {
        Notice notice = noticeMapper.findById(id);
        if (notice == null) {
            throw alreadyDeleted();
        }
        return notice;
    }

    public void add(User writer, Notice notice) {
        notice.setWriterId(writer.getId());
        notice.setWriterName(writer.getName());
        noticeMapper.insert(notice);
    }

    public void update(Notice notice) {
        if (noticeMapper.update(notice) == 0) {
            throw alreadyDeleted();
        }
    }

    public void delete(Long id) {
        noticeMapper.delete(id);
    }

    private BusinessException alreadyDeleted() {
        return new BusinessException("이미 지워진 공지사항입니다.");
    }
}
