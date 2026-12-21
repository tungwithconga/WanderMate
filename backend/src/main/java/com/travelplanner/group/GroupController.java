package com.travelplanner.group;

import com.travelplanner.group.GroupDtos.AddChecklistRequest;
import com.travelplanner.group.GroupDtos.AddExpenseRequest;
import com.travelplanner.group.GroupDtos.AddMemberRequest;
import com.travelplanner.group.GroupDtos.ChecklistSuggestion;
import com.travelplanner.group.GroupDtos.GroupView;
import com.travelplanner.group.GroupDtos.UpdateChecklistRequest;
import com.travelplanner.group.GroupDtos.VoteRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Thành viên, ai trả – ai nợ, bình chọn, đồ cần mang. Thao tác sửa cần header X-Edit-Code. */
@RestController
@RequestMapping("/api/trips/{token}/group")
public class GroupController {

    private static final String CODE = "X-Edit-Code";
    private final GroupService service;

    public GroupController(GroupService service) {
        this.service = service;
    }

    @GetMapping
    public GroupView view(@PathVariable String token) {
        return service.view(token);
    }

    @PostMapping("/members")
    public GroupView addMember(@PathVariable String token, @RequestHeader(value = CODE, required = false) String code,
                               @Valid @RequestBody AddMemberRequest r) {
        return service.addMember(token, code, r.name());
    }

    @DeleteMapping("/members/{id}")
    public GroupView removeMember(@PathVariable String token, @PathVariable UUID id,
                                  @RequestHeader(value = CODE, required = false) String code) {
        return service.removeMember(token, code, id);
    }

    @PostMapping("/expenses")
    public GroupView addExpense(@PathVariable String token, @RequestHeader(value = CODE, required = false) String code,
                                @Valid @RequestBody AddExpenseRequest r) {
        return service.addExpense(token, code, r);
    }

    @DeleteMapping("/expenses/{id}")
    public GroupView removeExpense(@PathVariable String token, @PathVariable UUID id,
                                   @RequestHeader(value = CODE, required = false) String code) {
        return service.removeExpense(token, code, id);
    }

    @PostMapping("/votes/{itemId}")
    public GroupView vote(@PathVariable String token, @PathVariable UUID itemId,
                          @RequestHeader(value = CODE, required = false) String code, @Valid @RequestBody VoteRequest r) {
        return service.toggleVote(token, code, itemId, r.voter());
    }

    @PostMapping("/checklist")
    public GroupView addChecklist(@PathVariable String token, @RequestHeader(value = CODE, required = false) String code,
                                  @Valid @RequestBody AddChecklistRequest r) {
        return service.addChecklist(token, code, r);
    }

    @PatchMapping("/checklist/{id}")
    public GroupView updateChecklist(@PathVariable String token, @PathVariable UUID id,
                                     @RequestHeader(value = CODE, required = false) String code,
                                     @Valid @RequestBody UpdateChecklistRequest r) {
        return service.updateChecklist(token, code, id, r);
    }

    @DeleteMapping("/checklist/{id}")
    public GroupView removeChecklist(@PathVariable String token, @PathVariable UUID id,
                                     @RequestHeader(value = CODE, required = false) String code) {
        return service.removeChecklist(token, code, id);
    }

    /** Gợi ý đồ cần mang, chưa lưu: người dùng chọn mục nào thì thêm mục đó. */
    @PostMapping("/checklist/suggest")
    public ChecklistSuggestion suggest(@PathVariable String token, @RequestHeader(value = CODE, required = false) String code) {
        return service.suggestChecklist(token, code);
    }
}
