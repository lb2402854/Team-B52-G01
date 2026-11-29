package service;

import java.util.ArrayList;
import java.util.UUID;
import java.time.Instant;
import model.*;
import repository.Inventory;

public class SaleService{

    private Inventory inventory;
    private PricingService pricingService;
    private Sale currentSale;

    public SaleService(Inventory inventory,PricingService pricingService){
        this.inventory=inventory;
        this.pricingService=pricingService;
    }

    public Sale startSale(){

        if(currentSale!=null&&currentSale.getStatus().equals("PENDING")){
            throw new IllegalArgumentException("Finish or cancel the current sale first.");
        }

        currentSale=new Sale(UUID.randomUUID().toString(),"PENDING",new ArrayList<>(),null);

        return currentSale;
    }

    public SaleLine addItem(String key,int quantity){

        requirePendingSale();

        InventoryItem item=inventory.find(key);

        if(item==null){
            throw new IllegalArgumentException("Item not found.");
        }

        checkAvailability(item,quantity);

        ArrayList<SaleLine> lines=currentSale.getLines();
        SaleLine existing=findLine(item.getId());
        int totalQuantity=quantity;

        if(existing!=null){

            if(quantity>Integer.MAX_VALUE-existing.getQuantity()){
                throw new IllegalArgumentException("Quantity is too large.");
            }

            totalQuantity+=existing.getQuantity();
        }

        checkAvailability(item,totalQuantity);

        SaleLine line=new SaleLine(item.getId(),item.getName(),
                item.getPrice(),totalQuantity);

        if(existing!=null){

            line=new SaleLine(existing.getItemId(),existing.getName(),
                    existing.getPrice(),totalQuantity);

            lines.remove(existing);
        }

        lines.add(line);

        currentSale=new Sale(currentSale.getId(),"PENDING",lines,null);

        return line;
    }

    public void removeLine(String itemId){

        requirePendingSale();

        SaleLine line=findLine(itemId);

        if(line==null){
            throw new IllegalArgumentException("Item is not in the sale.");
        }

        ArrayList<SaleLine> lines=currentSale.getLines();
        lines.remove(line);

        currentSale=new Sale(currentSale.getId(),"PENDING",lines,null);
    }

    public PayableAmount calculatePayable(){

        requirePendingSale();

        return pricingService.calculatePayable(currentSale);
    }

    public SalesReceipt confirmSale(){

        requirePendingSale();

        PayableAmount amount=calculatePayable();

        SalesReceipt receipt=new SalesReceipt(
                currentSale.getId(),
                currentSale.getLines(),
                amount.getSubtotal(),
                amount.getDiscountTotal(),
                amount.getTaxTotal(),
                amount.getFinalAmount());

        Sale completed=new Sale(currentSale.getId(),"COMPLETED",
                currentSale.getLines(),receipt);

        inventory.commit(state->{

            for(SaleLine line:completed.getLines()){

                InventoryItem item=state.require(line.getItemId());

                checkAvailability(item,line.getQuantity());

                int remaining=item.getQuantity()-line.getQuantity();

                state.putItem(item.withQuantity(remaining));

                state.addMovement(new InventoryMovement(
                        item.getId(),
                        -line.getQuantity(),
                        "SALE",
                        completed.getId(),
                        Instant.now()));
            }

            state.putSale(completed);
        });

        currentSale=completed;

        return receipt;
    }

    public void cancelSale(){

        requirePendingSale();

        Sale cancelled=new Sale(currentSale.getId(),"CANCELLED",
                currentSale.getLines(),null);

        inventory.commit(state->state.putSale(cancelled));

        currentSale=cancelled;
    }

    public Sale getCurrentSale(){
        return currentSale;
    }

    private void checkAvailability(InventoryItem item,int quantity){

        if(quantity<=0){
            throw new IllegalArgumentException(
                    "Quantity must be positive. Available quantity: "
                    +item.getQuantity());
        }

        if(quantity>item.getQuantity()){
            throw new IllegalArgumentException(
                    "Insufficient stock. Available quantity: "
                    +item.getQuantity());
        }
    }

    private void requirePendingSale(){

        if(currentSale==null||!currentSale.getStatus().equals("PENDING")){
            throw new IllegalArgumentException("Start a pending sale first.");
        }
    }

    private SaleLine findLine(String itemId){

        for(SaleLine line:currentSale.getLines()){

            if(line.getItemId().equals(itemId)){
                return line;
            }
        }

        return null;
    }
}
