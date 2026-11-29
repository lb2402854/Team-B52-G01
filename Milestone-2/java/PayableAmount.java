package model;

import java.math.BigDecimal;

public class PayableAmount{
    private BigDecimal subtotal;
    private BigDecimal discountTotal;
    private BigDecimal taxTotal;
    private BigDecimal finalAmount;

    public PayableAmount(BigDecimal subtotal,BigDecimal discountTotal,BigDecimal taxTotal){
        this.subtotal=subtotal;
        this.discountTotal=discountTotal;
        this.taxTotal=taxTotal;
        finalAmount=subtotal.subtract(discountTotal).add(taxTotal);
    }

    public BigDecimal getSubtotal(){
        return subtotal;
    }

    public BigDecimal getDiscountTotal(){
        return discountTotal;
    }

    public BigDecimal getTaxTotal(){
        return taxTotal;
    }

    public BigDecimal getFinalAmount(){
        return finalAmount;
    }
}
