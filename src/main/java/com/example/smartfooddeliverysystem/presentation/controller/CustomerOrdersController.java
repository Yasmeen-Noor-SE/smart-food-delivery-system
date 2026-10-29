package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.payment.Payment.PaymentStatus;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.OrderItem;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.payment.*;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.util.*;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import com.example.smartfooddeliverysystem.service.OrderService;
import javafx.animation.*;
import javafx.fxml.*;
import javafx.scene.Parent;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;
import static com.example.smartfooddeliverysystem.presentation.util.ViewSupport.shown;

public class CustomerOrdersController {
    private enum Filter {
        ALL("All"),PENDING("Pending"),ACTIVE("Active"),PAST("Past");
        final String title;Filter(String title){this.title=title;}
        boolean matches(Order order){return switch(this){case ALL->true;case PENDING->order.getStatus()==OrderStatus.PENDING;case ACTIVE->order.getStatus()!=OrderStatus.PENDING&&!order.getStatus().isTerminal();case PAST->order.getStatus().isTerminal();};}
    }
    private record Snapshot(List<Order> orders,Map<Long,String> names,PaymentDisplay.Snapshot payments) { }
    @FXML private BorderPane ordersPage,detailsPanel;
    @FXML private VBox orderContainer,detailsPlaceholder,schedulePanel;
    @FXML private HBox progressSteps;
    @FXML private GridPane orderItemsGrid;
    @FXML private ScrollPane detailsScroll;
    @FXML private Label queueCount,pageMessage,placeholderTitle,placeholderMessage,restaurantNameLabel,detailsHeaderLabel,detailsStatusLabel,detailsAddressLabel,detailsTotalLabel,detailsSubtotalLabel,detailsDeliveryFeeLabel,detailsDistanceLabel,detailsAdjustmentsLabel,placedLabel,itemCount,progressTitle,progressMessage,requestedTime,scheduleNote;
    @FXML private ToggleButton allFilter,pendingFilter,activeFilter,pastFilter;
    @FXML private Button refreshButton,timelineButton,receiptButton,cancelButton;
    @FXML private PaymentSummaryController paymentSummaryController;
    private final ToggleGroup filters=new ToggleGroup();
    private final Map<Filter,ToggleButton> filterButtons=new EnumMap<>(Filter.class);
    private final Map<Long,Parent> cards=new HashMap<>();
    private final Timeline refreshTimer=new Timeline(new KeyFrame(Duration.seconds(15),event->{if(ordersPage.getScene()!=null&&ordersPage.getScene().getWindow()!=null&&ordersPage.getScene().getWindow().isShowing())loadOrders(true);}));
    private RestaurantRepository restaurants=new RestaurantRepository();
    private OrderService orderService;
    private com.example.smartfooddeliverysystem.service.PaymentService paymentService;
    private ApplicationTime time=ApplicationTime.system();
    private List<Order> orders=List.of();
    private Map<Long,String> names=Map.of();
    private PaymentDisplay.Snapshot payments=PaymentDisplay.Snapshot.unavailable();
    private User customer;
    private Order selected;
    private Long requestedOrderId,afterCancelId;
    private Filter filter=Filter.ALL;
    private long revision;
    private boolean loading,cancelling,dialogOpen,loaded,loadFailed,active=true;

