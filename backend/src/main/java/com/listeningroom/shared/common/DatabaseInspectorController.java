package com.listeningroom.shared.common;

import com.listeningroom.shared.dto.ApiResponse;
import com.listeningroom.shared.exception.BadRequestException;
import com.listeningroom.shared.exception.ForbiddenException;
import com.listeningroom.shared.security.SecurityUtils;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/admin/tables")
public class DatabaseInspectorController {

    private static final List<String> ORDERED_TABLES = List.of(
            "rooms",
            "members",
            "room_invitations",
            "tracks",
            "queue_items",
            "playback_states",
            "voting_rounds",
            "voting_round_eligible_voters",
            "votes"
    );

    private static final Set<String> ALLOWED_TABLES = Set.copyOf(ORDERED_TABLES);

    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;
    private final Environment environment;

    public DatabaseInspectorController(
            JdbcTemplate jdbcTemplate,
            DataSource dataSource,
            Environment environment
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.dataSource = dataSource;
        this.environment = environment;
    }

    @GetMapping
    public ApiResponse<DatabaseOverviewResponse> listTables() {
        requireLocalOrAdmin();

        String product = "Unknown";
        try (Connection conn = dataSource.getConnection()) {
            product = conn.getMetaData().getDatabaseProductName();
        } catch (Exception ignored) {
        }

        List<TableSummary> summaries = new ArrayList<>();
        for (String table : ORDERED_TABLES) {
            long count = 0;
            try {
                Long res = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
                count = res != null ? res : 0;
            } catch (Exception ignored) {
                count = -1;
            }
            summaries.add(new TableSummary(table, count));
        }

        return ApiResponse.ok(new DatabaseOverviewResponse(product, summaries));
    }

    @GetMapping("/{tableName}")
    public ApiResponse<TableRowsResponse> getTableRows(
            @PathVariable String tableName,
            @RequestParam(name = "limit", defaultValue = "50") int limit
    ) {
        requireLocalOrAdmin();

        String normalized = tableName.trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_TABLES.contains(normalized)) {
            throw new BadRequestException("INVALID_TABLE", "Unknown or unsupported table name: " + tableName);
        }

        int safeLimit = Math.min(Math.max(limit, 1), 200);
        List<Map<String, Object>> rawRows = jdbcTemplate.queryForList(
                "SELECT * FROM " + normalized + " LIMIT " + safeLimit
        );

        List<String> columns = rawRows.isEmpty()
                ? List.of()
                : new ArrayList<>(rawRows.getFirst().keySet());

        List<Map<String, String>> formattedRows = rawRows.stream()
                .map(row -> {
                    Map<String, String> mapped = new LinkedHashMap<>();
                    row.forEach((k, v) -> mapped.put(k, v == null ? "NULL" : String.valueOf(v)));
                    return mapped;
                })
                .toList();

        return ApiResponse.ok(new TableRowsResponse(normalized, columns, formattedRows));
    }

    private void requireLocalOrAdmin() {
        boolean isLocal = Arrays.asList(environment.getActiveProfiles()).contains("local");
        if (isLocal) {
            return;
        }
        if (!SecurityUtils.currentUser().admin()) {
            throw new ForbiddenException("ADMIN_REQUIRED", "Admin role is required to inspect database tables");
        }
    }

    public record TableSummary(String name, long rowCount) {
    }

    public record DatabaseOverviewResponse(String databaseProduct, List<TableSummary> tables) {
    }

    public record TableRowsResponse(String tableName, List<String> columns, List<Map<String, String>> rows) {
    }
}
