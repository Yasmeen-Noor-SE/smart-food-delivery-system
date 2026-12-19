package com.example.smartfooddeliverysystem.presentation.util;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import javafx.scene.Node;
import javafx.scene.image.ImageView;
import javafx.scene.image.Image;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.Region;
import javafx.scene.layout.TilePane;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class ViewSupport {
    private ViewSupport() { }
    public static String money(BigDecimal amount) {
        if (amount == null) {
            return "$0.00";
        }
        return "$" + amount.setScale(2, RoundingMode.HALF_UP)
                .toPlainString();
    }
    public static String address(Restaurant restaurant) {
        String address=Stream.of(restaurant.getStreet(),restaurant.getCity()).filter(s->s!=null&&!s.isBlank()).collect(Collectors.joining(", "));
        return address.isBlank()?"Location details unavailable":address;
    }
    public static void shown(Node node,boolean value) { node.setVisible(value);node.setManaged(value); }
    public static User user() { return UserSession.getInstance().findCurrentUser().orElse(null); }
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

    public static void availability(ToggleButton button, boolean available) {
        state(button, available, false);
    }

    public static void restaurant(ToggleButton button, boolean open) {
        state(button, open, true);
    }

    private static void state(ToggleButton button, boolean on, boolean restaurant) {
        button.getStyleClass().removeAll("item-available", "item-unavailable", "restaurant-open", "restaurant-closed");
        button.getStyleClass().add(restaurant ? on ? "restaurant-open" : "restaurant-closed"
                : on ? "item-available" : "item-unavailable");
        button.setSelected(on);
        button.setText(restaurant ? on ? "Open for orders" : "Closed for orders" : on ? "Available" : "Unavailable");
        button.setAccessibleText(restaurant ? on ? "Restaurant open for orders. Click to close." : "Restaurant closed for orders. Click to open."
                : on ? "Item available. Click to mark unavailable." : "Item unavailable. Click to make available.");
    }

    public static void image(ImageView view, Node placeholder, String url) {
        loadImage(view, url, ready -> placeholder.setVisible(!ready));
    }

    public static void optionalImage(ImageView view, Node frame, String url) {
        loadImage(view, url, ready -> shown(frame, ready));
    }

    private static void loadImage(ImageView view, String url, Consumer<Boolean> onReady) {
        view.setImage(null);
        onReady.accept(false);
        if (url == null || url.isBlank()) return;
        try {
            Image image = new Image(url, 360, 324, true, true, true);
            view.setImage(image);
            Runnable update = () -> {
                if (view.getImage() == image) onReady.accept(!image.isError() && image.getProgress() >= 1);
            };
            image.progressProperty().addListener(o -> update.run());
            image.errorProperty().addListener(o -> update.run());
            update.run();
        } catch (IllegalArgumentException error) {
            view.setImage(null);
        }
    }
}
