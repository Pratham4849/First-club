package com.membership.feature_membership.controller;

import com.membership.common.dto.ApiResponse;
import com.membership.feature_membership.dto.request.ChangeBillingPlanRequest;
import com.membership.feature_membership.dto.request.ChangeTierRequest;
import com.membership.feature_membership.dto.request.SubscribeRequest;
import com.membership.feature_membership.dto.response.MembershipHistoryResponse;
import com.membership.feature_membership.dto.response.UserMembershipResponse;
import com.membership.feature_membership.service.MembershipHistoryService;
import com.membership.feature_membership.service.UserMembershipService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users/{userId}/memberships")
class MembershipController {

    private final UserMembershipService membershipService;
    private final MembershipHistoryService historyService;

    MembershipController(UserMembershipService membershipService,
                         MembershipHistoryService historyService) {
        this.membershipService = membershipService;
        this.historyService = historyService;
    }

    @PostMapping
    ResponseEntity<ApiResponse<UserMembershipResponse>> subscribe(
            @PathVariable Long userId,
            @Valid @RequestBody SubscribeRequest request) {
        UserMembershipResponse response = membershipService.subscribe(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Subscribed successfully", response));
    }

    @GetMapping
    ResponseEntity<ApiResponse<UserMembershipResponse>> getActiveMembership(@PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.ok(membershipService.getActiveMembership(userId)));
    }

    @PatchMapping("/plan")
    ResponseEntity<ApiResponse<UserMembershipResponse>> changeBillingPlan(
            @PathVariable Long userId,
            @Valid @RequestBody ChangeBillingPlanRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Billing plan updated", membershipService.changeBillingPlan(userId, request)));
    }

    @PatchMapping("/tier")
    ResponseEntity<ApiResponse<UserMembershipResponse>> changeTier(
            @PathVariable Long userId,
            @Valid @RequestBody ChangeTierRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Tier updated", membershipService.changeTier(userId, request)));
    }

    @DeleteMapping
    ResponseEntity<ApiResponse<Void>> cancel(@PathVariable Long userId) {
        membershipService.cancel(userId);
        return ResponseEntity.ok(ApiResponse.ok("Membership cancelled", null));
    }

    @GetMapping("/history")
    ResponseEntity<ApiResponse<List<MembershipHistoryResponse>>> getHistory(@PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.ok(historyService.getHistoryForUser(userId)));
    }
}
