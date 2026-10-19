package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.order.FulfillmentSettings;
import com.example.smartfooddeliverysystem.service.OrderService;
import com.example.smartfooddeliverysystem.presentation.util.ModalDialogs;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;
import java.time.*;
import java.time.format.*;
import java.util.function.Consumer;

public class ScheduleDeliveryController {
    @FXML private DatePicker scheduleDatePicker;
    @FXML private ChoiceBox<Integer> scheduleHour,scheduleMinute;
    @FXML private Label dialogMessage,dialogStatus,scheduleNotice,confirmationPreview,preparationPreview,deliveryPreview;
    @FXML private Button submitButton;
    private OrderService service;
    private FulfillmentSettings settings;
    private Consumer<Instant> onSelected;
    @FXML private void initialize(){
        var converter=new StringConverter<Integer>() {
            public String toString(Integer value){return value==null?"":String.format("%02d",value);}
            public Integer fromString(String value){return Integer.valueOf(value);}
        };
        scheduleHour.setConverter(converter);scheduleMinute.setConverter(converter);
        for(int i=0;i<24;i++)scheduleHour.getItems().add(i);
        for(int i=0;i<60;i++)scheduleMinute.getItems().add(i);
        var format=DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
        scheduleDatePicker.setConverter(new StringConverter<LocalDate>() {
            public String toString(LocalDate value){return value==null?"":format.format(value);}
            public LocalDate fromString(String value){return value==null || value.isBlank()?null:LocalDate.parse(value,format);}
        });
        scheduleDatePicker.setPromptText("dd/mm/yyyy");
        dialogStatus.managedProperty().bind(dialogStatus.textProperty().isNotEmpty());
        dialogStatus.visibleProperty().bind(dialogStatus.managedProperty());
        scheduleDatePicker.valueProperty().addListener((o,a,b)->preview());
        scheduleHour.valueProperty().addListener((o,a,b)->preview());scheduleMinute.valueProperty().addListener((o,a,b)->preview());
    }
    public void initializeData(OrderService service,FulfillmentSettings settings,Instant selected,Consumer<Instant> onSelected){
        this.service=service;this.settings=settings;this.onSelected=onSelected;
        var time=service.getTime();dialogMessage.setText("Times shown in "+time.zone()+".");
        scheduleNotice.setText("Allow at least "+settings.preparationLeadMinutes()+" minutes of preparation notice. This is a requested delivery time; arrival is not guaranteed.");
        scheduleDatePicker.setDayCellFactory(p->new DateCell(){@Override public void updateItem(LocalDate day,boolean empty){super.updateItem(day,empty);setDisable(empty || day.isBefore(time.today()));}});
        Instant initial=selected==null?time.now().plusSeconds((settings.preparationLeadMinutes()+15L)*60):selected;
        var local=initial.atZone(time.zone());scheduleDatePicker.setValue(local.toLocalDate());scheduleHour.setValue(local.getHour());scheduleMinute.setValue(local.getMinute());preview();
    }
    private Instant selected(){
        if(scheduleDatePicker.getValue()==null || scheduleHour.getValue()==null || scheduleMinute.getValue()==null)
            throw new IllegalArgumentException("Choose a date, hour and minute");
        return service.resolveScheduledTime(scheduleDatePicker.getValue().atTime(scheduleHour.getValue(),scheduleMinute.getValue()));
    }
    private void preview(){
        if(service==null)return;
        try {
            var selected=selected();var format=DateTimeFormatter.ofPattern("EEE, d MMM · HH:mm");
            confirmationPreview.setText(selected.minusSeconds(settings.confirmationLeadMinutes()*60L).atZone(service.getTime().zone()).format(format));
            preparationPreview.setText(selected.minusSeconds(settings.preparationLeadMinutes()*60L).atZone(service.getTime().zone()).format(format));
            deliveryPreview.setText(selected.atZone(service.getTime().zone()).format(format));
            dialogStatus.setText("");
        }catch(RuntimeException e){confirmationPreview.setText("Choose a valid date and time.");preparationPreview.setText("");deliveryPreview.setText("");}
    }
    @FXML private void submitAction(){
        try {
            scheduleDatePicker.commitValue();Instant selected=selected();
            if(selected.minusSeconds(settings.preparationLeadMinutes()*60L).isBefore(service.getTime().now()))
                throw new IllegalArgumentException("Please allow at least "+settings.preparationLeadMinutes()+" minutes of preparation notice.");
            onSelected.accept(selected);closeAction();
        }catch(RuntimeException e){dialogStatus.setText(e instanceof DateTimeException?"Enter a valid date as dd/mm/yyyy.":e.getMessage());}
    }
    @FXML private void closeAction(){ModalDialogs.close(submitButton);}
}
