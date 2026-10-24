package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.util.CustomerBrowseDisplay;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.repository.MenuItemRepositoryPostgres;
import com.example.smartfooddeliverysystem.service.MenuService;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.io.IOException;
import java.util.*;
import java.util.function.BiConsumer;
import static com.example.smartfooddeliverysystem.presentation.util.CustomerBrowseDisplay.shown;

public class MenuController {
    @FXML private BorderPane menuPage;
    @FXML private TilePane menuTilePane;
    @FXML private TextField searchTextField;
    @FXML private Button refreshButton;
    @FXML private Label resultsLabel,emptyTitle,emptyMessage;
    @FXML private VBox emptyMenu;
    private MenuService service=new MenuService(new MenuItemRepositoryPostgres(),null);
    private List<MenuItem> items=List.of();
    private final List<DishCardController> cards=new ArrayList<>();
    private BiConsumer<MenuItem,Integer> changed=(item,quantity)->{};
    private java.util.function.Consumer<Boolean> availabilityChanged = available -> {};
    public void setOnAvailabilityChanged(java.util.function.Consumer<Boolean> handler){availabilityChanged=Objects.requireNonNull(handler);}
    private Restaurant restaurant;
    private User user;
    private long revision;
    private boolean loading,loaded,disposed;
    public void setMenuService(MenuService service){this.service=Objects.requireNonNull(service);}
    @FXML public void initialize(){
        user=CustomerBrowseDisplay.user();
        menuPage.sceneProperty().addListener((o,old,scene)->{if(old!=null&&scene==null){disposed=true;revision++;}});
        CustomerBrowseDisplay.responsive(menuTilePane,320,14);
        searchTextField.textProperty().addListener((o,a,b)->render());
    }
    public void loadMenuForRestaurant(Restaurant restaurant){loadMenuForRestaurant(restaurant,null);}
    public void loadMenuForRestaurant(Restaurant restaurant,BiConsumer<MenuItem,Integer> changed){
        this.restaurant=Objects.requireNonNull(restaurant);this.changed=changed==null?(item,quantity)->{}:changed;refreshAction();
    }
    @FXML private void refreshAction(){
        if(restaurant==null||disposed||loading)return;
        long version=++revision;loading=true;refreshButton.setDisable(true);shown(emptyMenu,false);resultsLabel.setText("Loading menu...");
        items=List.of();cards.clear();menuTilePane.getChildren().clear();availabilityChanged.accept(false);
        UiTasks.run(()->service.getAvailableMenuForRestaurant(restaurant.getId()),result->{
            if(!current(version))return;loading=false;loaded=true;refreshButton.setDisable(false);items=List.copyOf(result);render();availabilityChanged.accept(true);
        },error->{
            if(!current(version))return;
            loading=false;loaded=false;refreshButton.setDisable(false);items=List.of();cards.clear();menuTilePane.getChildren().clear();resultsLabel.setText("");
            boolean unavailable=error instanceof com.example.smartfooddeliverysystem.service.exception.RestaurantUnavailableException;
            emptyTitle.setText(unavailable?"Restaurant unavailable":"Could not load the menu");
            emptyMessage.setText(unavailable?error.getMessage():"Use Refresh to try again. Your basket has been kept.");
            shown(emptyMenu,true);availabilityChanged.accept(false);
        });
    }
    private boolean current(long version){return !disposed&&version==revision&&CustomerBrowseDisplay.sameSession(user);}
    private void render(){
        if(loading||!loaded)return;
        String query=searchTextField.getText().strip().toLowerCase(Locale.ROOT);
        List<MenuItem> filtered=items.stream().filter(i->(Objects.toString(i.getName(),"")+" "+Objects.toString(i.getDescription(),"")).toLowerCase(Locale.ROOT).contains(query)).collect(java.util.stream.Collectors.toList());
        menuTilePane.getChildren().clear();cards.clear();
        try{
            for(MenuItem item:filtered){FXMLLoader loader=new FXMLLoader(getClass().getResource("/views/DishCard.fxml"));Parent card=loader.load();DishCardController controller=loader.getController();controller.setData(item,(dish,quantity)->{refreshQuantities();changed.accept(dish,quantity);});cards.add(controller);menuTilePane.getChildren().add(card);}
            resultsLabel.setText(filtered.size()+(filtered.size()==1?" dish":" dishes"));
            emptyTitle.setText(query.isBlank()?"No dishes available right now":"No dishes found");emptyMessage.setText(query.isBlank()?"Check back soon or refresh the menu.":"Try another dish or ingredient.");shown(emptyMenu,filtered.isEmpty());CustomerBrowseDisplay.resize(menuTilePane,320,14);
        }catch(IOException error){emptyTitle.setText("Could not display the menu");emptyMessage.setText("Use Refresh to try again.");shown(emptyMenu,true);}
    }
    public void refreshQuantities(){cards.forEach(DishCardController::refreshQuantity);}
    public void resetAllQuantities(){refreshQuantities();}
}
