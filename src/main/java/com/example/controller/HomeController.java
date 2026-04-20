package com.example.controller;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.concurrent.WorkerStateEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import lombok.extern.slf4j.Slf4j;

import com.example.App;
import com.example.menu.AppPage;
import com.example.service.ApiService;
import com.example.util.DialogManager;
import com.example.util.UserSession;
import com.example.ai.AIService;
import com.example.cache.PageCache;
import com.example.cache.MenuCache;
import com.example.factory.MenuItemFactory;
import com.example.factory.ContentLoaderFactory;

import io.swagger.client.ApiException;
import io.swagger.client.api.DefaultApi;
import io.swagger.client.model.MenuDTO;
import io.swagger.client.model.ServiceResultListMenuDTO;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * 主页控制器
 * 负责管理应用主界面的菜单、内容区域和用户交互
 */
@Slf4j
public class HomeController {

    // ==================== FXML 注入组件 ====================
    @FXML
    private Label welcomeLabel;
    @FXML
    private Label usernameLabel1;
    @FXML
    private Label usernameLabel2;
    @FXML
    private TextField aiPromptField;
    @FXML
    private Button aiGenerateBtn;
    @FXML
    private Button aiUploadBtn;
    @FXML
    private StackPane contentArea;
    @FXML
    private VBox menuItemsContainer;
    @FXML
    private ProgressIndicator contentLoadingIndicator;
    @FXML
    private VBox contentPlaceholder;

    // 备用菜单按钮（用于降级方案）
    @FXML
    private Button feedButton;
    @FXML
    private Button albumButton;
    @FXML
    private Button journalButton;
    @FXML
    private Button mindmapsButton;
    @FXML
    private Button quickgenButton;
    @FXML
    private Button templatesButton;
    @FXML
    private Button settingsButton;
    @FXML
    private Button helpButton;

    // ==================== 依赖 ====================
    private DialogManager dialogManager;
    private PageCache pageCache;
    private MenuCache menuCache;
    private MenuItemFactory menuItemFactory;
    private ContentLoaderFactory contentLoaderFactory;

    // 状态管理
    private MenuDTO currentSelectedMenu;
    private Button currentSelectedButton;

    // ==================== 初始化方法 ====================

    @FXML
    public void initialize() {
        initializeDependencies();
        setupUserInfo();
        loadMenuData();
        setupDefaultContent();
    }

    /**
     * 初始化依赖组件
     */
    private void initializeDependencies() {
        this.dialogManager = DialogManager.getInstance();
        this.pageCache = PageCache.getInstance();
        this.menuCache = MenuCache.getInstance();
        this.menuItemFactory = new MenuItemFactory();
        this.contentLoaderFactory = new ContentLoaderFactory(this);
    }

    /**
     * 设置用户信息
     */
    private void setupUserInfo() {
        String username = UserSession.getUsername();
        Platform.runLater(() -> {
            usernameLabel1.setText(username);
            usernameLabel2.setText(username);
            welcomeLabel.setText("欢迎回来，");
        });
    }

    /**
     * 设置默认内容
     */
    private void setupDefaultContent() {
        loadPage("dynamic");
    }

    // ==================== 菜单加载逻辑 ====================

    /**
     * 从后端加载菜单数据
     */
    private void loadMenuData() {
        try {
            ApiService.getInstance().callAsync(
                    this::fetchMenuData,
                    this::handleMenuSuccess,
                    this::handleMenuError,
                    this::showLoading);
        } catch (Exception e) {
            log.error("加载菜单失败", e);
            dialogManager.showError(500, "加载菜单失败，使用默认菜单");
        }
    }

    /**
     * 获取菜单数据
     */
    private ServiceResultListMenuDTO fetchMenuData() throws ApiException {
        DefaultApi api = ApiService.getInstance().getApi(DefaultApi.class);
        return api.findByMenu();
    }

    /**
     * 处理菜单加载成功
     */
    private void handleMenuSuccess(ServiceResultListMenuDTO result) {
        Platform.runLater(() -> {
            if (isValidMenuResult(result)) {
                renderMenuTree(result.getData());
                // 菜单加载成功后，高亮第一个菜单项
                highlightFirstMenuItem();
            } else {
                log.warn("菜单数据无效，使用默认菜单");
            }
        });
    }

    /**
     * 处理菜单加载错误
     */
    private void handleMenuError(Throwable error) {
        log.error("菜单加载失败", error);
        Platform.runLater(() -> {
            dialogManager.showError(404, "加载菜单失败，使用默认菜单");
        });
    }