    @FXML public void initialize(){
        customer=ViewSupport.user();filterButtons.put(Filter.ALL,allFilter);filterButtons.put(Filter.PENDING,pendingFilter);filterButtons.put(Filter.ACTIVE,activeFilter);filterButtons.put(Filter.PAST,pastFilter);
        filterButtons.forEach((value,button)->{button.setToggleGroup(filters);button.setUserData(value);});allFilter.setSelected(true);
        paymentSummaryController.setReceiptButtonAllowed(false);
        refreshTimer.setCycleCount(Animation.INDEFINITE);
        ordersPage.sceneProperty().addListener((o,old,scene)->{active=scene!=null;if(active)refreshTimer.playFromStart();else{refreshTimer.stop();revision++;}});
        clearDetails("Your order, in detail.","Select an order to see its progress and payment details.");
    }
    public void setRestaurantRepository(RestaurantRepository repository){restaurants=Objects.requireNonNull(repository);}
    public void setPaymentService(com.example.smartfooddeliverysystem.service.PaymentService service){paymentService=service;}
    public void setOrderService(OrderService service){orderService=Objects.requireNonNull(service);time=service.getTime();if(customer==null)customer=ViewSupport.user();loadCustomerOrders();}
    public void selectOrder(Long id){requestedOrderId=id;if(loaded&&!loading&&!cancelling)applyRequestedSelection();}
    private boolean currentSession(){return customer!=null&&ViewSupport.sameSession(customer);}
    @FXML private void refreshAction(){loadCustomerOrders();}
    public void loadCustomerOrders(){loadOrders(false);}
    private void loadOrders(boolean preserveNotice){
        if(loading||cancelling||dialogOpen||!active||orderService==null||!currentSession())return;
        if(!preserveNotice)notice("",false);loading=true;updateActions();long version=++revision;
        if(!loaded)placeholderMessage.setText("Loading your orders...");
        UiTasks.run(()->{
            List<Order> result=orderService.getCustomerOrders(customer.getId()).stream().filter(o->customer.getId().equals(o.getCustomerId())).sorted(Comparator.comparing(Order::getCreatedAt,Comparator.nullsLast(Comparator.reverseOrder()))).collect(Collectors.toList());
            Map<Long,String> names=new HashMap<>();for(Order order:result)names.computeIfAbsent(order.getRestaurantId(),id->restaurants.findById(id).map(Restaurant::getName).orElse("Restaurant #"+id));
            PaymentDisplay.Snapshot paymentData=paymentService==null?PaymentDisplay.Snapshot.unavailable():PaymentDisplay.load(()->paymentService.getCustomerPayments(customer));
            return new Snapshot(result,names,paymentData);
        },result->{
            loading=false;if(!valid(version))return;if(loadFailed)notice("",false);loadFailed=false;loaded=true;orders=result.orders();names=result.names();payments=result.payments();
            if(requestedOrderId!=null){applyRequestedSelection();return;}
            Long desired=afterCancelId!=null?afterCancelId:selected==null?null:selected.getId();afterCancelId=null;
            renderQueue();Optional<Order> match=orders.stream().filter(o->Objects.equals(desired,o.getId())&&filter.matches(o)).findFirst();
            if(match.isPresent())displayOrderDetails(match.get());else selectFirstOrClear();updateActions();
        },error->{
            loading=false;if(!valid(version))return;loaded=false;loadFailed=true;orders=List.of();names=Map.of();payments=PaymentDisplay.Snapshot.unavailable();renderQueue();clearDetails("Could not load orders","Use Refresh orders to try again.");notice("Unable to load your orders. Refresh to retry.",true);updateActions();
        });
    }
    private boolean valid(long version){return active&&version==revision&&currentSession();}
    @FXML private void filterAction(){
        if(filters.getSelectedToggle()==null){filterButtons.get(filter).setSelected(true);return;}
        filter=(Filter)filters.getSelectedToggle().getUserData();renderQueue();
        if(selected==null||!filter.matches(selected))selectFirstOrClear();
    }
    private void applyRequestedSelection(){
        Long id=requestedOrderId;requestedOrderId=null;filter=Filter.ALL;allFilter.setSelected(true);renderQueue();
        orders.stream().filter(o->Objects.equals(id,o.getId())).findFirst().ifPresentOrElse(this::displayOrderDetails,()->clearDetails("This order is no longer available for your account.","Choose another order from the list."));
    }
    private void selectFirstOrClear(){orders.stream().filter(filter::matches).findFirst().ifPresentOrElse(this::displayOrderDetails,()->clearDetails("Your order, in detail.","Select an order to see its progress and payment details."));}
    private void renderQueue(){
        orderContainer.getChildren().clear();cards.clear();
        filterButtons.forEach((value,button)->button.setText(value.title+(loaded?" · "+orders.stream().filter(value::matches).count():"")));
        List<Order> visible=orders.stream().filter(filter::matches).collect(Collectors.toList());queueCount.setText(loaded?visible.size()+(visible.size()==1?" order":" orders"):"");
        try{
            for(Order order:visible){FXMLLoader loader=new FXMLLoader(getClass().getResource("/views/CustomerOrdersCard.fxml"));Parent card=loader.load();CustomerOrdersCardController controller=loader.getController();controller.setTime(time);controller.setOrderData(order,restaurantName(order),this::displayOrderDetails);controller.setPayment(payments.values().get(order.getId()),payments.available());cards.put(order.getId(),card);orderContainer.getChildren().add(card);}
            if(visible.isEmpty()){
                VBox empty=new VBox(10);empty.getStyleClass().add("schedule-panel");Label title=new Label(loadFailed?"Could not load orders":!loaded?"Loading orders...":filter==Filter.ALL?"No orders yet":"No "+filter.title.toLowerCase(Locale.ROOT)+" orders");title.setWrapText(true);title.getStyleClass().add("section-title");Label message=new Label(loadFailed?"Use Refresh orders to retry.":filter==Filter.PENDING?"Orders waiting for confirmation will appear here.":"Your orders will appear here when available.");message.setWrapText(true);message.getStyleClass().add("muted");empty.getChildren().addAll(title,message);orderContainer.getChildren().add(empty);
            }
        }catch(IOException error){notice("Unable to display your orders. Refresh to retry.",true);}
        highlight();
    }
    private void displayOrderDetails(Order order){
        boolean changed=selected==null||!selected.getId().equals(order.getId());selected=order;shown(detailsPanel,true);shown(detailsPlaceholder,false);
        restaurantNameLabel.setText(restaurantName(order));detailsHeaderLabel.setText("Order #"+order.getId()+" · "+CustomerOrdersCardController.type(order));CustomerOrdersCardController.status(detailsStatusLabel,order.getStatus());
        placedLabel.setText("Placed "+new TimeDisplay(time).orderDate(order.getCreatedAt()));detailsTotalLabel.setText(ViewSupport.money(order.getTotalAmount()));
        showProgress(order);
        shown(schedulePanel,order.getScheduledFor()!=null);requestedTime.setText(new TimeDisplay(time).orderDate(order.getScheduledFor()));scheduleNote.setText("Preparation opens at "+new TimeDisplay(time).orderDate(order.getPreparationReleaseAt())+". Requested time is not a guaranteed arrival deadline.");
        paymentSummaryController.display(order,payments.values().get(order.getId()),payments.available(),time);
        detailsAddressLabel.setText(order.getDeliveryAddress()==null||order.getDeliveryAddress().isBlank()?"Delivery address unavailable":order.getDeliveryAddress());
        detailsSubtotalLabel.setText(ViewSupport.money(order.getFoodSubtotal()));detailsDeliveryFeeLabel.setText(ViewSupport.money(order.getDeliveryFee()));detailsAdjustmentsLabel.setText(PaymentDisplay.adjustments(order.getPricing()));
        detailsDistanceLabel.setText(order.getDeliveryDistanceKm()==null?"Delivery distance not recorded":String.format(Locale.ROOT,"%.2f km delivery distance · straight-line",order.getDeliveryDistanceKm()));
        long count=order.getItems().stream().mapToLong(OrderItem::getQuantity).sum();itemCount.setText(count+(count==1?" item":" items"));orderItemsGrid.getChildren().clear();row(0,"ITEM","QTY","AMOUNT",true);
        int index=1;for(OrderItem item:order.getItems())row(index++,item.getItemName(),Integer.toString(item.getQuantity()),ViewSupport.money(item.getSubtotal()),false);
        if(order.getItems().isEmpty())row(1,"No items recorded","","",false);
        if(changed)detailsScroll.setVvalue(0);highlight();updateActions();
    }
    private void row(int row,String a,String b,String c,boolean heading){int column=0;for(String text:new String[]{a,b,c}){Label label=new Label(text);label.setWrapText(true);label.setMinHeight(Region.USE_PREF_SIZE);label.getStyleClass().add(heading?"eyebrow":"muted");orderItemsGrid.add(label,column++,row);}}
    private String restaurantName(Order order){return names.getOrDefault(order.getRestaurantId(),"Restaurant #"+order.getRestaurantId());}
    private void clearDetails(String title,String message){
        selected=null;paymentSummaryController.hide();orderItemsGrid.getChildren().clear();shown(detailsPanel,false);shown(detailsPlaceholder,true);placeholderTitle.setText(title);placeholderMessage.setText(message);detailsHeaderLabel.setText(title);
        for(Label label:List.of(detailsAddressLabel,detailsStatusLabel,detailsTotalLabel,detailsSubtotalLabel,detailsDeliveryFeeLabel,detailsDistanceLabel,detailsAdjustmentsLabel,requestedTime,scheduleNote))label.setText("");highlight();updateActions();
    }
    private void highlight(){cards.forEach((id,card)->{card.getStyleClass().remove("selected");if(selected!=null&&id.equals(selected.getId()))card.getStyleClass().add("selected");});}
    private Payment selectedPayment(){return selected==null||!payments.available()?null:payments.values().get(selected.getId());}
    private void updateActions(){
        boolean blocked=loading||cancelling||dialogOpen||!currentSession();refreshButton.setDisable(blocked);orderContainer.setDisable(cancelling);filterButtons.values().forEach(button->button.setDisable(cancelling));
        shown(cancelButton,selected!=null&&selected.getStatus()==OrderStatus.PENDING);cancelButton.setDisable(blocked);
        Payment payment=selectedPayment();shown(receiptButton,payment!=null&&payment.status()==PaymentStatus.PAID);receiptButton.setDisable(cancelling||dialogOpen);timelineButton.setDisable(selected==null||cancelling||dialogOpen);
    }
    private void dialog(Runnable show){if(dialogOpen||cancelling||!currentSession())return;dialogOpen=true;updateActions();try{show.run();}finally{dialogOpen=false;updateActions();}}
    @FXML private void timelineAction(){if(selected!=null)dialog(()->ModalDialogs.timeline(timelineButton,selected,time));}
    @FXML private void receiptAction(){Payment payment=selectedPayment();if(payment!=null&&payment.status()==PaymentStatus.PAID)dialog(()->ModalDialogs.receipt(receiptButton,payment,time,null));}
    @FXML private void cancelAction(){
        if(selected==null||selected.getStatus()!=OrderStatus.PENDING||loading||cancelling)return;Order order=selected;
        dialog(()->ModalDialogs.confirm(cancelButton,"CancelOrderDialog","Cancel this order?","Order #"+order.getId()+" · "+restaurantName(order),"Cancel order",()->cancel(order)));
    }
    private void cancel(Order order){
        if(cancelling||!currentSession()||order.getStatus()!=OrderStatus.PENDING)return;
        User actor=customer;long version=++revision;cancelling=true;updateActions();
        UiTasks.run(()->{orderService.cancelOrder(order.getId(),actor.getId());return true;},ignored->{
            cancelling=false;if(!valid(version))return;afterCancelId=order.getId();filter=Filter.PAST;pastFilter.setSelected(true);notice("Order cancelled.",false);loadOrders(true);
        },error->{cancelling=false;if(!valid(version))return;notice(error instanceof IllegalArgumentException||error instanceof IllegalStateException?error.getMessage():"Unable to cancel your order. Refresh and try again.",true);loadOrders(true);});
    }
    private void notice(String text,boolean error){pageMessage.setText(text==null?"Unable to complete this action. Please refresh.":text);pageMessage.getStyleClass().remove("page-error");if(error)pageMessage.getStyleClass().add("page-error");}

