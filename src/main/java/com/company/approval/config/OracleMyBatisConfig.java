package com.company.approval.config;

import java.sql.CallableStatement;
import java.sql.Date;
import java.time.LocalDate;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.mybatis.spring.boot.autoconfigure.ConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Oracle NUMBER(1) flags use numeric JDBC bindings, including on 23ai drivers. */
@Configuration
@Profile("oracle")
public class OracleMyBatisConfig {
    @Bean
    ConfigurationCustomizer oracleBooleanMapping() {
        return configuration -> {
            var registry = configuration.getTypeHandlerRegistry();
            var handler = new NumericBooleanHandler();
            registry.register(Boolean.class, handler);
            registry.register(boolean.class, handler);
            registry.register(LocalDate.class, new OracleLocalDateHandler());
        };
    }

    static final class NumericBooleanHandler extends BaseTypeHandler<Boolean> {
        @Override
        public void setNonNullParameter(PreparedStatement ps, int i, Boolean value, JdbcType type) throws SQLException {
            ps.setInt(i, value ? 1 : 0);
        }

        @Override
        public Boolean getNullableResult(ResultSet rs, String column) throws SQLException {
            int value = rs.getInt(column);
            return rs.wasNull() ? null : value != 0;
        }

        @Override
        public Boolean getNullableResult(ResultSet rs, int column) throws SQLException {
            int value = rs.getInt(column);
            return rs.wasNull() ? null : value != 0;
        }

        @Override
        public Boolean getNullableResult(CallableStatement cs, int column) throws SQLException {
            int value = cs.getInt(column);
            return cs.wasNull() ? null : value != 0;
        }
    }
    static final class OracleLocalDateHandler extends BaseTypeHandler<LocalDate> {
        @Override
        public void setNonNullParameter(PreparedStatement ps, int i, LocalDate value, JdbcType type) throws SQLException {
            ps.setDate(i, Date.valueOf(value));
        }

        private LocalDate asLocalDate(Date date) {
            return date == null ? null : date.toLocalDate();
        }

        @Override
        public LocalDate getNullableResult(ResultSet rs, String column) throws SQLException {
            return asLocalDate(rs.getDate(column));
        }

        @Override
        public LocalDate getNullableResult(ResultSet rs, int column) throws SQLException {
            return asLocalDate(rs.getDate(column));
        }

        @Override
        public LocalDate getNullableResult(CallableStatement cs, int column) throws SQLException {
            return asLocalDate(cs.getDate(column));
        }
    }
}
