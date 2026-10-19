package com.example.smartfooddeliverysystem.presentation.util;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.payment.Payment;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.controller.*;
import com.example.smartfooddeliverysystem.service.*;
import com.example.smartfooddeliverysystem.service.dto.DeliveryOperationResult;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.Alert;
import java.io.*;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public final class PaymentDialogs {
    private PaymentDialogs(){}
    public static Optional<DeliveryOperationResult<Payment>> collect(Node owner,Order order,User manager,PaymentService payments,DeliveryWorkflowService delivery){
        try{
            FXMLLoader loader=new FXMLLoader(PaymentDialogs.class.getResource("/views/CashCollectionDialog.fxml"));Parent root=loader.load();
            CashCollectionController controller=loader.getController();var stage=ModalDialogs.create(owner,root,"Collect cash",controller::isSaving);
            AtomicReference<DeliveryOperationResult<Payment>> result=new AtomicReference<>();controller.initializeData(payments,delivery,manager,order,result::set);
            try{stage.showAndWait();}finally{controller.dispose();}return Optional.ofNullable(result.get());
        }catch(IOException error){throw new UncheckedIOException("Unable to open cash collection",error);}
    }
    public static void receipt(Node owner,Payment payment,ApplicationTime time,String warning){
        try{
            FXMLLoader loader=new FXMLLoader(PaymentDialogs.class.getResource("/views/CashReceiptDialog.fxml"));Parent root=loader.load();
            loader.<CashReceiptController>getController().initializeData(payment,time,warning);
            ModalDialogs.createAdaptive(owner,root,"Cash receipt",()->false).showAndWait();
        }catch(IOException error){new Alert(Alert.AlertType.WARNING,"Cash collection is recorded, but the receipt could not open. Refresh orders to view its details.").showAndWait();}
    }
    public static void placed(Node owner,Order order,ApplicationTime time){
        try{
            FXMLLoader loader=new FXMLLoader(PaymentDialogs.class.getResource("/views/OrderPlacedDialog.fxml"));Parent root=loader.load();
            loader.<OrderPlacedController>getController().initializeData(order,time);
            ModalDialogs.create(owner,root,"Order placed",()->false).showAndWait();
        }catch(IOException error){new Alert(Alert.AlertType.INFORMATION,"Order #"+order.getId()+" placed. Pay "+PaymentDisplay.money(order.getTotalAmount())+" in cash when it arrives.").showAndWait();}
    }
}
