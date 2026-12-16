package com.example.smartfooddeliverysystem.presentation.controller;
import java.io.UncheckedIOException;

import com.example.smartfooddeliverysystem.presentation.SceneManager;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.repository.storage.*;
import com.example.smartfooddeliverysystem.service.*;
import javafx.application.Platform;
import javafx.beans.binding.*;
import javafx.beans.property.*;
import javafx.concurrent.Worker;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.web.*;
import javafx.stage.FileChooser;
import netscape.javascript.JSObject;
import java.io.File;

public class
SignUpController {
    @FXML private WebView InteractiveMapHolder;
    @FXML private Button apply, signUp, uploadProof, retryMapButton;
    @FXML private TextField customerEmail,customerFirstName,customerLastName,customerPhone;
    @FXML private PasswordField customerPassword,customerConfrimPassword;
    @FXML private TextField managerEmail,managerFirstName,managerLastName,managerPhone,restName,restCity,restStreet;
    @FXML private PasswordField managerPassword,managerConfirm;
    @FXML private Hyperlink login,customerPloicy,restPolicy;
    @FXML private CheckBox customerPolicyCheck,restPolicyCheck;
    @FXML private Label locationInfo,proofInfo,customerValidationLabel,managerValidationLabel;
    @FXML private TabPane applyTabPane;
    @FXML private StackPane signUpPage;
    @FXML private VBox signupCard;
    private Double selectedLatitude,selectedLongitude;
    private File selectedProofFile;
    private final BooleanProperty locationSelected = new SimpleBooleanProperty(false);
    private final BooleanProperty proofSelected = new SimpleBooleanProperty(false);
    private final BooleanProperty busy = new SimpleBooleanProperty(false);
    private RestaurantApplicationService onboardingService = new RestaurantApplicationService(new RestaurantRepository(),new UserRepository());
    private FileStorageService fileStorageService = new FileStorageService();
    private AuthService authService = new AuthService(new UserRepository());
    private JavaBridge javaBridge;
    private boolean active = true;
    private final javafx.animation.PauseTransition mapTimeout = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(12));
    private final SceneManager sceneManager;

    public SignUpController(SceneManager sceneManager) {
        this.sceneManager = sceneManager;
    }

    @FXML public void initialize() {
        signupCard.prefHeightProperty().bind(Bindings.createDoubleBinding(() -> Math.max(300,Math.min(applyTabPane.getSelectionModel().getSelectedIndex()==1?780:620,signUpPage.getHeight()-48)),signUpPage.heightProperty(),applyTabPane.getSelectionModel().selectedIndexProperty()));
        signupCard.maxHeightProperty().bind(signupCard.prefHeightProperty());
        applyTabPane.getSelectionModel().selectedIndexProperty().addListener((o,a,b) -> { signupCard.setMaxWidth(b.intValue()==1?930:640);if(b.intValue()==1)Platform.runLater(this::resizeMap); });
        BooleanBinding customerMissing = missing(customerFirstName,customerLastName,customerEmail,customerPhone,customerPassword,customerConfrimPassword);
        BooleanBinding managerMissing = missing(managerFirstName,managerLastName,managerEmail,managerPhone,managerPassword,managerConfirm,restName,restCity,restStreet);
        BooleanBinding customerMismatch = Bindings.notEqual(customerPassword.textProperty(),customerConfrimPassword.textProperty());
        BooleanBinding managerMismatch = Bindings.notEqual(managerPassword.textProperty(),managerConfirm.textProperty());
        signUp.disableProperty().bind(customerMissing.or(customerMismatch).or(customerPolicyCheck.selectedProperty().not()).or(busy));
        apply.disableProperty().bind(managerMissing.or(managerMismatch).or(restPolicyCheck.selectedProperty().not()).or(locationSelected.not()).or(proofSelected.not()).or(busy));
        bindFeedback(customerValidationLabel,customerMismatch,customerConfrimPassword,customerEmail,customerPhone,customerPassword);
        bindFeedback(managerValidationLabel,managerMismatch,managerConfirm,managerEmail,managerPhone,managerPassword);
        applyTabPane.disableProperty().bind(busy);login.disableProperty().bind(busy);
        signUp.textProperty().bind(Bindings.when(busy).then("Submitting…").otherwise("Create account"));
        apply.textProperty().bind(Bindings.when(busy).then("Submitting…").otherwise("Submit application"));
        signUpPage.sceneProperty().addListener((o,previous,scene) -> { if(previous!=null && scene==null)active=false; });
        setupMap();
    }
    private BooleanBinding missing(TextField... fields) {
        return Bindings.createBooleanBinding(() -> java.util.Arrays.stream(fields).anyMatch(f -> f.getText().isBlank()),java.util.Arrays.stream(fields).map(TextField::textProperty).toArray(javafx.beans.Observable[]::new));
    }
    private void bindFeedback(Label label,BooleanBinding mismatch,PasswordField confirmation,TextField email,TextField phone,PasswordField password) {
        label.textProperty().bind(Bindings.createStringBinding(() -> {
            if(!confirmation.getText().isEmpty() && mismatch.get()) return "The passwords do not match.";
            try {
                if(!email.getText().isBlank())AuthService.validateEmail(email.getText());
                if(!phone.getText().isBlank())AuthService.validatePhone(phone.getText());
                if(!password.getText().isEmpty())AuthService.validatePassword(password.getText());
                return "";
            } catch(IllegalArgumentException error) { return error.getMessage(); }
        },mismatch,confirmation.textProperty(),email.textProperty(),phone.textProperty(),password.textProperty()));
        label.visibleProperty().bind(label.textProperty().isNotEmpty());label.managedProperty().bind(label.visibleProperty());
    }
    private void resizeMap() {
        if(InteractiveMapHolder.getEngine().getLoadWorker().getState()==Worker.State.SUCCEEDED) {
            try { InteractiveMapHolder.getEngine().executeScript("if(typeof map!=='undefined')map.invalidateSize();"); }
            catch(RuntimeException error) { mapFailed(); }
        }
    }
    protected void setupMap() {
        WebEngine engine=InteractiveMapHolder.getEngine();
        mapTimeout.setOnFinished(event -> { if(active && !locationSelected.get())mapFailed(); });
        var url=getClass().getResource("/com/example/smartfooddeliverysystem/map/map-picker.html");
        if(url==null){mapFailed();return;}
        engine.getLoadWorker().stateProperty().addListener((o,a,state) -> {
            if(!active)return;
            if(state==Worker.State.SCHEDULED)mapTimeout.playFromStart();
            if(state==Worker.State.SUCCEEDED) {
                mapTimeout.stop();
                try {
                    if(!Boolean.TRUE.equals(engine.executeScript("typeof map!=='undefined' && typeof L!=='undefined'"))){mapFailed();return;}
                    javaBridge=new JavaBridge();((JSObject)engine.executeScript("window")).setMember("javaBridge",javaBridge);
                    engine.executeScript("map.eachLayer(function(layer){if(layer.on && layer.getTileUrl)layer.on('tileerror',function(){if(window.javaBridge)window.javaBridge.onMapError();});});");
                    locationInfo.setText(locationSelected.get()?String.format("Location: %.6f, %.6f",selectedLatitude,selectedLongitude):"Click the map to select your restaurant location.");
                    retryMapButton.setVisible(false);retryMapButton.setManaged(false);resizeMap();
                }catch(RuntimeException error){mapFailed();}
            }else if(state==Worker.State.FAILED || state==Worker.State.CANCELLED){mapTimeout.stop();mapFailed();}
        });
        engine.load(url.toExternalForm());
    }
    private void mapFailed() {
        locationInfo.setText("The map could not load fully. Check your connection and retry."+(locationSelected.get()?" Your selected location is kept.":""));
        retryMapButton.setVisible(true);retryMapButton.setManaged(true);
    }
    @FXML private void retryMapAction() {
        if(busy.get() || !active)return;
        locationInfo.setText("Loading map…");InteractiveMapHolder.getEngine().reload();
    }
    public class JavaBridge {
        public void onMapError(){Platform.runLater(() -> {if(active)mapFailed();});}
        public void onLocationPicked(double latitude,double longitude) {
            Platform.runLater(() -> {
                if(!active || busy.get() || !Double.isFinite(latitude) || !Double.isFinite(longitude) || Math.abs(latitude)>90 || Math.abs(longitude)>180)return;
                selectedLatitude=latitude;selectedLongitude=longitude;locationSelected.set(true);
                locationInfo.setText(String.format("Location: %.6f, %.6f",latitude,longitude));
            });
        }
    }
    @FXML void applyAction(ActionEvent event) {
        if(busy.get() || !active || apply.isDisabled())return;
        String first=managerFirstName.getText(),last=managerLastName.getText();
        String email=managerEmail.getText(),password=managerPassword.getText(),phone=managerPhone.getText();
        String name=restName.getText(),street=restStreet.getText(),city=restCity.getText();
        try { AuthService.validateRequiredText(first,"First name");AuthService.validateRequiredText(last,"Last name");AuthService.validateAccount(email,password,first.trim()+" "+last.trim(),phone); }
        catch(IllegalArgumentException error){showAlert(Alert.AlertType.ERROR,"Application Failed",error.getMessage());return;}
        String fullName=first.trim()+" "+last.trim();double latitude=selectedLatitude,longitude=selectedLongitude;File proof=selectedProofFile;
        busy.set(true);
        UiTasks.run(() -> onboardingService.apply(AuthService.validateEmail(email),password,fullName,phone.trim(),name.trim(),street.trim(),city.trim(),latitude,longitude,proof,fileStorageService),saved -> {
            if(!current())return;busy.set(false);
            showAlert(Alert.AlertType.INFORMATION,"Application Submitted","Your restaurant application has been submitted and is awaiting admin review.");
            if(current())navigate("Login");
        },error -> {
            if(!current())return;busy.set(false);
            showAlert(Alert.AlertType.ERROR,error instanceof UncheckedIOException?"Upload Failed":"Application Failed",friendly(error,"Could not submit your application. Your entries have been kept; please retry."));
        });
    }
    @FXML void signUpAction(ActionEvent event) {
        if(busy.get() || !active || signUp.isDisabled())return;
        String first=customerFirstName.getText(),last=customerLastName.getText();
        String email=customerEmail.getText(),password=customerPassword.getText(),phone=customerPhone.getText();
        try { AuthService.validateRequiredText(first,"First name");AuthService.validateRequiredText(last,"Last name");AuthService.validateAccount(email,password,first.trim()+" "+last.trim(),phone); }
        catch(IllegalArgumentException error){showAlert(Alert.AlertType.ERROR,"Registration Failed",error.getMessage());return;}
        busy.set(true);
        UiTasks.run(() -> authService.signUpCustomer(email,password,first.trim()+" "+last.trim(),phone,""),saved -> {
            if(!current())return;busy.set(false);
            showAlert(Alert.AlertType.INFORMATION,"Registration Successful","Account created successfully! Please log in.");
            if(current())navigate("Login");
        },error -> {if(!current())return;busy.set(false);showAlert(Alert.AlertType.ERROR,"Registration Failed",friendly(error,"Could not create your account. Your entries have been kept; please retry."));});
    }
    private String friendly(Throwable error,String fallback) { return error instanceof SecurityException || error instanceof IllegalArgumentException || error instanceof UncheckedIOException?error.getMessage():fallback; }
    private boolean current() { return active && signUpPage.getScene()!=null && signUpPage.getScene().getWindow()!=null && signUpPage.getScene().getWindow().isShowing(); }
    @FXML void loginAction(ActionEvent event) { if(!busy.get()){active=false;navigate("Login");} }
    @FXML void customerPolicyAction(ActionEvent event) { }
    @FXML void restPolicyAction(ActionEvent event) { }
    @FXML void uploadProofAction(ActionEvent event) {
        if(busy.get())return;
        FileChooser chooser=new FileChooser();chooser.setTitle("Select Business Proof Document");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF or Image (up to 10 MB)","*.pdf","*.png","*.jpg","*.jpeg"));
        File file=chooser.showOpenDialog(uploadProof.getScene().getWindow());
        if(file==null)return;
        busy.set(true);proofInfo.setText("Checking document…");
        UiTasks.run(() -> {RestaurantService.validateProof(file);return file;},valid -> {
            if(!current())return;busy.set(false);selectedProofFile=valid;proofSelected.set(true);proofInfo.setText(valid.getName());
        },error -> {if(!current())return;busy.set(false);proofInfo.setText(selectedProofFile==null?"No document selected":selectedProofFile.getName());showAlert(Alert.AlertType.ERROR,"Invalid Document",friendly(error,"Could not read this document."));});
    }
    protected void navigate(String view) { sceneManager.loadView(view); }
    protected void showAlert(Alert.AlertType type,String title,String content) {
        com.example.smartfooddeliverysystem.presentation.util.ModalDialogs.feedback(signUpPage,type,title,content);
    }
}
