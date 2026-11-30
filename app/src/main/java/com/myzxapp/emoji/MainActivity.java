package com.myzxapp.emoji;

import android.content.ClipData;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.splashscreen.SplashScreen;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.sidesheet.SideSheetDialog;
import com.myzxapp.emoji.databinding.ActivityMainBinding;
import com.myzxapp.emoji.databinding.SidesheetDetachedColorBinding;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** 主活动：管理 Emoji 背景动画、侧边颜色选择器、长按刷新、双击菜单及导出分享 */
public class MainActivity extends AppCompatActivity {

    // 视图绑定 - 主界面布局
    private ActivityMainBinding activityMainBinding;
    // 视图绑定 - 侧边颜色选择器布局
    private SidesheetDetachedColorBinding sidesheetDetachedColorBinding;

    // UI组件 - 侧边滑出对话框（颜色选择器宿主）
    private SideSheetDialog sheetDialog;
    // UI组件 - SplashScreen
    private SplashScreen splashScreen;

    // 绘制组件 - Emoji 背景 Drawable，负责绘制与刷新 Emoji 图案
    private EmojiBackgroundDrawable emojiDrawable;
    // 逻辑控制器 - 颜色选择器
    private color colorPicker;

    // 状态标记 - 模糊效果开关（1=关闭，2=开启）
    private int i = 1;

    // 手势识别器 - 双击弹出侧边菜单
    private GestureDetector gestureDetector;

    // 弹出菜单
    private PopupMenu popup;

    // 关于对话框
    private MaterialAlertDialogBuilder aboutDialog;

    // 分享相关
    private Bitmap bitmap;
    private File shareDir;
    private File imageFile;
    private Uri uri;
    private Intent share;

    // 屏幕方向相关
    private int currentOrientation;
    private int requestedOrientation;
    private boolean isLandscape;
    // 屏幕方向变化时保存的新配置
    private Configuration newConfig;
    // 上一次记录的屏幕方向
    private int lastOrientation;

    // 装饰视图 - 用于设置 RenderEffect
    private View decorView;
    private TypedValue typedValue;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // 关键：必须在 super.onCreate() 之前安装 SplashScreen，否则不生效
        splashScreen = SplashScreen.installSplashScreen(this);
        // 初始化全局异常处理器，捕获所有未处理的异常
        UncaughtExceptionHandler.init(this);

        super.onCreate(savedInstanceState);

