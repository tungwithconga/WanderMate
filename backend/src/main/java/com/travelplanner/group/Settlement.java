package com.travelplanner.group;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tính ai trả – ai nợ. Mỗi khoản chia đều cho những người cùng chia (tính bằng đồng, phần lẻ
 * vài đồng cộng cho người đứng đầu danh sách), rồi ghép người nợ nhiều nhất với người được nhận
 * nhiều nhất cho tới hết, nên số lần chuyển khoản ít (tối đa số người − 1).
 */
public final class Settlement {

    private Settlement() {
    }

    public record Expense(long amount, String paidBy, List<String> split, ExpenseType type) {
        public Expense(long amount, String paidBy, List<String> split) {
            this(amount, paidBy, split, ExpenseType.EXPENSE);
        }
    }

    /** net > 0: được nhận lại; net < 0: phải trả thêm. */
    public record Balance(String name, long paid, long owed, long net) {}

    public record Transfer(String from, String to, long amount) {}

    /** Tổng hợp quỹ chung: đã thu, đã chi từ quỹ, số dư còn lại (âm = thủ quỹ ứng thêm). */
    public record FundSummary(long collected, long spent, long balance) {}

    public record Result(List<Balance> balances, List<Transfer> transfers, long total, FundSummary fund) {}

    public static Result compute(List<String> members, List<Expense> expenses) {
        Map<String, long[]> acc = new LinkedHashMap<>();       // tên -> {thực chi ròng, phần phải chịu}
        members.forEach(m -> acc.putIfAbsent(m, new long[2]));
        long total = 0;
        long fundCollected = 0;
        long fundSpent = 0;
        for (Expense e : expenses) {
            if (e.amount() <= 0 || e.split().isEmpty()) continue;
            ExpenseType type = e.type() == null ? ExpenseType.EXPENSE : e.type();
            if (type == ExpenseType.SETTLEMENT) {
                if (e.split().size() != 1) {
                    throw new IllegalArgumentException("Khoản chuyển tiền phải có đúng một người nhận");
                }
                String receiver = e.split().get(0);
                if (e.paidBy() != null && e.paidBy().equalsIgnoreCase(receiver)) {
                    throw new IllegalArgumentException("Người chuyển và người nhận không được trùng nhau");
                }
                acc.computeIfAbsent(e.paidBy(), k -> new long[2])[0] += e.amount();
                acc.computeIfAbsent(receiver, k -> new long[2])[0] -= e.amount();
                continue;
            }
            if (type == ExpenseType.FUND_CONTRIBUTION) {
                fundCollected += e.amount();
                String holder = e.split().get(0);
                acc.computeIfAbsent(e.paidBy(), k -> new long[2])[0] += e.amount();
                acc.computeIfAbsent(holder, k -> new long[2])[0] -= e.amount();
                continue;
            }
            if (type == ExpenseType.FUND_EXPENSE) {
                fundSpent += e.amount();
            }
            total += e.amount();
            acc.computeIfAbsent(e.paidBy(), k -> new long[2])[0] += e.amount();
            int n = e.split().size();
            long base = e.amount() / n, rest = e.amount() % n;
            for (int i = 0; i < n; i++) {
                acc.computeIfAbsent(e.split().get(i), k -> new long[2])[1] += base + (i < rest ? 1 : 0);
            }
        }
        List<Balance> balances = new ArrayList<>();
        acc.forEach((name, v) -> balances.add(new Balance(name, v[0], v[1], v[0] - v[1])));

        List<long[]> credit = new ArrayList<>(), debt = new ArrayList<>();
        List<String> names = new ArrayList<>(acc.keySet());
        for (int i = 0; i < balances.size(); i++) {
            long net = balances.get(i).net();
            if (net > 0) credit.add(new long[]{i, net});
            else if (net < 0) debt.add(new long[]{i, -net});
        }
        Comparator<long[]> bigFirst = (a, b) -> Long.compare(b[1], a[1]);
        List<Transfer> transfers = new ArrayList<>();
        while (!credit.isEmpty() && !debt.isEmpty()) {
            credit.sort(bigFirst);
            debt.sort(bigFirst);
            long[] c = credit.get(0), d = debt.get(0);
            long x = Math.min(c[1], d[1]);
            transfers.add(new Transfer(names.get((int) d[0]), names.get((int) c[0]), x));
            c[1] -= x;
            d[1] -= x;
            if (c[1] == 0) credit.remove(0);
            if (d[1] == 0) debt.remove(0);
        }
        FundSummary fund = new FundSummary(fundCollected, fundSpent, fundCollected - fundSpent);
        return new Result(List.copyOf(balances), List.copyOf(transfers), total, fund);
    }
}