    /**
     * 验证菜单结果是否有效
     */
    private boolean isValidMenuResult(ServiceResultListMenuDTO result) {
        return result != null &&
                Boolean.TRUE.equals(result.getSuccess()) &&
                result.getData() != null &&
                !result.getData().isEmpty();
    }

    /**
     * 高亮第一个菜单项
     */
    private void highlightFirstMenuItem() {
        for (Node node : menuItemsContainer.getChildren()) {
            if (node instanceof Button) {
                Button button = (Button) node;
                Object userData = button.getUserData();
                if (userData instanceof MenuDTO) {
                    highlightButton(button);
                    handleMenuClick((MenuDTO) userData);
                    break;
                }
            }
        }
    }

    /**
     * 渲染菜单树
     */
    private void renderMenuTree(List<MenuDTO> menuList) {
        menuItemsContainer.getChildren().clear();

        menuList.forEach(menu -> {
            if (hasChildren(menu)) {
                renderCategoryMenu(menu);
            } else {
                renderSingleMenu(menu);
            }
        });
    }

    /**
     * 渲染分类菜单（带子菜单）
     */
    private void renderCategoryMenu(MenuDTO category) {
        // 添加分类标题
        Node categoryLabel = menuItemFactory.createCategoryLabel(category);
        menuItemsContainer.getChildren().add(categoryLabel);

        // 渲染子菜单
        renderSubMenus(category.getChildren(), 0);

        // 添加分隔线
        addSeparator();
    }

    /**
     * 渲染单个菜单
     */
    private void renderSingleMenu(MenuDTO menu) {
        Button menuButton = menuItemFactory.createMenuItem(menu, 0);
        menuButton.setOnAction(e -> handleMenuClick(menu));
        menuItemsContainer.getChildren().add(menuButton);
    }

    /**
     * 渲染子菜单（递归）
     */
    private void renderSubMenus(List<MenuDTO> menus, int level) {
        menus.forEach(menu -> {
            Button menuButton = menuItemFactory.createMenuItem(menu, level);
            menuButton.setOnAction(e -> handleMenuClick(menu));
            menuItemsContainer.getChildren().add(menuButton);

            if (hasChildren(menu)) {
                renderSubMenus(menu.getChildren(), level + 1);
            }
        });
    }

    /**
     * 添加分隔线
     */
    private void addSeparator() {
        Separator separator = new Separator();
        separator.setStyle("-fx-padding: 10 0");
        menuItemsContainer.getChildren().add(separator);
    }

    /**
     * 判断菜单是否有子菜单
     */
    private boolean hasChildren(MenuDTO menu) {
        return menu.getChildren() != null && !menu.getChildren().isEmpty();
    }

    // ==================== 统一按钮样式管理 ====================

    /**
     * 应用默认按钮样式
     */
    private void applyDefaultButtonStyle(Button button) {
        String baseStyle = "-fx-background-color: transparent; -fx-alignment: CENTER_LEFT; " +
                "-fx-font-size: 14; -fx-text-fill: #333; -fx-padding: 10 15; " +
                "-fx-background-radius: 10; -fx-cursor: hand;";
        button.setStyle(baseStyle);

        button.setOnMouseEntered(e -> {
            if (currentSelectedButton != button) {
                button.setStyle("-fx-background-color: #f5f5f5; " + baseStyle);
            }
        });

        button.setOnMouseExited(e -> {
            if (currentSelectedButton != button) {
                button.setStyle(baseStyle);
            }
        });
    }

    /**
     * 应用动态菜单样式（带缩进）
     */
    private void applyDynamicMenuStyle(Button button) {
        String padding = extractPadding(button.getStyle());
        String baseStyle = String.format(
                "-fx-background-color: transparent; " +
                        "-fx-alignment: CENTER_LEFT; " +
                        "-fx-font-size: 14; " +
                        "-fx-text-fill: #333; " +
                        "-fx-padding: %s; " +
                        "-fx-background-radius: 10; " +
                        "-fx-cursor: hand;",
                padding != null ? padding : "8 15");
        button.setStyle(baseStyle);

        // 悬停效果
        button.setOnMouseEntered(e -> {
            if (currentSelectedButton != button) {
                button.setStyle("-fx-background-color: #f5f5f5; " + baseStyle);
            }
        });

        button.setOnMouseExited(e -> {
            if (currentSelectedButton != button) {
                button.setStyle(baseStyle);
            }
        });
    }

