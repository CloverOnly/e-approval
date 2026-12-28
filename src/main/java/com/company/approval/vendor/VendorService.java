package com.company.approval.vendor;

import com.company.approval.common.BusinessException;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** 거래처 목록. 문서에서는 이름을 추천할 뿐이라, 등록하지 않은 거래처도 직접 쓸 수 있다. */
@Service
public class VendorService {

    private final VendorMapper vendorMapper;

    public VendorService(VendorMapper vendorMapper) {
        this.vendorMapper = vendorMapper;
    }

    /** 이름이나 사업자등록번호의 일부로 찾는다. q가 null이면 모두 보여준다. */
    public List<Vendor> search(String q) {
        return vendorMapper.search(q);
    }

    /** 문서 작성 화면은 모든 직원이 보므로 계좌 같은 내용은 빼고 이름만 준다. */
    public List<String> findNames() {
        return vendorMapper.findNames();
    }

    /** 거래처 한 곳의 등록된 내용을 모두 불러온다. */
    public Vendor getById(Long id) {
        Vendor vendor = vendorMapper.findById(id);
        if (vendor == null) {
            throw alreadyDeleted();
        }
        return vendor;
    }

    public void add(Vendor vendor) {
        formatBusinessNo(vendor);
        try {
            vendorMapper.insert(vendor);
        } catch (DuplicateKeyException e) {
            throw alreadyExists(e);
        }
    }

    public void update(Vendor vendor) {
        formatBusinessNo(vendor);
        try {
            if (vendorMapper.update(vendor) == 0) {
                throw alreadyDeleted();
            }
        } catch (DuplicateKeyException e) {
            throw alreadyExists(e);
        }
    }

    public void delete(Long id) {
        vendorMapper.delete(id);
    }

    /** -를 어떻게 썼든 000-00-00000으로 맞춰야 같은 번호를 두 번 등록하지 못한다. */
    private void formatBusinessNo(Vendor vendor) {
        if (vendor.getBusinessNo() != null) {
            String digits = vendor.getBusinessNo().replace("-", "");
            vendor.setBusinessNo(digits.substring(0, 3) + "-" + digits.substring(3, 5) + "-" + digits.substring(5));
        }
    }

    private BusinessException alreadyExists(DuplicateKeyException e) {
        boolean sameNumber = String.valueOf(e.getMessage()).contains("vendors_business_no_key");
        return new BusinessException("같은 " + (sameNumber ? "사업자등록번호" : "이름") + "의 거래처가 이미 있습니다.");
    }

    private BusinessException alreadyDeleted() {
        return new BusinessException("이미 지워진 거래처입니다. 필요하면 다시 등록해주세요.");
    }
}
