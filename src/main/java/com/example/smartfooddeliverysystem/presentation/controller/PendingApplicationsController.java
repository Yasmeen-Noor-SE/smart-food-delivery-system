package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.presentation.util.ModalDialogs;
import com.example.smartfooddeliverysystem.presentation.util.TimeDisplay;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;
import com.example.smartfooddeliverysystem.repository.UserRepository;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import com.example.smartfooddeliverysystem.service.RestaurantService;
import javafx.concurrent.Worker;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.util.*;

public class PendingApplicationsController {
    @FXML private VBox ApplicationCardContainer;
    @FXML private BorderPane reviewPane;
    @FXML private Label RestNameTop, managerFirstName, managerLastName, managerEmail, managerPhone;
    @FXML private Label restNameDetails, restLocation, submittedLabel, feedbackLabel, pendingCount, mapStatusLabel;
    @FXML private WebView locationView;
    @FXML private Hyperlink businessProofLink;
    @FXML private Button approveBtn, rejectBtn, refreshButton;
    @FXML private TextField searchField;
    @FXML private ScrollPane detailsScrollPane;
    private RestaurantService onboardingService = new RestaurantService(
            new RestaurantRepository(), new UserRepository());
    private final ApplicationTime time = ApplicationTime.system();
    private final List<Restaurant> applications = new ArrayList<>();
    private final Map<Long,ApplicationCardController> cards = new HashMap<>();
    private Restaurant selectedRestaurant;
    private final User admin;
    private WebEngine mapEngine;
    private Node reviewTop, reviewCenter, reviewBottom;
    private boolean mapReady, loading, saving, managerReady, confirming, decisionUncertain;
    private long loadRevision, detailRevision;

    public void setOnboardingService(RestaurantService service) {
        onboardingService = Objects.requireNonNull(service);
    }

    public PendingApplicationsController(User admin) {
        this.admin = admin;
    }

    @FXML public void initialize() {
        reviewTop = reviewPane.getTop(); reviewCenter = reviewPane.getCenter(); reviewBottom = reviewPane.getBottom();
        feedbackLabel.visibleProperty().bind(feedbackLabel.textProperty().isNotEmpty());
        feedbackLabel.managedProperty().bind(feedbackLabel.visibleProperty());
        searchField.textProperty().addListener((o,a,b) -> renderApplications());
        showPlaceholder("Select an application", "Choose a restaurant from the queue to review its details.");
        setupMapViewer();
        loadApplications();
    }

    private boolean currentSession() {
        return UserSession.getInstance().isCurrentUser(admin);
    }

    protected void setupMapViewer() {
        mapEngine = locationView.getEngine();
        var mapUrl = getClass().getResource("/com/example/smartfooddeliverysystem/map/map-viewer.html");
        if (mapUrl == null) { mapStatusLabel.setText("Map unavailable."); return; }
        mapEngine.getLoadWorker().stateProperty().addListener((o,a,state) -> {
            if (state == Worker.State.SUCCEEDED) {
                mapReady = true; mapStatusLabel.setText("");
                if (selectedRestaurant != null) showLocationOnMap(selectedRestaurant);
            } else if (state == Worker.State.FAILED) {
                mapReady = false; mapStatusLabel.setText("Map could not load. The address is shown above.");
            }
        });
        mapEngine.load(mapUrl.toExternalForm());
    }

    @FXML private void refreshAction() { if (!saving && !confirming) loadApplications(); }

    private void loadApplications() {
        if (loading || saving) return;
        loading = true; long revision = ++loadRevision; controls();
        feedbackLabel.setText("Loading applications…");
        UiTasks.run(onboardingService::getPendingApplications, pending -> {
            if (!currentSession() || revision != loadRevision) return;
            loading = false; decisionUncertain = false;
            Long selectedId = selectedRestaurant == null ? null : selectedRestaurant.getId();
            applications.clear(); applications.addAll(pending);
            selectedRestaurant = null; managerReady = false; detailRevision++;
            feedbackLabel.setText("");
            renderApplications();
            Restaurant restored = applications.stream().filter(r -> Objects.equals(r.getId(), selectedId)).findFirst().orElse(null);
            if (restored != null && matches(restored)) showDetails(restored);
            else showPlaceholder(applications.isEmpty() ? "No pending applications" : "Select an application",
                    applications.isEmpty() ? "New applications will appear here when submitted." : "Choose a restaurant from the queue to review its details.");
            controls();
        }, error -> {
            if (!currentSession() || revision != loadRevision) return;
            loading = false; controls();
            feedbackLabel.setText("Could not refresh applications. Check the connection and try Refresh again.");
            if (applications.isEmpty()) showPlaceholder("Applications unavailable", "Use Refresh to retry loading the queue.");
        });
    }

