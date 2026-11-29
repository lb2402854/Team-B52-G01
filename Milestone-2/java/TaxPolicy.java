package service;

import java.math.BigDecimal;

public interface TaxPolicy{
    BigDecimal calculateTax(BigDecimal amount);
}
