package com.example.smartfooddeliverysystem.presentation.util;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import java.util.function.BooleanSupplier;

public final class ModalDialogs {
    private ModalDialogs() { }
    public static Stage create(Node owner, Parent content, String title, BooleanSupplier busy) {
        Stage stage=new Stage(StageStyle.TRANSPARENT);
        stage.initOwner(owner.getScene().getWindow());
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle(title);
        StackPane frame=new StackPane(content);
        frame.setStyle("-fx-padding: 22; -fx-background-color: transparent;");
        Scene scene=new Scene(frame);scene.setFill(Color.TRANSPARENT);stage.setScene(scene);
        content.applyCss();
        double width=content instanceof Region ? ((Region)content).prefWidth(-1) : 640;
        double height=Screen.getPrimary().getVisualBounds().getHeight()-100;
        if(content.prefHeight(width)+44>height) {
            ScrollPane scroll=new ScrollPane(content);scroll.setFitToWidth(true);
            scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            scroll.setPrefViewportWidth(width);scroll.setPrefViewportHeight(height-44);
            scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
            frame.getChildren().setAll(scroll);
        }
        Parent ownerRoot=owner.getScene().getRoot();
        var originalEffect=ownerRoot.getEffect();
        stage.setOnShown(e->{ColorAdjust dim=new ColorAdjust();dim.setBrightness(-.18);dim.setInput(originalEffect);ownerRoot.setEffect(dim);});
        stage.setOnHidden(e->ownerRoot.setEffect(originalEffect));
        stage.setOnCloseRequest(e->{if(busy.getAsBoolean())e.consume();});
        stage.setResizable(false);
        return stage;
    }
    public static void close(Node content) { content.getScene().getWindow().hide(); }
}
