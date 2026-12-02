# References: replenishment/ReplenishmentAcceptanceIntegrationTest.java
#             replenishment/ReplenishmentRejectIntegrationTest.java
@TS-15 @ordering
Feature: Provider decision on fuel requests
  @US-11 @TS-04
  Scenario: Accept a pending request
    Given a pending replenishment request with persisted delivery details
    And the authenticated provider owns the request
    When the provider sends POST /api/replenishment-requests/{id}/accept
    Then the response status should be 200
    And the request status should be ACCEPTED
    And the response should include an order identifier
    And exactly one order should be created for the fixture provider

  @US-42
  Scenario: Reject a pending request with a reason
    Given a pending replenishment request owned by the authenticated provider
    When the provider rejects it with reason "Sin stock disponible"
    Then the response status should be 200
    And the request status should be REJECTED
    And the rejection reason should be persisted

  @US-42
  Scenario: Reject a request without a reason
    Given a pending replenishment request owned by the authenticated provider
    When the provider attempts to reject it with a missing reason
    Then the response status should be 400
    And the request status should remain PENDING
