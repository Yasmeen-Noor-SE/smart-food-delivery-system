package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.payment.*;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.presentation.util.*;
import com.example.smartfooddeliverysystem.service.*;
import com.example.smartfooddeliverysystem.service.dto.*;
import com.example.smartfooddeliverysystem.service.exception.OrderValidationException;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.math.BigDecimal;
import java.util.function.Consumer;

public class CashCollectionController {
    @FXML private Label amountDueLabel,orderReferenceLabel,changeLabel,paymentError;
    @FXML private TextField cashReceivedField;
    @FXML private CheckBox collectionConfirmed;
    @FXML private Button closeButton,cancelButton,submitButton,exactAmountButton,reloadPaymentButton;
    private PaymentService payments;
    private DeliveryWorkflowService delivery;
    private User manager;
    private Order order;
    private Payment payment;
    private Consumer<DeliveryOperationResult<Payment>> onSaved;
    private boolean loading,saving,closed;
    private long loadVersion;
    @FXML private void initialize(){
        submitButton.setDisable(true);exactAmountButton.setDisable(true);
        cashReceivedField.textProperty().addListener((o,a,b)->preview(true));
        collectionConfirmed.selectedProperty().addListener((o,a,b)->preview(false));
    }
    public void initializeData(PaymentService payments,DeliveryWorkflowService delivery,User manager,Order order,Consumer<DeliveryOperationResult<Payment>> saved){
        this.payments=payments;this.delivery=delivery;this.manager=manager;this.order=order;this.onSaved=saved;
        orderReferenceLabel.setText("Order #"+order.getId());amountDueLabel.setText(PaymentDisplay.money(order.getTotalAmount()));reloadPayment();
    }
    public boolean isSaving(){return saving;}
    public void dispose(){closed=true;loadVersion++;}
    private boolean currentSession(){
        try{return !closed && UserSession.getCurrentUser()==manager;}catch(IllegalStateException e){return false;}
    }
    @FXML private void reloadPayment(){loadPayment(null);}
    private void loadPayment(String feedback){
        if(saving || loading || closed)return;
        loading=true;payment=null;long version=++loadVersion;controls();paymentError.setText(feedback==null?"Loading current payment...":feedback);
        UiTasks.run(()->payments.getForOrder(manager,order.getId()),value->{
            loading=false;if(!currentSession() || version!=loadVersion)return;
            payment=value.orElse(null);controls();
            if(payment==null)paymentError.setText("Payment record is missing. Check migration 009, then reload.");
            else if(payment.amountDue().compareTo(order.getTotalAmount())!=0){payment=null;controls();paymentError.setText("The saved amount changed. Close and refresh orders before collecting cash.");}
            else if(payment.status()!=PaymentStatus.UNPAID)paymentError.setText("This payment is already Paid or Cancelled. Close and refresh orders.");
            else{amountDueLabel.setText(PaymentDisplay.money(payment.amountDue()));paymentError.setText("");preview(false);if(feedback!=null)paymentError.setText(feedback);}
        },error->{loading=false;if(!currentSession() || version!=loadVersion)return;controls();paymentError.setText("Could not load payment. Your entry is kept; use Reload payment to retry.");});
    }
    private BigDecimal enteredCash(){
        String text=cashReceivedField.getText().trim();
        if(!text.matches("[0-9]{1,10}(\\.[0-9]{1,2})?"))throw new IllegalArgumentException("Enter a nonnegative cash amount with at most two decimal places.");
        return Payment.money(new BigDecimal(text));
    }
    private void preview(boolean showError){
        if(saving || loading)return;
        submitButton.setDisable(true);changeLabel.setText("—");
        if(payment==null || payment.status()!=PaymentStatus.UNPAID)return;
        try{
            BigDecimal change=payment.changeFor(enteredCash());changeLabel.setText(PaymentDisplay.money(change));paymentError.setText("");submitButton.setDisable(!collectionConfirmed.isSelected());
        }catch(IllegalArgumentException error){if(showError && !cashReceivedField.getText().isBlank())paymentError.setText(error.getMessage());}
    }
    @FXML private void exactAmountAction(){if(payment!=null && !saving && !loading)cashReceivedField.setText(payment.amountDue().toPlainString());}
    @FXML private void submitAction(){
        if(saving || loading || !currentSession())return;
        if(payment==null || payment.status()!=PaymentStatus.UNPAID){paymentError.setText("Load an Unpaid payment before collecting cash.");return;}
        CashCollectionRequest request;
        try{
            BigDecimal cash=enteredCash();payment.changeFor(cash);
            if(!collectionConfirmed.isSelected())throw new IllegalArgumentException("Confirm that the driver collected the cash and returned any change.");
            request=new CashCollectionRequest(cash,true);
        }catch(IllegalArgumentException error){paymentError.setText(error.getMessage());return;}
        saving=true;controls();paymentError.setText("Recording cash collection and delivery...");
        UiTasks.run(()->delivery.completeCashDelivery(manager,order.getId(),request),result->{
            saving=false;if(!currentSession()){closeAction();return;}onSaved.accept(result);closeAction();
        },error->{
            saving=false;if(!currentSession()){closeAction();return;}controls();
            loadPayment(error instanceof OrderValidationException?error.getMessage():"Could not confirm the result. Your entry is kept; current payment status has been reloaded. Retry only if still Unpaid.");
        });
    }
    @FXML private void closeAction(){if(!saving){dispose();ModalDialogs.close(closeButton);}}
    private void controls(){
        boolean blocked=saving || loading;
        boolean invalid=payment==null || payment.status()!=PaymentStatus.UNPAID;
        cashReceivedField.setDisable(blocked || invalid);collectionConfirmed.setDisable(blocked || invalid);
        exactAmountButton.setDisable(blocked || payment==null || payment.status()!=PaymentStatus.UNPAID);reloadPaymentButton.setDisable(blocked);
        closeButton.setDisable(saving);cancelButton.setDisable(saving);submitButton.setDisable(true);
    }
}
