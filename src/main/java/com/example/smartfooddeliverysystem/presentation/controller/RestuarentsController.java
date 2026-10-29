package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.presentation.UserSession;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.util.ViewSupport;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;

import com.example.smartfooddeliverysystem.service.RestaurantService;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;
import static com.example.smartfooddeliverysystem.presentation.util.ViewSupport.shown;

public class RestuarentsController {
    @FXML private BorderPane homePage;
    @FXML private TilePane restaurantTilePane;
    @FXML private TextField searchTextField;
    @FXML private Button refreshButton,clearSearch,resetSearch,basketButton;
    @FXML private Label resultsLabel,statusLabel,emptyTitle,emptyMessage;
    @FXML private VBox emptyState;
    private final RestaurantService catalog;
    private List<Restaurant> restaurants=List.of();
    private Consumer<Restaurant> selected=restaurant->{};
    private User user;
    private boolean loading,loaded,disposed;
    private long revision;
    public RestuarentsController(){this(new RestaurantService(new RestaurantRepository()));}
    public RestuarentsController(RestaurantService catalog){this.catalog=Objects.requireNonNull(catalog);}
    public void setOnRestaurantSelected(Consumer<Restaurant> handler){selected=Objects.requireNonNull(handler);}
    @FXML public void initialize(){
        user=ViewSupport.user();
        homePage.sceneProperty().addListener((o,old,scene)->{if(old!=null&&scene==null){disposed=true;revision++;}});
        ViewSupport.responsive(restaurantTilePane,310,18);
        searchTextField.textProperty().addListener((o,a,b)->filterAndDisplay());
        loadAvailableRestaurants();
    }
    @FXML private void refreshAction(){loadAvailableRestaurants();}
    @FXML private void clearSearchAction(){searchTextField.clear();}
    @FXML private void resetSearchAction(){if(loaded)searchTextField.clear();else loadAvailableRestaurants();}
    @FXML private void resumeBasketAction(){
        Long id=UserSession.getInstance().getCart().getRestaurantId();
        restaurants.stream().filter(r->r.getId().equals(id)).findFirst().ifPresent(selected);
    }
    public void loadAvailableRestaurants(){
        if(loading||disposed)return;
        long version=++revision;loading=true;refreshButton.setDisable(true);shown(emptyState,false);
        statusLabel.setText("Loading restaurants...");
        UiTasks.run(catalog::getAvailableRestaurants,result->{
            if(!current(version))return;
            loading=false;loaded=true;refreshButton.setDisable(false);
            restaurants=result.stream().filter(Restaurant::isOpen).collect(java.util.stream.Collectors.toList());
            statusLabel.setText("");filterAndDisplay();
        },error->{if(!current(version))return;loading=false;loaded=false;refreshButton.setDisable(false);restaurants=List.of();restaurantTilePane.getChildren().clear();resultsLabel.setText("");statusLabel.setText("");shown(basketButton,false);emptyTitle.setText("Could not load restaurants");emptyMessage.setText("Use Refresh to try again.");resetSearch.setText("Retry");shown(resetSearch,true);shown(emptyState,true);});
    }
    private boolean current(long version){return !disposed&&version==revision&&ViewSupport.sameSession(user);}
    private void filterAndDisplay(){
        String query=searchTextField.getText().strip().toLowerCase(Locale.ROOT);
        shown(clearSearch,!query.isBlank());
        if(!loaded)return;
        List<Restaurant> filtered=restaurants.stream().filter(r->(Objects.toString(r.getName(),"")+" "+ViewSupport.address(r)).toLowerCase(Locale.ROOT).contains(query)).collect(java.util.stream.Collectors.toList());
        restaurantTilePane.getChildren().clear();
        try{
            for(Restaurant restaurant:filtered){
                FXMLLoader loader=new FXMLLoader(getClass().getResource("/views/restuarents_cards.fxml"));Parent card=loader.load();
                RestuarentCardController controller=loader.getController();controller.setData(restaurant);controller.setOnCardClicked(selected);
                restaurantTilePane.getChildren().add(card);
            }
            resultsLabel.setText(filtered.size()+(filtered.size()==1?" restaurant":" restaurants"));
            emptyTitle.setText(query.isBlank()?"No restaurants available right now":"No restaurants found");
            emptyMessage.setText(query.isBlank()?"Check back soon, or refresh to try again.":"Try another name or location.");
            resetSearch.setText("Show all restaurants");shown(resetSearch,!query.isBlank());shown(emptyState,filtered.isEmpty());
            ViewSupport.resize(restaurantTilePane,310,18);
        }catch(IOException error){statusLabel.setText("Could not display restaurants. Use Refresh to retry.");}
        Long id=UserSession.getInstance().getCart().getRestaurantId();boolean resume=restaurants.stream().anyMatch(r->r.getId().equals(id));
        shown(basketButton,resume);long count=UserSession.getInstance().getCart().getItems().stream().mapToLong(i->i.getQuantity()).sum();basketButton.setText("Your basket · "+count);
    }
}
