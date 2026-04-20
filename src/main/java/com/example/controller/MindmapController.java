package com.example.controller;

import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import javafx.scene.paint.Color;
import javafx.scene.Group;
import java.util.*;

public class MindmapController {

    @FXML
    private ComboBox<String> layoutCombo;
    
    @FXML
    private Pane mindMapCanvas;
    
    private MindMapModel mindMapData;
    
    @FXML
    public void initialize() {
        // 初始化布局選擇器
        layoutCombo.getItems().addAll("思維導圖", "組織架構圖", "時間軸", "魚骨圖");
        layoutCombo.setValue("思維導圖");
        
        // 監聽布局切換
        layoutCombo.setOnAction(e -> switchLayout(layoutCombo.getValue()));
    }
    
    /**
     * 初始化思維導圖數據
     */
    public void initData(String jsonData) {
        // 解析JSON數據（這裡需要根據你的AI返回格式來實現）
        this.mindMapData = parseMindMapData(jsonData);
        
        // 繪製思維導圖
        drawMindMap();
    }
    
    /**
     * 解析AI返回的JSON數據
     */
    private MindMapModel parseMindMapData(String jsonData) {
        // TODO: 根據實際的AI返回格式解析JSON
        // 這裡先創建一個示例數據
        MindMapModel model = new MindMapModel();
        model.setCentralTopic("AI思維導圖");
        
        List<MindMapNode> children = new ArrayList<>();
        children.add(new MindMapNode("分支1", Arrays.asList(
            new MindMapNode("子節點1-1"),
            new MindMapNode("子節點1-2")
        )));
        children.add(new MindMapNode("分支2", Arrays.asList(
            new MindMapNode("子節點2-1"),
            new MindMapNode("子節點2-2")
        )));
        
        model.setChildren(children);
        return model;
    }
    
    /**
     * 繪製思維導圖
     */
    private void drawMindMap() {
        mindMapCanvas.getChildren().clear();
        
        if (mindMapData == null) return;
        
        // 中心位置
        double centerX = mindMapCanvas.getPrefWidth() / 2;
        double centerY = mindMapCanvas.getPrefHeight() / 2;
        
        // 繪製中心主題
        drawNode(centerX, centerY, mindMapData.getCentralTopic(), true);
        
        // 繪製分支
        List<MindMapNode> children = mindMapData.getChildren();
        if (children != null) {
            double angleStep = 360.0 / children.size();
            double radius = 150;
            
            for (int i = 0; i < children.size(); i++) {
                MindMapNode child = children.get(i);
                double angle = Math.toRadians(i * angleStep);
                double x = centerX + radius * Math.cos(angle);
                double y = centerY + radius * Math.sin(angle);
                
                // 繪製連線
                drawConnection(centerX, centerY, x, y);
                
                // 繪製分支節點
                drawNode(x, y, child.getTitle(), false);
                
                // 繪製子節點
                drawChildNodes(x, y, child.getChildren(), angle);
            }
        }
    }
    
    /**
     * 繪製節點
     */
    private void drawNode(double x, double y, String text, boolean isCentral) {
        // 創建節點背景
        Rectangle rect = new Rectangle();
        rect.setX(x - (isCentral ? 60 : 40));
        rect.setY(y - 15);
        rect.setWidth(isCentral ? 120 : 80);
        rect.setHeight(30);
        rect.setArcWidth(15);
        rect.setArcHeight(15);
        
        // 設置樣式
        if (isCentral) {
            rect.setFill(Color.web("#6B73FF"));
            rect.setStroke(Color.web("#000DFF"));
        } else {
            rect.setFill(Color.web("#E8F0FF"));
            rect.setStroke(Color.web("#6B73FF"));
        }
        rect.setStrokeWidth(1);
        
        // 創建文本
        Text textNode = new Text(x - (isCentral ? 35 : 20), y + 5, text);
        textNode.setFill(isCentral ? Color.WHITE : Color.web("#333"));
        
        // 添加到畫布
        mindMapCanvas.getChildren().addAll(rect, textNode);
    }
    
    /**
     * 繪製連線
     */
    private void drawConnection(double startX, double startY, double endX, double endY) {
        Line line = new Line(startX, startY, endX, endY);
        line.setStroke(Color.web("#CCCCCC"));
        line.setStrokeWidth(1);
        mindMapCanvas.getChildren().add(line);
    }
    
    /**
     * 繪製子節點
     */
    private void drawChildNodes(double parentX, double parentY, List<MindMapNode> children, double angle) {
        if (children == null) return;
        
        double radius = 80;
        for (int i = 0; i < children.size(); i++) {
            MindMapNode child = children.get(i);
            double childAngle = angle + Math.toRadians(30 * (i - children.size()/2.0));
            double x = parentX + radius * Math.cos(childAngle) * 0.8;
            double y = parentY + radius * Math.sin(childAngle) * 0.8;
            
            drawConnection(parentX, parentY, x, y);
            drawNode(x, y, child.getTitle(), false);
        }
    }
    
    /**
     * 切換佈局
     */
    @FXML
    private void switchLayout(String layout) {
        // TODO: 根據不同佈局重新繪製
        System.out.println("切換到佈局: " + layout);
        drawMindMap(); // 重新繪製
    }
    
    /**
     * 重新生成
     */
    @FXML
    private void handleRegenerate() {
        // TODO: 重新調用AI生成
        System.out.println("重新生成思維導圖");
    }
    
    /**
     * 智能美化
     */
    @FXML
    private void handleBeautify() {
        // TODO: 美化佈局
        System.out.println("智能美化");
    }
    
    /**
     * 導出
     */
    @FXML
    private void handleExport() {
        // TODO: 導出為圖片
        System.out.println("導出思維導圖");
    }
    
    // ========== 內部數據模型類 ==========
    
    public static class MindMapModel {
        private String centralTopic;
        private List<MindMapNode> children;
        
        public String getCentralTopic() { return centralTopic; }
        public void setCentralTopic(String centralTopic) { this.centralTopic = centralTopic; }
        
        public List<MindMapNode> getChildren() { return children; }
        public void setChildren(List<MindMapNode> children) { this.children = children; }
    }
    
    public static class MindMapNode {
        private String title;
        private List<MindMapNode> children;
        
        public MindMapNode(String title) {
            this.title = title;
            this.children = new ArrayList<>();
        }
        
        public MindMapNode(String title, List<MindMapNode> children) {
            this.title = title;
            this.children = children;
        }
        
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        
        public List<MindMapNode> getChildren() { return children; }
        public void setChildren(List<MindMapNode> children) { this.children = children; }
    }
}