package com.mahra.carpet.infrastructure;

import com.mahra.carpet.domain.RefValue;
import com.mahra.carpet.domain.ReferenceCategory;
import com.mahra.carpet.domain.ReferenceDataRepository;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcReferenceDataRepository implements ReferenceDataRepository {
    private final JdbcTemplate jdbc;

    JdbcReferenceDataRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<RefValue> findActive(ReferenceCategory category) {
        // Table names come from this closed switch, never from user input.
        String table = switch (category) {
            case REGION -> "ref_region";
            case DESIGN -> "ref_design";
            case MATERIAL -> "ref_material";
            case COLOR -> "ref_color";
            case CARPET_TYPE -> "ref_carpet_type";
            case CONDITION -> "ref_condition";
            case KNOT_TYPE -> "ref_knot_type";
        };
        return jdbc.query("select code, name_fa, name_en, sort_order from " + table
                        + " where active order by sort_order, code",
                (rs, i) -> new RefValue(rs.getString("code"), rs.getString("name_fa"), rs.getString("name_en"),
                        rs.getInt("sort_order")));
    }
}