    /**
     * 应用高亮样式
     */
    private void applyHighlightStyle(Button button) {
        if (button == null)
            return;

        String padding = extractPadding(button.getStyle());
        button.setStyle(String.format(
                "-fx-background-color: #e8f0ff; " +
                        "-fx-alignment: CENTER_LEFT; " +
                        "-fx-font-size: 14; " +
                        "-fx-text-fill: #6B73FF; " +
                        "-fx-font-weight: bold; " +
                        "-fx-padding: %s; " +
                        "-fx-background-radius: 10; " +
                        "-fx-cursor: hand;",
                padding != null ? padding : "8 15"));
    }

    /**
     * 统一高亮按钮
     */
    private void highlightButton(Button selectedButton) {
        if (selectedButton == null)
            return;

        // 清除之前的高亮
        if (currentSelectedButton != null && currentSelectedButton != selectedButton) {
            resetButtonStyle(currentSelectedButton);
        }

        // 高亮新按钮
        applyHighlightStyle(selectedButton);
        currentSelectedButton = selectedButton;
    }

    /**
     * 重置按钮样式
     */
    private void resetButtonStyle(Button button) {
        if (button == null)
            return;

        Object userData = button.getUserData();
        if (userData instanceof MenuDTO) {
            applyDynamicMenuStyle(button);
        } else {
            applyDefaultButtonStyle(button);
        }
    }

    /**
     * 提取按钮的 padding 值
     */
    private String extractPadding(String style) {
        if (style == null)
            return "8 15";

        return Optional.ofNullable(style)
                .map(s -> s.split("-fx-padding:"))
                .filter(parts -> parts.length > 1)
                .map(parts -> parts[1].split(";")[0].trim())
                .orElse("8 15");
    }

    // ==================== 菜单交互逻辑 ====================

    /**
     * 处理菜单点击
     */
    @FXML
    private void handleMenuClick(MenuDTO menu) {
        if (menu == null)
            return;

        currentSelectedMenu = menu;

        // 找到对应的按钮并高亮
        Button targetButton = findButtonByMenu(menu);
        if (targetButton != null) {
            highlightButton(targetButton);
        }

        loadContentForMenu(menu);
    }

    /**
     * 根据 MenuDTO 查找对应的按钮
     */
    private Button findButtonByMenu(MenuDTO menu) {
        for (Node node : menuItemsContainer.getChildren()) {
            if (node instanceof Button) {
                Button button = (Button) node;
                Object userData = button.getUserData();
                if (userData instanceof MenuDTO) {
                    MenuDTO menuDTO = (MenuDTO) userData;
                    if (menuDTO.getId() != null && menuDTO.getId().equals(menu.getId())) {
                        return button;
                    }
                }
            }
        }
        return null;
    }

    // ==================== 内容加载逻辑 ====================

    /**
     * 加载菜单对应的内容
     */
    private void loadContentForMenu(MenuDTO menu) {
        showContentLoading(true);

        Task<Node> loadTask = new Task<>() {
            @Override
            protected Node call() {
                return contentLoaderFactory.loadContent(menu);
            }
        };

        loadTask.setOnSucceeded(event -> {
            Node content = loadTask.getValue();
            updateContentArea(content);
            showContentLoading(false);
        });

        loadTask.setOnFailed(event -> {
            log.error("内容加载失败", loadTask.getException());
            showContentLoading(false);
            showErrorPage(menu, loadTask.getException());
        });

        new Thread(loadTask).start();
    }

    /**
     * 更新内容区域
     */
    private void updateContentArea(Node content) {
        Platform.runLater(() -> {
            contentArea.getChildren().clear();
            contentArea.getChildren().add(content);
        });
    }

    /**
     * 显示/隐藏内容加载指示器
     */
    private void showContentLoading(boolean show) {
        Platform.runLater(() -> {
            if (contentLoadingIndicator != null) {
                contentLoadingIndicator.setVisible(show);
            }
            if (contentPlaceholder != null) {
                contentPlaceholder.setVisible(!show);
            }
        });
    }

    /**
     * 显示错误页面
     */
    private void showErrorPage(MenuDTO menu, Throwable exception) {
        VBox errorBox = createErrorPage(menu, exception);
        Platform.runLater(() -> {
            contentArea.getChildren().clear();
            contentArea.getChildren().add(errorBox);
        });
    }

