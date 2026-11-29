package pearlmart.service;

/**
 * Strategy interface for tax rules (UC16 - Apply Discount and Tax Rules).
 */
public interface TaxPolicy {
    /** Returns the tax amount for the given (already discounted) amount (0 when no tax applies). */
    double calculateTax(double amount);
}
