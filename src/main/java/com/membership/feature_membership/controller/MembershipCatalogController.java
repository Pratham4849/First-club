package com.membership.feature_membership.controller;

import com.membership.common.dto.ApiResponse;
import com.membership.feature_membership.dto.response.MembershipPlanResponse;
import com.membership.feature_membership.dto.response.MembershipTierResponse;
import com.membership.feature_membership.service.MembershipCatalogService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/membership")
class MembershipCatalogController {

    private final MembershipCatalogService catalogService;

    MembershipCatalogController(MembershipCatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/plans")
    ResponseEntity<ApiResponse<List<MembershipPlanResponse>>> getPlans() {
        return ResponseEntity.ok(ApiResponse.ok(catalogService.getAllPlans()));
    }

    @GetMapping("/tiers")
    ResponseEntity<ApiResponse<List<MembershipTierResponse>>> getTiers() {
        return ResponseEntity.ok(ApiResponse.ok(catalogService.getAllTiers()));
    }
}