    private boolean matches(Restaurant restaurant) {
        return restaurant.getName().toLowerCase(Locale.ROOT).contains(searchField.getText().trim().toLowerCase(Locale.ROOT));
    }

    private void renderApplications() {
        ApplicationCardContainer.getChildren().clear(); cards.clear();
        pendingCount.setText(applications.size() + (applications.size() == 1 ? " application" : " applications"));
        try {
            for (Restaurant restaurant : applications) {
                if (!matches(restaurant)) continue;
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/ApplicationCard.fxml"));
                Parent card = loader.load();
                ApplicationCardController controller = loader.getController();
                controller.setTime(time); controller.setRestaurant(restaurant);
                controller.setOnCardClicked(r -> { if (!saving && !loading && !confirming) showDetails(r); });
                controller.setSelected(selectedRestaurant != null && Objects.equals(selectedRestaurant.getId(), restaurant.getId()));
                cards.put(restaurant.getId(),controller); ApplicationCardContainer.getChildren().add(card);
            }
        } catch (IOException error) {
            feedbackLabel.setText("Could not display an application card. Try Refresh again.");
        }
        if (ApplicationCardContainer.getChildren().isEmpty() && !loading) {
            Label label = new Label(applications.isEmpty() ? "No applications to review." : "No restaurants match your search.");
            label.setWrapText(true); label.getStyleClass().add("muted"); ApplicationCardContainer.getChildren().add(label);
        }
        if (selectedRestaurant != null && !matches(selectedRestaurant)) {
            showPlaceholder("Select an application", "Choose a matching restaurant from the queue.");
        }
    }

    private void showDetails(Restaurant restaurant) {
        selectedRestaurant = restaurant; managerReady = false; long revision = ++detailRevision;
        reviewPane.setTop(reviewTop); reviewPane.setCenter(reviewCenter); reviewPane.setBottom(reviewBottom);
        RestNameTop.setText(restaurant.getName()); restNameDetails.setText(restaurant.getName());
        restLocation.setText(ApplicationCardController.location(restaurant));
        submittedLabel.setText("Submitted " + new TimeDisplay(time).orderDate(restaurant.getCreatedAt()) + " · " + time.zone());
        managerFirstName.setText("Loading…"); managerLastName.setText("—"); managerEmail.setText("—"); managerPhone.setText("—");
        businessProofLink.setVisited(false); detailsScrollPane.setVvalue(0);
        cards.forEach((id,card) -> card.setSelected(Objects.equals(id,restaurant.getId())));
        if (mapReady) showLocationOnMap(restaurant);
        controls();
        UiTasks.run(() -> onboardingService.getManagerForRestaurant(restaurant), manager -> {
            if (!currentSession() || revision != detailRevision) return;
            if (manager.isPresent()) {
                User user = manager.get(); String name = user.getFullName() == null ? "" : user.getFullName().trim();
                String[] parts = name.split("\\s+",2);
                managerFirstName.setText(value(parts[0])); managerLastName.setText(parts.length > 1 ? value(parts[1]) : "—");
                managerEmail.setText(value(user.getEmail())); managerPhone.setText(value(user.getPhoneNumber()));
                managerReady = true;
            } else {
                managerFirstName.setText("Unavailable");
                feedbackLabel.setText("This application's manager record is missing. Refresh before deciding.");
            }
            controls();
        }, error -> {
            if (!currentSession() || revision != detailRevision) return;
            managerFirstName.setText("Unavailable"); managerReady = false; controls();
            feedbackLabel.setText("Could not load manager details. Refresh before deciding.");
        });
    }

    private String value(String text) { return text == null || text.isBlank() ? "—" : text; }

    private void showLocationOnMap(Restaurant restaurant) {
        try {
            mapEngine.executeScript("showLocation(" + restaurant.getLatitude() + "," + restaurant.getLongitude() + ")");
            mapStatusLabel.setText("");
        } catch (RuntimeException error) { mapStatusLabel.setText("Map unavailable. The address is shown above."); }
    }

