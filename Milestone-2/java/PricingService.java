package service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import model.PayableAmount;
import model.Sale;
import model.SaleLine;

public class PricingService{
    private DiscountPolicy discountPolicy;
    private TaxPolicy taxPolicy;

    public PricingService(DiscountPolicy discountPolicy,TaxPolicy taxPolicy){
        this.discountPolicy=discountPolicy;
        this.taxPolicy=taxPolicy;
    }

    public PayableAmount calculatePayable(Sale sale){

        if(sale==null||sale.getLines().isEmpty()){
            throw new IllegalArgumentException("Add at least one item first.");
        }

        if(discountPolicy==null||taxPolicy==null){
            throw new IllegalArgumentException("Pricing policy is missing.");
        }

        BigDecimal subtotal=new BigDecimal("0.00");
        BigDecimal discounts=new BigDecimal("0.00");
        BigDecimal taxes=new BigDecimal("0.00");

        for(SaleLine line:sale.getLines()){

            if(line.getQuantity()<=0||line.getPrice()==null||line.getPrice().signum()<=0){
                throw new IllegalArgumentException("Invalid sale line.");
            }

            BigDecimal amount=line.getAmount();
            BigDecimal discount=discountPolicy.calculateDiscount(line);

            if(discount==null||discount.signum()<0||discount.compareTo(amount)>0){
                throw new IllegalArgumentException("Invalid discount.");
            }

            discount=discount.setScale(2,RoundingMode.HALF_UP);

            BigDecimal tax=taxPolicy.calculateTax(amount.subtract(discount));

            if(tax==null||tax.signum()<0){
                throw new IllegalArgumentException("Invalid tax.");
            }

            tax=tax.setScale(2,RoundingMode.HALF_UP);

            subtotal=subtotal.add(amount);
            discounts=discounts.add(discount);
            taxes=taxes.add(tax);
        }

        return new PayableAmount(subtotal,discounts,taxes);
    }
}
