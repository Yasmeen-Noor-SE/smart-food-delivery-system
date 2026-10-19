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
        return create(owner,content,title,busy,false,false);
    }
    public static Stage createScrollable(Node owner, Parent content, String title, BooleanSupplier busy) {
        return create(owner,content,title,busy,true,false);
    }
    public static Stage createAdaptive(Node owner, Parent content, String title, BooleanSupplier busy) {
        return create(owner,content,title,busy,true,true);
    }
    private static Stage create(Node owner, Parent content, String title, BooleanSupplier busy, boolean alwaysScroll, boolean adaptive) {
        Stage stage=new Stage(StageStyle.TRANSPARENT);
        stage.initOwner(owner.getScene().getWindow());
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle(title);
        StackPane frame=new StackPane(content);
        frame.setStyle("-fx-padding: 22; -fx-background-color: transparent;");
        Scene scene=new Scene(frame);scene.setFill(Color.TRANSPARENT);stage.setScene(scene);
        scene.getStylesheets().add(ModalDialogs.class.getResource("/styleSheets/ModalDialogs.css").toExternalForm());
        content.applyCss();
        double width=content instanceof Region ? ((Region)content).prefWidth(-1) : 640;
        var ownerWindow=owner.getScene().getWindow();
        var screens=Screen.getScreensForRectangle(ownerWindow.getX(),ownerWindow.getY(),ownerWindow.getWidth(),ownerWindow.getHeight());
        var bounds=(screens.isEmpty()?Screen.getPrimary():screens.get(0)).getVisualBounds();
        width=Math.min(width,bounds.getWidth()-88);
        double height=bounds.getHeight()-80;
        Runnable[] resize={()->{}};
        if(alwaysScroll || content.prefHeight(width)+44>height) {
            ScrollPane scroll=new ScrollPane(content);scroll.setFitToWidth(true);
            scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
            if(content instanceof Region region) region.setMinHeight(Region.USE_PREF_SIZE);
            scroll.setPrefViewportWidth(width);scroll.setPrefViewportHeight(height-44);
            scroll.getStyleClass().add("modal-scroll-pane");
            if(adaptive) {
                final double viewportWidth=width;
                scroll.setPrefViewportHeight(Math.min(Math.ceil(content.prefHeight(width)),height-44));
                java.util.concurrent.atomic.AtomicBoolean queued=new java.util.concurrent.atomic.AtomicBoolean();
                resize[0]=()->{
                    if(!stage.isShowing())return;
                    content.applyCss();
                    double wanted=Math.min(Math.ceil(content.prefHeight(viewportWidth)),height-44);
                    if(Math.abs(scroll.getPrefViewportHeight()-wanted)>.5) {
                        scroll.setPrefViewportHeight(wanted);stage.sizeToScene();
                        stage.setX(Math.max(bounds.getMinX(),Math.min(stage.getX(),bounds.getMaxX()-stage.getWidth())));
                        stage.setY(Math.max(bounds.getMinY(),Math.min(stage.getY(),bounds.getMaxY()-stage.getHeight())));
                    }
                };
                javafx.beans.InvalidationListener schedule=observable->{
                    if(stage.isShowing() && queued.compareAndSet(false,true))javafx.application.Platform.runLater(()->{queued.set(false);resize[0].run();});
                };
                content.needsLayoutProperty().addListener(schedule);
                content.layoutBoundsProperty().addListener(schedule);
            }
            frame.getChildren().setAll(scroll);
        }
        Parent ownerRoot=owner.getScene().getRoot();
        var originalEffect=ownerRoot.getEffect();
        stage.setOnShown(e->{
            resize[0].run();
            stage.setX(Math.max(bounds.getMinX(),Math.min(stage.getX(),bounds.getMaxX()-stage.getWidth())));
            stage.setY(Math.max(bounds.getMinY(),Math.min(stage.getY(),bounds.getMaxY()-stage.getHeight())));
            ColorAdjust dim=new ColorAdjust();dim.setBrightness(-.18);dim.setInput(originalEffect);ownerRoot.setEffect(dim);});
        stage.setOnHidden(e->ownerRoot.setEffect(originalEffect));
        stage.setOnCloseRequest(e->{if(busy.getAsBoolean())e.consume();});
        stage.setResizable(false);
        return stage;
    }
    public static void close(Node content) { content.getScene().getWindow().hide(); }
}
