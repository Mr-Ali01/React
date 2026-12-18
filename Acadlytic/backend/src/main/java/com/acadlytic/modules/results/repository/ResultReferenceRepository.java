package com.acadlytic.modules.results.repository;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.Page;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ResultReferenceRepository {
    public enum Resource {
        AUTHORITY("authority"), REGULATION("regulation"), AUTHORITY_SCOPE("authority_scope"),
        EXTERNAL_IDENTIFIER("external_identifier"), SUBJECT_EQUIVALENCE("subject_equivalence"),
        EXAM_CONTEXT("exam_context"), PUBLICATION_RELEASE("publication_release");

        private final String table;

        Resource(String name) {
            this.table = "result_" + name;
        }

        public String table() {
            return table;
        }
    }

    private final NamedParameterJdbcTemplate jdbc;

    public ResultReferenceRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> query(String sql, Map<String, ?> params) {
        return jdbc.queryForList(sql, params);
    }

    public Map<String, Object> require(String table, long college, long id) {
        return query("SELECT * FROM " + table + " WHERE college_id=:c AND id=:id", params("c", college, "id", id))
                .stream().findFirst().orElseThrow(() -> new AppException(
                        "RESULT_REFERENCE_NOT_FOUND", "Reference not found in this College.", HttpStatus.NOT_FOUND));
    }

    public Map<String, Object> create(Resource resource, long college, Map<String, Object> fields) {
        fields.put("college_id", college);
        String columns = String.join(", ", fields.keySet());
        String placeholders = ":" + String.join(", :", fields.keySet());
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.update("INSERT INTO " + resource.table() + " (" + columns + ") VALUES (" + placeholders + ")",
                new MapSqlParameterSource(fields), key, new String[]{"id"});
        return require(resource.table(), college, key.getKey().longValue());
    }

    public int close(Resource resource, long college, long id, Object end, long expectedVersion) {
        return jdbc.update("UPDATE " + resource.table()
                        + " SET valid_to=:end, version=version+1 WHERE college_id=:c AND id=:id AND version=:version",
                params("end", end, "c", college, "id", id, "version", expectedVersion));
    }

    public Page page(String projection, String from, String order, Map<String, Object> params, int page, int size) {
        long total = jdbc.queryForObject("SELECT COUNT(*) " + from, params, Long.class);
        params.put("limit", size);
        params.put("offset", (long) page * size);
        return new Page(query("SELECT " + projection + " " + from + " ORDER BY " + order
                + " LIMIT :limit OFFSET :offset", params), page, size, total);
    }

    public static Map<String, Object> params(Object... pairs) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (int index = 0; index < pairs.length; index += 2) {
            values.put((String) pairs[index], pairs[index + 1]);
        }
        return values;
    }

    public static Map<String, Object> response(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        row.forEach((key, value) -> {
            if (!key.equals("college_id") && !key.equals("normalized_value")) {
                StringBuilder name = new StringBuilder();
                for (String part : key.split("_")) {
                    if (name.isEmpty()) {
                        name.append(part);
                    } else {
                        name.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
                    }
                }
                result.put(name.toString(), value instanceof BigDecimal decimal ? decimal.toPlainString() : value);
            }
        });
        return result;
    }
}
