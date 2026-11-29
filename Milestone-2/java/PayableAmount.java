package pearlmart.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Result of UC15 - Calculate Payable Amount.
 * Holds the subtotal, total discount, total tax and the final amount of a sale.
 */
public class PayableAmount {
    private double subtotal;
    private double discountTotal;
    private double taxTotal;
    private double finalAmount;

    public PayableAmount(double subtotal, double discountTotal, double taxTotal) {
        this.subtotal = subtotal;
        this.discountTotal = discountTotal;
        this.taxTotal = taxTotal;
        this.finalAmount = round(subtotal - discountTotal + taxTotal);
    }

    private static double round(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    public double getSubtotal() { return subtotal; }
    public double getDiscountTotal() { return discountTotal; }
    public double getTaxTotal() { return taxTotal; }
    public double getFinalAmount() { return finalAmount; }

    @Override
    public String toString() {
        return String.format("Subtotal: %.2f | Discount: %.2f | Tax: %.2f | Total: %.2f",
                subtotal, discountTotal, taxTotal, finalAmount);
    }
}
