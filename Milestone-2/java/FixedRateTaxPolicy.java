package pearlmart.service;

/** Tax rule: a fixed percentage of the discounted amount (e.g. 0.0 = no tax, 0.05 = 5%). */
public class FixedRateTaxPolicy implements TaxPolicy {
    private double rate;

    public FixedRateTaxPolicy(double rate) {
        if (rate < 0 || rate > 1) {
            throw new IllegalArgumentException("Tax rate must be between 0 and 1");
        }
        this.rate = rate;
    }

    @Override
    public double calculateTax(double amount) {
        return amount * rate;
    }
}
