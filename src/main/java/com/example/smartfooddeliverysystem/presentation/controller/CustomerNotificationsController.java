package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.notification.Notification;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.service.NotificationService;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import java.io.IOException;
import java.time.*;
import com.example.smartfooddeliverysystem.presentation.util.TimeDisplay;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import java.util.*;
import java.util.function.LongConsumer;


public class CustomerNotificationsController {
    private static final int PAGE_SIZE = 20;
    @FXML private VBox notificationsContainer;
    @FXML private ScrollPane notificationsScrollPane;
    @FXML private Label unreadSummaryLabel;
    @FXML private Circle unreadSummaryDot;
    @FXML private Button markAllReadBtn;
    @FXML private Button loadMoreBtn;
    @FXML private Button refreshBtn;
    @FXML private Label statusMessageLabel;
    private final Map<Long, NotificationCardController> cards = new LinkedHashMap<>();
    private NotificationService service;
    private User customer;
    private LongConsumer onUnreadCountChanged;
    private LongConsumer onViewOrder;
    private Notification cursor;
    private boolean busy, hasMore;
    private long unreadCount;
    private long countVersion;
    private LocalDate lastDay;
    private TimeDisplay timeDisplay = new TimeDisplay(ApplicationTime.system());
    public void setTime(ApplicationTime time) { timeDisplay = new TimeDisplay(time); }

