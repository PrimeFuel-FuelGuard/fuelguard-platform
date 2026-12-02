# Reference: contract/characterization/PaymentCharacterizationTest.java
@US-08 @TS-20 @payment
Feature: Register and confirm order payments
  Scenario: Register a pending payment and prevent duplication
    Given an order belonging to the authenticated buyer company
    And its total is 50
    When the buyer registers a payment matching the order total
    Then the stored payment status should be PENDING
    And the stored amount should be 50
    When the buyer submits a duplicate payment
    Then the response status should be 409

  Scenario: Reject an amount different from the order total
    Given an order belonging to the authenticated buyer company
    When the buyer submits a payment with an amount different from the order total
    Then the response status should be 400

  Scenario: Confirm the payment and mark the order paid
    Given a pending payment for the authenticated buyer's order
    When the buyer completes the payment with transaction reference "ref-1"
    Then the response status should be 200
    And the payment status should be COMPLETED
    And the transaction reference should be "ref-1"
    And the order status should be PAID
