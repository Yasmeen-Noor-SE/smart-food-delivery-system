package com.example.smartfooddeliverysystem.presentation.util;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import javafx.scene.Node;
import javafx.scene.layout.Region;
import javafx.scene.layout.TilePane;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class CustomerBrowseDisplay {
    private CustomerBrowseDisplay() { }
    public static String money(BigDecimal amount) {
        return "$"+(amount==null?BigDecimal.ZERO:amount).setScale(2,RoundingMode.HALF_UP).toPlainString();
    }
    public static String address(Restaurant restaurant) {
        String address=Stream.of(restaurant.getStreet(),restaurant.getCity()).filter(s->s!=null&&!s.isBlank()).collect(Collectors.joining(", "));
        return address.isBlank()?"Location details unavailable":address;
    }
    public static void shown(Node node,boolean value) { node.setVisible(value);node.setManaged(value); }
    public static User user() { try{return UserSession.getCurrentUser();}catch(IllegalStateException error){return null;} }
    public static boolean sameSession(User user) { return user()==user; }
    public static void responsive(TilePane tiles,double minimum,double gap) {
        tiles.widthProperty().addListener((o,a,b)->resize(tiles,minimum,gap));
    }
    public static void resize(TilePane tiles,double minimum,double gap) {
        double available=tiles.getWidth()-1;
        if(available<=0)return;
        int columns=Math.max(1,(int)((available+gap)/(minimum+gap)));
        double width=Math.floor((available-gap*(columns-1))/columns);
        tiles.setPrefColumns(columns);tiles.setPrefTileWidth(width);
        for(Node node:tiles.getChildren())if(node instanceof Region region){region.setMinWidth(0);region.setPrefWidth(width);region.setMaxWidth(width);}
    }
}