    @FXML public void initialize() {
        updateUnreadCount(0);
        showLoadMore(false);
        setMessage("", false);
    }
    public void initializeData(NotificationService service, User customer, LongConsumer onViewOrder) {
        this.service = Objects.requireNonNull(service);
        this.customer = Objects.requireNonNull(customer);
        this.onViewOrder = onViewOrder;
    }
    public void setOnUnreadCountChanged(LongConsumer listener) { onUnreadCountChanged = listener; }
    public boolean isBusy() { return busy; }
    public void updateUnreadCount(long count) {
        unreadCount = count;
        unreadSummaryLabel.setText(count == 0 ? "You're all caught up" : count + " unread notification" + (count == 1 ? "" : "s"));
        unreadSummaryDot.setVisible(count > 0);
        unreadSummaryDot.setManaged(count > 0);
        markAllReadBtn.setDisable(busy || count == 0);
    }
    private boolean currentSession() {
        try { return customer != null && UserSession.getInstance().getCurrentUser() == customer; }
        catch (IllegalStateException e) { return false; }
    }
    @FXML public void refresh() { loadPage(true); }
    @FXML private void handleLoadMore() { loadPage(false); }
    private record Page(List<Notification> items, long unread) { }
    private void loadPage(boolean reset) {
        if (busy || service == null || !currentSession()) return;
        Notification requestedCursor = reset ? null : cursor;
        setBusy(true);
        setMessage("Loading notifications…", false);
        UiTasks.run(() -> new Page(service.getNotificationsBefore(customer, PAGE_SIZE + 1, requestedCursor == null ? null : requestedCursor.createdAt(), requestedCursor == null ? null : requestedCursor.id()), service.countUnread(customer)), page -> {
            if (!currentSession()) return;
            if (reset) {
                cards.clear(); notificationsContainer.getChildren().clear(); lastDay = null;
                notificationsScrollPane.setVvalue(0);
            }
            hasMore = page.items().size() > PAGE_SIZE;
            int received = Math.min(PAGE_SIZE, page.items().size());
            try {
                for (Notification notification : page.items().subList(0, received)) {
                    if (!cards.containsKey(notification.id())) addCard(notification);
                }
                cursor = received == 0 ? requestedCursor : page.items().get(received - 1);
                if (cards.isEmpty()) {
                    Label empty = new Label("No notifications yet.\nOrder updates will appear here.");
                    empty.getStyleClass().add("notifications-empty");
                    notificationsContainer.getChildren().add(empty);
                }
                setMessage("", false);
            } catch (IOException e) { setMessage("Could not display notifications. Please refresh and try again.", true); }
            setBusy(false);
            showLoadMore(hasMore);
            publishUnreadCount(page.unread());
        }, error -> {
            if (!currentSession()) return;
            setBusy(false);
            setMessage("Could not load notifications. Click Refresh to try again.", true);
        });
    }
    private void addCard(Notification notification) throws IOException {
        LocalDate day = timeDisplay.day(notification.createdAt());
        if (!day.equals(lastDay)) {
            Label heading = new Label(timeDisplay.dayHeading(notification.createdAt()));
            heading.getStyleClass().add("notifications-day");
            notificationsContainer.getChildren().add(heading);
            lastDay = day;
        }
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/NotificationCard.fxml"));
        VBox card = loader.load();
        NotificationCardController controller = loader.getController();
        String status = notification.type().name().replaceFirst("^ORDER_", "").replace('_', ' ');
        controller.setData(notification.title(), notification.message(), timeDisplay.notificationTime(notification.createdAt()), status,
                notification.relatedOrderId(), notification.isRead(),
                () -> markRead(notification, controller, false), () -> markRead(notification, controller, true));
        cards.put(notification.id(), controller);
        notificationsContainer.getChildren().add(card);
    }
    private void markRead(Notification notification, NotificationCardController card, boolean openOrder) {
        if (busy || !currentSession()) return;
        if (card.isRead()) { if (openOrder) viewOrder(notification); return; }
        setBusy(true);
        UiTasks.run(() -> service.markAsRead(customer, notification.id()), owned -> {
            if (!currentSession()) return;
            setBusy(false);
            if (!owned) { setMessage("This notification is no longer available. Please refresh.", true); return; }
            card.setRead(true);
            setMessage("", false);
            refreshUnreadCount();
            if (openOrder) viewOrder(notification);
        }, error -> {
            if (!currentSession()) return;
            setBusy(false);
            setMessage("Could not mark the notification as read. Please try again.", true);
        });
    }
    private void viewOrder(Notification notification) {
        if (notification.relatedOrderId() != null && onViewOrder != null) onViewOrder.accept(notification.relatedOrderId());
    }
    @FXML private void handleMarkAllAsRead() {
        if (busy || !currentSession()) return;
        setBusy(true);
        UiTasks.run(() -> service.markAllAsRead(customer), changed -> {
            if (!currentSession()) return;
            cards.values().forEach(card -> card.setRead(true));
            setBusy(false);
            setMessage("", false);
            refreshUnreadCount();
        }, error -> {
            if (!currentSession()) return;
            setBusy(false);
            setMessage("Could not mark notifications as read. Please try again.", true);
        });
    }
    private void refreshUnreadCount() {
        long version = ++countVersion;
        UiTasks.run(() -> service.countUnread(customer), count -> {
            if (version == countVersion && currentSession()) publishUnreadCount(count);
        }, error -> {
            if (version == countVersion && currentSession()) setMessage("Read changes were saved, but the unread count could not refresh.", true);
        });
    }
    private void publishUnreadCount(long count) {
        updateUnreadCount(count);
        if (onUnreadCountChanged != null) onUnreadCountChanged.accept(count);
    }
    private void setBusy(boolean busy) {
        this.busy = busy;
        if (busy) countVersion++;
        notificationsContainer.setDisable(busy);
        refreshBtn.setDisable(busy);
        loadMoreBtn.setDisable(busy);
        markAllReadBtn.setDisable(busy || unreadCount == 0);
    }
    private void showLoadMore(boolean show) { loadMoreBtn.setVisible(show); loadMoreBtn.setManaged(show); }
    private void setMessage(String text, boolean error) {
        statusMessageLabel.setText(text);
        statusMessageLabel.setVisible(!text.isEmpty());
        statusMessageLabel.setManaged(!text.isEmpty());
        statusMessageLabel.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("error"), error);
    }
}
