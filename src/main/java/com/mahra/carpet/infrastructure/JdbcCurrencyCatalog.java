package com.mahra.carpet.infrastructure;

import com.mahra.carpet.domain.CurrencyCatalog;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcCurrencyCatalog implements CurrencyCatalog {
    private final JdbcTemplate jdbc;

    JdbcCurrencyCatalog(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<CurrencyInfo> findActive(String code) {
        return jdbc.query("select code, minor_units from currencies where code = ? and active",
                (rs, i) -> new CurrencyInfo(rs.getString("code"), rs.getInt("minor_units")), code)
                .stream().findFirst();
    }
}
