# References: supply/SupplyCatalogTest.java, supply/SupplyReservationTest.java
@US-46 @inventory
Feature: Tenant-scoped inventory and stock reservations
  @TS-11
  Scenario: Hide products from a different tenant
    Given an active fuel product belonging to provider 8
    When provider 7 looks up that product through its tenant-scoped catalog
    Then no product should be returned
    When provider 8 looks up the same product through its tenant-scoped catalog
    Then the product should be returned

  @TS-12
  Scenario: Prevent reservations beyond available stock
    Given a fuel product with 100 gallons available
    When an order reserves 30 gallons
    And another order attempts to reserve 80 gallons
    Then the first reservation should succeed
    And the second reservation should fail
