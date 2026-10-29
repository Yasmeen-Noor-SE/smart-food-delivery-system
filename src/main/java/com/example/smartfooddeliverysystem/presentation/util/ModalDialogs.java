package com.example.smartfooddeliverysystem.presentation.util;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.payment.Payment;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.controller.*;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import com.example.smartfooddeliverysystem.service.PaymentService;
import com.example.smartfooddeliverysystem.service.DeliveryService;
import com.example.smartfooddeliverysystem.service.dto.DeliveryOperationResult;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.Button;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.IntConsumer;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import java.util.function.BooleanSupplier;

public final class ModalDialogs {
    private ModalDialogs() { }
    public static Stage create(Node owner, Parent content, String title, BooleanSupplier busy) {
        return create(owner,content,title,busy,false,false);
    }
    public static Stage createScrollable(Node owner, Parent content, String title, BooleanSupplier busy) {
        return create(owner,content,title,busy,true,false);
    }
    public static Stage createAdaptive(Node owner, Parent content, String title, BooleanSupplier busy) {
        return create(owner,content,title,busy,true,true);
    }
    private static Stage create(Node owner, Parent content, String title, BooleanSupplier busy, boolean alwaysScroll, boolean adaptive) {
        Stage stage=new Stage(StageStyle.TRANSPARENT);
        stage.initOwner(owner.getScene().getWindow());
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle(title);
        StackPane frame=new StackPane(content);
        frame.setStyle("-fx-padding: 22; -fx-background-color: transparent;");
        Scene scene=new Scene(frame);scene.setFill(Color.TRANSPARENT);stage.setScene(scene);
        scene.getStylesheets().add(ModalDialogs.class.getResource("/styleSheets/ModalDialogs.css").toExternalForm());
        content.applyCss();
        double width=content instanceof Region ? ((Region)content).prefWidth(-1) : 640;
        var ownerWindow=owner.getScene().getWindow();
        var screens=Screen.getScreensForRectangle(ownerWindow.getX(),ownerWindow.getY(),ownerWindow.getWidth(),ownerWindow.getHeight());
        var bounds=(screens.isEmpty()?Screen.getPrimary():screens.get(0)).getVisualBounds();
        width=Math.min(width,bounds.getWidth()-88);
        double height=bounds.getHeight()-80;
        Runnable[] resize={()->{}};
        if(alwaysScroll || content.prefHeight(width)+44>height) {
            ScrollPane scroll=new ScrollPane(content);scroll.setFitToWidth(true);
            scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
            if(content instanceof Region region) region.setMinHeight(Region.USE_PREF_SIZE);
            scroll.setPrefViewportWidth(width);scroll.setPrefViewportHeight(height-44);
            scroll.getStyleClass().add("modal-scroll-pane");
            if(adaptive) {
                final double viewportWidth=width;
                scroll.setPrefViewportHeight(Math.min(Math.ceil(content.prefHeight(width)),height-44));
                java.util.concurrent.atomic.AtomicBoolean queued=new java.util.concurrent.atomic.AtomicBoolean();
                resize[0]=()->{
                    if(!stage.isShowing())return;
                    content.applyCss();
                    double wanted=Math.min(Math.ceil(content.prefHeight(viewportWidth)),height-44);
                    if(Math.abs(scroll.getPrefViewportHeight()-wanted)>.5) {
                        scroll.setPrefViewportHeight(wanted);stage.sizeToScene();
                        stage.setX(Math.max(bounds.getMinX(),Math.min(stage.getX(),bounds.getMaxX()-stage.getWidth())));
                        stage.setY(Math.max(bounds.getMinY(),Math.min(stage.getY(),bounds.getMaxY()-stage.getHeight())));
                    }
                };
                javafx.beans.InvalidationListener schedule=observable->{
                    if(stage.isShowing() && queued.compareAndSet(false,true))javafx.application.Platform.runLater(()->{queued.set(false);resize[0].run();});
                };
                content.needsLayoutProperty().addListener(schedule);
                content.layoutBoundsProperty().addListener(schedule);
            }
            frame.getChildren().setAll(scroll);
        }
        Parent ownerRoot=owner.getScene().getRoot();
        var originalEffect=ownerRoot.getEffect();
        stage.setOnShown(e->{
            resize[0].run();
            stage.setX(Math.max(bounds.getMinX(),Math.min(stage.getX(),bounds.getMaxX()-stage.getWidth())));
            stage.setY(Math.max(bounds.getMinY(),Math.min(stage.getY(),bounds.getMaxY()-stage.getHeight())));
            ColorAdjust dim=new ColorAdjust();dim.setBrightness(-.18);dim.setInput(originalEffect);ownerRoot.setEffect(dim);});
        stage.setOnHidden(e->ownerRoot.setEffect(originalEffect));
        stage.setOnCloseRequest(e->{if(busy.getAsBoolean())e.consume();});
        stage.setResizable(false);
        return stage;
    }
    public static void close(Node content) { content.getScene().getWindow().hide(); }
    public static void confirm(Node owner,String view,String title,String message,String action,Runnable confirmed){
        try{
            FXMLLoader loader=new FXMLLoader(ModalDialogs.class.getResource("/views/"+view+".fxml"));Parent root=loader.load();
            loader.<ConfirmationDialogController>getController().initializeData(title,message,action,confirmed);
            ModalDialogs.createAdaptive(owner,root,title,()->false).showAndWait();
        }catch(IOException error){failure(owner);}
    }
    public static void dish(Node owner,MenuItem item,IntConsumer add){
        try{
            FXMLLoader loader=new FXMLLoader(ModalDialogs.class.getResource("/views/DishDetailsDialog.fxml"));Parent root=loader.load();
            loader.<DishDetailsDialogController>getController().initializeData(item,add);
            ModalDialogs.createAdaptive(owner,root,"Dish details",()->false).showAndWait();
        }catch(IOException error){failure(owner);}
    }
    private static void failure(Node owner){
        Alert alert=new Alert(Alert.AlertType.ERROR,"Unable to open this dialog. Please try again.");alert.setHeaderText(null);
        if(owner.getScene()!=null)alert.initOwner(owner.getScene().getWindow());alert.showAndWait();
    }
    public static void feedback(Node owner,Alert.AlertType type,String title,String message){
        try{
            FXMLLoader loader=new FXMLLoader(ModalDialogs.class.getResource("/views/AuthenticationDialog.fxml"));
            Parent root=loader.load();
            loader.<ConfirmationDialogController>getController().initializeData(title,message,
                    type==Alert.AlertType.INFORMATION?"Back to login":"OK",()->{});
            if(type==Alert.AlertType.ERROR)
                ((javafx.scene.control.Label)loader.getNamespace().get("dialogTitle")).getStyleClass().add("feedback-error");
            ModalDialogs.createAdaptive(owner,root,title,()->false).showAndWait();
        }catch(IOException error){
            Alert alert=new Alert(type,message);alert.setTitle(title);alert.setHeaderText(null);
            if(owner.getScene()!=null)alert.initOwner(owner.getScene().getWindow());alert.showAndWait();
        }
    }
    public static void timeline(Node owner,Order order,ApplicationTime time){
        try {
            FXMLLoader loader=new FXMLLoader(ModalDialogs.class.getResource("/views/OrderTimelineDialog.fxml"));Parent root=loader.load();
            loader.<OrderTimelineController>getController().initializeData(order,time);
            ModalDialogs.createAdaptive(owner,root,"Order timeline",()->false).showAndWait();
        }catch(IOException e){new Alert(Alert.AlertType.ERROR,"Unable to open the order timeline.").showAndWait();}
    }
    public static void confirm(Node owner,String title,String message,String action,Runnable confirmed){
        try {
            FXMLLoader loader=new FXMLLoader(ModalDialogs.class.getResource("/views/ConfirmationDialog.fxml"));Parent root=loader.load();
            loader.<ConfirmationDialogController>getController().initializeData(title,message,action,confirmed);
            ModalDialogs.createAdaptive(owner,root,title,()->false).showAndWait();
        }catch(IOException e){new Alert(Alert.AlertType.ERROR,"Unable to open the confirmation. Please retry.").showAndWait();}
    }
    public static Optional<DeliveryOperationResult<Payment>> collectCash(Node owner,Order order,User manager,PaymentService payments,DeliveryService delivery){
        try{
            FXMLLoader loader=new FXMLLoader(ModalDialogs.class.getResource("/views/CashCollectionDialog.fxml"));Parent root=loader.load();
            CashCollectionController controller=loader.getController();var stage=ModalDialogs.create(owner,root,"Collect cash",controller::isSaving);
            AtomicReference<DeliveryOperationResult<Payment>> result=new AtomicReference<>();controller.initializeData(payments,delivery,manager,order,result::set);
            try{stage.showAndWait();}finally{controller.dispose();}return Optional.ofNullable(result.get());
        }catch(IOException error){throw new UncheckedIOException("Unable to open cash collection",error);}
    }
    public static void receipt(Node owner,Payment payment,ApplicationTime time,String warning){
        try{
            FXMLLoader loader=new FXMLLoader(ModalDialogs.class.getResource("/views/CashReceiptDialog.fxml"));Parent root=loader.load();
            ((Label)loader.getNamespace().get("receiptOrderLabel")).setText("Order #" + payment.orderId());
            ((PaymentSummaryController)loader.getNamespace().get("summaryController")).receipt(payment, time);
            Label notice = (Label)loader.getNamespace().get("receiptWarning");
            notice.setText(warning == null ? "" : warning);
            notice.setVisible(warning != null); notice.setManaged(warning != null);
            closeButtons(loader, "closeButton", "doneButton");
            ModalDialogs.createAdaptive(owner,root,"Cash receipt",()->false).showAndWait();
        }catch(IOException error){new Alert(Alert.AlertType.WARNING,"Cash collection is recorded, but the receipt could not open. Refresh orders to view its details.").showAndWait();}
    }
    public static void orderPlaced(Node owner,Order order,ApplicationTime time){
        try{
            FXMLLoader loader=new FXMLLoader(ModalDialogs.class.getResource("/views/OrderPlacedDialog.fxml"));Parent root=loader.load();
            ((Label)loader.getNamespace().get("placedOrderLabel")).setText("Order #" + order.getId() + " · Pending confirmation");
            ((Label)loader.getNamespace().get("amountDueLabel")).setText(PaymentDisplay.money(order.getTotalAmount()));
            Label schedule = (Label)loader.getNamespace().get("scheduleLabel");
            boolean scheduled = order.getScheduledFor() != null;
            schedule.setText(scheduled ? "Requested delivery: " + new TimeDisplay(time).orderDate(order.getScheduledFor()) + " · " + time.zone() : "");
            schedule.setVisible(scheduled); schedule.setManaged(scheduled);
            closeButtons(loader, "closeButton", "viewOrdersButton");
            ModalDialogs.create(owner,root,"Order placed",()->false).showAndWait();
        }catch(IOException error){new Alert(Alert.AlertType.INFORMATION,"Order #"+order.getId()+" placed. Pay "+PaymentDisplay.money(order.getTotalAmount())+" in cash when it arrives.").showAndWait();}
    }

    private static void closeButtons(FXMLLoader loader, String... ids) {
        for (String id : ids) {
            Button button = (Button)loader.getNamespace().get(id);
            button.setOnAction(event -> close(button));
        }
    }
}