    /**
     * 创建错误页面
     */
    private VBox createErrorPage(MenuDTO menu, Throwable exception) {
        VBox container = new VBox(20);
        container.setAlignment(Pos.CENTER);
        container.setStyle("-fx-padding: 40;");

        Label icon = new Label("⚠️");
        icon.setStyle("-fx-font-size: 48;");

        Label title = new Label("加载失败");
        title.setStyle("-fx-font-size: 20; -fx-font-weight: bold; -fx-text-fill: #ff4444;");

        Label message = new Label("无法加载 " + menu.getTitle() + " 页面");
        message.setStyle("-fx-font-size: 14; -fx-text-fill: #999;");

        Label detail = new Label(exception != null ? exception.getMessage() : "未知错误");
        detail.setStyle("-fx-font-size: 12; -fx-text-fill: #ff8888;");
        detail.setWrapText(true);

        Button retryBtn = new Button("重试");
        retryBtn.setStyle("-fx-background-color: #6B73FF; -fx-text-fill: white; " +
                "-fx-background-radius: 20; -fx-padding: 8 20;");
        retryBtn.setOnAction(e -> loadContentForMenu(menu));

        container.getChildren().addAll(icon, title, message, detail, retryBtn);
        return container;
    }

    /**
     * 加载页面（兼容旧方法）
     */
    private void loadPage(String pageId) {
        try {
            Node page = pageCache.getOrLoad(pageId, () -> {
                String fxmlPath = "/com/example/view/" + pageId + ".fxml";
                java.net.URL resource = getClass().getResource(fxmlPath);
                if (resource == null) {
                    throw new IOException("FXML文件不存在: " + fxmlPath);
                }
                FXMLLoader loader = new FXMLLoader(resource);
                return loader.load();
            });
            updateContentArea(page);
        } catch (Exception e) {
            log.error("页面加载失败: {}", pageId, e);
            showSimpleErrorPage("页面加载失败：" + pageId);
        }
    }

    /**
     * 显示简单错误页面
     */
    private void showSimpleErrorPage(String message) {
        VBox errorBox = new VBox(10);
        errorBox.setStyle("-fx-background-color: white; -fx-padding: 50; -fx-alignment: center;");
        errorBox.getChildren().add(new Label("❌ " + message));
        updateContentArea(errorBox);
    }

    // ==================== AI 功能 ====================

    /**
     * AI 生成思维导图
     */
    @FXML
    private void handleAIGenerate() {
        String prompt = aiPromptField.getText().trim();
        if (prompt.isEmpty()) {
            dialogManager.showWarning("请输入生成主题");
            return;
        }

        showAILoading();

        Task<String> aiTask = new Task<>() {
            @Override
            protected String call() {
                return AIService.generateMindMap(prompt);
            }
        };

        aiTask.setOnSucceeded(e -> loadMindMapView(aiTask.getValue()));
        aiTask.setOnFailed(e -> handleAIFailure(e));

        new Thread(aiTask).start();
    }

    /**
     * 显示 AI 加载状态
     */
    private void showAILoading() {
        VBox loadingBox = new VBox(new Label("✨ AI正在思考中..."));
        loadingBox.setStyle("-fx-background-color: white; -fx-padding: 50; -fx-alignment: center;");
        updateContentArea(loadingBox);
    }

    /**
     * 处理 AI 生成失败
     */
    private void handleAIFailure(WorkerStateEvent e) {
        log.error("AI生成失败", e);
        dialogManager.showError(500, "AI生成失败，请稍后重试");
        loadPage("dynamic");
    }

