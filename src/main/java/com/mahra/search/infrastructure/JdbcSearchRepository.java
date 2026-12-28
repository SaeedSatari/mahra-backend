package com.mahra.search.infrastructure;

import com.mahra.search.domain.FacetField;
import com.mahra.search.domain.IndexedListing;
import com.mahra.search.domain.PersianNormalizer;
import com.mahra.search.domain.SearchCriteria;
import com.mahra.search.domain.SearchRepository;
import com.mahra.search.domain.SearchRow;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

/**
 * PostgreSQL full-text search (simple dictionary over Persian-normalized text), trigram similarity for typos, and
 * plain indexed filters. All values are bound parameters; the only text spliced into SQL are fixed column names.
 */
@Repository
class JdbcSearchRepository implements SearchRepository {
    private static final String COLUMNS = "s.listing_id, s.organization_id, s.title, s.carpet_type_code, "
            + "s.region_code, s.city, s.design_code, s.condition_code, s.width_cm, s.length_cm, s.area_m2, "
            + "s.price_amount, s.currency, s.seller_verification, s.availability, s.primary_media_id, s.published_at";

    private static final RowMapper<SearchRow> ROW = JdbcSearchRepository::mapRow;

    private final NamedParameterJdbcTemplate jdbc;

    JdbcSearchRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------ writes

    @Override
    public void upsert(IndexedListing l) {
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("id", l.listingId()).addValue("org", l.organizationId()).addValue("title", l.title())
                .addValue("type", l.carpetTypeCode()).addValue("region", l.regionCode()).addValue("city", l.city())
                .addValue("design", l.designCode()).addValue("pile", l.pileMaterial())
                .addValue("cond", l.conditionCode()).addValue("width", l.widthCm()).addValue("length", l.lengthCm())
                .addValue("area", l.areaM2()).addValue("yf", l.yearFrom()).addValue("yt", l.yearTo())
                .addValue("price", l.priceAmount()).addValue("currency", l.currency())
                .addValue("sv", l.sellerVerification()).addValue("avail", l.availability())
                .addValue("media", l.primaryMediaId()).addValue("published", Timestamp.from(l.publishedAt()))
                .addValue("text", l.searchText());
        jdbc.update("""
                INSERT INTO listing_search (listing_id, organization_id, title, carpet_type_code, region_code, city,
                    design_code, pile_material, condition_code, width_cm, length_cm, area_m2, year_from, year_to,
                    price_amount, currency, seller_verification, availability, primary_media_id, published_at,
                    search_text, tsv, indexed_at)
                VALUES (:id, :org, :title, :type, :region, :city, :design, :pile, :cond, :width, :length, :area,
                    :yf, :yt, :price, :currency, :sv, :avail, :media, :published, :text,
                    to_tsvector('simple', :text), now())
                ON CONFLICT (listing_id) DO UPDATE SET organization_id = EXCLUDED.organization_id,
                    title = EXCLUDED.title, carpet_type_code = EXCLUDED.carpet_type_code,
                    region_code = EXCLUDED.region_code, city = EXCLUDED.city, design_code = EXCLUDED.design_code,
                    pile_material = EXCLUDED.pile_material, condition_code = EXCLUDED.condition_code,
                    width_cm = EXCLUDED.width_cm, length_cm = EXCLUDED.length_cm, area_m2 = EXCLUDED.area_m2,
                    year_from = EXCLUDED.year_from, year_to = EXCLUDED.year_to, price_amount = EXCLUDED.price_amount,
                    currency = EXCLUDED.currency, seller_verification = EXCLUDED.seller_verification,
                    availability = EXCLUDED.availability, primary_media_id = EXCLUDED.primary_media_id,
                    published_at = EXCLUDED.published_at, search_text = EXCLUDED.search_text,
                    tsv = EXCLUDED.tsv, indexed_at = now()
                """, p);

        MapSqlParameterSource id = new MapSqlParameterSource("id", l.listingId());
        jdbc.update("DELETE FROM listing_search_color WHERE listing_id = :id", id);
        jdbc.update("DELETE FROM listing_search_claim WHERE listing_id = :id", id);

        List<SqlParameterSource> colors = new ArrayList<>();
        l.dominantColors().forEach(c -> colors.add(color(l.listingId(), c, true)));
        l.secondaryColors().stream().filter(c -> !l.dominantColors().contains(c))
                .forEach(c -> colors.add(color(l.listingId(), c, false)));
        if (!colors.isEmpty()) {
            jdbc.batchUpdate("INSERT INTO listing_search_color (listing_id, color_code, dominant) "
                    + "VALUES (:id, :code, :dominant)", colors.toArray(new SqlParameterSource[0]));
        }
        List<SqlParameterSource> claims = new ArrayList<>();
        l.verifiedClaims().forEach((attribute, status) -> claims.add(new MapSqlParameterSource()
                .addValue("id", l.listingId()).addValue("attr", attribute).addValue("status", status)));
        if (!claims.isEmpty()) {
            jdbc.batchUpdate("INSERT INTO listing_search_claim (listing_id, attribute, status) "
                    + "VALUES (:id, :attr, :status)", claims.toArray(new SqlParameterSource[0]));
        }
    }

