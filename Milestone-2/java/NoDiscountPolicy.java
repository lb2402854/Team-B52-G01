package pearlmart.service;

import pearlmart.model.SaleLine;

/** Discount rule used when no discount applies (UC16 alternative 1a: return zero). */
public class NoDiscountPolicy implements DiscountPolicy {
    @Override
    public double calculateDiscount(SaleLine line) {
        return 0.0;
    }
}
