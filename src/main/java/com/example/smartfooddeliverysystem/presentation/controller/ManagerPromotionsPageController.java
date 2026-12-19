package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.promotion.Promotion;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.service.PromotionService;
import javafx.fxml.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.*;
import java.util.List;

public class ManagerPromotionsPageController {
    @FXML private VBox promotionsContainer;
    @FXML private Label activeCountLabel,pausedCountLabel,expiredCountLabel,promotionsStatusLabel;
    @FXML private Button createPromotionButton,refreshButton;
    private PromotionService service;private User actor;private Long restaurantId;private boolean busy;
    @FXML private void initialize(){
        promotionsStatusLabel.visibleProperty().bind(promotionsStatusLabel.textProperty().isNotEmpty());
        promotionsStatusLabel.managedProperty().bind(promotionsStatusLabel.visibleProperty());
    }
    public void initializeData(PromotionService service,User actor){this.service=service;this.actor=actor;reload();}
    @FXML private void refreshAction(){if(!busy)reload();}
    private record Loaded(Long restaurant,List<Promotion> promotions){}
    private void reload(){
        setBusy(true);promotionsStatusLabel.setText("Loading your promotions...");
        UiTasks.run(()->new Loaded(service.restaurantId(actor),service.list(actor)),r->{restaurantId=r.restaurant();render(r.promotions());setBusy(false);promotionsStatusLabel.setText(r.promotions().isEmpty()?"No promo codes yet.":"");},e->{setBusy(false);createPromotionButton.setDisable(restaurantId==null);promotionsStatusLabel.setText(message(e));});
    }
    private void render(List<Promotion> list){
        promotionsContainer.getChildren().clear();int active=0,paused=0,expired=0;
        for(Promotion p:list){
            if(p.expiresOn().isBefore(service.today()))expired++;else if(p.active())active++;else paused++;
            try {FXMLLoader loader=new FXMLLoader(getClass().getResource("/views/PromotionCard.fxml"));Parent card=loader.load();
                loader.<PromotionCardController>getController().setData(p,service.today(),this::edit,this::toggle);promotionsContainer.getChildren().add(card);
            }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
        }
        activeCountLabel.setText(active+" active");pausedCountLabel.setText(paused+" paused");expiredCountLabel.setText(expired+" expired");
    }
    @FXML private void createAction(){if(!busy && restaurantId!=null)form(null);}
    private void edit(Promotion p){if(!busy)form(p);}
    private Stage popup(Parent content){
        Stage stage=new Stage(StageStyle.TRANSPARENT);stage.initOwner(createPromotionButton.getScene().getWindow());stage.initModality(Modality.WINDOW_MODAL);
        StackPane wrap=new StackPane(content);wrap.setStyle("-fx-padding: 24; -fx-background-color: transparent;");

        double availableHeight=Math.min(stage.getOwner().getHeight(),Screen.getPrimary().getVisualBounds().getHeight())-80;
        if(content.prefHeight(600)+48>availableHeight) {
            ScrollPane scroll=new ScrollPane(content);scroll.setFitToWidth(true);scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            scroll.setPrefViewportWidth(600);scroll.setPrefViewportHeight(Math.max(300,availableHeight-48));
            scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent; -fx-border-color: transparent;");
            wrap.getChildren().setAll(scroll);
        }
        Scene scene=new Scene(wrap);scene.setFill(Color.TRANSPARENT);stage.setScene(scene);stage.setResizable(false);
        stage.setOnShown(e->{Window owner=stage.getOwner();stage.setX(owner.getX()+(owner.getWidth()-stage.getWidth())/2);stage.setY(owner.getY()+(owner.getHeight()-stage.getHeight())/2);});
        return stage;
    }
    private void form(Promotion p){
        try {FXMLLoader loader=new FXMLLoader(getClass().getResource("/views/PromotionForm.fxml"));Parent content=loader.load();Stage stage=popup(content);
            PromotionFormController controller=loader.getController();controller.initializeData(service,actor,restaurantId,p,stage::close,this::reload);
            stage.setOnCloseRequest(e->{if(controller.isBusy())e.consume();});stage.showAndWait();
        }catch(java.io.IOException e){promotionsStatusLabel.setText("Unable to open the promotion form.");}
    }
    private void toggle(Promotion p){
        if(busy)return;
        if(!p.active()){changeActive(p,true);return;}
        try {FXMLLoader loader=new FXMLLoader(getClass().getResource("/views/DeactivatePromotion.fxml"));Parent content=loader.load();Stage stage=popup(content);
            loader.<ConfirmationDialogController>getController().initializeData("Pause "+p.code()+"?",
                    "Customers will no longer be able to redeem this code. Discounts on existing orders stay unchanged.",
                    "Pause code",()->changeActive(p,false));stage.showAndWait();
        }catch(java.io.IOException e){promotionsStatusLabel.setText("Unable to open the confirmation.");}
    }
    private void changeActive(Promotion p,boolean active){setBusy(true);UiTasks.run(()->service.setActive(actor,p,active),v->{setBusy(false);reload();},e->{setBusy(false);promotionsStatusLabel.setText(message(e));});}
    private void setBusy(boolean value){busy=value;createPromotionButton.setDisable(value);refreshButton.setDisable(value);promotionsContainer.setDisable(value);}
    private String message(Throwable e){return e instanceof IllegalArgumentException || e instanceof IllegalStateException?e.getMessage():"Could not access promotions. Check the connection and migration 006, then refresh.";}
}