    private static SqlParameterSource color(UUID id, String code, boolean dominant) {
        return new MapSqlParameterSource().addValue("id", id).addValue("code", code).addValue("dominant", dominant);
    }

    @Override
    public void remove(UUID listingId) {
        jdbc.update("DELETE FROM listing_search WHERE listing_id = :id", new MapSqlParameterSource("id", listingId));
    }

    @Override
    public void updateAvailability(UUID listingId, String availability) {
        jdbc.update("UPDATE listing_search SET availability = :a, indexed_at = now() WHERE listing_id = :id",
                new MapSqlParameterSource("a", availability).addValue("id", listingId));
    }

    @Override
    public boolean isIndexed(UUID listingId) {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM listing_search WHERE listing_id = :id",
                new MapSqlParameterSource("id", listingId), Integer.class);
        return n != null && n > 0;
    }

    // ------------------------------------------------------------------ queries

    @Override
    public List<SearchRow> search(SearchCriteria c, int limit, int offset) {
        Query q = build(c);
        String rank = q.hasText ? "ts_rank(s.tsv, to_tsquery('simple', :tsq)) + word_similarity(:qn, s.search_text)"
                : "0";
        String order = switch (c.sort()) {
            case PRICE_ASC -> "s.price_amount ASC NULLS LAST, s.published_at DESC, s.listing_id";
            case PRICE_DESC -> "s.price_amount DESC NULLS LAST, s.published_at DESC, s.listing_id";
            case AREA_DESC -> "s.area_m2 DESC NULLS LAST, s.published_at DESC, s.listing_id";
            case RELEVANCE -> q.hasText ? "relevance DESC, s.published_at DESC, s.listing_id"
                    : "s.published_at DESC, s.listing_id";
            case NEWEST -> "s.published_at DESC, s.listing_id";
        };
        q.params.addValue("limit", limit).addValue("offset", offset);
        return jdbc.query("SELECT " + COLUMNS + ", " + rank + " AS relevance FROM listing_search s" + q.where
                + " ORDER BY " + order + " LIMIT :limit OFFSET :offset", q.params, ROW);
    }

    @Override
    public long count(SearchCriteria c) {
        Query q = build(c);
        Long n = jdbc.queryForObject("SELECT count(*) FROM listing_search s" + q.where, q.params, Long.class);
        return n == null ? 0 : n;
    }

    @Override
    public Map<String, Long> facet(SearchCriteria c, FacetField field) {
        Query q = build(c);
        String col = "s." + field.column();
        Map<String, Long> result = new LinkedHashMap<>();
        jdbc.query("SELECT " + col + " AS k, count(*) AS n FROM listing_search s" + q.where + " AND " + col
                + " IS NOT NULL GROUP BY " + col + " ORDER BY n DESC, k LIMIT 50", q.params,
                (RowMapper<Void>) (rs, i) -> {
                    result.put(rs.getString("k"), rs.getLong("n"));
                    return null;
                });
        return result;
    }

    @Override
    public List<SearchRow> findByIds(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.query("SELECT " + COLUMNS + ", 0 AS relevance FROM listing_search s WHERE s.listing_id IN (:ids)",
                new MapSqlParameterSource("ids", ids), ROW);
    }

    @Override
    public List<SearchRow> related(UUID listingId, int limit) {
        List<SearchRow> self = findByIds(List.of(listingId));
        if (self.isEmpty()) {
            return List.of();
        }
        SearchRow me = self.get(0);
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("id", listingId)
                .addValue("region", me.regionCode()).addValue("design", me.designCode())
                .addValue("type", me.carpetTypeCode()).addValue("area", me.areaM2() == null ? BigDecimal.ZERO : me.areaM2())
                .addValue("limit", limit);
        String currency = "";
        if (me.currency() != null) {
            currency = " AND s.currency = :currency";
            p.addValue("currency", me.currency());
        }
        return jdbc.query("SELECT " + COLUMNS + ", 0 AS relevance FROM listing_search s WHERE s.listing_id <> :id "
                + "AND s.availability = 'AVAILABLE' AND (s.region_code = :region OR s.design_code = :design "
                + "OR s.carpet_type_code = :type)" + currency
                + " ORDER BY (coalesce((s.region_code = :region)::int, 0) * 2 "
                + "+ coalesce((s.design_code = :design)::int, 0) * 2 "
                + "+ coalesce((s.carpet_type_code = :type)::int, 0)) DESC, "
                + "abs(coalesce(s.area_m2, 0) - :area) ASC, s.published_at DESC LIMIT :limit", p, ROW);
    }

    // ------------------------------------------------------------------ featured

    @Override
    public void feature(UUID listingId, int position, Instant until, UUID actorUserId, Instant now) {
        jdbc.update("""
                INSERT INTO featured_listings (listing_id, position, featured_until, created_by, created_at)
                VALUES (:id, :pos, :until, :actor, :now)
                ON CONFLICT (listing_id) DO UPDATE SET position = EXCLUDED.position,
                    featured_until = EXCLUDED.featured_until, created_by = EXCLUDED.created_by
                """, new MapSqlParameterSource().addValue("id", listingId).addValue("pos", position)
                .addValue("until", until == null ? null : Timestamp.from(until)).addValue("actor", actorUserId)
                .addValue("now", Timestamp.from(now)));
    }

    @Override
    public boolean unfeature(UUID listingId) {
        return jdbc.update("DELETE FROM featured_listings WHERE listing_id = :id",
                new MapSqlParameterSource("id", listingId)) > 0;
    }

    @Override
    public List<SearchRow> featured(int limit) {
        return jdbc.query("SELECT " + COLUMNS + ", 0 AS relevance FROM featured_listings f "
                + "JOIN listing_search s ON s.listing_id = f.listing_id "
                + "WHERE s.availability = 'AVAILABLE' AND (f.featured_until IS NULL OR f.featured_until > now()) "
                + "ORDER BY f.position ASC, f.created_at DESC LIMIT :limit",
                new MapSqlParameterSource("limit", limit), ROW);
    }

    // ------------------------------------------------------------------ query building

    private static final class Query {
        final StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        final MapSqlParameterSource params = new MapSqlParameterSource();
        boolean hasText;
    }

    private Query build(SearchCriteria c) {
        Query q = new Query();
        StringBuilder w = q.where;
        MapSqlParameterSource p = q.params;
        if (c.availableOnly()) {
            w.append(" AND s.availability = 'AVAILABLE'");
        }
        in(q, "s.region_code", "region", c.regions());
        in(q, "s.design_code", "design", c.designs());
        in(q, "s.carpet_type_code", "type", c.carpetTypes());
        in(q, "s.condition_code", "cond", c.conditions());
        in(q, "s.pile_material", "pile", c.pileMaterials());
        in(q, "s.seller_verification", "sv", c.sellerVerifications());
        if (c.city() != null) {
            w.append(" AND lower(s.city) = lower(:city)");
            p.addValue("city", c.city());
        }
        if (c.currency() != null) {
            w.append(" AND s.currency = :currency");
            p.addValue("currency", c.currency());
        }
        range(q, "s.price_amount", "priceMin", c.priceMin(), "priceMax", c.priceMax());
        range(q, "s.area_m2", "areaMin", c.areaMin(), "areaMax", c.areaMax());
        range(q, "s.width_cm", "widthMin", c.widthMin(), "widthMax", c.widthMax());
        range(q, "s.length_cm", "lengthMin", c.lengthMin(), "lengthMax", c.lengthMax());
        if (c.yearFrom() != null) {
            w.append(" AND coalesce(s.year_to, s.year_from) >= :yearFrom");
            p.addValue("yearFrom", c.yearFrom());
        }
        if (c.yearTo() != null) {
            w.append(" AND coalesce(s.year_from, s.year_to) <= :yearTo");
            p.addValue("yearTo", c.yearTo());
        }
        if (!c.colors().isEmpty()) {
            w.append(" AND EXISTS (SELECT 1 FROM listing_search_color lc WHERE lc.listing_id = s.listing_id "
                    + "AND lc.color_code IN (:colors))");
            p.addValue("colors", c.colors());
        }
        int i = 0;
        for (String attribute : c.expertVerified()) {
            w.append(" AND EXISTS (SELECT 1 FROM listing_search_claim k WHERE k.listing_id = s.listing_id "
                    + "AND k.attribute = :ev").append(i).append(" AND k.status = 'EXPERT_VERIFIED')");
            p.addValue("ev" + i++, attribute);
        }
        for (String attribute : c.documentVerified()) {
            w.append(" AND EXISTS (SELECT 1 FROM listing_search_claim k WHERE k.listing_id = s.listing_id "
                    + "AND k.attribute = :dv").append(i).append(" AND k.status IN ('DOCUMENT_VERIFIED', 'EXPERT_VERIFIED'))");
            p.addValue("dv" + i++, attribute);
        }
        if (c.q() != null) {
            String[] tokens = PersianNormalizer.tokens(c.q());
            if (tokens.length > 0) {
                // Every word must match on its own: as a prefix (full-text) or, for words of 4+ characters, as a close
                // misspelling (trigram similarity). So "tabriz carpet" never matches a carpet that lacks "tabriz".
                for (int k = 0; k < tokens.length; k++) {
                    w.append(" AND (s.tsv @@ to_tsquery('simple', :tq").append(k).append(")");
                    p.addValue("tq" + k, tokens[k] + ":*");
                    if (tokens[k].length() >= 4) {
                        w.append(" OR word_similarity(:tw").append(k).append(", s.search_text) >= 0.6");
                        p.addValue("tw" + k, tokens[k]);
                    }
                    w.append(")");
                }
                // used only to rank results
                p.addValue("tsq", java.util.Arrays.stream(tokens).map(t -> t + ":*").collect(Collectors.joining(" & ")));
                p.addValue("qn", String.join(" ", tokens));
                q.hasText = true;
            }
        }
        return q;
    }

    private static void in(Query q, String column, String param, List<String> values) {
        if (!values.isEmpty()) {
            q.where.append(" AND ").append(column).append(" IN (:").append(param).append(")");
            q.params.addValue(param, values);
        }
    }

    private static void range(Query q, String column, String minParam, BigDecimal min, String maxParam, BigDecimal max) {
        if (min != null) {
            q.where.append(" AND ").append(column).append(" >= :").append(minParam);
            q.params.addValue(minParam, min);
        }
        if (max != null) {
            q.where.append(" AND ").append(column).append(" <= :").append(maxParam);
            q.params.addValue(maxParam, max);
        }
    }

    private static SearchRow mapRow(ResultSet rs, int i) throws SQLException {
        return new SearchRow(rs.getObject("listing_id", UUID.class), rs.getObject("organization_id", UUID.class),
                rs.getString("title"), rs.getString("carpet_type_code"), rs.getString("region_code"),
                rs.getString("city"), rs.getString("design_code"), rs.getString("condition_code"),
                rs.getBigDecimal("width_cm"), rs.getBigDecimal("length_cm"), rs.getBigDecimal("area_m2"),
                rs.getBigDecimal("price_amount"), rs.getString("currency"), rs.getString("seller_verification"),
                rs.getString("availability"), rs.getObject("primary_media_id", UUID.class),
                rs.getTimestamp("published_at").toInstant());
    }
}
