# Reference: fulfillment/DeliveryLifecycleTest.java
@TS-17 @delivery
Feature: Delivery lifecycle and volume validation
  @US-12 @US-13
  Scenario: Complete a delivery through valid lifecycle transitions
    Given a delivery with requested volume 100
    When the delivery is assigned
    And the delivery is started
    And the delivery arrives
    And the delivery is completed with a delivered volume of 80
    Then the physical state should be COMPLETED

  @US-13
  Scenario: Reject a delivered volume greater than requested
    Given an arrived delivery with requested volume 100
    When completion is attempted with a delivered volume of 150
    Then the completion should fail
    And the physical state should remain ARRIVED

  @US-13
  Scenario: Completing twice cannot double count fuel
    Given an arrived delivery with requested volume 100
    When the delivery is completed with a delivered volume of 50
    And completion is attempted again with a delivered volume of 30
    Then the second completion should fail
    And the stored delivered volume should remain 50
