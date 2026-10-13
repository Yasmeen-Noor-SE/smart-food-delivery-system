package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.promotion.Promotion;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
public class PromotionCardController {
    @FXML private Label codeLabel,statusLabel,discountLabel,minimumLabel,maximumLabel,expiryLabel;
    @FXML private Button editButton,toggleButton;
    private Promotion promotion;private Consumer<Promotion> edit,toggle;
    public void setData(Promotion p,LocalDate today,Consumer<Promotion> edit,Consumer<Promotion> toggle){
        this.promotion=p;this.edit=edit;this.toggle=toggle;
        boolean expired=p.expiresOn().isBefore(today);
        codeLabel.setText(p.code());statusLabel.setText(expired?"Expired":p.active()?"Active":"Paused");
        statusLabel.getStyleClass().removeAll("badge-active","badge-neutral","badge-expired");statusLabel.getStyleClass().add(expired?"badge-expired":p.active()?"badge-active":"badge-neutral");
        discountLabel.setText(p.percentage().stripTrailingZeros().toPlainString()+"% off food");
        minimumLabel.setText("$"+p.minimumSubtotal().toPlainString());maximumLabel.setText(p.maximumDiscount()==null?"No cap":"$"+p.maximumDiscount().toPlainString());expiryLabel.setText(p.expiresOn().format(DateTimeFormatter.ofPattern("d MMM uuuu")));
        toggleButton.setText(p.active()?"Deactivate":"Activate");toggleButton.setDisable(expired);
    }
    @FXML private void editAction(){edit.accept(promotion);}
    @FXML private void toggleAction(){toggle.accept(promotion);}
}