        // 初始化视图绑定
        initBindings();
        // 初始化侧边对话框
        initSideSheetDialog();
        // 初始化沉浸式状态栏 + 输入法适配
        initWindowInsets();
        // 初始化 Emoji 背景
        initEmojiBackground();
        // 初始化颜色选择器
        initColorPicker();
        // 初始化手势监听（长按刷新、双击弹菜单）
        initGestures();
    }

    /** 初始化视图绑定 */
    private void initBindings() {
        // 绑定主界面布局
        activityMainBinding = ActivityMainBinding.inflate(getLayoutInflater());
        // 绑定侧边颜色选择器布局
        sidesheetDetachedColorBinding = SidesheetDetachedColorBinding.inflate(getLayoutInflater());
        // 设置内容视图
        setContentView(activityMainBinding.getRoot());
    }

    /** 初始化侧边滑出对话框 */
    private void initSideSheetDialog() {
        // 创建侧边滑出对话框
        sheetDialog = new SideSheetDialog(this, R.style.SideSheet_Modal_Detached);
        // 设置侧边颜色选择器布局
        sheetDialog.setContentView(sidesheetDetachedColorBinding.getRoot());
        // 侧边栏关闭按钮 → 隐藏侧边栏
        sidesheetDetachedColorBinding.closeButton.setOnClickListener(v -> sheetDialog.hide());
    }

    /** 初始化沉浸式状态栏 + 输入法适配 */
    private void initWindowInsets() {
        // 由工具类统一处理
        WindowInsetsUtils.setupImmersiveWithIme(this, activityMainBinding.getRoot());
    }

    /** 初始化 Emoji 背景 Drawable 并挂载到根布局 */
    private void initEmojiBackground() {
        // 创建 Emoji 背景 Drawable
        emojiDrawable = new EmojiBackgroundDrawable(this);
        // 将 Emoji 背景挂到根布局上
        activityMainBinding.getRoot().setBackground(emojiDrawable);
    }

    /** 初始化颜色选择器，并绑定颜色变化回调 */
    private void initColorPicker() {
        // 最后一个参数是显示颜色码的 MaterialTextView
        colorPicker =
                new color(
                        sidesheetDetachedColorBinding.aColor,
                        sidesheetDetachedColorBinding.rColor,
                        sidesheetDetachedColorBinding.gColor,
                        sidesheetDetachedColorBinding.bColor,
                        sidesheetDetachedColorBinding.showColorCard);

        // 颜色变化实时同步给 emoji 背景
        colorPicker.setOnColorChangeListener(emojiDrawable::setBackgroundColor);

        // 启动颜色选择器（会初始化滑块并同步一次颜色）
        colorPicker.start();
    }

    /** 初始化手势监听：长按刷新 Emoji 布局，双击弹出侧边菜单 */
    private void initGestures() {
        // 长按根布局 → 刷新 Emoji 布局
        activityMainBinding
                .getRoot()
                .setOnLongClickListener(
                        v -> {
                            emojiDrawable.refreshLayout();
                            return true; // 消费事件
                        });

        // 双击根布局 → 弹出侧边栏颜色选择器
        gestureDetector =
                new GestureDetector(
                        this,
                        new GestureDetector.SimpleOnGestureListener() {
                            @Override
                            public boolean onDoubleTap(MotionEvent e) {
                                showImagePopupMenu(activityMainBinding.button);
                                return true;
                            }
                        });

        // 将触摸事件转发给 GestureDetector 识别手势
        activityMainBinding
                .getRoot()
                .setOnTouchListener((v, event) -> gestureDetector.onTouchEvent(event));

        activityMainBinding.button.setOnClickListener(
                v -> {
                    showImagePopupMenu(v);
                });
    }

    /** 显示图片长按弹出菜单（壁纸颜色、分享、取色、模糊） */
    private void showImagePopupMenu(View anchor) {
        // 创建弹出菜单
        popup = new PopupMenu(MainActivity.this, anchor);
        // 添加壁纸颜色菜单项
        popup.getMenu().add(0, 1, 0, getString(R.string.menu_wallpaper_color));
        // 添加分享菜单项
        popup.getMenu().add(0, 2, 0, getString(R.string.menu_share));
        // 添加取色菜单项
        popup.getMenu().add(0, 3, 0, getString(R.string.menu_pick_color));
        // 添加模糊菜单项
        popup.getMenu().add(0, 4, 0, getString(R.string.menu_RenderEffect));
        // 添加“关于”菜单项
        popup.getMenu().add(0, 5, 0, getString(R.string.menu_about));
        // 添加“报错”菜单项
        popup.getMenu().add(0, 6, 0, getString(R.string.menu_error));
        // 添加横屏控制
        popup.getMenu().add(0, 7, 0, getString(R.string.menu_screen));
        // 设置菜单项点击监听
        popup.setOnMenuItemClickListener(
                menuItem -> {
                    switch (menuItem.getItemId()) {
                        case 1:
                            emojiDrawable.setBackgroundColor(resolveColorSurface());
                            break;
                        case 2:
                            shareEmojiBackground();
                            break;
                        case 3:
                            sheetDialog.show();
                            break;
                        case 4:
                            toggleBlurEffect();
                            break;
                        case 5:
                            showAboutDialog();
                            break;
                        case 6:
                            error();
                            break;
                        case 7:
                            toggleScreen();
                            break;
                    }
                    return false;
                });
        // 显示弹出菜单
        popup.show();
    }

    /** 显示"关于"对话框（Material 风格） */
    private void showAboutDialog() {
        aboutDialog =
                new MaterialAlertDialogBuilder(this, R.style.Material_Centered_FullWidthButtons);
        aboutDialog.setTitle(R.string.menu_about);
        aboutDialog.setMessage(R.string.about);
        aboutDialog.setIcon(R.mipmap.ic_launcher);
        TextView messageView = aboutDialog.show().findViewById(android.R.id.message);
        messageView.setTextIsSelectable(true);
    }

    /** 切换窗口模糊效果（开/关） */
    private void toggleBlurEffect() {
        // 只获取一次 DecorView
        decorView = getWindow().getDecorView();
        if (i == 2) {
            decorView.setRenderEffect(null);
            i = 1;
        } else {
            decorView.setRenderEffect(RenderEffect.createBlurEffect(13, 13, Shader.TileMode.CLAMP));
            i = i + 1;
        }
    }

    // 测试报错
    private void error() {
        String str = null;
        str.length();
    }

    /**
     * 切换屏幕方向：横屏转竖屏，竖屏转横屏。
     *
     * <p>通过比较当前配置的 orientation 与 requestedOrientation 判断实际方向， 然后设置相反的方向。调用后系统会重建 Activity 以应用新方向。
     */
    private void toggleScreen() {
        // 获取当前实际的屏幕方向
        currentOrientation = getResources().getConfiguration().orientation;
        // 获取当前请求的方向（可能为 SCREEN_ORIENTATION_UNSPECIFIED）
        requestedOrientation = getRequestedOrientation();

        // 判断当前是否为横屏：
        // 1. 配置为横屏，或
        // 2. 已显式请求横屏
        isLandscape =
                currentOrientation == Configuration.ORIENTATION_LANDSCAPE
                        || requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                        || requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        || requestedOrientation
                                == ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE;

        // 横屏 → 竖屏，竖屏 → 横屏
        if (isLandscape) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        }
    }

    /**
     * 将当前 Emoji 背景导出为图片并发起系统分享。
     *
     * <p>实现步骤：
     *
     * <ol>
     *   <li>将 {@link EmojiBackgroundDrawable} 绘制为 Bitmap
     *   <li>把 Bitmap 以 PNG 格式写入 app 缓存目录
     *   <li>通过 {@link Intent#ACTION_SEND} 发送图片，拉起系统分享面板
     * </ol>
     */
    private void shareEmojiBackground() {
        bitmap = emojiDrawable.toBitmap();
        if (bitmap == null) {
            showToast(R.string.emoji_bg_not_ready);
            return;
        }

        shareDir = new File(getCacheDir(), "share");
        if (!shareDir.exists() && !shareDir.mkdirs()) {
            showToast(R.string.emoji_bg_cache_dir_fail);
            return;
        }

        imageFile = new File(shareDir, "emoji_background_" + System.currentTimeMillis() + ".png");
        try (OutputStream out = new FileOutputStream(imageFile)) {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                out.flush();
            }
        } catch (IOException e) {
            showToast(getString(R.string.emoji_bg_export_fail, e.getMessage()));
            return;
        }

        // 通过 FileProvider 生成可分享的 content Uri
        uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", imageFile);

        share = new Intent(Intent.ACTION_SEND);
        share.setType("image/png");
        share.putExtra(Intent.EXTRA_STREAM, uri);
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        share.setClipData(ClipData.newRawUri("emoji_background", uri));
        startActivity(
                Intent.createChooser(share, getString(R.string.share_emoji_background_title)));
    }

    /**
     * 解析主题属性 {@code ?attr/colorSurface} 为实际的 ARGB 颜色值。
     *
     * <p>{@code colorSurface} 是 Material 主题中的表面背景色，可能带透明度或参与动态取色， 无法直接作为 int 传给 {@code
     * setBackgroundColor()}，须先经主题解析得到最终颜色。
     *
     * @return 解析后的表面颜色（ARGB）
     */
    private int resolveColorSurface() {
        typedValue = new TypedValue();
        if (getTheme()
                .resolveAttribute(
                        com.google.android.material.R.attr.colorPrimaryContainer,
                        typedValue,
                        true)) {
            return typedValue.data; // 已解析的 ARGB 颜色值
        }
        // 兜底：解析失败时返回一个安全颜色
        return ContextCompat.getColor(this, R.color.system_accent1_100);
    }

    /** 封装 Toast：短时间显示字符串资源 */
    private void showToast(int resId) {
        Toast.makeText(this, resId, Toast.LENGTH_SHORT).show();
    }

    /** 封装 Toast：短时间显示字符串文本 */
    private void showToast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }
    
    /** 屏幕方向发生改变监听 */
    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        this.newConfig = newConfig;
        if (this.newConfig.orientation != lastOrientation) {
            lastOrientation = this.newConfig.orientation;
            // 不做处理
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        // 释放线程池，避免内存泄漏
        if (emojiDrawable != null) {
            emojiDrawable.release();
            emojiDrawable = null;
        }

        // 关闭侧边栏，避免窗口泄漏
        if (sheetDialog != null) {
            sheetDialog.dismiss();
            sheetDialog = null;
        }

        // 关闭关于对话框，避免窗口泄漏
        if (aboutDialog != null) {
            aboutDialog = null;
            aboutDialog = null;
        }

        // 释放视图绑定，避免内存泄漏
        this.activityMainBinding = null;
        this.sidesheetDetachedColorBinding = null;

        // 释放其他引用，避免内存泄漏
        this.gestureDetector = null;
        this.popup = null;
        this.bitmap = null;
        this.shareDir = null;
        this.imageFile = null;
        this.uri = null;
        this.typedValue = null;
        this.share = null;
        this.splashScreen = null;
        this.decorView = null;
    }
}