    /**
     * 加载思维导图视图
     */
    private void loadMindMapView(String mindMapData) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/mindmap-view.fxml"));
            Node mindMapView = loader.load();
            updateContentArea(mindMapView);
        } catch (IOException e) {
            log.error("加载思维导图视图失败", e);
            dialogManager.showError(500, "无法加载思维导图视图");
        }
    }

    @FXML
    private void handleAIUpload() {
        dialogManager.showInfo("文件上传功能开发中");
    }

    // ==================== 快捷工具 ====================

    @FXML
    private void handleQuickNote() {
        VBox noteBox = createQuickNoteView();
        updateContentArea(noteBox);
    }

    /**
     * 创建快速笔记视图
     */
    private VBox createQuickNoteView() {
        VBox container = new VBox(15);
        container.setStyle("-fx-padding: 20; -fx-background-color: white; -fx-background-radius: 8;");
        container.setAlignment(Pos.TOP_CENTER);

        Label title = new Label("📝 快速笔记");
        title.setStyle("-fx-font-size: 20; -fx-font-weight: bold; -fx-text-fill: #333;");

        TextArea noteArea = new TextArea();
        noteArea.setPromptText("在这里写下你的想法...");
        noteArea.setPrefHeight(400);
        noteArea.setStyle("-fx-font-size: 14; -fx-background-radius: 8;");

        HBox buttonBox = createNoteButtonBox(noteArea);

        container.getChildren().addAll(title, noteArea, buttonBox);
        return container;
    }

    /**
     * 创建笔记按钮区域
     */
    private HBox createNoteButtonBox(TextArea noteArea) {
        HBox buttonBox = new HBox(10);
        buttonBox.setAlignment(Pos.CENTER);

        Button saveBtn = new Button("保存");
        saveBtn.setStyle("-fx-background-color: #6B73FF; -fx-text-fill: white; " +
                "-fx-background-radius: 20; -fx-padding: 8 20;");
        saveBtn.setOnAction(e -> {
            if (!noteArea.getText().trim().isEmpty()) {
                dialogManager.showSuccess("笔记已保存");
                noteArea.clear();
            } else {
                dialogManager.showWarning("请输入内容");
            }
        });

        Button cancelBtn = new Button("取消");
        cancelBtn.setStyle("-fx-background-color: #f0f0f0; -fx-text-fill: #666; " +
                "-fx-background-radius: 20; -fx-padding: 8 20;");
        cancelBtn.setOnAction(e -> {
            if (currentSelectedMenu != null) {
                loadContentForMenu(currentSelectedMenu);
            } else {
                loadPage("dynamic");
            }
        });

        buttonBox.getChildren().addAll(saveBtn, cancelBtn);
        return buttonBox;
    }

    @FXML
    private void handleAIAssistant() {
        VBox aiBox = createAIAssistantView();
        updateContentArea(aiBox);
    }

    /**
     * 创建 AI 助手视图
     */
    private VBox createAIAssistantView() {
        VBox container = new VBox(15);
        container.setStyle("-fx-padding: 20; -fx-background-color: white; -fx-background-radius: 8;");
        container.setAlignment(Pos.TOP_CENTER);

        Label title = new Label("🤖 AI助手");
        title.setStyle("-fx-font-size: 20; -fx-font-weight: bold; -fx-text-fill: #333;");

        TextArea chatArea = new TextArea();
        chatArea.setEditable(false);
        chatArea.setPrefHeight(300);
        chatArea.setStyle("-fx-font-size: 14; -fx-background-radius: 8;");
        chatArea.setText("AI助手已就绪，有什么可以帮你的吗？\n");

        HBox inputBox = createAIInputBox(chatArea);

        Button backBtn = new Button("返回");
        backBtn.setStyle("-fx-background-color: #f0f0f0; -fx-text-fill: #666; " +
                "-fx-background-radius: 20; -fx-padding: 8 20;");
        backBtn.setOnAction(e -> {
            if (currentSelectedMenu != null) {
                loadContentForMenu(currentSelectedMenu);
            } else {
                loadPage("dynamic");
            }
        });

        container.getChildren().addAll(title, chatArea, inputBox, backBtn);
        return container;
    }

    /**
     * 创建 AI 输入区域
     */
    private HBox createAIInputBox(TextArea chatArea) {
        HBox inputBox = new HBox(10);
        inputBox.setAlignment(Pos.CENTER);

        TextField inputField = new TextField();
        inputField.setPromptText("输入你的问题...");
        inputField.setPrefWidth(400);
        inputField.setStyle("-fx-font-size: 14; -fx-background-radius: 20;");

        Button sendBtn = new Button("发送");
        sendBtn.setStyle("-fx-background-color: #6B73FF; -fx-text-fill: white; " +
                "-fx-background-radius: 20; -fx-padding: 8 20;");
        sendBtn.setOnAction(e -> {
            String question = inputField.getText().trim();
            if (!question.isEmpty()) {
                chatArea.appendText("\n你: " + question + "\n");
                chatArea.appendText("AI: 这是AI助手的回复，功能开发中...\n");
                inputField.clear();
            }
        });

        inputBox.getChildren().addAll(inputField, sendBtn);
        return inputBox;
    }

    // ==================== 用户操作 ====================

    @FXML
    private void handleLogout() {
        UserSession.logout();
        App.navigateTo(AppPage.LOGIN);
    }

    // ==================== 辅助方法 ====================

    private void showLoading(boolean isLoading) {
        // 可以添加全局加载动画
    }
}