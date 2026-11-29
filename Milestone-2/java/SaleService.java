package pearlmart.service;

import pearlmart.model.*;
import pearlmart.repository.SalesRepository;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * UC13 - Process Sale.
 * Includes UC14 (verify availability, through InventoryService), UC15/UC16
 * (through PricingService) and UC17 - Cancel Current Receipt as an alternative flow.
 *
 * Stock is only deducted in confirmSale(), exactly once. Adding items, calculating
 * and cancelling never change the inventory.
 */
public class SaleService {
    private InventoryService inventoryService;
    private PricingService pricingService;
    private SalesRepository salesRepository;
    private Sale currentSale;

    public SaleService(InventoryService inventoryService, PricingService pricingService,
                       SalesRepository salesRepository) {
        this.inventoryService = inventoryService;
        this.pricingService = pricingService;
        this.salesRepository = salesRepository;
    }

    /** Step 1: create a new pending sale. */
    public Sale startSale() throws ValidationException {
        if (currentSale != null && currentSale.isPending() && !currentSale.getLines().isEmpty()) {
            throw new ValidationException("Finish or cancel the current sale first.");
        }
        currentSale = new Sale(UUID.randomUUID().toString());
        return currentSale;
    }

    /**
     * Steps 2-3: add an item to the pending sale.
     * UC14 checks the item exists and that the TOTAL quantity in this sale is available.
     * If the item is already in the sale, the quantities are combined in one line.
     */
    public SaleLine addItem(String idOrBarcode, int quantity) throws ValidationException {
        requirePendingSale();
        if (idOrBarcode == null || idOrBarcode.isBlank()) {
            throw new ValidationException("Enter an item ID or barcode.");
        }
        if (quantity <= 0) {                                        // UC14 alt 2a
            throw new ValidationException("Quantity must be a positive number.");
        }
        InventoryItem item = inventoryService.findItem(idOrBarcode.trim());
        if (item == null) {                                          // UC13 alt 2a / UC14 alt 1a
            throw new ValidationException("Item not found: " + idOrBarcode);
        }

        SaleLine existing = findLine(item.getItemId());
        int totalQuantity = quantity + (existing == null ? 0 : existing.getQuantity());
        inventoryService.checkAvailability(item.getItemId(), totalQuantity);  // UC14 (alt 2b)

        if (existing != null) {
            currentSale.removeLine(item.getItemId());
        }
        SaleLine line = new SaleLine(item, totalQuantity);   // keeps the price at sale time
        currentSale.addLine(line);
        currentSale.setPayableAmount(null);                   // totals must be recalculated
        return line;
    }

    /** Alternative 2a: remove an invalid or unwanted line. */
    public void removeLine(String itemId) throws ValidationException {
        requirePendingSale();
        if (findLine(itemId) == null) {
            throw new ValidationException("This item is not in the sale.");
        }
        currentSale.removeLine(itemId);
        currentSale.setPayableAmount(null);
    }

    /** Step 4: UC15 (with UC16) calculates the payable amount. Stock is unchanged. */
    public PayableAmount calculatePayable() throws ValidationException {
        requirePendingSale();
        PayableAmount amount = pricingService.calculatePayable(currentSale);
        currentSale.setPayableAmount(amount);
        return amount;
    }

    /**
     * Steps 5-6: confirm the sale.
     * Rechecks stock for every line (alt 5b), calculates the total, deducts stock
     * exactly once, marks the sale completed and generates the SalesReceipt.
     * If anything fails, the sale stays pending and the inventory is unchanged.
     */
    public SalesReceipt confirmSale() throws ValidationException {
        requirePendingSale();
        if (currentSale.getLines().isEmpty()) {
            throw new ValidationException("Cannot confirm an empty sale.");
        }
        // 5b: stock may have changed since the items were added (e.g. by another operation)
        for (SaleLine line : currentSale.getLines()) {
            inventoryService.checkAvailability(line.getItem().getItemId(), line.getQuantity());
        }
        PayableAmount amount = pricingService.calculatePayable(currentSale);
        currentSale.setPayableAmount(amount);

        inventoryService.deductStock(currentSale);   // all-or-nothing deduction + SALE movements

        currentSale.markCompleted();
        SalesReceipt receipt = new SalesReceipt(generateReceiptNumber(), currentSale);
        salesRepository.saveSale(currentSale);
        salesRepository.saveReceipt(receipt);
        return receipt;
    }

    /** UC17 - Cancel Current Receipt: only while the sale is pending. No stock change. */
    public void cancelSale() throws ValidationException {
        if (currentSale == null) {
            throw new ValidationException("There is no sale to cancel.");
        }
        if (!currentSale.isPending()) {                  // UC17 alt 1a
            throw new ValidationException("This sale is already completed or cancelled.");
        }
        currentSale.markCancelled();
        salesRepository.saveSale(currentSale);           // the cancelled transaction is recorded
    }

    /** Used by ProcessSaleController to show the lines and totals. */
    public Sale getCurrentSale() {
        return currentSale;
    }

    // ---------- helpers ----------

    private void requirePendingSale() throws ValidationException {
        if (currentSale == null || !currentSale.isPending()) {
            throw new ValidationException("Start a new sale first.");
        }
    }

    private SaleLine findLine(String itemId) {
        for (SaleLine line : currentSale.getLines()) {
            if (line.getItem().getItemId().equals(itemId)) {
                return line;
            }
        }
        return null;
    }

    private String generateReceiptNumber() {
        return "R-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