    private void showProgress(Order order){
        progressTitle.setText(switch(order.getStatus()){
            case PENDING->"Waiting for confirmation";case CONFIRMED->order.getScheduledFor()!=null?"Your scheduled order is confirmed":"Your order is confirmed";
            case PREPARING->"Preparing your meal";case READY->"Your meal is ready";case OUT_FOR_DELIVERY->"Your order is on the way";
            case DELIVERED->"Your order was delivered";case CANCELLED->"This order was cancelled";
        });
        progressMessage.setText(switch(order.getStatus()){
            case PENDING->"The restaurant has not confirmed your order yet.";
            case CONFIRMED->order.getScheduledFor()!=null&&!order.isReleased(time.now())?"The restaurant has accepted your order. Preparation opens at "+new TimeDisplay(time).orderDate(order.getPreparationReleaseAt())+".":"The restaurant has accepted your order.";
            case PREPARING->"The restaurant is preparing your order.";case READY->"Your order is ready and waiting for driver pickup.";
            case OUT_FOR_DELIVERY->"Your order has been handed to the driver for delivery.";case DELIVERED->"Delivery is complete. You can review the saved order details below.";
            case CANCELLED->"No further preparation or delivery will take place for this order.";
        });
        progressSteps.getChildren().clear();ViewSupport.shown(progressSteps,order.getStatus()!=OrderStatus.CANCELLED);
        if(order.getStatus()==OrderStatus.CANCELLED)return;
        List<OrderStatus> statuses=List.of(OrderStatus.PENDING,OrderStatus.CONFIRMED,OrderStatus.PREPARING,OrderStatus.READY,OrderStatus.OUT_FOR_DELIVERY,OrderStatus.DELIVERED);
        String[] captions={"Placed","Confirmed","Preparing","Ready","On the way","Delivered"};int current=statuses.indexOf(order.getStatus());
        for(int i=0;i<statuses.size();i++){
            VBox step=new VBox(7);step.setAlignment(Pos.CENTER);step.setMinWidth(0);step.setMaxWidth(Double.MAX_VALUE);step.getStyleClass().add("progress-step");HBox.setHgrow(step,Priority.ALWAYS);
            Label dot=new Label(i<current?"✓":Integer.toString(i+1));dot.getStyleClass().add("step-circle");if(i<current)dot.getStyleClass().add("complete");if(i==current)dot.getStyleClass().add("current");
            Label caption=new Label(captions[i]);caption.getStyleClass().add("step-label");step.getChildren().addAll(dot,caption);progressSteps.getChildren().add(step);
        }
    }
}
