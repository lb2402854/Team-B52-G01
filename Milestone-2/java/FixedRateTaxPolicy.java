package service;

import java.math.BigDecimal;

public class FixedRateTaxPolicy implements TaxPolicy{
    private BigDecimal rate;

    public FixedRateTaxPolicy(BigDecimal rate){
        if(rate==null||rate.signum()<0||rate.compareTo(BigDecimal.ONE)>0){
            throw new IllegalArgumentException("Invalid tax rate.");
        }
        this.rate=rate;
    }

    @Override
    public BigDecimal calculateTax(BigDecimal amount){
        return amount.multiply(rate);
    }
}