    @FXML private void businessProofAction() {
        if (selectedRestaurant == null || saving || !currentSession()) return;
        String proof = selectedRestaurant.getProofUrl();
        if (proof == null || proof.isBlank()) return;
        UiTasks.run(() -> { Desktop.getDesktop().browse(new URI(proof)); return true; },
                result -> {}, error -> { if (currentSession()) feedbackLabel.setText("Could not open the business proof document. Check the link and try again."); });
    }

    @FXML private void approveAction() { decide(true); }
    @FXML private void rejectAction() { decide(false); }

    protected boolean confirmDecision(Restaurant restaurant, boolean approve) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/ApplicationDecisionDialog.fxml"));
        Parent dialog = loader.load(); ConfirmationDialogController controller = loader.getController();
        ((Label)loader.getNamespace().get("restaurantLabel")).setText(restaurant.getName());
        controller.initializeData(approve ? "Approve this restaurant?" : "Reject this application?",
                approve ? "The restaurant will be approved and removed from the pending queue."
                        : "The application will be rejected. The restaurant will not be approved.",
                approve ? "Approve application" : "Reject application", () -> {});
        Button confirm = (Button)loader.getNamespace().get("submitButton");
        confirm.getStyleClass().removeAll("primary-button", "reject-solid");
        confirm.getStyleClass().add(approve ? "primary-button" : "reject-solid");
        ModalDialogs.create(approveBtn,dialog,approve ? "Approve application" : "Reject application",() -> false).showAndWait();
        return controller.isConfirmed();
    }

    private void decide(boolean approve) {
        if (selectedRestaurant == null || !managerReady || decisionUncertain || saving || loading || confirming || !currentSession()) return;
        Restaurant restaurant = selectedRestaurant;
        confirming = true; controls();
        try {
            if (!confirmDecision(restaurant,approve)) return;
        } catch (IOException error) {
            feedbackLabel.setText("Could not open the confirmation. No decision was submitted."); return;
        } finally { confirming = false; controls(); }
        if (!currentSession()) return;
        saving = true; controls(); feedbackLabel.setText("Saving application decision…");
        UiTasks.run(() -> {
            if (approve) onboardingService.approveApplication(restaurant.getId());
            else onboardingService.rejectApplication(restaurant.getId());
            return true;
        }, result -> {
            if (!currentSession()) return;
            saving = false; applications.removeIf(r -> Objects.equals(r.getId(),restaurant.getId()));
            showPlaceholder(applications.isEmpty() ? "No pending applications" : "Select an application",
                    applications.isEmpty() ? "New applications will appear here when submitted." : "Choose the next restaurant to review.");
            renderApplications(); controls(); feedbackLabel.setText(restaurant.getName() + (approve ? " was approved." : " was rejected."));
        }, error -> {
            if (!currentSession()) return;
            saving = false; managerReady = false; decisionUncertain = true; controls();
            feedbackLabel.setText("Could not confirm the saved result. Refresh the queue before trying again.");
        });
    }

    private void showPlaceholder(String title, String message) {
        selectedRestaurant = null; managerReady = false; detailRevision++;
        VBox placeholder = new VBox(12); placeholder.setAlignment(Pos.CENTER); placeholder.setStyle("-fx-padding:32;");
        Label heading = new Label(title); heading.getStyleClass().add("section-title");
        Label body = new Label(message); body.setWrapText(true); body.getStyleClass().add("muted");
        placeholder.getChildren().addAll(heading,body);
        reviewPane.setTop(null); reviewPane.setCenter(placeholder); reviewPane.setBottom(null);
        cards.values().forEach(card -> card.setSelected(false)); controls();
    }

    private void controls() {
        boolean blocked = saving || loading || confirming;
        refreshButton.setDisable(blocked); searchField.setDisable(blocked); ApplicationCardContainer.setDisable(blocked);
        approveBtn.setDisable(blocked || selectedRestaurant == null || !managerReady || decisionUncertain);
        rejectBtn.setDisable(blocked || selectedRestaurant == null || !managerReady || decisionUncertain);
        businessProofLink.setDisable(saving || selectedRestaurant == null || selectedRestaurant.getProofUrl() == null || selectedRestaurant.getProofUrl().isBlank());
    }
}
