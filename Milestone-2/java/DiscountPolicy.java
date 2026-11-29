package pearlmart.service;

import pearlmart.model.SaleLine;

/**
 * Strategy interface for discount rules (UC16 - Apply Discount and Tax Rules).
 * A new discount rule can be added by creating a new class that implements this
 * interface, without changing PricingService or SaleService.
 */
public interface DiscountPolicy {
    /** Returns the discount amount for one sale line (0 when no discount applies). */
    double calculateDiscount(SaleLine line);
}
