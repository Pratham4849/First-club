package com.membership.feature_membership.service.impl;

import com.membership.feature_membership.repository.UserMembershipRepository;
import com.membership.feature_membership.service.MembershipRenewalService;
import com.membership.feature_membership.service.UserMembershipService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MembershipRenewalServiceTest {

    @Mock UserMembershipRepository membershipRepository;
    @Mock UserMembershipService userMembershipService;

    private MembershipRenewalService renewalService;

    @BeforeEach
    void setUp() {
        renewalService = new MembershipRenewalServiceImpl(membershipRepository, userMembershipService, 24L);
    }

    @Test
    void renewsExpiringMemberships() {
        when(membershipRepository.findUserIdsDueForRenewal(any())).thenReturn(List.of(1L, 2L, 3L));

        renewalService.renewExpiringMemberships();

        verify(userMembershipService).renewMembership(1L);
        verify(userMembershipService).renewMembership(2L);
        verify(userMembershipService).renewMembership(3L);
    }

    @Test
    void skipsWhenNothingDueForRenewal() {
        when(membershipRepository.findUserIdsDueForRenewal(any())).thenReturn(List.of());

        renewalService.renewExpiringMemberships();

        verifyNoInteractions(userMembershipService);
    }

    @Test
    void passesCorrectThresholdToRepository() {
        ArgumentCaptor<LocalDateTime> thresholdCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        when(membershipRepository.findUserIdsDueForRenewal(thresholdCaptor.capture())).thenReturn(List.of());

        LocalDateTime before = LocalDateTime.now().plusHours(24).minusSeconds(1);
        renewalService.renewExpiringMemberships();
        LocalDateTime after = LocalDateTime.now().plusHours(24).plusSeconds(1);

        LocalDateTime captured = thresholdCaptor.getValue();
        assertThat(captured).isAfter(before).isBefore(after);
    }

    @Test
    void continuesRenewalWhenOneUserFails() {
        when(membershipRepository.findUserIdsDueForRenewal(any())).thenReturn(List.of(1L, 2L, 3L));
        doThrow(new RuntimeException("DB error")).when(userMembershipService).renewMembership(2L);

        renewalService.renewExpiringMemberships();

        verify(userMembershipService).renewMembership(1L);
        verify(userMembershipService).renewMembership(2L);
        verify(userMembershipService).renewMembership(3L);
    }
}
