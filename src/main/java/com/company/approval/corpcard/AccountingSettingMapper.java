package com.company.approval.corpcard;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AccountingSettingMapper {

    record Value(AccountingSetting settingKey, String settingValue) {}

    record TaxDefault(String accountName, VatStatus vatStatus) {}

    List<Value> findAll();

    void save(@Param("key") AccountingSetting key, @Param("value") String value);

    void delete(@Param("key") AccountingSetting key);

    List<TaxDefault> findTaxDefaults();

    void saveTaxDefault(@Param("accountName") String accountName, @Param("vatStatus") VatStatus vatStatus);

    void deleteTaxDefault(@Param("accountName") String accountName);
}