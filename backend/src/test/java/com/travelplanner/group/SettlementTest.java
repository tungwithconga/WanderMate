package com.travelplanner.group;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
}
