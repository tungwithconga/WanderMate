package com.travelplanner.group;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.ai.AiJson;
import com.travelplanner.destination.dto.BudgetLevel;
import com.travelplanner.group.GroupDtos.AddExpenseRequest;
import com.travelplanner.trip.entity.Trip;
import com.travelplanner.trip.repository.TripItemRepository;
import com.travelplanner.trip.service.TripService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SettlementTest {

    @Test
    void chiaDeuVaChuyenItLanNhat() {
        // An trả 900k cho 3 người, Bình trả 300k cho 3 người: mỗi người chịu 400k
        var r = Settlement.compute(List.of("An", "Bình", "Chi"), List.of(
                new Settlement.Expense(900_000, "An", List.of("An", "Bình", "Chi")),
                new Settlement.Expense(300_000, "Bình", List.of("An", "Bình", "Chi"))));
        assertEquals(1_200_000L, r.total());
        assertEquals(500_000L, r.balances().get(0).net());   // An được nhận 500k
        assertEquals(-100_000L, r.balances().get(1).net());  // Bình trả thêm 100k
        assertEquals(-400_000L, r.balances().get(2).net());  // Chi trả 400k
        assertEquals(2, r.transfers().size());
        long toAn = r.transfers().stream().filter(t -> t.to().equals("An")).mapToLong(Settlement.Transfer::amount).sum();
        assertEquals(500_000L, toAn);
    }

    @Test
    void phanLeKhongBiMat() {
        var r = Settlement.compute(List.of("A", "B", "C"), List.of(new Settlement.Expense(100_000, "A", List.of("A", "B", "C"))));
        long owed = r.balances().stream().mapToLong(Settlement.Balance::owed).sum();
        assertEquals(100_000L, owed);
        long net = r.balances().stream().mapToLong(Settlement.Balance::net).sum();
        assertEquals(0L, net);
    }

    @Test
    void chiChiaChoMotSoNguoi() {
        var r = Settlement.compute(List.of("A", "B", "C"), List.of(new Settlement.Expense(200_000, "A", List.of("B", "C"))));
        assertEquals(0L, r.balances().get(0).owed());
        assertEquals(2, r.transfers().size());
        assertTrue(r.transfers().stream().allMatch(t -> t.to().equals("A") && t.amount() == 100_000));
    }

    @Test
    void khongCoKhoanChiThiKhongCoChuyenKhoan() {
        var r = Settlement.compute(List.of("A", "B"), List.of());
        assertEquals(0, r.transfers().size());
        assertEquals(2, r.balances().size());
    }

    @Test
    void goiYDoCanMangTheoPhongCachVaThang() {
        var mua = GroupService.ruleChecklist(java.util.Set.of(com.travelplanner.destination.dto.TravelStyle.SAN_MAY), 7, 2);
        assertTrue(mua.contains("Áo mưa hoặc ô gấp"));
        assertTrue(mua.contains("Đèn pin đi sớm"));
        assertTrue(mua.contains("Quần áo cho 3 ngày"));
    }

    @Test
    void tenThanhVienKhongPhanBietHoaThuong() {
        assertEquals("Minh", GroupService.match(List.of("Minh", "Lan"), "  minh "));
    }

    @Test
    void quyChungConDuThuQuyHoanTien() {
        // 3 người mỗi người nộp 500k cho thủ quỹ An (quỹ = 1.500k), An chi từ quỹ 900k cho cả 3
        // Mỗi người chịu 300k, dư quỹ 600k -> An phải trả lại Bình 200k và Chi 200k
        var r = Settlement.compute(List.of("An", "Bình", "Chi"), List.of(
                new Settlement.Expense(500_000, "An", List.of("An"), ExpenseType.FUND_CONTRIBUTION),
                new Settlement.Expense(500_000, "Bình", List.of("An"), ExpenseType.FUND_CONTRIBUTION),
                new Settlement.Expense(500_000, "Chi", List.of("An"), ExpenseType.FUND_CONTRIBUTION),
                new Settlement.Expense(900_000, "An", List.of("An", "Bình", "Chi"), ExpenseType.FUND_EXPENSE)));

        assertEquals(900_000L, r.total());
        assertEquals(1_500_000L, r.fund().collected());
        assertEquals(900_000L, r.fund().spent());
        assertEquals(600_000L, r.fund().balance());
        assertEquals(-400_000L, r.balances().get(0).net());
        assertEquals(200_000L, r.balances().get(1).net());
        assertEquals(200_000L, r.balances().get(2).net());
        assertEquals(0L, r.balances().stream().mapToLong(Settlement.Balance::net).sum());
        assertTrue(r.transfers().size() <= 2);
    }

    @Test
    void quyChungAmVaKetHopUngCaNhanDamBaoBatBien() {
        // 3 người nộp mỗi người 200k cho An (quỹ = 600k), An chi quỹ 800k (quỹ âm -200k), Bình ứng thêm 300k
        var r = Settlement.compute(List.of("An", "Bình", "Chi"), List.of(
                new Settlement.Expense(200_000, "An", List.of("An"), ExpenseType.FUND_CONTRIBUTION),
                new Settlement.Expense(200_000, "Bình", List.of("An"), ExpenseType.FUND_CONTRIBUTION),
                new Settlement.Expense(200_000, "Chi", List.of("An"), ExpenseType.FUND_CONTRIBUTION),
                new Settlement.Expense(800_000, "An", List.of("An", "Bình", "Chi"), ExpenseType.FUND_EXPENSE),
                new Settlement.Expense(300_000, "Bình", List.of("An", "Bình", "Chi"), ExpenseType.EXPENSE)));

        assertEquals(1_100_000L, r.total());
        assertEquals(600_000L, r.fund().collected());
        assertEquals(800_000L, r.fund().spent());
        assertEquals(-200_000L, r.fund().balance());
        assertEquals(0L, r.balances().stream().mapToLong(Settlement.Balance::net).sum());
        assertTrue(r.transfers().size() <= 2);
        long chiPays = r.transfers().stream().filter(t -> t.from().equals("Chi")).mapToLong(Settlement.Transfer::amount).sum();
        assertEquals(-r.balances().get(2).net(), chiPays);
    }

    @Test
    void danhDauDaChuyenDuTienKhongConAiNoVaTongChiKhongDoi() {
        // B trả 600k cho [A, B] -> A nợ B 300k; sau đó A chuyển 300k cho B
        var r = Settlement.compute(List.of("A", "B"), List.of(
                new Settlement.Expense(600_000, "B", List.of("A", "B"), ExpenseType.EXPENSE),
                new Settlement.Expense(300_000, "A", List.of("B"), ExpenseType.SETTLEMENT)));

        assertTrue(r.transfers().isEmpty());
        assertEquals(0L, r.balances().get(0).net());
        assertEquals(0L, r.balances().get(1).net());
        assertEquals(600_000L, r.total());
        assertEquals(0L, r.fund().collected());
        assertEquals(0L, r.fund().spent());
        assertEquals(0L, r.fund().balance());
    }

    @Test
    void chuyenMotPhanConNoPhanConLai() {
        // B trả 600k cho [A, B] -> A nợ B 300k; A chuyển trước 100k -> còn nợ 200k
        var r = Settlement.compute(List.of("A", "B"), List.of(
                new Settlement.Expense(600_000, "B", List.of("A", "B"), ExpenseType.EXPENSE),
                new Settlement.Expense(100_000, "A", List.of("B"), ExpenseType.SETTLEMENT)));

        assertEquals(1, r.transfers().size());
        assertEquals("A", r.transfers().get(0).from());
        assertEquals("B", r.transfers().get(0).to());
        assertEquals(200_000L, r.transfers().get(0).amount());
        assertEquals(600_000L, r.total());
    }

    @Test
    void nguoiChuyenTrungNguoiNhanHoacSaiNguoiNhanBaoLoi() {
        // Settlement.compute: trùng người (không phân biệt hoa thường) hoặc sai số người nhận
        assertThrows(IllegalArgumentException.class, () -> Settlement.compute(List.of("An", "Bình"), List.of(
                new Settlement.Expense(100_000, "An", List.of("an"), ExpenseType.SETTLEMENT))));
        assertThrows(IllegalArgumentException.class, () -> Settlement.compute(List.of("An", "Bình", "Chi"), List.of(
                new Settlement.Expense(100_000, "An", List.of("Bình", "Chi"), ExpenseType.SETTLEMENT))));

        // GroupService.addExpense validation & lưu hợp lệ
        Instant now = Instant.parse("2026-12-31T06:00:00Z");
        TripService trips = mock(TripService.class);
        TripItemRepository items = mock(TripItemRepository.class);
        MemberRepository members = mock(MemberRepository.class);
        ExpenseRepository expenses = mock(ExpenseRepository.class);
        VoteRepository votes = mock(VoteRepository.class);
        ChecklistRepository checklist = mock(ChecklistRepository.class);
        AiJson ai = mock(AiJson.class);

        Trip trip = new Trip("Đà Lạt", "k", "Đà Lạt", LocalDate.of(2027, 1, 10), 2, 3,
                BudgetLevel.TRUNG_BINH, "", "t".repeat(32), "hash", now);
        when(trips.requireEditor("tok", "123456")).thenReturn(trip);
        when(expenses.countByTripId(trip.getId())).thenReturn(0L);
        when(members.findByTripIdOrderByCreatedAtAsc(trip.getId())).thenReturn(List.of(
                new TripMember(trip.getId(), "An", now),
                new TripMember(trip.getId(), "Bình", now),
                new TripMember(trip.getId(), "Chi", now)));
        when(expenses.findByTripIdOrderByCreatedAtAsc(trip.getId())).thenReturn(List.of());
        when(votes.findByTripIdOrderByCreatedAtAsc(trip.getId())).thenReturn(List.of());
        when(checklist.findByTripIdOrderByCreatedAtAsc(trip.getId())).thenReturn(List.of());

        GroupService gs = new GroupService(trips, items, members, expenses, votes, checklist,
                ai, new ObjectMapper(), Clock.fixed(now, ZoneOffset.UTC));

        // a) Trùng người chuyển / người nhận (khác hoa thường)
        assertThrows(IllegalArgumentException.class, () -> gs.addExpense("tok", "123456",
                new AddExpenseRequest("Chuyển lại", 300_000L, "An", List.of("an"), ExpenseType.SETTLEMENT, null)));
        // b) Thiếu người nhận (null / rỗng)
        assertThrows(IllegalArgumentException.class, () -> gs.addExpense("tok", "123456",
                new AddExpenseRequest("Chuyển lại", 300_000L, "An", null, ExpenseType.SETTLEMENT, null)));
        assertThrows(IllegalArgumentException.class, () -> gs.addExpense("tok", "123456",
                new AddExpenseRequest("Chuyển lại", 300_000L, "An", List.of(), ExpenseType.SETTLEMENT, null)));
        // c) Nhiều hơn 1 người nhận
        assertThrows(IllegalArgumentException.class, () -> gs.addExpense("tok", "123456",
                new AddExpenseRequest("Chuyển lại", 300_000L, "An", List.of("Bình", "Chi"), ExpenseType.SETTLEMENT, null)));

        // Hợp lệ: An chuyển 300k cho Bình
        gs.addExpense("tok", "123456",
                new AddExpenseRequest("An trả Bình", 300_000L, "An", List.of("Bình"), ExpenseType.SETTLEMENT, null));
        ArgumentCaptor<TripExpense> captor = ArgumentCaptor.forClass(TripExpense.class);
        verify(expenses).save(captor.capture());
        TripExpense saved = captor.getValue();
        assertEquals(ExpenseType.SETTLEMENT, saved.getExpenseType());
        assertEquals("An", saved.getPaidBy());
        assertEquals(List.of("Bình"), saved.getSplit());
        assertNull(saved.getTripItemId());
    }
}
