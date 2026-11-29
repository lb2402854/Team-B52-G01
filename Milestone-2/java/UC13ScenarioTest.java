package pearlmart;

import pearlmart.model.*;
import pearlmart.repository.*;
import pearlmart.service.*;

/** Runs the UC13 scenarios from Appendix B without the GUI. Prints PASS/FAIL for each. */
public class UC13ScenarioTest {
    static int pass = 0, fail = 0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) pass++; else fail++;
    }

    static InventoryRepository repo;
    static SalesRepository salesRepo;
    static SaleService sale;

    static void setUp(DiscountPolicy d, TaxPolicy t) {
        repo = new InventoryRepository();
        repo.saveItem(new InventoryItem("I001", "111", "Milk", 6.50, 10, "Almarai", "KSA", null, ""));
        repo.saveItem(new InventoryItem("I002", "222", "Bread", 3.00, 5, "Qbake", "Qatar", null, ""));
        salesRepo = new SalesRepository();
        sale = new SaleService(new InventoryService(repo), new PricingService(d, t), salesRepo);
    }

    static int qty(String id) { return repo.findByIdOrBarcode(id).getAvailableQuantity(); }

    public static void main(String[] args) throws Exception {
        // 1. Normal sale: two items, 10% discount, 5% tax
        setUp(new PercentageDiscountPolicy(0.10), new FixedRateTaxPolicy(0.05));
        sale.startSale();
        sale.addItem("I001", 2);          // 13.00
        sale.addItem("222", 3);           // 9.00 (by barcode)
        PayableAmount a = sale.calculatePayable();
        check("Totals: subtotal 22.00, discount 2.20, tax 1.00 (0.59+0.41), final 20.80",
              a.getSubtotal() == 22.00 && a.getDiscountTotal() == 2.20 && a.getTaxTotal() == 1.00 && a.getFinalAmount() == 20.80);
        check("Calculating does not change stock", qty("I001") == 10 && qty("I002") == 5);
        SalesReceipt r = sale.confirmSale();
        check("Confirm deducts stock once (Milk 8, Bread 2)", qty("I001") == 8 && qty("I002") == 2);
        check("Two SALE movements recorded", repo.getMovements().size() == 2);
        check("Sale completed and saved with receipt", sale.getCurrentSale().getStatus() == SaleStatus.COMPLETED
              && salesRepo.getSales().size() == 1 && salesRepo.getReceipts().size() == 1 && r != null);
        try { sale.confirmSale(); check("Cannot confirm the same sale twice", false); }
        catch (ValidationException e) { check("Cannot confirm the same sale twice", qty("I001") == 8); }

        // 2. Zero discount and zero tax (policies 'not applicable')
        setUp(new NoDiscountPolicy(), new FixedRateTaxPolicy(0.0));
        sale.startSale(); sale.addItem("I001", 1);
        a = sale.calculatePayable();
        check("No discount/tax gives zero adjustments", a.getDiscountTotal() == 0 && a.getTaxTotal() == 0 && a.getFinalAmount() == 6.50);

        // 3. Unknown item (2a)
        setUp(new NoDiscountPolicy(), new FixedRateTaxPolicy(0.0));
        sale.startSale();
        try { sale.addItem("X999", 1); check("Unknown item rejected", false); }
        catch (ValidationException e) { check("Unknown item rejected: " + e.getMessage(), sale.getCurrentSale().getLines().isEmpty()); }

        // 4. Invalid quantity
        try { sale.addItem("I001", 0); check("Zero quantity rejected", false); }
        catch (ValidationException e) { check("Zero quantity rejected", true); }
        try { sale.addItem("I001", -3); check("Negative quantity rejected", false); }
        catch (ValidationException e) { check("Negative quantity rejected", true); }

        // 5. Insufficient stock (2b), including the same item added twice
        try { sale.addItem("I002", 6); check("Quantity above stock rejected", false); }
        catch (ValidationException e) { check("Quantity above stock rejected: " + e.getMessage(), true); }
        sale.addItem("I002", 3);
        try { sale.addItem("I002", 3); check("Same item twice above stock rejected (3+3 > 5)", false); }
        catch (ValidationException e) { check("Same item twice above stock rejected (3+3 > 5)", sale.getCurrentSale().getLines().get(0).getQuantity() == 3); }
        sale.addItem("I002", 2);
        check("Same item twice merged into one line of 5", sale.getCurrentSale().getLines().size() == 1
              && sale.getCurrentSale().getLines().get(0).getQuantity() == 5);

        // 6. Remove a line, then calculate with no lines (UC15 1a)
        sale.removeLine("I002");
        try { sale.calculatePayable(); check("Empty sale cannot be calculated", false); }
        catch (ValidationException e) { check("Empty sale cannot be calculated", true); }

        // 7. Cancel pending sale (UC17)
        setUp(new NoDiscountPolicy(), new FixedRateTaxPolicy(0.0));
        sale.startSale(); sale.addItem("I001", 4); sale.calculatePayable();
        sale.cancelSale();
        check("Cancel leaves stock unchanged", qty("I001") == 10 && repo.getMovements().isEmpty());
        check("Cancelled sale is recorded, no receipt", sale.getCurrentSale().getStatus() == SaleStatus.CANCELLED
              && salesRepo.getSales().size() == 1 && salesRepo.getReceipts().isEmpty());
        try { sale.confirmSale(); check("Cancelled sale cannot be confirmed", false); }
        catch (ValidationException e) { check("Cancelled sale cannot be confirmed", qty("I001") == 10); }

        // 8. Cancel after completion is not allowed (UC17 1a)
        setUp(new NoDiscountPolicy(), new FixedRateTaxPolicy(0.0));
        sale.startSale(); sale.addItem("I001", 1); sale.confirmSale();
        try { sale.cancelSale(); check("Completed sale cannot be cancelled", false); }
        catch (ValidationException e) { check("Completed sale cannot be cancelled", qty("I001") == 9); }

        // 9. Stock changes before confirm (5b): nothing deducted, sale stays pending
        setUp(new NoDiscountPolicy(), new FixedRateTaxPolicy(0.0));
        sale.startSale(); sale.addItem("I001", 2); sale.addItem("I002", 5);
        repo.findByIdOrBarcode("I002").decreaseQuantity(1);    // someone else took one bread
        try { sale.confirmSale(); check("Stock change before confirm rejected", false); }
        catch (ValidationException e) { check("Stock change before confirm rejected, nothing deducted",
              qty("I001") == 10 && qty("I002") == 4 && repo.getMovements().isEmpty() && sale.getCurrentSale().isPending()); }

        // 10. Transaction-time price kept even if price changes later
        setUp(new NoDiscountPolicy(), new FixedRateTaxPolicy(0.0));
        sale.startSale(); sale.addItem("I001", 1);
        repo.findByIdOrBarcode("I001").setSellingPrice(99.0);
        check("Price at time of adding is kept", sale.calculatePayable().getFinalAmount() == 6.50);

        // 11. Invalid policy values rejected (UC16 2a)
        try { new PercentageDiscountPolicy(1.5); check("Invalid discount rate rejected", false); }
        catch (IllegalArgumentException e) { check("Invalid discount rate rejected", true); }
        setUp(null, new FixedRateTaxPolicy(0.0));
        sale.startSale(); sale.addItem("I001", 1);
        try { sale.calculatePayable(); check("Missing policy gives calculation error", false); }
        catch (ValidationException e) { check("Missing policy gives calculation error", true); }

        // 12. Actions without a started sale
        setUp(new NoDiscountPolicy(), new FixedRateTaxPolicy(0.0));
        try { sale.addItem("I001", 1); check("Add item without starting a sale rejected", false); }
        catch (ValidationException e) { check("Add item without starting a sale rejected", true); }

        System.out.println("\n" + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
