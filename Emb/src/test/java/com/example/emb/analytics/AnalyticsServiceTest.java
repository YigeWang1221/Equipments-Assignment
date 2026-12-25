package com.example.emb.analytics;

import com.example.emb.entity.Browtable;
import com.example.emb.entity.Mettable;
import com.example.emb.export.AsyncExportService;
import com.example.emb.mapper.BrowtableMapper;
import com.example.emb.mapper.MettableMapper;
import com.example.emb.mapper.StuworktableMapper;
import com.example.emb.mapper.WorktableMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private MettableMapper mettableMapper;

    @Mock
    private BrowtableMapper browtableMapper;

    @Mock
    private WorktableMapper worktableMapper;

    @Mock
    private StuworktableMapper stuworktableMapper;

    @Mock
    private AsyncExportService asyncExportService;

    private AnalyticsService analyticsService;

    @BeforeEach
    void setUp() {
        analyticsService = new AnalyticsService(
                mettableMapper,
                browtableMapper,
                worktableMapper,
                stuworktableMapper,
                asyncExportService,
                14);
    }

    @Test
    void getEquipmentUtilizationAndOverviewCalculatePercentagesAccurately() {
        Mettable osc = new Mettable();
        osc.setId(1);
        osc.setName("Oscilloscope");
        osc.setNumber(20);
        osc.setUsed(5);

        Mettable board = new Mettable();
        board.setId(2);
        board.setName("STM32 Board");
        board.setNumber(0);
        board.setUsed(0);

        when(mettableMapper.selectList(null)).thenReturn(List.of(osc, board));
        when(browtableMapper.selectList(null)).thenReturn(List.of());
        when(worktableMapper.selectCount(null)).thenReturn(4);
        when(stuworktableMapper.selectCount(null)).thenReturn(12);
        when(asyncExportService.countCompletedJobs()).thenReturn(3L);

        List<Map<String, Object>> utilization = analyticsService.getEquipmentUtilization();
        assertEquals(2, utilization.size());
        assertEquals(25.0, utilization.get(0).get("utilizationPct"));
        assertEquals(15, utilization.get(0).get("available"));
        assertEquals(0.0, utilization.get(1).get("utilizationPct"));

        Map<String, Object> overview = analyticsService.getOverview();
        assertEquals(2, overview.get("totalEquipmentTypes"));
        assertEquals(20, overview.get("totalUnits"));
        assertEquals(5, overview.get("borrowedUnits"));
        assertEquals(15, overview.get("availableUnits"));
        assertEquals(25.0, overview.get("utilizationPct"));
        assertEquals(4L, overview.get("totalAssignments"));
        assertEquals(12L, overview.get("totalSubmissions"));
        assertEquals(3L, overview.get("completedExports"));
    }

    @Test
    void getBorrowStatusBreakdownAggregatesAllStatusesIncludingOverdue() {
        Instant now = Instant.now();

        Browtable pending = borrow(0, Date.from(now.minus(Duration.ofHours(2))));
        Browtable approved = borrow(1, Date.from(now.minus(Duration.ofDays(3))));
        Browtable overdueByTime = borrow(1, Date.from(now.minus(Duration.ofDays(20))));
        Browtable returned = borrow(2, Date.from(now.minus(Duration.ofDays(5))));
        Browtable rejected = borrow(3, Date.from(now.minus(Duration.ofDays(1))));
        Browtable cancelled = borrow(4, Date.from(now.minus(Duration.ofDays(2))));
        Browtable expired = borrow(5, Date.from(now.minus(Duration.ofDays(4))));

        when(browtableMapper.selectList(null)).thenReturn(List.of(
                pending, approved, overdueByTime, returned, rejected, cancelled, expired));

        Map<String, Long> breakdown = analyticsService.getBorrowStatusBreakdown();

        assertEquals(1L, breakdown.get(AnalyticsService.STATUS_PENDING));
        assertEquals(1L, breakdown.get(AnalyticsService.STATUS_APPROVED));
        assertEquals(1L, breakdown.get(AnalyticsService.STATUS_OVERDUE));
        assertEquals(1L, breakdown.get(AnalyticsService.STATUS_RETURNED));
        assertEquals(1L, breakdown.get(AnalyticsService.STATUS_REJECTED));
        assertEquals(1L, breakdown.get(AnalyticsService.STATUS_CANCELLED));
        assertEquals(1L, breakdown.get(AnalyticsService.STATUS_EXPIRED));
    }

    @Test
    void getBorrowTrendsReturnsFourteenDailyBuckets() {
        Instant now = Instant.now();
        Browtable todayBorrow1 = borrow(1, Date.from(now));
        Browtable todayBorrow2 = borrow(0, Date.from(now));
        Browtable oldBorrow = borrow(2, Date.from(now.minus(Duration.ofDays(30))));

        when(browtableMapper.selectList(null)).thenReturn(List.of(todayBorrow1, todayBorrow2, oldBorrow));

        List<Map<String, Object>> trends = analyticsService.getBorrowTrends();

        assertEquals(14, trends.size());
        assertEquals(2L, trends.get(13).get("count"));
    }

    private Browtable borrow(int status, Date browTime) {
        Browtable b = new Browtable();
        b.setIsReturned(status);
        b.setBrowTime(browTime);
        b.setBroNum(1);
        return b;
    }
}
