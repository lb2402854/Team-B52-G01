package service;

import java.math.BigDecimal;
import model.SaleLine;

public class NoDiscountPolicy implements DiscountPolicy{

    @Override
    public BigDecimal calculateDiscount(SaleLine line){
        return BigDecimal.ZERO;
    }
}
