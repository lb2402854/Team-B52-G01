package pearlmart.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import pearlmart.model.PayableAmount;
import pearlmart.model.Sale;
import pearlmart.model.SaleLine;

/**
 * UC15 - Calculate Payable Amount.
 * Calculates each line amount, asks the discount and tax policies (UC16) for the
 * adjustments, and returns the final payable amount. Stock is never changed here.
 */
public class PricingService {
    private DiscountPolicy discountPolicy;
    private TaxPolicy taxPolicy;

    public PricingService(DiscountPolicy discountPolicy, TaxPolicy taxPolicy) {
        this.discountPolicy = discountPolicy;
        this.taxPolicy = taxPolicy;
    }

    public PayableAmount calculatePayable(Sale sale) throws ValidationException {
        // UC15 alternative 1a: no valid sale lines
        if (sale == null || sale.getLines().isEmpty()) {
            throw new ValidationException("No valid sale lines. Add at least one item first.");
        }
        // UC16 alternative 2a: policy missing
        if (discountPolicy == null || taxPolicy == null) {
            throw new ValidationException("Discount or tax policy is not defined.");
        }

        double subtotal = 0, discountTotal = 0, taxTotal = 0;
        for (SaleLine line : sale.getLines()) {
            double lineSubtotal = round(line.getLineSubtotal());
            double discount = round(discountPolicy.calculateDiscount(line));        // UC16
            double tax = round(taxPolicy.calculateTax(lineSubtotal - discount));    // UC16

            // UC15 alternative 2a: policy gives an invalid result -> fail, do not invent amounts
            if (discount < 0 || discount > lineSubtotal || tax < 0
                    || Double.isNaN(discount) || Double.isNaN(tax)) {
                throw new ValidationException("Invalid discount or tax result for item "
                        + line.getItem().getItemId());
            }
            line.setAdjustments(discount, tax);
            subtotal += lineSubtotal;
            discountTotal += discount;
            taxTotal += tax;
        }
        return new PayableAmount(round(subtotal), round(discountTotal), round(taxTotal));
    }

    private static double round(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
