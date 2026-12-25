package com.example.emb.analytics;

import com.example.emb.entity.Browtable;
import com.example.emb.entity.Mettable;
import com.example.emb.export.AsyncExportService;
import com.example.emb.mapper.BrowtableMapper;
import com.example.emb.mapper.MettableMapper;
import com.example.emb.mapper.StuworktableMapper;
import com.example.emb.mapper.WorktableMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregates real-time lab equipment, borrow lifecycle, assignment, and export metrics.
 */
@Service
public class AnalyticsService {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_RETURNED = "RETURNED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final String STATUS_EXPIRED = "EXPIRED";
    public static final String STATUS_OVERDUE = "OVERDUE";

    private static final int TREND_DAYS = 14;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    private final MettableMapper mettableMapper;
    private final BrowtableMapper browtableMapper;
    private final WorktableMapper worktableMapper;
    private final StuworktableMapper stuworktableMapper;
    private final AsyncExportService asyncExportService;
    private final int overdueDays;

    @Autowired
    public AnalyticsService(
            MettableMapper mettableMapper,
            BrowtableMapper browtableMapper,
            WorktableMapper worktableMapper,
            StuworktableMapper stuworktableMapper,
            AsyncExportService asyncExportService,
            @Value("${app.borrow.overdue-days:14}") int overdueDays) {
        this.mettableMapper = mettableMapper;
        this.browtableMapper = browtableMapper;
        this.worktableMapper = worktableMapper;
        this.stuworktableMapper = stuworktableMapper;
        this.asyncExportService = asyncExportService;
        this.overdueDays = overdueDays > 0 ? overdueDays : 14;
    }

    public Map<String, Object> getOverview() {
        List<Mettable> equipments = safeList(mettableMapper.selectList(null));
        int totalEquipmentTypes = equipments.size();
        int totalUnits = 0;
        int borrowedUnits = 0;
        for (Mettable m : equipments) {
            totalUnits += m.getNumber() != null ? m.getNumber() : 0;
            borrowedUnits += m.getUsed() != null ? m.getUsed() : 0;
        }
        int availableUnits = Math.max(0, totalUnits - borrowedUnits);
        double utilizationPct = calculateUtilizationPct(borrowedUnits, totalUnits);

        Map<String, Long> breakdown = getBorrowStatusBreakdown();
        long pendingApprovals = breakdown.getOrDefault(STATUS_PENDING, 0L);
        long overdueBorrows = breakdown.getOrDefault(STATUS_OVERDUE, 0L);
        long activeBorrows = breakdown.getOrDefault(STATUS_APPROVED, 0L) + overdueBorrows;

        Integer assignmentCount = worktableMapper.selectCount(null);
        Integer submissionCount = stuworktableMapper.selectCount(null);
        long totalAssignments = assignmentCount != null ? assignmentCount : 0L;
        long totalSubmissions = submissionCount != null ? submissionCount : 0L;
        long completedExports = asyncExportService != null ? asyncExportService.countCompletedJobs() : 0L;

        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("totalEquipmentTypes", totalEquipmentTypes);
        overview.put("totalUnits", totalUnits);
        overview.put("borrowedUnits", borrowedUnits);
        overview.put("availableUnits", availableUnits);
        overview.put("utilizationPct", utilizationPct);
        overview.put("pendingApprovals", pendingApprovals);
        overview.put("activeBorrows", activeBorrows);
        overview.put("overdueBorrows", overdueBorrows);
        overview.put("totalAssignments", totalAssignments);
        overview.put("totalSubmissions", totalSubmissions);
        overview.put("completedExports", completedExports);
        return overview;
    }

    public List<Map<String, Object>> getEquipmentUtilization() {
        List<Mettable> equipments = safeList(mettableMapper.selectList(null));
        List<Map<String, Object>> result = new ArrayList<>(equipments.size());
        for (Mettable m : equipments) {
            int total = m.getNumber() != null ? m.getNumber() : 0;
            int used = m.getUsed() != null ? m.getUsed() : 0;
            int available = Math.max(0, total - used);
            double utilizationPct = calculateUtilizationPct(used, total);

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", m.getId());
            item.put("name", m.getName());
            item.put("total", total);
            item.put("used", used);
            item.put("available", available);
            item.put("utilizationPct", utilizationPct);
            result.add(item);
        }
        return result;
    }

    public Map<String, Long> getBorrowStatusBreakdown() {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put(STATUS_PENDING, 0L);
        counts.put(STATUS_APPROVED, 0L);
        counts.put(STATUS_RETURNED, 0L);
        counts.put(STATUS_REJECTED, 0L);
        counts.put(STATUS_CANCELLED, 0L);
        counts.put(STATUS_EXPIRED, 0L);
        counts.put(STATUS_OVERDUE, 0L);

        List<Browtable> borrows = safeList(browtableMapper.selectList(null));
        Instant overdueCutoff = Instant.now().minus(Duration.ofDays(overdueDays));

        for (Browtable borrow : borrows) {
            String status = resolveBorrowStatus(borrow, overdueCutoff);
            counts.merge(status, 1L, Long::sum);
        }
        return counts;
    }

    public List<Map<String, Object>> getBorrowTrends() {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        LocalDate startDate = today.minusDays(TREND_DAYS - 1L);

        Map<String, Long> dailyCounts = new LinkedHashMap<>();
        for (int i = 0; i < TREND_DAYS; i++) {
            LocalDate date = startDate.plusDays(i);
            dailyCounts.put(DATE_FORMATTER.format(date), 0L);
        }

        List<Browtable> borrows = safeList(browtableMapper.selectList(null));
        for (Browtable borrow : borrows) {
            if (borrow.getBrowTime() == null) {
                continue;
            }
            LocalDate borrowDate = borrow.getBrowTime().toInstant().atZone(zone).toLocalDate();
            if (!borrowDate.isBefore(startDate) && !borrowDate.isAfter(today)) {
                String key = DATE_FORMATTER.format(borrowDate);
                dailyCounts.merge(key, 1L, Long::sum);
            }
        }

        List<Map<String, Object>> trends = new ArrayList<>(dailyCounts.size());
        for (Map.Entry<String, Long> entry : dailyCounts.entrySet()) {
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", entry.getKey());
            point.put("count", entry.getValue());
            trends.add(point);
        }
        return trends;
    }

    private String resolveBorrowStatus(Browtable borrow, Instant overdueCutoff) {
        Integer code = borrow.getIsReturned();
        if (code == null || code == 0) {
            return STATUS_PENDING;
        }
        switch (code) {
            case 1:
                if (borrow.getBrowTime() != null && borrow.getBrowTime().toInstant().isBefore(overdueCutoff)) {
                    return STATUS_OVERDUE;
                }
                return STATUS_APPROVED;
            case 2:
                return STATUS_RETURNED;
            case 3:
                return STATUS_REJECTED;
            case 4:
                return STATUS_CANCELLED;
            case 5:
                return STATUS_EXPIRED;
            case 6:
                return STATUS_OVERDUE;
            default:
                return STATUS_PENDING;
        }
    }

    private double calculateUtilizationPct(int used, int total) {
        if (total <= 0) {
            return 0.0;
        }
        return Math.round((used * 10000.0) / total) / 100.0;
    }

    private <T> List<T> safeList(List<T> list) {
        return list != null ? list : Collections.emptyList();
    }
}
