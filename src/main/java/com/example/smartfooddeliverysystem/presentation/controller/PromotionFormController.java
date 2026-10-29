package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.promotion.Promotion;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.service.PromotionService;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class PromotionFormController {
    @FXML private TextField codeField,percentageField,minimumSubtotalField,maximumDiscountField;
    @FXML private DatePicker expiryDatePicker;
    @FXML private CheckBox activeCheckBox;
    @FXML private Button closeButton,cancelButton,submitButton;
    @FXML private Label formStatusLabel,offerTitleLabel,offerDetailsLabel,formTitleLabel;
    @FXML private VBox formFields;
    private PromotionService service;private User actor;private Long restaurantId;private Promotion original;
    private Runnable close,onSaved;private boolean busy;
    @FXML private void initialize(){
        DateTimeFormatter format=DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(java.time.format.ResolverStyle.STRICT);
        expiryDatePicker.setConverter(new StringConverter<LocalDate>(){
            public String toString(LocalDate value){return value==null?"":format.format(value);}
            public LocalDate fromString(String value){return value==null || value.isBlank()?null:LocalDate.parse(value,format);}
        });
        expiryDatePicker.setPromptText("dd/mm/yyyy");
        for(TextField f:new TextField[]{percentageField,minimumSubtotalField,maximumDiscountField})f.textProperty().addListener((o,a,b)->preview());
        expiryDatePicker.valueProperty().addListener((o,a,b)->preview());
    }
    public void initializeData(PromotionService service,User actor,Long restaurantId,Promotion original,Runnable close,Runnable onSaved){
        this.service=service;this.actor=actor;this.restaurantId=restaurantId;this.original=original;this.close=close;this.onSaved=onSaved;
        formTitleLabel.setText(original==null?"Create promo code":"Edit promo code");
        submitButton.setText(original==null?"Create code":"Save changes");
        expiryDatePicker.setDayCellFactory(p->new DateCell(){@Override public void updateItem(LocalDate day,boolean empty){super.updateItem(day,empty);setDisable(empty || day.isBefore(service.today()));}});
        if(original==null){codeField.clear();percentageField.clear();minimumSubtotalField.setText("0.00");maximumDiscountField.clear();expiryDatePicker.setValue(service.today().plusDays(30));activeCheckBox.setSelected(true);}
        else {codeField.setText(original.code());percentageField.setText(original.percentage().toPlainString());minimumSubtotalField.setText(original.minimumSubtotal().toPlainString());maximumDiscountField.setText(original.maximumDiscount()==null?"":original.maximumDiscount().toPlainString());expiryDatePicker.setValue(original.expiresOn());activeCheckBox.setSelected(original.active());}
        preview();
    }
    private void preview(){
        offerTitleLabel.setText((percentageField.getText().isBlank()?"…":percentageField.getText())+"% off food orders of $"+minimumSubtotalField.getText()+" or more");
        offerDetailsLabel.setText((maximumDiscountField.getText().isBlank()?"No maximum discount":"Save up to $"+maximumDiscountField.getText())+" · "+(expiryDatePicker.getValue()==null?"choose an expiry date":"valid through "+expiryDatePicker.getValue().format(DateTimeFormatter.ofPattern("d MMM uuuu"))));
    }
    @FXML private void closeAction(){if(!busy)close.run();}
    public boolean isBusy(){return busy;}
    @FXML private void submitAction(){
        if(busy)return;
        try {
            expiryDatePicker.commitValue();
            Promotion p=new Promotion(original==null?null:original.id(),restaurantId,codeField.getText(),new BigDecimal(percentageField.getText().trim()),
                new BigDecimal(minimumSubtotalField.getText().trim()),maximumDiscountField.getText().isBlank()?null:new BigDecimal(maximumDiscountField.getText().trim()),
                expiryDatePicker.getValue(),activeCheckBox.isSelected(),original==null?0:original.version());
            setBusy(true);formStatusLabel.setText("Saving promotion...");
            UiTasks.run(()->service.save(actor,p),v->{setBusy(false);close.run();onSaved.run();},e->{setBusy(false);formStatusLabel.setText(e instanceof IllegalArgumentException || e instanceof IllegalStateException?e.getMessage():"Could not save the promotion. Check the connection and retry.");});
        }catch(NumberFormatException e){formStatusLabel.setText("Enter valid numbers for the discount and spending limits.");}
        catch(RuntimeException e){formStatusLabel.setText(e.getMessage()==null?"Complete all required fields and choose a valid date.":e.getMessage());}
    }
    private void setBusy(boolean value){busy=value;formFields.setDisable(value);submitButton.setDisable(value);closeButton.setDisable(value);cancelButton.setDisable(value);}
}
