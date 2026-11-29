package service;

import java.math.BigDecimal;
import model.SaleLine;

public interface DiscountPolicy{
    BigDecimal calculateDiscount(SaleLine line);
}
