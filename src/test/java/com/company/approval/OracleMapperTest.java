package com.company.approval;

import static org.assertj.core.api.Assertions.assertThat;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/** Parses all Oracle mapper XML using MyBatis without needing a running database. */
class OracleMapperTest {
    @Test
    void oracleMappersLoadWithoutDatabase() throws Exception {
        var config = new Configuration();
        var resources = new PathMatchingResourcePatternResolver()
                .getResources("classpath:mapper-oracle/*.xml");
        assertThat(resources).hasSize(26);
        for (var resource : resources) {
            try (var stream = resource.getInputStream()) {
                new XMLMapperBuilder(stream, config, resource.toString(), config.getSqlFragments()).parse();
            }
        }
        assertThat(config.getMappedStatementNames())
                .contains("com.company.approval.document.DocumentMapper.advanceNumber",
                          "com.company.approval.document.DocumentMapper.readNumber",
                          "com.company.approval.closing.PeriodMapper.lockAlone");
    }
}
