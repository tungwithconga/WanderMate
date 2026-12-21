package com.travelplanner.group;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** DTO của các tính năng nhóm trong một chuyến đi. */
public final class GroupDtos {

    private GroupDtos() {
    }

    public record AddMemberRequest(@NotBlank(message = "Nhập tên thành viên") @Size(max = 40, message = "Tên tối đa 40 ký tự") String name) {}

    /** splitAmong rỗng = chia cho tất cả thành viên hiện có (hoặc thủ quỹ đầu tiên nếu FUND_CONTRIBUTION). */
    public record AddExpenseRequest(
            @NotBlank(message = "Nhập nội dung khoản chi") @Size(max = 120) String title,
            @NotNull(message = "Nhập số tiền") @Min(value = 1000, message = "Số tiền tối thiểu 1.000 đ") @Max(value = 1_000_000_000L, message = "Số tiền quá lớn") Long amountVnd,
            @NotBlank(message = "Chọn người đã trả") @Size(max = 40) String paidBy,
            @Size(max = 30) List<@NotBlank @Size(max = 40) String> splitAmong,
            ExpenseType expenseType,
            UUID tripItemId
    ) {}

    public record VoteRequest(@NotBlank(message = "Nhập tên của bạn để bình chọn") @Size(max = 40) String voter) {}

    public record AddChecklistRequest(
            @NotBlank(message = "Nhập món đồ hoặc việc cần làm") @Size(max = 120) String text,
            @Size(max = 40) String assignee
    ) {}

    /** assignee = "" để bỏ giao việc. */
    public record UpdateChecklistRequest(Boolean done, @Size(max = 40) String assignee) {}

    public record MemberView(UUID id, String name) {}

    public record ExpenseView(UUID id, String title, long amountVnd, String paidBy, List<String> splitAmong,
                              ExpenseType expenseType, UUID tripItemId, Instant createdAt) {}

    public record ChecklistView(UUID id, String text, String assignee, boolean done) {}

    /**
     * @param votes itemId -> tên những người đã thích mục đó
     */
    public record GroupView(List<MemberView> members, List<ExpenseView> expenses, long totalSpent,
                            Settlement.FundSummary fund,
                            List<Settlement.Balance> balances, List<Settlement.Transfer> transfers,
                            Map<UUID, List<String>> votes, List<ChecklistView> checklist) {}

    public record ChecklistSuggestion(List<String> items, boolean aiUsed, String warning) {}
}
