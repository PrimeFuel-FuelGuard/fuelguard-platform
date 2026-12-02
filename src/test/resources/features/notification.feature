# Reference: notification/NotificationFanoutTest.java
@TS-26 @notification
Feature: Organization-scoped operational notifications
  @US-29
  Scenario: Notify active members about an accepted request
    Given a customer organization with an active owner and an active member
    And a pending replenishment request for that organization
    When the request is accepted
    Then each active member should receive exactly one ORDER_ACCEPTED notification
    And the notification channel should be IN_APP

  @US-29
  Scenario: Do not duplicate notifications for a replayed event
    Given an organization with an active recipient
    When the same replenishment.accepted.v1 event is processed twice
    Then the recipient should have exactly one ORDER_ACCEPTED notification

  @US-29
  Scenario: Revoked members do not receive new approval notifications
    Given an organization with an active owner and a revoked member
    When a replenishment request for that organization is accepted
    Then the owner should receive one ORDER_ACCEPTED notification
    And the revoked member should receive no new ORDER_ACCEPTED notification
