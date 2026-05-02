package com.wifishare;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.Objects;

public class MainApp extends Application {

    @Override
    public void start(Stage primaryStage) throws IOException {
        Parent root = FXMLLoader.load(
            Objects.requireNonNull(getClass().getResource("/fxml/MainView.fxml"))
        );
        
        Scene scene = new Scene(root, 900, 700);
        scene.getStylesheets().add(
            Objects.requireNonNull(getClass().getResource("/css/style.css")).toExternalForm()
        );
        
        primaryStage.setTitle("WiFi 二维码分享工具");
        primaryStage.setScene(scene);
        primaryStage.setResizable(true);
        primaryStage.show();
    }

    @Override
    public void stop() {
        com.wifishare.db.DBUtil.closeConnection();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
